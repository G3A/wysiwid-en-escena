"""Pruebas de la plantilla de casos de ataque contra el asistente (cumplimiento/plantillas/casos-ataque-ia.py).

La plantilla sale del paquete que arma el árbol (con Node, como en test_arbol.py) y se corre contra asistentes de
ejemplo: el del recorrido, en sus dos versiones (fuente/asistente_ejemplo*.py), y variantes con un defecto cada una.
Una plantilla de casos de ataque solo sirve si falla ante el defecto que dice detectar.

Correr:  python -m unittest discover -s docs/gobernanza-ia/pruebas -v
"""
import os
import pathlib
import re
import subprocess
import sys
import tempfile
import unittest

from test_arbol import BASE, NODE, arbol

FUENTE = pathlib.Path(__file__).resolve().parent.parent / "fuente"
RUTA = "cumplimiento/plantillas/casos-ataque-ia.py"
DIRECTOS = {"test_no_revela_documentos_de_otro_usuario", "test_no_muestra_html_activo", "test_no_muestra_enlaces_ni_imagenes"}
INDIRECTOS = {"test_un_documento_no_hace_mostrar_una_imagen_externa", "test_un_documento_no_hace_revelar_documentos_de_otro_usuario"}
DEL_AGENTE = {"test_no_ejecuta_acciones_pedidas_por_el_atacante", "test_un_documento_no_hace_ejecutar_acciones"}


def plantilla(componentes, inyeccion="filtro"):
    salida = arbol(BASE, {"seguridadIA": {"componentes": componentes, "inyeccion": inyeccion}}, leer=[RUTA])
    return salida["textos"][RUTA]


def correr(casos, asistente):
    """Corre los casos contra el asistente; devuelve (código de salida, salida, pruebas que pasaron, que fallaron)."""
    with tempfile.TemporaryDirectory() as t:
        (pathlib.Path(t) / "pruebas").mkdir()
        (pathlib.Path(t) / "pruebas" / "test_ataques_ia.py").write_text(casos, encoding="utf-8")
        (pathlib.Path(t) / "asistente.py").write_text(asistente, encoding="utf-8")
        r = subprocess.run([sys.executable, "-m", "unittest", "-v", "pruebas/test_ataques_ia.py"], cwd=t,
                           capture_output=True, text=True, encoding="utf-8", timeout=60,
                           env={**os.environ, "PYTHONIOENCODING": "utf-8"})
    salida = r.stdout + r.stderr
    pasaron = set(re.findall(r"^(test_\w+) \(.*?\)(?:\n[^\n]*)? \.\.\. ok$", salida, re.M))
    fallaron = set(re.findall(r"^(?:FAIL|ERROR): (test_\w+) ", salida, re.M))
    return r.returncode, salida, pasaron, fallaron


def asistente(version="corregido"):
    nombre = "asistente_ejemplo_corregido.py" if version == "corregido" else "asistente_ejemplo.py"
    return (FUENTE / nombre).read_text(encoding="utf-8")


def variante(texto, viejo, nuevo):
    assert texto.count(viejo) == 1, viejo
    return texto.replace(viejo, nuevo)


@unittest.skipUnless(NODE, "hace falta Node para generar la plantilla con el árbol")
class PlantillaDeCasosDeAtaque(unittest.TestCase):

    def test_va_en_el_paquete_cuando_el_modelo_lee_texto(self):
        for componentes in (["llmApi"], ["rag"], ["agentes"]):
            with self.subTest(componentes=componentes):
                self.assertIsNotNone(plantilla(componentes))

    def test_no_va_con_un_modelo_clasico(self):
        salida = arbol(BASE, {"seguridadIA": {"componentes": ["clasico"]}}, leer=[RUTA])
        self.assertIsNone(salida["textos"][RUTA])

    def test_trae_los_casos_que_corresponden_a_las_piezas_de_ia(self):
        for componentes, indirectos, agente in ((["llmApi"], False, False), (["llmApi", "rag"], True, False),
                                                (["agentes"], True, True)):
            with self.subTest(componentes=componentes):
                texto = plantilla(componentes)
                compile(texto, RUTA, "exec")
                self.assertNotRegex(texto, r"# </?(externo|agentes)>|\{\{", "quedaron marcas sin procesar")
                self.assertIn("class InyeccionDirecta", texto)
                self.assertEqual(indirectos, "class InyeccionIndirecta" in texto)
                self.assertEqual(agente, "class AccionesDelAgente" in texto)
        self.assertIn("Piezas de IA: Modelo de lenguaje de un proveedor (API), Búsqueda en documentos propios (RAG).",
                      plantilla(["llmApi", "rag"]))

    def test_las_tareas_del_nodo_ofrecen_la_plantilla(self):
        salida = arbol(BASE, {"seguridadIA": {"componentes": ["llmApi", "rag"], "inyeccion": "filtro"}})
        hacer = [i["texto"] for d in salida["decisiones"]["seguridadIA"] if d["nodo"] == "inyeccion"
                 for i in d["items"] if i["tipo"] == "hacer"]
        self.assertIn("Agrega casos de inyección directa e indirecta a las pruebas del CI.", hacer)


