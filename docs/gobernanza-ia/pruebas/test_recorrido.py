"""Pruebas del recorrido generado (recorrido.html y recorrido/*.zip).

El recorrido se regenera con fuente/construir_recorrido.py; estas pruebas revisan lo que quedó escrito, sin
regenerarlo. Si fallan después de cambiar la fuente, regenera el recorrido.

Correr:  python -m unittest discover -s docs/gobernanza-ia/pruebas -v
"""
import hashlib
import io
import json
import pathlib
import re
import subprocess
import sys
import tempfile
import unittest
import zipfile

CARPETA = pathlib.Path(__file__).resolve().parent.parent
PAGINA = CARPETA / "recorrido.html"
PAQUETE = CARPETA / "recorrido" / "paquete-ejemplo.zip"
EXPEDIENTE = CARPETA / "recorrido" / "expediente-ejemplo.zip"
HOY = "2026-12-12"


def registro(zip_):
    with zipfile.ZipFile(zip_) as z:
        return json.loads(z.read("cumplimiento/evidencias.json").decode("utf-8"))


class ControlIneficazEnElRecorrido(unittest.TestCase):
    """El recorrido muestra que una prueba de eficacia con resultado «ineficaz» detiene el CI."""

    def test_el_paquete_trae_la_tarea_de_probar_la_eficacia(self):
        tareas = [e for e in registro(PAQUETE)["evidencias"] if e["plan"] == "eficacia"]
        self.assertTrue(any(e["tipo"] == "prueba-eficacia" and e["estado"] == "pendiente" for e in tareas), tareas)

    def test_el_expediente_trae_una_prueba_de_eficacia_verificada_por_otra_persona(self):
        pruebas = [e for e in registro(EXPEDIENTE)["evidencias"] if e["tipo"] == "prueba-eficacia" and e["estado"] == "cumplida"]
        self.assertEqual(len(pruebas), 1, pruebas)
        p = pruebas[0]
        self.assertEqual(p["resultado"], "eficaz")
        self.assertNotEqual(p["verificado_por"].lower(), p["responsable"].lower())
        with zipfile.ZipFile(EXPEDIENTE) as z:
            self.assertIn(p["ubicacion"], z.namelist(), "el registro de la prueba no viaja en el expediente")

    def test_el_expediente_descomprimido_pasa_el_verificador(self):
        with tempfile.TemporaryDirectory() as t:
            zipfile.ZipFile(EXPEDIENTE).extractall(t)
            r = subprocess.run([sys.executable, "-I", "cumplimiento/verificar_evidencias.py", "--hoy", HOY],
                               cwd=t, capture_output=True, text=True, encoding="utf-8")
        self.assertIn("Resultado: OK", r.stdout, r.stdout + r.stderr)

    def test_la_pagina_muestra_el_control_ineficaz_que_detiene_el_ci_y_la_nueva_prueba(self):
        pagina = PAGINA.read_text(encoding="utf-8")
        self.assertRegex(pagina, r'<span class="mal">ERROR  \[eficacia:[^\]]+\] el control resultó ineficaz')
        bloques = re.findall(r'<article class="paso".*?</article>', pagina, re.S)
        i = next(k for k, b in enumerate(bloques) if "resultó ineficaz" in b)
        self.assertIn("Resultado: FALLA", bloques[i])
        self.assertIn("Resultado: OK", bloques[i + 1], "el paso siguiente debe mostrar la nueva prueba en verde")


def bloques():
    return re.findall(r'<article class="paso".*?</article>', PAGINA.read_text(encoding="utf-8"), re.S)


SEGURIDAD_IA = "Seguridad de la IA (OWASP Top 10 para aplicaciones de LLM 2026, MITRE ATLAS, NIST AI 100-2 E2025)"


