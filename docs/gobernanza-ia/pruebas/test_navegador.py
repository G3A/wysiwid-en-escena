"""Pruebas en navegadores reales (Chrome o Chromium, y Firefox, sin interfaz) del árbol y del visor.

Las demás pruebas corren la lógica sin dibujar la página; estas la dibujan. Cubren lo que solo se ve al dibujar: una
excepción al mostrar un plan, un texto con HTML que aparece escapado, el formulario de evidencias y los estados que
ve el auditor. Inyectan un script en una copia temporal de la página (como el recorrido) y leen el DOM resultante.

Buscan Chrome en la variable CHROME y Firefox en la variable FIREFOX, en el PATH o en su ruta habitual de Windows y
macOS; las de un navegador que no encuentran se saltan. Chrome entrega la página con --dump-dom. Firefox no tiene ese
modo: con un perfil temporal que habilita dump() y window.close(), la página escribe su resultado en la salida
estándar y cierra el navegador (sin Selenium ni geckodriver). Safari no corre en Windows ni sin interfaz.

Correr:  python -m unittest discover -s docs/gobernanza-ia/pruebas -v
"""
import base64
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile
import unittest

AQUI = pathlib.Path(__file__).resolve().parent
ARBOL = AQUI.parent / "arbol-de-decision.html"
VISOR = AQUI.parent / "visor-auditoria.html"


def buscar_chrome():
    candidatos = [os.environ.get("CHROME")] + [shutil.which(x) for x in ("chrome", "google-chrome", "chromium", "chromium-browser")]
    candidatos += [r"C:\Program Files\Google\Chrome\Application\chrome.exe",
                   r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
                   "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"]
    return next((c for c in candidatos if c and pathlib.Path(c).is_file()), None)


def buscar_firefox():
    candidatos = [os.environ.get("FIREFOX"), shutil.which("firefox")]
    candidatos += [r"C:\Program Files\Mozilla Firefox\firefox.exe", r"C:\Program Files (x86)\Mozilla Firefox\firefox.exe",
                   "/Applications/Firefox.app/Contents/MacOS/firefox"]
    return next((c for c in candidatos if c and pathlib.Path(c).is_file()), None)


CHROME = buscar_chrome()
FIREFOX = buscar_firefox()

# Escenarios del árbol principal: cubren todos los planes que hoy existen.
ESCENARIOS = {
    "prod": {"uso": "prod", "desarrollo": "ambos", "datos": "si", "paises": ["UE", "PE", "CO"], "rol": "ambos", "prohibido": "no",
             "altoRiesgo": "si", "transparencia": ["chat", "sintetico"], "gpai": "sistemico", "sector": ["finanzas", "salud"],
             "contrato": ["27001", "42001", "otra"], "demostrar": "certificar", "iso27001": "si"},
    "prohibido": {"uso": "prod", "desarrollo": "propio", "datos": "si", "paises": ["UE"], "rol": "proveedor", "prohibido": "si"},
    "dudas": {"uso": "prod", "desarrollo": "propio", "datos": "nose", "paises": ["UE"], "rol": "despliegue", "prohibido": "no",
              "altoRiesgo": "nose", "transparencia": [], "gpai": "no", "sector": [], "contrato": [], "demostrar": "documentar",
              "iso27001": "no"},
    "documentar": {"uso": "prod", "desarrollo": "externo", "datos": "si", "paises": ["CO"], "sector": [], "contrato": [],
                   "demostrar": "documentar", "iso27001": "no"},
    "dev": {"uso": "dev", "desarrollo": "propio", "datos": "si", "paises": ["CO"], "sector": [], "contrato": [], "demostrar": "documentar",
            "iso27001": "no"},
    "nada": {"uso": "none", "desarrollo": "no", "datos": "no", "paises": ["MX"], "sector": [], "contrato": [], "iso27001": "no"},
}

