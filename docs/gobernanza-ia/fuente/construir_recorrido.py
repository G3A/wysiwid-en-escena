"""Regenera el recorrido (recorrido.html y recorrido/*.png) a partir de arbol-de-decision.html.

Uso, desde la raíz del repositorio:

    python docs/gobernanza-ia/fuente/construir_recorrido.py --chrome "<ruta a chrome>"

Hace, en orden:
  1. Arma una copia de arbol-de-decision.html con arnes.js inyectado (en una carpeta temporal).
  2. Exporta el paquete de cumplimiento (.zip) que genera la página y llena el modelo de amenazas con su plantilla.
  3. Por cada paso del navegador, comprueba que no haya errores de JavaScript y toma la captura.
  4. Exporta otra vez el paquete después de registrar en el árbol la renovación (paso 16), el modelo de amenazas
     (paso 24), la prueba de eficacia (pasos 25 y 26) y los casos de ataque con el modelo 1.1 (paso 28), y corre
     recorrido.sh con esos paquetes (git, unzip, python y Docker); guarda la salida de cada comando.
  5. Abre en visor-auditoria.html el expediente que generó recorrido.sh (y una copia alterada) y toma sus capturas.
  6. Escribe recorrido.html y guarda el paquete y el expediente del ejemplo en recorrido/.

La fecha queda fija (FECHA) en el navegador y en el verificador, para que el resultado no dependa del día.
"""
import argparse
import base64
import html
import io
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

from llenar_modelo_amenazas import con_casos_de_ataque, llenar

FECHA = "2026-12-12"
FUENTE = pathlib.Path(__file__).resolve().parent
CARPETA = FUENTE.parent                       # docs/gobernanza-ia
ARBOL = CARPETA / "arbol-de-decision.html"
DESTINO = CARPETA / "recorrido.html"
CAPTURAS = CARPETA / "recorrido"
PAQUETE = CAPTURAS / "paquete-ejemplo.zip"   # el mismo que usa la parte de terminal; se enlaza desde la página
EXPEDIENTE = CAPTURAS / "expediente-ejemplo.zip"   # el que genera el paso 29; se abre en el visor
VISOR = CARPETA / "visor-auditoria.html"
ALTERADO = "cumplimiento/documentos/ciclo-desarrollo-seguro.md"   # el documento que se altera para el paso 32
# Pasos del visor: qué expediente abre y tamaño de la ventana.
VENTANAS_VISOR = {"v1": (1400, 1750), "v2": (1400, 1000), "v3": (1400, 1050)}
# Paso del arnés y tamaño de ventana de su captura (ancho, alto).
VENTANAS = {"p01": (1400, 1000), "p02": (1400, 1000), "p03": (1400, 1500), "p04": (1400, 1250), "p05": (1400, 1250),
            "p06": (1400, 1500), "p07": (1400, 1000), "p08": (1400, 1450), "p09": (1400, 1150), "p10": (1400, 800),
            "p11": (1400, 1500), "p12": (1400, 1600), "p13": (1400, 900), "p14": (1400, 800), "p15": (1400, 1450),
            "p16": (1400, 1000)}
# Pasos del arnés que reciben el modelo de amenazas aprobado; #zip-ataques recibe además su versión 1.1 (paso 28).
CON_MODELO = {"p15", "zip-amenazas", "zip-ineficaz", "zip-eficaz", "zip-ataques"}
REEXPORTADOS = ("zip-renovado", "zip-amenazas", "zip-ineficaz", "zip-eficaz", "zip-ataques")   # pasos 16, 24, 25, 26 y 28
AMENAZAS = "cumplimiento/plantillas/modelo-amenazas-ia.md"


def escena(tmp):
    """Copia del árbol con el arnés: avisa por el título si hay un error de JavaScript."""
    arbol = ARBOL.read_text(encoding="utf-8")
    arnes = (FUENTE / "arnes.js").read_text(encoding="utf-8").replace('window.HOY_PRUEBA = "2026-12-12"',
                                                                    f'window.HOY_PRUEBA = "{FECHA}"')
    vigia = '<script>window.addEventListener("error",e=>{document.title="ERROR "+e.message});</script>'
    envoltura = ("<script>try{\n" + arnes + "\n}catch(e){document.title=\"EXC \"+e.message}</script>\n</body>")
    destino = tmp / "escena.html"
    destino.write_text(arbol.replace("<head>", "<head>\n" + vigia, 1).replace("</body>", envoltura, 1),
                       encoding="utf-8", newline="\n")
    return destino.as_uri()