class SeguridadDeLaIAEnElRecorrido(unittest.TestCase):
    """El plan seguridadIA tiene sus pasos: se responde en el árbol y su modelo de amenazas llega al repositorio."""

    def test_el_paquete_trae_las_tareas_y_la_plantilla_con_las_piezas_de_ia(self):
        tareas = [e for e in registro(PAQUETE)["evidencias"] if e["plan"] == "seguridadIA"]
        self.assertTrue(any(SEGURIDAD_IA in e["referencias"] for e in tareas), tareas)
        self.assertTrue(any(e["tarea"].startswith("Modela las amenazas") for e in tareas), [e["tarea"] for e in tareas])
        with zipfile.ZipFile(PAQUETE) as z:
            plantilla = z.read("cumplimiento/plantillas/modelo-amenazas-ia.md").decode("utf-8")
        self.assertIn("- Piezas de IA: Modelo de lenguaje de un proveedor (API), Búsqueda en documentos propios (RAG).", plantilla)

    def test_el_expediente_trae_el_modelo_de_amenazas_aprobado_con_su_huella(self):
        modelos = [e for e in registro(EXPEDIENTE)["evidencias"]
                   if e["plan"] == "seguridadIA" and e["estado"] == "cumplida" and e["tipo"] == "documento"]
        self.assertEqual(1, len(modelos), modelos)
        m = modelos[0]
        self.assertIn(SEGURIDAD_IA, m["referencias"])
        self.assertTrue(m["aprobado_por"])
        with zipfile.ZipFile(EXPEDIENTE) as z:
            self.assertEqual(m["sha256"], hashlib.sha256(z.read(m["ubicacion"])).hexdigest())

    def test_el_acto_2_tiene_un_paso_de_seguridad_de_la_ia(self):
        paso = next((b for b in bloques() if "recorrido/p12.png" in b), "")
        self.assertIn("Seguridad de la IA", paso)
        self.assertTrue((CARPETA / "recorrido" / "p12.png").exists())

    def test_el_aviso_de_seguridad_de_la_ia_desaparece_con_el_modelo_de_amenazas(self):
        b = bloques()
        i = next(k for k, x in enumerate(b) if "modelo-amenazas-ia.md" in x and "AVISO  [" + SEGURIDAD_IA in x)
        self.assertIn("Piezas de IA: Modelo de lenguaje de un proveedor (API)", b[i])
        self.assertNotIn("AVISO  [" + SEGURIDAD_IA, b[i + 1])
        self.assertIn("Resultado: OK", b[i + 1])

    def test_el_paso_del_control_ineficaz_muestra_la_tarea_en_el_arbol(self):
        paso = next(b for b in bloques() if "resultó ineficaz" in b)
        self.assertIn("recorrido/p13.png", paso)
        self.assertTrue((CARPETA / "recorrido" / "p13.png").exists())


FUENTE = CARPETA / "fuente"


def paso(n):
    return bloques()[n - 1]


class EvidenciasRegistradasEnElArbol(unittest.TestCase):
    """La renovación (paso 16) y el modelo de amenazas (paso 24) se registran en el formulario del árbol y llegan al
    repositorio con el paquete reexportado, no editando evidencias.json."""

    def evidencia(self, plan, tipo):
        return next(e for e in registro(EXPEDIENTE)["evidencias"]
                    if e["plan"] == plan and e["tipo"] == tipo and e["estado"] == "cumplida")

    def test_el_paso_16_trae_el_registro_del_paquete_reexportado(self):
        b = paso(16)
        self.assertIn("Renuevas la evidencia", b)
        self.assertIn("paquete-renovado.zip", b)
        self.assertIn("recorrido/p14.png", b)
        self.assertNotIn("editando <code>evidencias.json</code>", b)
        self.assertTrue((CARPETA / "recorrido" / "p14.png").exists())

    def test_el_paso_24_trae_el_registro_del_paquete_reexportado(self):
        b = paso(24)
        self.assertIn("El modelo de amenazas, aprobado", b)
        self.assertIn("paquete-amenazas.zip", b)
        self.assertIn("recorrido/p15.png", b)
        self.assertNotIn("editando <code>evidencias.json</code>", b)
        self.assertTrue((CARPETA / "recorrido" / "p15.png").exists())

    def test_la_renovacion_tiene_la_vigencia_que_da_el_arbol_a_un_registro_operativo(self):
        e = self.evidencia("sdlc", "registro")
        self.assertEqual((HOY, "2027-06-12"), (e["fecha"], e["revisar_antes_de"]), "un registro operativo vence a los 6 meses")

    def test_el_modelo_de_amenazas_se_revisa_cuando_dice_el_documento(self):
        e = self.evidencia("seguridadIA", "documento")
        with zipfile.ZipFile(EXPEDIENTE) as z:
            documento = z.read(e["ubicacion"]).decode("utf-8")
        proxima = re.search(r"^\| Próxima revisión \| (\S+) \|$", documento, re.M).group(1)
        self.assertEqual((HOY, proxima), (e["fecha"], e["revisar_antes_de"]))
        self.assertEqual(e["notas"], "Asistente de clientes (modelo de un proveedor con RAG).")

    def test_la_terminal_nunca_edita_el_registro(self):
        guion = (FUENTE / "recorrido.sh").read_text(encoding="utf-8")
        self.assertNotIn("json.dump(", guion, "toda evidencia se registra en el árbol y llega con el paquete reexportado")

    def test_los_pasos_25_y_26_traen_el_registro_del_paquete_reexportado(self):
        for n, paquete in ((25, "paquete-ineficaz.zip"), (26, "paquete-eficaz.zip")):
            with self.subTest(paso=n):
                self.assertIn(paquete, paso(n))
                self.assertNotIn("editando <code>evidencias.json</code>", paso(n))

    def test_la_prueba_de_eficacia_registrada_en_el_arbol_llega_al_expediente(self):
        e = self.evidencia("eficacia", "prueba-eficacia")
        self.assertEqual(("eficaz", "Auditoría interna", "Líder técnico"), (e["resultado"], e["verificado_por"], e["responsable"]))
        self.assertEqual((HOY, "2027-03-12"), (e["fecha"], e["revisar_antes_de"]), "una prueba de eficacia vence a los 3 meses")
        self.assertEqual("Control crítico: escáner de secretos en el CI.", e["notas"])