ARNES = r"""
window.HOY_PRUEBA = "2026-12-12";
(function () {
  const salida = {};
  const fin = () => { const pre = document.createElement("pre"); pre.id = "resultado-prueba";
    pre.textContent = JSON.stringify(salida); document.body.appendChild(pre); };
  try {
    const [caso, arg] = decodeURIComponent(location.hash.slice(1)).split("|");
    const usar = r => { Object.keys(respuestas).forEach(k => delete respuestas[k]); Object.assign(respuestas, r); estado.actual = "fin"; };
    const tarea = (plan, nodo) => {
      const p = hojaDeRuta(aplicables()).find(x => x.id === plan);
      return decisiones(p, aplicables()).find(d => d.n.id === nodo).items.filter(x => x.tipo !== "alerta")[0].id;
    };
    const EV = { tipo: "prueba-eficacia", ubicacion: "https://ci.ejemplo/runs/9", prueba: "", responsable: "Líder técnico",
      verificado_por: "Auditoría interna", resultado: "eficaz", aprobado_por: "", fecha: "2026-12-10", revisar_antes_de: "2027-03-10", sha256: "", notas: "" };
    const BASE = { uso: "prod", desarrollo: "propio", datos: "si", paises: ["CO"], sector: [], contrato: [], demostrar: "documentar", iso27001: "no" };

    if (caso === "planes") {
      // Dibuja cada plan con su subárbol respondido con las primeras y con las últimas opciones.
      usar(JSON.parse(arg));
      salida.planes = []; salida.fallas = []; salida.pilares = {};
      // Un texto con HTML que se dibuja escapado deja la etiqueta a la vista. Se mira solo lo que se ve:
      // el texto de los <script> (las plantillas y este mismo arnés) no cuenta.
      const revisar = donde => {
        const vista = document.body.cloneNode(true);
        vista.querySelectorAll("script, style").forEach(x => x.remove());
        const escapado = vista.textContent.match(/.{0,40}<\/?(b|i|em|strong|code|br|ul|li|a)(\s[^>]*)?>.{0,20}/i);
        if (escapado) salida.fallas.push(donde + ": etiqueta HTML a la vista: " + escapado[0]);
      };
      for (const extremo of ["primera", "ultima"]) {
        for (const p of hojaDeRuta(aplicables())) {
          const r = sub(p.id).r;
          Object.keys(r).forEach(k => delete r[k]);
          for (const n of p.arbol) {
            if (!subAplica(n, r, aplicables())) continue;
            const o = extremo === "primera" ? n.ops[0] : n.ops[n.ops.length - 1];
            r[n.id] = n.tipo === "varios" ? n.ops.map(x => x.v) : o.v;
          }
          estado.activo = p.id;
          // Cada pregunta del subárbol (su ayuda y su «por qué» solo se ven mientras está en curso) y el plan terminado.
          const pasos = extremo === "primera" ? p.arbol.filter(n => subAplica(n, r, aplicables())).map(n => n.id) : [];
          try {
            for (const paso of pasos) { sub(p.id).actual = paso; dibujar(); revisar(p.id + " · " + paso); }
            sub(p.id).actual = "fin";
            dibujar();
            revisar(p.id + " (" + extremo + ")");
          } catch (e) { salida.fallas.push(p.id + " (" + extremo + "): " + e.message); }
          if (extremo === "primera") salida.planes.push(p.id);
          salida.pilares[p.id] = [...document.querySelectorAll(".plan-cab .pilar")].map(x => x.textContent);
        }
      }
    }
    if (caso === "formulario") {
      usar(BASE); sub("eficacia").r.como = "documental"; sub("eficacia").actual = "fin"; estado.activo = "eficacia";
      const id = tarea("eficacia", "como"); estado.abierta = id; dibujar();
      const f = document.querySelector("form.form-ev");
      const datos = JSON.parse(arg);
      Object.entries(datos).forEach(([k, v]) => { f[k].value = v; });
      f.requestSubmit();
      salida.errores = [...f.isConnected ? f.querySelectorAll(".errores div") : []].map(d => d.textContent);
      salida.guardada = estado.evidencias[id] || null;
      salida.registro = registroEvidencias().evidencias.find(e => e.id === id);
    }
    if (caso === "ineficaz") {
      usar(BASE); sub("eficacia").r.como = "documental"; sub("eficacia").actual = "fin"; estado.activo = "eficacia";
      const id = tarea("eficacia", "como"); estado.evidencias[id] = { ...EV, resultado: arg }; dibujar();
      const li = document.querySelector(`[data-evid="${id}"]`).closest("li");
      salida.chip = li.querySelector(".chip.est").textContent; salida.clase = li.className;
    }
    if (caso === "filtroPilar") {
      // La lista de planes filtrada por pilar: botones, planes y fases a la vista, plan abierto.
      usar(JSON.parse(arg)); estado.activo = "aiActUE"; dibujar();
      const vista = () => ({
        botones: [...document.querySelectorAll("#lista-planes [data-filtro-pilar]")].map(b => [b.dataset.filtroPilar, b.textContent, b.classList.contains("activo")]),
        planes: [...document.querySelectorAll("#lista-planes button[data-plan]")].map(b => b.dataset.plan),
        fases: [...document.querySelectorAll("#lista-planes .fn")].map(x => x.textContent),
        activo: estado.activo, titulo: document.querySelector(".plan-cab h3").textContent });
      salida.todos = vista();
      document.querySelector('#lista-planes [data-filtro-pilar="seguridad"]').click();
      salida.seguridad = vista();
      salida.esperados = hojaDeRuta(aplicables()).filter(p => p.pilares.includes("seguridad")).map(p => p.id);
      document.querySelector('#lista-planes [data-filtro-pilar="transversal"]').click();
      salida.transversal = vista();
      // Ir a un plan de otro pilar (como «Requiere:» o «Siguiente plan») devuelve el filtro a «Todos».
      document.querySelector('#lista-planes [data-filtro-pilar="seguridad"]').click();
      estado.activo = "aiActUE"; dibujar();
      salida.fuera = vista();
    }
  } catch (e) { salida.excepcion = e.message; }
  fin();
})();
"""