def chrome(ejecutable, tmp, url, *opciones):
    perfil = tempfile.mkdtemp(dir=tmp)       # un perfil nuevo por paso: nada queda guardado de un paso al otro
    try:
        r = subprocess.run([ejecutable, "--headless=new", "--disable-gpu", "--hide-scrollbars", f"--user-data-dir={perfil}",
                            "--virtual-time-budget=8000", *opciones, url], capture_output=True, text=True,
                           encoding="utf-8", errors="replace", timeout=180)
        return r.stdout
    finally:
        shutil.rmtree(perfil, ignore_errors=True)


def alterar(expediente):
    """Copia del expediente con un documento cambiado después de generarlo (el manifiesto queda igual)."""
    entrada, salida = zipfile.ZipFile(io.BytesIO(expediente)), io.BytesIO()
    with zipfile.ZipFile(salida, "w", zipfile.ZIP_DEFLATED) as z:
        for info in entrada.infolist():
            datos = entrada.read(info)
            z.writestr(info, datos + "Línea agregada después de aprobado.\n".encode() if info.filename == ALTERADO else datos)
    return salida.getvalue()


def escena_visor(tmp, normal, alterado):
    """Copia del visor que abre el expediente según el fragmento de la URL (#v1, #v2, #v3) y avisa en el título."""
    visor = VISOR.read_text(encoding="utf-8")
    vigia = '<script>window.addEventListener("error",e=>{document.title="ERROR "+e.message});</script>'
    b64 = {k: base64.b64encode(v).decode() for k, v in (("normal", normal), ("alterado", alterado))}
    guion = """<script>
(async () => {
  try {
    const paso = location.hash.slice(1);
    const bin = atob(paso === "v3" ? "%(alterado)s" : "%(normal)s");
    const bytes = Uint8Array.from(bin, c => c.charCodeAt(0));
    await abrirZip("expediente-cumplimiento.zip", bytes);
    if (paso === "v1") {
      notas.auditor = "Auditor externo";
      notas.controles["ISO/IEC 27001:2022 8.25"] = { conclusion: "Conforme", nota: "Ciclo escrito y aprobado; huella verificada." };
      notas.controles["ISO/IEC 27001:2022 8.26"] = { conclusion: "Observación", nota: "La revisión de requisitos se renovó tarde." };
      notas.controles["ISO/IEC 27001:2022 8.27"] = { conclusion: "No conformidad menor", nota: "Sin evidencia de pruebas de arquitectura." };
      dibujar();
    }
    if (paso === "v2") {
      pestana = "evidencias"; filtroEv = "cumplidas"; dibujar();
      verArchivo(res.registro.evidencias.findIndex(e => e.ubicacion === "%(ruta)s"));
      await new Promise(r => setTimeout(r, 500));
    }
    document.title += " · listo";
  } catch (e) { document.title = "EXC " + e.message; }
})();
</script>
</body>""" % {"normal": b64["normal"], "alterado": b64["alterado"], "ruta": ALTERADO}
    destino = tmp / "visor.html"
    destino.write_text(visor.replace("<head>", "<head>\n" + vigia, 1).replace("</body>", guion, 1), encoding="utf-8", newline="\n")
    return destino.as_uri()


def revisar(ejecutable, tmp, url):
    dom = chrome(ejecutable, tmp, url, "--dump-dom")
    titulo = re.search(r"<title>([^<]*)</title>", dom)
    if not titulo or titulo.group(1).startswith(("ERROR", "EXC")):
        sys.exit(f"{url}: {titulo.group(1) if titulo else 'la página no cargó'}")
    return dom


def exportar(ejecutable, tmp, url):
    """Bytes del paquete que exporta el árbol en ese estado del arnés."""
    paquete = re.search(r'<pre id="zip64">([^<]+)</pre>', revisar(ejecutable, tmp, url))
    if not paquete:
        sys.exit(f"{url}: la página no generó el paquete")
    return base64.b64decode(paquete.group(1))


def term(nombre, titulo="Terminal"):
    return f"{{{{TERM:{nombre}:{titulo}}}}}"