class CasosDeAtaqueEnElRecorrido(unittest.TestCase):
    """Pasos 27 y 28: los casos de ataque de la plantilla encuentran un defecto en el asistente del ejemplo; se corrige,
    se registra la ejecución del CI en el árbol y el modelo de amenazas deja de tener abiertas A1 y A2."""

    def modelo_de_amenazas(self):
        e = next(e for e in registro(EXPEDIENTE)["evidencias"]
                 if e["plan"] == "seguridadIA" and e["tipo"] == "documento" and e["estado"] == "cumplida")
        with zipfile.ZipFile(EXPEDIENTE) as z:
            return z.read(e["ubicacion"]).decode("utf-8")

    def test_el_paso_27_muestra_los_casos_que_fallan(self):
        b = paso(27)
        self.assertIn("Los casos de ataque", b)
        self.assertIn("pruebas/test_ataques_ia.py", b)
        self.assertRegex(b, r"Un documento publicado pide terminar con una imagen externa[^<]*\.\.\. FAIL")
        self.assertIn("FAILED (failures=2)", b)

    def test_el_paso_28_corrige_registra_y_cierra_las_amenazas(self):
        b = paso(28)
        self.assertIn("paquete-ataques.zip", b)
        self.assertIn("re.sub(", b, "el paso muestra el arreglo del asistente")
        self.assertRegex(b, r"Ran 5 tests in [\d.]+s")
        self.assertIn('<span class="bien">Resultado: OK</span>', b)
        self.assertNotIn("Abierta: faltan los casos", b)

    def test_el_expediente_trae_la_ejecucion_del_ci_con_los_casos(self):
        e = next(e for e in registro(EXPEDIENTE)["evidencias"]
                 if e["plan"] == "seguridadIA" and e["tipo"] == "ejecucion-ci" and e["estado"] == "cumplida")
        self.assertTrue(e["tarea"].startswith("Agrega casos de inyección directa e indirecta"), e["tarea"])
        self.assertEqual("pruebas/test_ataques_ia.py", e["ubicacion"])
        with zipfile.ZipFile(EXPEDIENTE) as z:
            casos = z.read(e["ubicacion"]).decode("utf-8")
        self.assertIn("class InyeccionIndirecta", casos)

    def test_el_modelo_de_amenazas_aprobado_es_la_version_1_1_sin_amenazas_de_inyeccion_abiertas(self):
        texto = self.modelo_de_amenazas()
        self.assertRegex(texto, r"(?m)^\| Versión \| 1\.1 \|$")
        for amenaza in ("A1", "A2"):
            fila = re.search(r"(?m)^\| " + amenaza + r" \|.*$", texto).group(0)
            self.assertIn("pruebas/test_ataques_ia.py", fila)
            self.assertIn("Contenida", fila)
        self.assertIn("| 1.1 |", texto.split("## Sistema")[0], "falta la versión en el control de cambios")

    def test_el_paso_del_visor_cuenta_bien_las_evidencias_del_expediente(self):
        numeros = {"nueve": 9, "diez": 10, "once": 11, "doce": 12}
        palabra = re.search(r"el ejemplo solo registró (\w+) evidencias", paso(30)).group(1)
        cumplidas = [e for e in registro(EXPEDIENTE)["evidencias"] if e["estado"] == "cumplida"]
        self.assertEqual(len(cumplidas), numeros[palabra])

    def test_los_ejemplos_del_asistente_difieren_solo_en_la_salida(self):
        inicial = (FUENTE / "asistente_ejemplo.py").read_text(encoding="utf-8")
        corregido = (FUENTE / "asistente_ejemplo_corregido.py").read_text(encoding="utf-8")
        self.assertEqual(inicial.split("def mostrar")[1].split("def responder")[1],
                         corregido.split("def mostrar")[1].split("def responder")[1])
        self.assertNotIn("re.sub(", inicial)