GUION_VISOR = """<script>
(async () => {
  const salida = {};
  try {
    const bin = atob("%s"); const zip = Uint8Array.from(bin, c => c.charCodeAt(0));
    await abrirZip("expediente.zip", zip);
    salida.controles = Object.fromEntries(estadoControles().map(x => [x.id, x.estado]));
    salida.pilares = Object.fromEntries([...document.querySelectorAll("#sec-controles tbody tr")].map(tr =>
      [tr.querySelector("td b").textContent, [...tr.querySelectorAll(".pilar")].map(x => x.textContent)]));
    // Cada filtro por pilar de la pestaña de controles: qué controles deja a la vista.
    salida.filtrosPilar = [];
    for (const b of document.querySelectorAll("#sec-controles [data-pilar]")) {
      const f = b.dataset.pilar;
      document.querySelector(`#sec-controles [data-pilar="${CSS.escape(f)}"]`).click();
      const sel = document.querySelector(`#sec-controles [data-pilar="${CSS.escape(f)}"]`);
      salida.filtrosPilar.push([f, sel.textContent, sel.classList.contains("primario"),
        [...document.querySelectorAll("#sec-controles tbody tr td:first-child b")].map(x => x.textContent)]);
    }
    document.querySelector('#sec-controles [data-pilar="todos"]').click();
    // Un registro sin pilares (anterior a ellos) no muestra la fila de filtros.
    const guardados = res.registro.controles.map(c => c.pilares);
    res.registro.controles.forEach(c => delete c.pilares); dibujar();
    salida.filaSinPilares = !!document.querySelector("#sec-controles [data-pilar]");
    res.registro.controles.forEach((c, i) => { if (guardados[i]) c.pilares = guardados[i]; }); dibujar();
    salida.integridad = $("#integridad .alerta")?.className;
    pestana = "evidencias"; dibujar();
    salida.chips = [...document.querySelectorAll("#sec-evidencias .chip")].map(c => c.textContent);
    salida.verifico = document.body.textContent.includes("Verificó: Auditoría interna");
    // Cada filtro de la pestaña Evidencias: qué evidencias deja a la vista.
    salida.filtros = {};
    for (const b of document.querySelectorAll("#sec-evidencias [data-filtro]")) {
      const f = b.dataset.filtro;
      document.querySelector(`#sec-evidencias [data-filtro="${f}"]`).click();
      salida.filtros[f] = { etiqueta: document.querySelector(`#sec-evidencias [data-filtro="${f}"]`).textContent,
        ids: [...document.querySelectorAll("#sec-evidencias tbody tr td:first-child .mono")].map(x => x.textContent) };
    }
    document.querySelector('#sec-evidencias [data-filtro="todas"]').click();
    // Filtro por pilar de las evidencias (el pilar sale de los controles que citan): cada uno, y combinado con el de estado.
    const idsEv = () => [...document.querySelectorAll("#sec-evidencias tbody tr td:first-child .mono")].map(x => x.textContent);
    salida.pilaresEv = [];
    for (const b of document.querySelectorAll("#sec-evidencias [data-pilar-ev]")) {
      const f = b.dataset.pilarEv;
      document.querySelector(`#sec-evidencias [data-pilar-ev="${CSS.escape(f)}"]`).click();
      const sel = document.querySelector(`#sec-evidencias [data-pilar-ev="${CSS.escape(f)}"]`);
      salida.pilaresEv.push([f, sel.textContent, sel.classList.contains("primario"), idsEv()]);
    }
    document.querySelector('#sec-evidencias [data-filtro="pendientes"]').click();
    document.querySelector('#sec-evidencias [data-pilar-ev="<b>otro</b>"]').click();
    salida.combinado = idsEv();
    document.querySelector('#sec-evidencias [data-filtro="avisos"]').click();
    document.querySelector('#sec-evidencias [data-pilar-ev="sin"]').click();
    salida.combinadoVacio = document.querySelector("#sec-evidencias tbody").textContent.trim();
    document.querySelector('#sec-evidencias [data-filtro="todas"]').click();
    document.querySelector('#sec-evidencias [data-pilar-ev="todos"]').click();
    // Ver un documento: diálogo modal con su huella.
    document.querySelector("[data-ver]").click();
    await new Promise(r => setTimeout(r, 300));
    salida.dialogo = { abierto: $("#ver").open, titulo: $("#ver-titulo").textContent, texto: $("#ver-cuerpo").textContent };
    $("#ver").close(); $("#cerrar").click();
    // La misma carpeta, como la entrega el navegador al elegirla: archivos con su ruta relativa.
    const mapa = await Nucleo.leerZip(zip);
    const archivos = [...mapa].filter(([r]) => !["expediente.json", "verificacion.txt"].includes(r))
      .map(([r, b]) => ({ webkitRelativePath: "repo/" + r, name: r.split("/").pop(), arrayBuffer: async () => b.slice().buffer }));
    await abrirCarpeta(archivos);
    salida.carpeta = { tipo: abierto.tipo, controles: Object.fromEntries(estadoControles().map(x => [x.id, x.estado])) };
  } catch (e) { salida.excepcion = e.message; }
  const pre = document.createElement("pre"); pre.id = "resultado-prueba"; pre.textContent = JSON.stringify(salida);
  document.body.appendChild(pre);
})();
</script></body>"""