def term_html(terminal, nombre, titulo):
    lineas = (terminal / f"{nombre}.txt").read_text(encoding="utf-8").rstrip("\n").split("\n")
    salida = []
    for l in lineas:
        e = html.escape(l)
        if l.startswith("$ "):
            salida.append(f'<span class="cmd"><span class="prompt">$</span> {e[2:]}</span>')
        elif re.match(r"^(ERROR|.*WRN leaks found|Resultado: FALLA|ls: cannot access)", l) or l == "[código de salida: 1]":
            salida.append(f'<span class="mal">{e}</span>')
        elif l.startswith("AVISO"):
            salida.append(f'<span class="aviso">{e}</span>')
        elif re.match(r"^(Resultado: OK|No issues found|.*INF no leaks found)", l) or l == "[código de salida: 0]":
            salida.append(f'<span class="bien">{e}</span>')
        elif re.match(r"^(Total \d+ package|\| https://osv)", l):
            salida.append(f'<span class="mal">{e}</span>')
        else:
            salida.append(e)
    return (f'<div class="terminal"><div class="barra"><i></i><i></i><i></i><span>{html.escape(titulo)}</span></div>'
            f'<pre>{chr(10).join(salida)}</pre></div>')


def captura(n, alt):
    return (f'<a class="captura" href="recorrido/{n}.png" data-ampliar><img src="recorrido/{n}.png" alt="{html.escape(alt)}" '
            f'loading="lazy"></a>')