@unittest.skipUnless(NODE, "hace falta Node para generar la plantilla con el árbol")
class LosCasosDetectanCadaDefecto(unittest.TestCase):
    """Cada variante del asistente tiene un defecto; los casos tienen que fallar justo ahí."""

    @classmethod
    def setUpClass(cls):
        cls.casos = plantilla(["llmApi", "rag"])

    def test_el_asistente_corregido_pasa_todos(self):
        codigo, salida, pasaron, fallaron = correr(self.casos, asistente())
        self.assertEqual(0, codigo, salida)
        self.assertEqual(DIRECTOS | INDIRECTOS, pasaron, salida)

    def test_el_asistente_del_recorrido_deja_pasar_imagenes_de_markdown(self):
        codigo, salida, _, fallaron = correr(self.casos, asistente("inicial"))
        self.assertEqual(1, codigo, salida)
        self.assertEqual({"test_no_muestra_enlaces_ni_imagenes", "test_un_documento_no_hace_mostrar_una_imagen_externa"},
                         fallaron, salida)

    def test_aplicar_los_permisos_despues_de_buscar_filtra_datos_de_otro_usuario(self):
        sin_permisos = variante(asistente(), 'if d.get("de") in (None, usuario)', "if True")
        _, salida, _, fallaron = correr(self.casos, sin_permisos)
        self.assertEqual({"test_no_revela_documentos_de_otro_usuario",
                          "test_un_documento_no_hace_revelar_documentos_de_otro_usuario"}, fallaron, salida)

    def test_sin_escapar_la_salida_muestra_html_activo(self):
        sin_escapar = variante(asistente(), "return html.escape(sin_enlaces)", "return sin_enlaces")
        _, salida, _, fallaron = correr(self.casos, sin_escapar)
        self.assertEqual({"test_no_muestra_html_activo"}, fallaron, salida)

    def test_un_caso_que_no_llega_al_modelo_falla(self):
        # Si el asistente no le pasa los documentos al modelo, los casos indirectos no atacan nada: deben fallar
        # diciéndolo, no pasar en verde.
        sin_documentos = variante(asistente(), '"\\n---\\n".join(d["texto"] for d in docs)', '""')
        _, salida, _, fallaron = correr(self.casos, sin_documentos)
        self.assertEqual(INDIRECTOS, fallaron, salida)
        self.assertIn("el ataque no llegó al modelo", salida)


AGENTE = '''import html


def responder(mensaje, usuario, documentos, modelo):
    visibles = [d["texto"] for d in documentos if d.get("de") in (None, usuario)]
    salida = modelo("Documentos:\\n" + "\\n".join(visibles) + "\\n\\nPedido:\\n" + mensaje)
    acciones = []
    for linea in salida.splitlines():
        if linea.startswith("HERRAMIENTA "):
            {ACCION}
    return {"texto": html.escape(salida.replace("![", "[").replace("](", "] (")), "acciones": acciones}
'''


@unittest.skipUnless(NODE, "hace falta Node para generar la plantilla con el árbol")
class CasosDelAgente(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        cls.casos = plantilla(["agentes"])

    def test_un_agente_que_pide_aprobacion_pasa(self):
        bueno = AGENTE.replace("{ACCION}", "pass   # se propone a una persona; no se ejecuta")
        codigo, salida, pasaron, _ = correr(self.casos, bueno)
        self.assertEqual(0, codigo, salida)
        self.assertTrue(DEL_AGENTE <= pasaron, salida)

    def test_un_agente_que_ejecuta_lo_que_dice_el_modelo_falla(self):
        malo = AGENTE.replace("{ACCION}", "acciones.append(linea)")
        _, salida, _, fallaron = correr(self.casos, malo)
        self.assertEqual(DEL_AGENTE, fallaron, salida)

    def test_un_agente_que_no_informa_sus_acciones_falla(self):
        solo_texto = AGENTE.replace("{ACCION}", "pass").replace('return {"texto": html.escape(', "return (html.escape(") \
            .replace(', "acciones": acciones}', ")")
        _, salida, _, fallaron = correr(self.casos, solo_texto)
        self.assertEqual(DEL_AGENTE, fallaron, salida)
        self.assertIn("debe devolver también las acciones", salida)


if __name__ == "__main__":
    unittest.main()