def chrome(url, tmp):
    perfil = tempfile.mkdtemp(dir=tmp)
    r = subprocess.run([CHROME, "--headless=new", "--disable-gpu", f"--user-data-dir={perfil}", "--virtual-time-budget=10000",
                        "--dump-dom", url], capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=180)
    m = re.search(r'<pre id="resultado-prueba">(.*?)</pre>', r.stdout, re.S)
    if not m:
        raise AssertionError("la página no terminó la prueba:\n" + r.stdout[-2000:] + r.stderr[-2000:])
    import html
    return json.loads(html.unescape(m.group(1)))


PREFERENCIAS_FIREFOX = """\
user_pref("browser.dom.window.dump.enabled", true);
user_pref("dom.allow_scripts_to_close_windows", true);
user_pref("browser.shell.checkDefaultBrowser", false);
user_pref("browser.startup.page", 0);
user_pref("browser.startup.homepage_override.mstone", "ignore");
user_pref("browser.aboutwelcome.enabled", false);
user_pref("datareporting.policy.dataSubmissionEnabled", false);
user_pref("toolkit.telemetry.reportingpolicy.firstRun", false);
"""


def firefox(url, tmp):
    perfil = pathlib.Path(tempfile.mkdtemp(dir=tmp))
    (perfil / "user.js").write_text(PREFERENCIAS_FIREFOX, encoding="utf-8")
    with subprocess.Popen([FIREFOX, "--headless", "--no-remote", "--profile", str(perfil), url],
                          stdout=subprocess.PIPE, stderr=subprocess.STDOUT) as proceso:
        try:
            salida, _ = proceso.communicate(timeout=120)
        except subprocess.TimeoutExpired:
            proceso.kill()
            salida, _ = proceso.communicate()
    m = re.search(rb"RESULTADO-PRUEBA (.*)", salida)
    if not m:
        raise AssertionError("la página no terminó la prueba:\n" + salida[-3000:].decode("utf-8", "replace"))
    return json.loads(m.group(1).decode("ascii"))