PASOS = [
    # (acto, id, título, qué haces, qué pasa (html), contenido)
    ("decidir", "Empiezas el árbol",
     "Abres <code>arbol-de-decision.html</code> en el navegador. No hay servidor ni cuenta: todo se guarda en ese navegador.",
     "Son 13 preguntas. A la izquierda ves el recorrido: las que dependen de respuestas anteriores aparecen como "
     "«Depende de respuestas anteriores» y se saltan solas si no te aplican.",
     captura("p01", "Primera pregunta del árbol principal")),
    ("decidir", "Cada respuesta arma el resultado",
     "Respondes: la IA es parte del producto, desarrollas software, tratas datos personales y operas en la "
     "Unión Europea y en Colombia.",
     "A la derecha aparecen las normas que te alcanzan, cada una con <b>«Porque respondiste…»</b>. Marcar la UE agrega "
     "el RGPD, el Reglamento de IA y la alfabetización; marcar Colombia agrega la Ley 1581 y los proyectos de ley en "
     "trámite.",
     captura("p02", "Resultado parcial con las normas que se agregan al marcar países")),
    ("decidir", "El mapa de cumplimiento",
     "Terminas las preguntas (proveedor, sin alto riesgo, chatbot, banca, ISO/IEC 27001 exigida por contrato y "
     "certificación).",
     "El resultado separa lo <b>obligatorio</b> (9 normas en este caso) de lo recomendable. El primer bloque es el "
     "ciclo de desarrollo seguro con sus diez controles, de 8.25 a 8.34.",
     captura("p03", "Mapa de cumplimiento completo")),
    ("implementar", "La hoja de ruta",
     "Pulsas «Ir a la hoja de ruta» y eliges «Ciclo de desarrollo seguro».",
     "Cada norma es un plan, ordenado por fases (fundamentos, obligaciones legales, demostrar, operar). El plan tiene "
     "su propio árbol: arriba el tablero de los diez controles, todos «Sin evaluar»; abajo, la primera pregunta.",
     captura("p04", "Hoja de ruta con el plan de desarrollo seguro abierto")),
    ("implementar", "El subárbol se encadena",
     "Respondes que el ciclo existe pero no está escrito, que no numeras requisitos, que tienes principios de "
     "arquitectura escritos pero sin pruebas…",
     "Cada respuesta abre las preguntas que siguen: «parcial» en 8.25 trae «¿Qué marco usarás?»; un "
     "sistema web con datos personales trae preguntas de privacidad. El tablero se colorea control por control.",
     captura("p05", "Subárbol a mitad de camino con el tablero coloreado")),
    ("implementar", "El plan de acción",
     "Respondes la última pregunta del subárbol.",
     "Queda el plan: 26 tareas, cada una de tipo <b>Hacer</b> (lo que falta) o <b>Verificar</b> (lo que dices tener). "
     "Fíjate en 8.29 y 8.33: respondiste que sí, pero el tablero dice <b>«Declarado · faltan N evidencias»</b>. "
     "Responder que sí no basta: el control no cuenta como cumplido hasta que haya evidencia.",
     captura("p06", "Plan de acción con 26 tareas sin evidencia")),
    ("implementar", "Cómo hacer cada tarea",
     "Abres «Cómo hacerlo y qué evidencia guardar» en la primera tarea.",
     "La ficha dice <b>cuándo está terminada</b>, los pasos, <b>qué evidencia espera un auditor</b> y dónde guardarla. "
     "Si hay plantilla, se descarga ya llena con tus respuestas (aquí, <code>ciclo-desarrollo-seguro.md</code>).",
     captura("p07", "Ficha de la tarea con criterio, pasos y plantilla")),
    ("implementar", "Registrar la evidencia (y que la rechace)",
     "Pulsas «Registrar evidencia», eliges «Documento aprobado» y guardas sin decir quién lo aprobó ni su huella.",
     "El formulario lo rechaza con las mismas reglas que aplicará el CI: un documento aprobado necesita quién lo aprobó "
     "y su huella SHA-256. La huella se calcula eligiendo el archivo; el archivo no sale de tu equipo.",
     captura("p08", "Formulario de evidencia con dos errores de validación")),
    ("implementar", "Evidencia registrada",
     "Completas el aprobador y eliges el archivo; registras también la ejecución del CI que prueba los datos sintéticos.",
     "Las tareas pasan a <b>«Con evidencia»</b>, con su ubicación y su fecha de revisión. 8.33 cambia a "
     "<b>«Cumple, con evidencia»</b>. El avance del plan solo cuenta tareas con evidencia vigente.",
     captura("p09", "Dos tareas con evidencia y el control 8.33 cumplido")),
    ("implementar", "Las evidencias vencen",
     "Pasa el tiempo. Una revisión de requisitos registrada en mayo debía renovarse antes del 30 de noviembre.",
     "La tarea vuelve a quedar pendiente con <b>«Vencida: renuévala»</b>. Cada tipo de evidencia tiene su vigencia "
     "(6 o 12 meses) y 30 días antes avisa «Vence pronto».",
     captura("p10", "Tarea con la evidencia vencida")),
    ("implementar", "Un plan completo",
     "Haces lo mismo en el plan de alfabetización en IA (art. 4 del Reglamento de IA de la UE).",
     "Con todas las decisiones tomadas y cada tarea con evidencia vigente, el plan queda <b>Completo · 100 %</b> y te "
     "propone el siguiente.",
     captura("p11", "Plan de alfabetización completo")),
    ("implementar", "La seguridad de la IA",
     "Abres el plan «Seguridad de la IA» y lo respondes para el asistente de clientes del banco: usa un modelo de un "
     "proveedor que responde con documentos propios (RAG), no tiene modelo de amenazas, se defiende de la inyección "
     "con instrucciones en el prompt y nadie lo prueba con ataques.",
     "Las preguntas dependen de las piezas de IA que marcas: sin agentes no pregunta por sus permisos y sin modelo "
     "propio no pregunta por el robo de los pesos. El plan muestra lo que un análisis de seguridad clásico no ve: "
     "<b>un filtro o una instrucción en el prompt reducen la inyección, pero no la detienen</b>; el control real es "
     "limitar lo que el modelo puede hacer con lo que lee. Entre las tareas está el modelo de amenazas, con su "
     "plantilla.",
     captura("p12", "Plan de seguridad de la IA con sus decisiones y tareas")),
    ("repositorio", "Descargas el paquete y lo pones en tu repositorio",
     "En la hoja de ruta pulsas «Paquete de cumplimiento (.zip)» y lo descomprimes en la raíz de tu repositorio.",
     "Puedes descargar el de este ejemplo: <a href=\"recorrido/paquete-ejemplo.zip\">paquete-ejemplo.zip</a>. "
     "Trae el registro de evidencias (<code>evidencias.json</code>), el verificador, los dos flujos de CI, las "
     "plantillas y un <code>.gitattributes</code> para que git no altere los documentos aprobados (paso 18).",
     term("t01")),
    ("repositorio", "Subes los documentos aprobados",
     "Copias a <code>cumplimiento/documentos/</code> los documentos que registraste y haces el commit (en la vida real, "
     "en un PR que revisa quien aprueba).",
     "Las huellas coinciden con las que calculó el navegador: <code>3d76ae5c…</code> es la del ciclo de desarrollo "
     "y <code>ecc0a5d3…</code> la del plan de formación.",
     term("t02")),
    ("repositorio", "El CI verifica: falla por la evidencia vencida",
     "El flujo <code>cumplimiento.yml</code> corre este mismo comando en cada PR, en cada push a main y cada lunes.",
     "Los <b>AVISO</b> señalan controles que aplican y aún no tienen evidencia: no detienen el CI (salvo que actives "
     "<code>exigir_cobertura</code>). El <b>ERROR</b> sí: la evidencia vencida deja el PR en rojo.",
     term("t03")),
    ("repositorio", "Renuevas la evidencia y pasa",
     "Revisas los requisitos de nuevo. En el árbol pulsas «Ver o renovar evidencia» en la tarea vencida, cambias la "
     "fecha y la de revisión, y vuelves a exportar el paquete (aquí, <code>paquete-renovado.zip</code>). Del paquete "
     "nuevo solo copias el registro y el estado del árbol: lo demás ya está en tu repositorio.",
     "La tarea vuelve a <b>«Con evidencia»</b>, ahora hasta junio: un registro operativo dura 6 meses. En el commit "
     "solo cambian <code>evidencias.json</code> y <code>estado-arbol.json</code>, y con el registro al día el "
     "verificador termina en <b>OK</b>.",
     captura("p14", "Tarea de revisión de requisitos renovada en el árbol")
     + term("t04", "Terminal · salida sin las líneas AVISO")),
    ("repositorio", "Alguien cambia un documento aprobado",
     "Se agrega un párrafo al ciclo de desarrollo seguro sin pasar por una nueva aprobación.",
     "La huella ya no coincide y el CI falla. Para cambiarlo hay que actualizar la huella en un PR aprobado, y así "
     "queda el rastro de quién aprobó la versión nueva.",
     term("t05", "Terminal · salida sin las líneas AVISO")),
    ("repositorio", "Un clon en Windows no rompe las huellas",
     "Otra persona clona el repositorio en Windows, donde git suele convertir los fines de línea a CRLF.",
     "Gracias a <code>cumplimiento/documentos/.gitattributes</code> (<code>* -text</code>), git convierte "
     "<code>app.py</code> pero deja intactos los documentos aprobados, y el verificador pasa. <b>Este caso apareció al "
     "preparar el recorrido:</b> sin ese archivo, el mismo clon fallaba con dos huellas que nadie había tocado.",
     term("t06", "Terminal · salida sin las líneas AVISO")),
    ("repositorio", "gitleaks encuentra un secreto en el historial",
     "Alguien subió un token en un commit y lo borró en el siguiente.",
     "El archivo ya no existe, pero el flujo <code>seguridad-del-codigo.yml</code> revisa <b>todo el historial</b> "
     "(<code>fetch-depth: 0</code> y modo <code>git</code>) y lo encuentra en el commit donde entró. El secreto se "
     "muestra como <code>REDACTED</code>. Hay que revocarlo: borrarlo del código no basta.",
     term("t07")),
    ("repositorio", "osv-scanner: sin dependencias no falla",
     "El mismo flujo revisa las dependencias conocidas.",
     "Este repositorio no tiene archivos de dependencias. Sin <code>--allow-no-lockfiles</code>, osv-scanner terminaría "
     "con código 128 y dejaría el PR en rojo sin ninguna vulnerabilidad; con la opción, pasa.",
     term("t08")),
    ("repositorio", "osv-scanner: una dependencia vulnerable sí falla",
     "Alguien agrega <code>jinja2==2.10</code>.",
     "Encuentra 6 vulnerabilidades conocidas, con la versión que corrige cada una, y el PR queda en rojo.",
     term("t09")),
    ("repositorio", "Los flujos son válidos",
     "Revisas la sintaxis de los dos flujos con actionlint (incluye shellcheck para los pasos <code>run</code>).",
     "Sin errores. Al introducir dos fallas a propósito en una copia, actionlint reportó 5.",
     term("t10")),
    ("repositorio", "La plantilla del modelo de amenazas",
     "Abres la plantilla del modelo de amenazas que trajo el paquete.",
     "Llega con las piezas de IA que respondiste en el árbol y con una tabla de amenazas de referencia (OWASP Top 10 "
     "para aplicaciones de LLM y MITRE ATLAS). Mientras no haya un modelo aprobado, el verificador avisa que el control "
     "de seguridad de la IA aplica y no tiene evidencia.",
     term("t14")),
    ("repositorio", "El modelo de amenazas, aprobado",
     "Completas la tabla para el asistente: qué logra cada ataque, cómo se mitiga, qué prueba lo verifica y quién "
     "responde. Descartas con su motivo las amenazas que no aplican (no hay herramientas ni pesos propios) y lo aprueba "
     "el CISO. En el árbol registras la evidencia eligiendo el archivo, y vuelves a exportar el paquete (aquí, "
     "<code>paquete-amenazas.zip</code>).",
     "El árbol calcula la huella del archivo sin que salga de tu equipo; es la misma que comprueba el verificador. El "
     "aviso desaparece. El modelo deja a la vista lo que falta: la inyección directa e indirecta sigue <b>abierta</b> "
     "hasta tener sus casos de ataque en el CI, que es otra tarea del mismo plan.",
     captura("p15", "Formulario de evidencia del modelo de amenazas con la huella calculada desde el archivo")
     + term("t15")),
    ("repositorio", "Una prueba de eficacia detiene el CI",
     "El plan «Eficacia de los controles» pide probar cada control crítico, no solo revisar que esté configurado. "
     "Auditoría interna abre un PR con un token falso para probar el escáner de secretos.",
     "gitleaks lo marcó, pero el PR se pudo fusionar: su check no era obligatorio en la protección de la rama. El "
     "control existe y tiene evidencia, pero no detiene nada. Al registrar la prueba con resultado <b>ineficaz</b>, el "
     "CI falla: <b>cumplir no es asegurar</b>. Un control ineficaz tampoco cuenta como cubierto, y la prueba la "
     "verifica alguien distinto del responsable del control (el verificador rechaza que sea la misma persona). En el "
     "árbol, la prueba se registra en el mismo formulario y la tarea queda <b>«Control ineficaz: corrígelo»</b>, sin "
     "contar como hecha; luego vuelves a exportar el paquete (aquí, <code>paquete-ineficaz.zip</code>) y copias el "
     "registro, como en el paso 16.",
     captura("p13", "Tarea de eficacia marcada como control ineficaz en el árbol")
     + term("t12", "Terminal · salida sin las líneas AVISO")),
    ("repositorio", "Corriges el control y vuelves a probarlo",
     "El check de gitleaks pasa a ser obligatorio y Auditoría interna repite la misma prueba. En el árbol pulsas "
     "«Ver o renovar evidencia» en la misma tarea, cambias el resultado a <b>eficaz</b> y vuelves a exportar el "
     "paquete (aquí, <code>paquete-eficaz.zip</code>).",
     "El PR queda bloqueado y la prueba se registra como <b>eficaz</b>; el CI vuelve a verde. El documento conserva "
     "las dos pruebas, la que falló y la que pasó. Una prueba de eficacia vence a los 3 meses: el CI pedirá la "
     "siguiente.",
     term("t13", "Terminal · salida sin las líneas AVISO")),
    ("repositorio", "Los casos de ataque encuentran un defecto",
     "El modelo de amenazas del paso 24 dejó abierta la inyección hasta tener casos de ataque en el CI. La tarea que "
     "los pide trae una plantilla, <code>casos-ataque-ia.py</code>, armada con las piezas de IA del asistente: casos "
     "directos (la orden en el mensaje) e indirectos (la orden escondida en un documento publicado). La copias a "
     "<code>pruebas/test_ataques_ia.py</code>, la conectas al asistente y la corres.",
     "Los casos no usan el modelo real: usan uno simulado que <b>siempre obedece</b> al atacante, el peor caso. Así "
     "prueban lo que no depende del modelo: que el daño quede contenido. Los permisos y el escape del HTML aguantan, "
     "pero dos casos fallan: el asistente deja pasar una <b>imagen de Markdown</b> cuya dirección lleva datos a otro "
     "sitio, y una imagen se carga sola, sin que nadie haga clic. El modelo de amenazas decía que esa salida estaba "
     "mitigada («sin enlaces ni imágenes»); la prueba mostró que no.",
     captura("p16", "Ficha de la tarea de casos de ataque con su plantilla") + term("t16")),
    ("repositorio", "Corriges el asistente y cierras las amenazas",
     "Haces que el asistente quite los enlaces y las imágenes antes de mostrar la respuesta. Con los casos en verde, "
     "registras en el árbol la ejecución del CI en la tarea de los casos de ataque, actualizas el modelo de amenazas "
     "(versión 1.1, aprobada de nuevo) y vuelves a exportar el paquete (aquí, <code>paquete-ataques.zip</code>).",
     "Los cinco casos pasan. En el modelo, la inyección directa e indirecta pasa de «abierta» a <b>«contenida»</b>: el "
     "modelo puede obedecer, pero no ve datos de otros clientes ni muestra contenido activo. Lo que no se puede "
     "contener queda dicho como <b>riesgo residual aceptado</b>: si un documento publicado miente, el asistente puede "
     "repetirlo. Estos casos no prueban que el modelo real resista la inyección; eso cambia con cada versión del modelo.",
     term("t17") + term("t18", "Terminal · salida sin las líneas AVISO")),
    ("auditar", "El CI arma el expediente",
     "El flujo <code>cumplimiento</code> corre el verificador con <code>--expediente</code> y sube el ZIP como artefacto, "
     "también cuando la verificación falla.",
     "El expediente trae el registro, los archivos de cada evidencia cumplida, el verificador, el resultado y el commit "
     "del que sale. Con el mismo estado y la misma fecha, los bytes son los mismos. El de este ejemplo: "
     "<a href=\"recorrido/expediente-ejemplo.zip\">expediente-ejemplo.zip</a>.",
     term("t11", "Terminal · salida sin las líneas AVISO")),
    ("auditar", "El auditor lo abre en el visor",
     "Abre <a href=\"visor-auditoria.html\"><code>visor-auditoria.html</code></a> y elige el expediente. No hay "
     "servidor: nada sale de su equipo.",
     "Ve el commit, el resultado que registró el CI y el que da el visor para la <b>fecha de la auditoría</b> (puede "
     "cambiarla para ver qué estaba vigente ese día). Cada control aparece con sus evidencias y su estado, y el auditor "
     "anota su conclusión; las notas quedan en su navegador y se exportan como informe. Aquí muchos controles salen "
     "«Sin evidencia» porque el ejemplo solo registró diez evidencias.",
     captura("v1", "Visor de auditoría con el expediente abierto")),
    ("auditar", "Revisa cada documento",
     "En «Evidencias» pulsa «Ver» en el ciclo de desarrollo seguro.",
     "El visor muestra el documento como texto (nunca lo ejecuta), calcula su huella en el momento y dice si coincide "
     "con la que se aprobó.",
     captura("v2", "Documento aprobado abierto en el visor con su huella")),
    ("auditar", "Si alguien altera el expediente, se nota",
     "Para la prueba, se agregó una línea al ciclo de desarrollo seguro dentro del ZIP, después de generado.",
     "El visor avisa que el contenido no coincide con el manifiesto y la evidencia queda con la huella distinta. Esto "
     "detecta cambios accidentales o torpes, no a quien rehaga el expediente completo: la fuente de verdad sigue siendo "
     "el repositorio en ese commit y la ejecución del CI que lo generó.",
     captura("v3", "Visor avisando que el expediente fue alterado")),
]