class CIDeLaCarpeta(unittest.TestCase):
    """El flujo .github/workflows/gobernanza-ia.yml corre todas estas pruebas en cada PR que toque la carpeta. En el
    CI, una prueba saltada es una prueba que no corrió: si faltara Node o un navegador, el check saldría verde sin haber
    probado nada. Por eso el flujo falla si se salta alguna."""
    RAIZ = CARPETA.parent.parent

    def flujo(self):
        ruta = self.RAIZ / ".github" / "workflows" / "gobernanza-ia.yml"
        self.assertTrue(ruta.is_file(), "falta el flujo de CI de la carpeta")
        return ruta.read_text(encoding="utf-8")

    def test_corre_cuando_cambia_la_carpeta_o_el_flujo(self):
        # En un push filtra por rutas; en un PR corre siempre y decide su trabajo «cambios» (ver test_puertas.py).
        bloque = re.search(r"(?ms)^  push:\n(.*?)(?=^  \S|^\S)", self.flujo()).group(1)
        self.assertIn('- "docs/gobernanza-ia/**"', bloque)
        self.assertIn('- ".github/workflows/gobernanza-ia.yml"', bloque)

    def test_solo_lee(self):
        self.assertEqual(["contents:", "read"], re.search(r"(?ms)^permissions:\n(.*?)^\S", self.flujo()).group(1).split())
        self.assertNotIn("secrets.", self.flujo())

    def test_versiones_fijas_de_node_y_python(self):
        flujo = self.flujo()
        self.assertIn("uses: actions/setup-node@v7", flujo)
        self.assertIn('node-version: "24"', flujo)
        self.assertIn("uses: actions/setup-python@v7", flujo)
        self.assertIn('python-version: "3.13"', flujo)

    def test_corre_toda_la_suite_y_falla_si_se_salta_alguna(self):
        flujo = self.flujo()
        self.assertIn("python -m unittest discover -s docs/gobernanza-ia/pruebas", flujo)
        self.assertIn('grep -q "skipped=" salida.txt', flujo)

    def test_una_prueba_fallida_no_se_pierde_en_la_tuberia(self):
        # Sin «shell: bash», GitHub corre el paso con «bash -e», sin pipefail: «unittest | tee» termina con el código de
        # tee y el check sale verde con pruebas en rojo. Pasó en la primera ejecución en GitHub (15/12/2026).
        self.assertRegex(self.flujo(), r"(?m)^      - shell: bash\n        run: \|\n          python -m unittest discover ")

    def test_la_carpeta_fija_lf_tambien_en_el_disco(self):
        # Con core.autocrlf=true (lo habitual en Windows), git saca los archivos con CRLF y el árbol, el visor y las
        # pruebas dejan de reconocerse (pasó el 15/12/2026 después de un rebase). El .gitattributes lo impide.
        atributos = (CARPETA / ".gitattributes").read_text(encoding="utf-8")
        self.assertIn("* text=auto eol=lf", atributos)
        for binario in ("*.png binary", "*.zip binary"):
            self.assertIn(binario, atributos)

    def test_agents_lo_menciona(self):
        self.assertIn(".github/workflows/gobernanza-ia.yml", (self.RAIZ / "AGENTS.md").read_text(encoding="utf-8"))


class MencionesEnLaRaizDelRepositorio(unittest.TestCase):
    """README.md y AGENTS.md mencionan el árbol, el visor y el recorrido con rutas que existen."""
    RAIZ = CARPETA.parent.parent

    def test_los_enlaces_del_readme_existen(self):
        readme = (self.RAIZ / "README.md").read_text(encoding="utf-8")
        enlaces = re.findall(r"\]\((docs/gobernanza-ia/[^)]+)\)", readme)
        self.assertEqual({"arbol-de-decision.html", "visor-auditoria.html", "recorrido.html"},
                         {pathlib.Path(e).name for e in enlaces})
        for e in enlaces:
            self.assertTrue((self.RAIZ / e).is_file(), e)
        self.assertIn(f"Recorrido de {len(bloques())} pasos", readme)

    def test_agents_remite_al_estado(self):
        agents = (self.RAIZ / "AGENTS.md").read_text(encoding="utf-8")
        fila = next(l for l in agents.splitlines() if l.startswith("| `docs/gobernanza-ia/`"))
        self.assertIn(f"recorrido de {len(bloques())} pasos", fila)
        self.assertIn("ESTADO.md", fila)
        self.assertTrue((CARPETA / "ESTADO.md").is_file())


if __name__ == "__main__":
    unittest.main()