NAVEGADORES = {"chrome": (CHROME, chrome), "firefox": (FIREFOX, firefox)}

# Un error de JavaScript fuera de la prueba también cuenta: queda en el resultado. En Firefox el resultado sale por
# dump(), en ASCII para no depender de la página de códigos de la consola, y la página cierra el navegador.
VIGIA = r"""<script>
window.addEventListener("error", e => { const p = document.createElement("pre"); p.id = "resultado-prueba";
  p.textContent = JSON.stringify({ excepcion: "error global: " + e.message }); document.body.appendChild(p); });
new MutationObserver((_, o) => {
  const p = document.getElementById("resultado-prueba");
  if (!p || typeof dump !== "function") return;
  o.disconnect();
  dump("RESULTADO-PRUEBA " + p.textContent.replace(/[\u0080-￿]/g, c => "\\u" + c.charCodeAt(0).toString(16).padStart(4, "0")) + "\n");
  window.close();
}).observe(document.documentElement, { childList: true, subtree: true });
</script>"""


def con_vigia(pagina, guion):
    return pagina.replace("<head>", "<head>\n" + VIGIA, 1).replace("</body>", guion, 1)


class EnUnNavegador:
    """Base de las pruebas: cada subclase fija NAVEGADOR («chrome» o «firefox») y se salta si no lo encuentra."""
    NAVEGADOR = None

    @classmethod
    def setUpClass(cls):
        ejecutable, abrir = NAVEGADORES[cls.NAVEGADOR]
        cls.abrir = staticmethod(abrir)
        if not ejecutable:
            raise unittest.SkipTest(f"no se encontró {cls.NAVEGADOR} (variable {cls.NAVEGADOR.upper()}) para las pruebas en el navegador")
        cls.tmp = tempfile.TemporaryDirectory()
        cls.preparar(pathlib.Path(cls.tmp.name))

    @classmethod
    def preparar(cls, tmp):
        pass

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()