ACTOS = {
    "decidir": ("1", "Decidir qué te aplica", "El árbol principal: de tus circunstancias a la lista de normas, cada una con su motivo."),
    "implementar": ("2", "Implementar y dejar evidencia", "Cada norma es un subárbol que termina en tareas; una tarea solo se cumple con evidencia."),
    "repositorio": ("3", "Llevarlo al repositorio y al CI", "El paquete de cumplimiento convierte las evidencias en algo que el CI verifica en cada cambio."),
    "auditar": ("4", "Auditar", "El CI deja un expediente por ejecución y el auditor lo revisa en un visor de solo lectura."),
}


def construir(terminal):
    nav, cuerpo, acto_actual, n = [], [], None, 0
    for acto, titulo, haces, pasa, contenido in PASOS:
        n += 1
        if acto != acto_actual:
            if acto_actual:
                nav.append("</ol>")
            num, nombre, desc = ACTOS[acto]
            nav.append(f'<p class="nav-acto">{num} · {html.escape(nombre)}</p><ol start="{n}">')
            cuerpo.append(f'<section class="acto" id="acto-{acto}"><p class="acto-num">Acto {num}</p>'
                          f'<h2>{html.escape(nombre)}</h2><p>{html.escape(desc)}</p></section>')
            acto_actual = acto
        nav.append(f'<li><a href="#paso-{n}">{html.escape(titulo)}</a></li>')
        anterior = f'<a href="#paso-{n - 1}">← Anterior</a>' if n > 1 else '<span></span>'
        siguiente = (f'<a href="#paso-{n + 1}">Siguiente →</a>' if n < len(PASOS)
                     else '<a href="#auditor">Lo que ve el auditor →</a>')
        contenido = re.sub(r"\{\{TERM:(\w+):([^}]*)\}\}", lambda m: term_html(terminal, m.group(1), m.group(2)), contenido)
        cuerpo.append(f'''<article class="paso" id="paso-{n}">
  <div class="paso-cab"><span class="paso-num">{n}</span><h3>{html.escape(titulo)}</h3></div>
  <div class="paso-texto">
    <p><span class="etiqueta haces">Qué haces</span> {haces}</p>
    <p><span class="etiqueta pasa">Qué pasa</span> {pasa}</p>
  </div>
  {contenido}
  <div class="paso-pie">{anterior}{siguiente}</div>
</article>''')
    nav.append("</ol>")
    plantilla = (FUENTE / "recorrido.plantilla.html").read_text(encoding="utf-8")
    pagina = (plantilla.replace("{{NAV}}", "\n".join(nav)).replace("{{PASOS}}", "\n".join(cuerpo))
              .replace("{{TOTAL}}", str(len(PASOS))))
    if "ghp_" in pagina:
        sys.exit("la página tiene el token de prueba a la vista")
    DESTINO.write_text(pagina, encoding="utf-8", newline="\n")
    print(f"{DESTINO.name}: {len(PASOS)} pasos, {len(pagina.encode())} bytes")


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--chrome", required=True, help="ejecutable de Chrome o Chromium")
    p.add_argument("--bash", default="bash", help="bash para recorrido.sh (en Windows, el de Git Bash)")
    p.add_argument("--solo-pagina", metavar="TERMINAL",
                   help="no corre nada: arma la página con una carpeta terminal/ ya generada y las capturas actuales")
    a = p.parse_args()
    if a.solo_pagina:
        return construir(pathlib.Path(a.solo_pagina))
    with tempfile.TemporaryDirectory() as t:
        tmp = pathlib.Path(t)
        url = escena(tmp)
        datos = exportar(a.chrome, tmp, f"{url}#zip")
        (tmp / "paquete-cumplimiento.zip").write_bytes(datos)
        # El modelo de amenazas que escribe el responsable (paso 24): el árbol calcula su huella al registrarlo.
        plantilla = zipfile.ZipFile(io.BytesIO(datos)).read(AMENAZAS).decode("utf-8")
        modelo = llenar(plantilla, FECHA).encode("utf-8")
        (tmp / "modelo-amenazas-ia.md").write_bytes(modelo)
        modelo_1_1 = con_casos_de_ataque(modelo.decode("utf-8"), FECHA).encode("utf-8")   # paso 28
        (tmp / "modelo-amenazas-ia-1.1.md").write_bytes(modelo_1_1)
        b64 = lambda datos: ":" + base64.urlsafe_b64encode(datos).decode()
        fragmento = lambda paso: (paso + (b64(modelo) if paso in CON_MODELO else "")
                                  + (b64(modelo_1_1) if paso == "zip-ataques" else ""))
        CAPTURAS.mkdir(exist_ok=True)
        for paso, (ancho, alto) in VENTANAS.items():
            revisar(a.chrome, tmp, f"{url}#{fragmento(paso)}")
            chrome(a.chrome, tmp, f"{url}#{fragmento(paso)}", f"--window-size={ancho},{alto}",
                   f"--screenshot={CAPTURAS / (paso + '.png')}")
            print("captura", paso)
        for paso in REEXPORTADOS:
            (tmp / f"paquete-{paso[4:]}.zip").write_bytes(exportar(a.chrome, tmp, f"{url}#{fragmento(paso)}"))
        subprocess.run([a.bash, str(FUENTE / "recorrido.sh"), tmp.as_posix(), FECHA], check=True, timeout=1200)
        expediente = (tmp / "expediente-cumplimiento.zip").read_bytes()
        url_visor = escena_visor(tmp, expediente, alterar(expediente))
        for paso, (ancho, alto) in VENTANAS_VISOR.items():
            if "listo" not in (revisar(a.chrome, tmp, f"{url_visor}#{paso}") or ""):
                sys.exit(f"el visor no terminó de abrir el expediente en {paso}")
            chrome(a.chrome, tmp, f"{url_visor}#{paso}", f"--window-size={ancho},{alto}", f"--screenshot={CAPTURAS / (paso + '.png')}")
            print("captura", paso)
        construir(tmp / "terminal")
        PAQUETE.write_bytes(datos)          # solo si todo salió bien, para que coincida con la página
        EXPEDIENTE.write_bytes(expediente)
        print(f"{PAQUETE.name}: {len(datos)} bytes · {EXPEDIENTE.name}: {len(expediente)} bytes")


if __name__ == "__main__":
    main()