class ArbolEnElNavegador(EnUnNavegador):

    @classmethod
    def preparar(cls, tmp):
        destino = tmp / "arbol.html"
        guion = "<script>try{\n" + ARNES + "\n}catch(e){}</script>\n</body>"
        destino.write_text(con_vigia(ARBOL.read_text(encoding="utf-8"), guion), encoding="utf-8", newline="\n")
        cls.url = destino.as_uri()

    def correr(self, caso, arg=""):
        salida = self.abrir(self.url + "#" + caso + "|" + arg.replace("#", "%23"), self.tmp.name)
        self.assertNotIn("excepcion", salida, salida.get("excepcion"))
        return salida

    def test_cada_plan_se_dibuja_sin_errores_ni_html_escapado(self):
        vistos, pilares = set(), {}
        for nombre, respuestas in ESCENARIOS.items():
            with self.subTest(escenario=nombre):
                salida = self.correr("planes", json.dumps(respuestas))
                vistos.update(salida["planes"])
                self.assertEqual([], salida["fallas"])
                pilares.update(salida["pilares"])
        # Los escenarios deben recorrer todos los planes: si se agrega uno, hay que cubrirlo aquí.
        planes = set(re.findall(r"^  (\w+): \{\n    fase:", ARBOL.read_text(encoding="utf-8"), re.M))
        self.assertEqual(set(), planes - vistos)
        # Cada plan muestra su pilar en la cabecera: el principal primero.
        self.assertEqual([], [p for p, v in pilares.items() if not v])
        self.assertEqual(["Seguridad", "Cumplimiento"], pilares["sdlc"])
        self.assertEqual(["Transversal: eficacia"], pilares["eficacia"])

    def test_filtra_los_planes_por_pilar(self):
        salida = self.correr("filtroPilar", json.dumps(ESCENARIOS["prod"]))
        todos = salida["todos"]
        self.assertEqual(["todos", "gobernanza", "seguridad", "cumplimiento", "transversal"], [b[0] for b in todos["botones"]])
        self.assertEqual(("Todos", True), tuple(todos["botones"][0][1:]))
        # Cada botón cuenta los planes de la hoja de ruta con ese pilar.
        seguridad = salida["seguridad"]
        self.assertEqual(salida["esperados"], seguridad["planes"])
        self.assertIn(["seguridad", "Seguridad (%d)" % len(salida["esperados"]), True], seguridad["botones"])
        self.assertIn("seguridadIA", seguridad["planes"])
        self.assertNotIn("aiActUE", seguridad["planes"])
        # El plan abierto (aiActUE, de cumplimiento) no estaba en el filtro: se abre el primero de la lista.
        self.assertEqual(seguridad["planes"][0], seguridad["activo"])
        self.assertNotIn("Fase 2 · Obligaciones legales", seguridad["fases"])          # sin planes de seguridad
        transversal = salida["transversal"]
        self.assertEqual(["eficacia"], transversal["planes"])
        self.assertEqual(["Fase 4 · Operar y vigilar"], transversal["fases"])
        self.assertEqual("eficacia", transversal["activo"])
        self.assertEqual("Eficacia de los controles (aseguramiento)", transversal["titulo"])
        fuera = salida["fuera"]
        self.assertEqual("aiActUE", fuera["activo"])
        self.assertEqual(todos["planes"], fuera["planes"])
        self.assertEqual(("Todos", True), tuple(fuera["botones"][0][1:]))

    def test_el_formulario_rechaza_una_prueba_de_eficacia_sin_resultado_ni_verificador_independiente(self):
        salida = self.correr("formulario", json.dumps({"tipo": "prueba-eficacia", "ubicacion": "https://ci.ejemplo/runs/9",
                                                       "responsable": "Líder técnico", "verificado_por": "líder técnico", "resultado": ""}))
        self.assertIsNone(salida["guardada"])
        self.assertEqual(2, len(salida["errores"]), salida["errores"])
        self.assertTrue(any("resultado" in e for e in salida["errores"]))
        self.assertTrue(any("distinto del responsable" in e for e in salida["errores"]))

    def test_el_formulario_guarda_el_resultado_y_quien_verifico(self):
        salida = self.correr("formulario", json.dumps({"tipo": "prueba-eficacia", "ubicacion": "https://ci.ejemplo/runs/9",
                                                       "responsable": "Líder técnico", "verificado_por": "Auditoría interna",
                                                       "resultado": "degradado"}))
        self.assertEqual("degradado", salida["guardada"]["resultado"])
        self.assertEqual("Auditoría interna", salida["registro"]["verificado_por"])

    def test_otro_tipo_de_evidencia_no_guarda_resultado(self):
        salida = self.correr("formulario", json.dumps({"tipo": "registro", "ubicacion": "https://ci.ejemplo/runs/9",
                                                       "responsable": "Líder técnico", "verificado_por": "X", "resultado": "eficaz"}))
        self.assertNotIn("resultado", salida["guardada"])
        self.assertNotIn("verificado_por", salida["registro"])

    def test_una_tarea_con_un_control_ineficaz_se_marca_y_no_queda_hecha(self):
        salida = self.correr("ineficaz", "ineficaz")
        self.assertEqual("Control ineficaz: corrígelo", salida["chip"])
        self.assertIn("est-ineficaz", salida["clase"])
        self.assertEqual("Con evidencia", self.correr("ineficaz", "eficaz")["chip"])


# Como en test_verificar_evidencias.py: baja los límites de zipfile para que el verificador escriba el expediente en ZIP64.
FORZAR_ZIP64 = ("import runpy, sys, zipfile; zipfile.ZIP64_LIMIT = zipfile.ZIP_FILECOUNT_LIMIT = 1;"
                " sys.argv = sys.argv[1:]; runpy.run_path(sys.argv[0], run_name='__main__')")


class VisorEnElNavegador(EnUnNavegador):
    """El visor abre un expediente real (lo genera el verificador), muestra los estados de eficacia y sus documentos,
    y abre la misma carpeta como la entrega el navegador."""

    def abrir_expediente(self, zip64):
        tmp = pathlib.Path(tempfile.mkdtemp(dir=self.tmp.name))
        raiz = tmp / "repo"
        (raiz / "cumplimiento" / "documentos").mkdir(parents=True)
        verificador = re.search(r'<script type="text/plain" data-archivo="cumplimiento/verificar_evidencias.py">\n(.*?)</script>',
                                ARBOL.read_text(encoding="utf-8"), re.S).group(1)
        (raiz / "cumplimiento" / "verificar_evidencias.py").write_text(verificador, encoding="utf-8", newline="\n")
        (raiz / "ci.yml").write_text("name: ci\n", encoding="utf-8", newline="\n")
        base = {"criterio": "", "estado": "cumplida", "ubicacion": "ci.yml", "prueba": "", "aprobado_por": "", "sha256": "",
                "fecha": "2026-12-01", "revisar_antes_de": "2027-03-01", "tipo": "prueba-eficacia", "responsable": "Líder técnico",
                "verificado_por": "Auditoría interna", "plan": "eficacia", "tarea": "Prueba"}
        registro = {"version": 1, "exigir_cobertura": False,
                    "controles": [{"id": c, "titulo": c, "aplica": True, "justificacion": "", **p} for c, p in (
                        ("A", {"pilares": ["seguridad", "cumplimiento"]}), ("B", {}), ("C", {"pilares": ["transversal"]}),
                        ("D", {"pilares": ["<b>otro</b>"]}))],
                    "evidencias": [{**base, "id": "e:1", "referencias": ["A"], "resultado": "ineficaz"},
                                   {**base, "id": "e:2", "referencias": ["A"], "tipo": "configuracion"},
                                   {**base, "id": "e:3", "referencias": ["B"], "resultado": "degradado"},
                                   {**base, "id": "e:4", "referencias": ["C"], "resultado": "eficaz"},
                                   {**base, "id": "e:5", "referencias": ["D"], "tipo": "configuracion",
                                    "revisar_antes_de": "2026-12-30"},                     # vence pronto
                                   {**base, "id": "e:6", "referencias": ["D"], "tipo": "configuracion", "estado": "pendiente"},
                                   {**base, "id": "e:7", "referencias": ["B"], "tipo": "configuracion",
                                    "revisar_antes_de": "2026-11-30"}]}                    # vencida
        (raiz / "cumplimiento" / "evidencias.json").write_text(json.dumps(registro, ensure_ascii=False), encoding="utf-8")
        expediente = tmp / "expediente.zip"
        subprocess.run([sys.executable, "-I", *(["-c", FORZAR_ZIP64] if zip64 else []),
                        str(raiz / "cumplimiento" / "verificar_evidencias.py"), "--raiz", str(raiz),
                        "--hoy", "2026-12-12", "--expediente", str(expediente)], capture_output=True)
        self.assertEqual(zip64, b"PK\x06\x06" in expediente.read_bytes())
        pagina = tmp / "visor.html"
        guion = GUION_VISOR % base64.b64encode(expediente.read_bytes()).decode()
        pagina.write_text(con_vigia(VISOR.read_text(encoding="utf-8"), guion), encoding="utf-8", newline="\n")
        salida = self.abrir(pagina.as_uri(), tmp)
        self.assertNotIn("excepcion", salida, salida.get("excepcion"))
        return salida

    def comprobar(self, salida):
        estados = {"A": "Control ineficaz", "B": "Con observaciones", "C": "Con evidencia vigente",
                   "D": "Vigente, vence pronto"}
        self.assertEqual(estados, salida["controles"])
        self.assertEqual("alerta bien", salida["integridad"])
        # El pilar de cada control (lo escribe el árbol); un valor que no conoce se muestra tal cual, escapado.
        self.assertEqual({"A": ["Seguridad", "Cumplimiento"], "B": [], "C": ["Transversal: eficacia"], "D": ["<b>otro</b>"]},
                         salida["pilares"])
        # Filtro por pilar: los presentes en el orden de siempre, con su número de controles; luego los desconocidos y
        # los controles sin pilar. Gobernanza no aparece: ningún control la tiene.
        self.assertEqual([["todos", "Todos", True, ["A", "B", "C", "D"]],
                          ["seguridad", "Seguridad (1)", True, ["A"]],
                          ["cumplimiento", "Cumplimiento (1)", True, ["A"]],
                          ["transversal", "Transversal: eficacia (1)", True, ["C"]],
                          ["<b>otro</b>", "<b>otro</b> (1)", True, ["D"]],
                          ["sin", "Sin pilar (1)", True, ["B"]]], salida["filtrosPilar"])
        self.assertFalse(salida["filaSinPilares"])
        # En Evidencias: el pilar de cada evidencia es el de los controles que cita; se combina con el filtro de estado.
        self.assertEqual([["todos", "Todos", True, ["e:1", "e:2", "e:3", "e:4", "e:5", "e:6", "e:7"]],
                          ["seguridad", "Seguridad (2)", True, ["e:1", "e:2"]],
                          ["cumplimiento", "Cumplimiento (2)", True, ["e:1", "e:2"]],
                          ["transversal", "Transversal: eficacia (1)", True, ["e:4"]],
                          ["<b>otro</b>", "<b>otro</b> (2)", True, ["e:5", "e:6"]],
                          ["sin", "Sin pilar (2)", True, ["e:3", "e:7"]]], salida["pilaresEv"])
        self.assertEqual(["e:6"], salida["combinado"])
        self.assertEqual("Ninguna con este filtro.", salida["combinadoVacio"])
        for etiqueta in ("Ineficaz", "Degradado", "Válida"):
            self.assertIn(etiqueta, salida["chips"])
        self.assertEqual(1, salida["chips"].count("Vence pronto"))     # e:5; la degradada no se rotula así
        # «Vencen pronto» no mezcla las pruebas degradadas; ellas y las ineficaces tienen su propio filtro. Las vencidas
        # tienen el suyo y siguen también en «Con errores» (son error del CI).
        filtros = {f: (x["etiqueta"], x["ids"]) for f, x in salida["filtros"].items()}
        self.assertEqual({"todas": ("Todas", ["e:1", "e:2", "e:3", "e:4", "e:5", "e:6", "e:7"]),
                          "cumplidas": ("Cumplidas", ["e:1", "e:2", "e:3", "e:4", "e:5", "e:7"]),
                          "errores": ("Con errores", ["e:1", "e:7"]),
                          "vencidas": ("Vencidas", ["e:7"]),
                          "avisos": ("Vencen pronto", ["e:5"]),
                          "eficacia": ("Degradadas o ineficaces", ["e:1", "e:3"]),
                          "pendientes": ("Pendientes", ["e:6"])}, filtros)
        self.assertTrue(salida["verifico"])
        self.assertTrue(salida["dialogo"]["abierto"])
        self.assertEqual("ci.yml", salida["dialogo"]["titulo"])
        self.assertIn("SHA-256 ", salida["dialogo"]["texto"])
        self.assertIn("name: ci", salida["dialogo"]["texto"])
        self.assertEqual({"tipo": "Carpeta del repositorio", "controles": estados}, salida["carpeta"])

    def test_muestra_los_controles_ineficaces_y_degradados(self):
        self.comprobar(self.abrir_expediente(zip64=False))

    def test_abre_un_expediente_zip64(self):
        self.comprobar(self.abrir_expediente(zip64=True))


class ArbolEnChrome(ArbolEnElNavegador, unittest.TestCase):
    NAVEGADOR = "chrome"


class ArbolEnFirefox(ArbolEnElNavegador, unittest.TestCase):
    NAVEGADOR = "firefox"


class VisorEnChrome(VisorEnElNavegador, unittest.TestCase):
    NAVEGADOR = "chrome"


class VisorEnFirefox(VisorEnElNavegador, unittest.TestCase):
    NAVEGADOR = "firefox"


if __name__ == "__main__":
    unittest.main()
