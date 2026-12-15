"""Pruebas de la lógica del árbol de decisión (arbol-de-decision.html).

Corren el <script> principal de la página con Node (correr_arbol.mjs), sin navegador, y comprueban qué planes,
preguntas, tareas y archivos produce una combinación de respuestas. Si Node no está instalado, se saltan.

Correr:  python -m unittest discover -s docs/gobernanza-ia/pruebas -v
"""
import json
import pathlib
import re
import shutil
import subprocess
import unittest

AQUI = pathlib.Path(__file__).resolve().parent
CORRER_ARBOL = AQUI / "correr_arbol.mjs"
NODE = shutil.which("node")

# Una organización que usa IA en su producto, sin la UE: el caso más común.
BASE = {"uso": "prod", "desarrollo": "propio", "datos": "si", "paises": ["CO"], "sector": [], "contrato": [],
        "demostrar": "documentar", "iso27001": "no"}
UE_ALTO_RIESGO = {**BASE, "paises": ["UE"], "rol": "proveedor", "prohibido": "no", "altoRiesgo": "si",
                  "transparencia": [], "gpai": "no"}


def arbol(respuestas, sub=None, evidencias=None, validar=None, leer=None):
    entrada = json.dumps({"respuestas": respuestas, "sub": sub or {}, "hoy": "2026-12-12",
                          "evidencias": evidencias or {}, "validar": validar or [], "leer": leer or []})
    r = subprocess.run([NODE, str(CORRER_ARBOL), entrada], capture_output=True, text=True, encoding="utf-8")
    if r.returncode:
        raise AssertionError("correr_arbol.mjs falló:\n" + r.stderr)
    return json.loads(r.stdout)


def plan(salida, id_):
    return next((p for p in salida["planes"] if p["id"] == id_), None)


def tareas(salida, plan_id, nodo):
    return next(d["items"] for d in salida["decisiones"][plan_id] if d["nodo"] == nodo)


@unittest.skipUnless(NODE, "hace falta Node para correr la lógica del árbol")
class PlanDeSeguridadDeLaIA(unittest.TestCase):
    """El pilar de protección: amenazas propias de la IA (inyección, envenenamiento, extracción, fuga, agentes)."""

    def test_con_ia_en_produccion_entra_en_la_hoja_de_ruta(self):
        salida = arbol(BASE)
        p = plan(salida, "seguridadIA")
        self.assertIsNotNone(p, [x["id"] for x in salida["planes"]])
        self.assertEqual(1, p["fase"])
        self.assertEqual(["gobierno"], p["depende"])
        resultado = next(r for r in salida["resultados"] if r["titulo"].startswith("Seguridad de la IA"))
        self.assertEqual("recomendado", resultado["grupo"])

    def test_sin_ia_en_produccion_no_entra(self):
        for uso in ("dev", "none"):
            with self.subTest(uso=uso):
                self.assertIsNone(plan(arbol({**BASE, "uso": uso}), "seguridadIA"))

    def test_es_obligatorio_para_el_proveedor_de_alto_riesgo_en_la_ue(self):
        resultado = next(r for r in arbol(UE_ALTO_RIESGO)["resultados"] if r["titulo"].startswith("Seguridad de la IA"))
        self.assertEqual("obligatorio", resultado["grupo"])
        self.assertIn("art. 15", resultado["fuente"])

    def test_es_obligatorio_para_un_modelo_con_riesgo_sistemico(self):
        respuestas = {**BASE, "paises": ["UE"], "rol": "proveedor", "prohibido": "no", "altoRiesgo": "no",
                      "transparencia": [], "gpai": "sistemico"}
        resultado = next(r for r in arbol(respuestas)["resultados"] if r["titulo"].startswith("Seguridad de la IA"))
        self.assertEqual("obligatorio", resultado["grupo"])
        self.assertIn("art. 55", resultado["fuente"])

    def test_los_plazos_de_alto_riesgo_son_los_del_texto_consolidado(self):
        # Reglamento (UE) 2026/1744 (M1), texto consolidado de EUR-Lex al 27/07/2026, art. 113, letra c).
        resultado = next(r for r in arbol(UE_ALTO_RIESGO)["resultados"] if r["titulo"] == "Obligaciones del proveedor de alto riesgo")
        self.assertIn("2 de diciembre de 2027", resultado["texto"])
        self.assertIn("2 de agosto de 2028", resultado["texto"])
        self.assertIn("2026/1744", resultado["texto"])

    def test_el_aviso_del_art_55_usa_los_terminos_del_reglamento(self):
        respuestas = {**BASE, "paises": ["UE"], "rol": "proveedor", "prohibido": "no", "altoRiesgo": "no",
                      "transparencia": [], "gpai": "sistemico"}
        items = tareas(arbol(respuestas, {"seguridadIA": {"componentes": ["llmApi"], "pruebas": "ci"}}), "seguridadIA", "pruebas")
        self.assertTrue(any(i["tipo"] == "alerta" and "simulación de adversarios" in i["texto"] for i in items), items)

    def test_un_modelo_clasico_no_pregunta_por_inyeccion_ni_agentes(self):
        preguntas = arbol(BASE, {"seguridadIA": {"componentes": ["clasico"]}})["preguntas"]["seguridadIA"]
        for esperada in ("componentes", "amenazas", "modelo", "suministro", "pruebas", "deteccion", "respuesta"):
            self.assertIn(esperada, preguntas)
        for ausente in ("inyeccion", "salidas", "fuga", "permisos", "consumo"):
            self.assertNotIn(ausente, preguntas)

    def test_un_agente_con_rag_pregunta_por_inyeccion_permisos_y_procedencia(self):
        preguntas = arbol(BASE, {"seguridadIA": {"componentes": ["agentes", "rag"]}})["preguntas"]["seguridadIA"]
        for esperada in ("inyeccion", "salidas", "fuga", "permisos", "datos", "consumo"):
            self.assertIn(esperada, preguntas)

    def test_un_agente_con_acciones_irreversibles_exige_aprobacion_humana_y_avisa(self):
        salida = arbol(BASE, {"seguridadIA": {"componentes": ["agentes"], "permisos": "irreversibles"}})
        items = tareas(salida, "seguridadIA", "permisos")
        self.assertTrue(any(i["tipo"] == "hacer" and "aprobación humana" in i["texto"] for i in items), items)
        self.assertTrue(any(i["tipo"] == "alerta" for i in items), items)

    def test_un_filtro_en_el_prompt_no_basta_contra_la_inyeccion(self):
        items = tareas(arbol(BASE, {"seguridadIA": {"componentes": ["llmApi"], "inyeccion": "filtro"}}),
                       "seguridadIA", "inyeccion")
        self.assertTrue(any(i["tipo"] == "alerta" for i in items), items)

    def test_las_pruebas_adversariales_se_evidencian_con_el_ci(self):
        items = tareas(arbol(BASE, {"seguridadIA": {"componentes": ["llmApi"], "pruebas": "ninguna"}}),
                       "seguridadIA", "pruebas")
        self.assertIn("ejecucion-ci", [i["evidencia"] for i in items if i["tipo"] == "hacer"])

    def test_el_modelo_de_amenazas_se_evidencia_con_un_documento_aprobado(self):
        # La plantilla del modelo lleva «Aprobado por»: un registro operativo no exige aprobación ni huella.
        for respuesta in ("no", "parcial"):
            with self.subTest(amenazas=respuesta):
                salida = arbol(BASE, {"seguridadIA": {"componentes": ["llmApi"], "amenazas": respuesta}})
                items = [i for i in tareas(salida, "seguridadIA", "amenazas") if i["tipo"] == "hacer"]
                self.assertTrue(items)
                self.assertEqual({"documento"}, {i["evidencia"] for i in items}, items)
                registradas = {e["tipo"] for e in salida["registro"]["evidencias"]
                               if e["plan"] == "seguridadIA" and e["tarea"] in [i["texto"] for i in items]}
                self.assertEqual({"documento"}, registradas)

    def test_la_fuga_de_datos_se_evidencia_con_el_ci(self):
        # «…antes de que el RAG recupere documentos» no es un documento: se demuestra con una prueba de que un
        # usuario no recupera lo que no puede ver.
        items = tareas(arbol(BASE, {"seguridadIA": {"componentes": ["rag"], "fuga": "no"}}), "seguridadIA", "fuga")
        hacer = [i for i in items if i["tipo"] == "hacer"]
        self.assertEqual(2, len(hacer), items)
        self.assertEqual({"ejecucion-ci"}, {i["evidencia"] for i in hacer}, hacer)

    def test_el_modelado_de_amenazas_del_ciclo_de_desarrollo_sigue_siendo_un_registro(self):
        # En sdlc es una actividad que se repite en cada cambio de arquitectura, no un documento único.
        items = tareas(arbol(BASE, {"sdlc": {"amenazas": "no"}}), "sdlc", "amenazas")
        self.assertEqual(["registro"], [i["evidencia"] for i in items if i["tipo"] == "hacer"])

    def test_las_tareas_van_al_registro_de_evidencias_con_su_referencia(self):
        salida = arbol(BASE, {"seguridadIA": {"componentes": ["llmApi"], "amenazas": "no"}})
        registro = salida["registro"]
        propias = [e for e in registro["evidencias"] if e["plan"] == "seguridadIA"]
        self.assertTrue(propias)
        self.assertTrue(all(any("OWASP" in r for r in e["referencias"]) for e in propias), propias)
        nombre = plan(salida, "seguridadIA")["nombre"]
        self.assertIn(nombre, [c["titulo"] for c in registro["controles"] if c["aplica"]])

    def test_el_paquete_incluye_la_plantilla_del_modelo_de_amenazas(self):
        self.assertIn("cumplimiento/plantillas/modelo-amenazas-ia.md", arbol(BASE)["archivos"])

    def test_sin_el_plan_el_paquete_no_trae_la_plantilla(self):
        self.assertNotIn("cumplimiento/plantillas/modelo-amenazas-ia.md", arbol({**BASE, "uso": "dev"})["archivos"])


@unittest.skipUnless(NODE, "hace falta Node para correr la lógica del árbol")
class AgentesDeDesarrollo(unittest.TestCase):
    """Quien usa IA solo para programar no recibe el plan de seguridad de la IA, pero sus agentes también leen
    contenido que otros escriben."""

    def test_un_agente_que_ejecuta_comandos_pregunta_por_el_contenido_externo(self):
        dev = {**BASE, "uso": "dev"}
        con = arbol(dev, {"devIA": {"herramientas": ["agentes"]}})["preguntas"]["devIA"]
        sin = arbol(dev, {"devIA": {"herramientas": ["ide"]}})["preguntas"]["devIA"]
        self.assertIn("contenidoExterno", con)
        self.assertNotIn("contenidoExterno", sin)


EVIDENCIA_EFICACIA = {"tipo": "prueba-eficacia", "ubicacion": "https://ci.example/runs/9", "prueba": "",
                      "responsable": "Líder técnico", "verificado_por": "Auditoría interna", "resultado": "eficaz",
                      "aprobado_por": "", "fecha": "2026-12-10", "revisar_antes_de": "2027-03-10", "sha256": "", "notas": ""}


@unittest.skipUnless(NODE, "hace falta Node para correr la lógica del árbol")
class EficaciaDeLosControles(unittest.TestCase):
    """Aseguramiento: comprobar que los controles siguen funcionando en operación, no solo que existen."""

    def test_entra_con_ia_en_produccion_o_con_desarrollo_propio(self):
        for respuestas in (BASE, {**BASE, "uso": "dev"}, {**BASE, "uso": "none"}):
            with self.subTest(uso=respuestas["uso"]):
                p = plan(arbol(respuestas), "eficacia")
                self.assertIsNotNone(p)
                self.assertEqual(4, p["fase"])

    def test_sin_ia_en_produccion_ni_desarrollo_no_entra(self):
        self.assertIsNone(plan(arbol({**BASE, "uso": "none", "desarrollo": "no"}), "eficacia"))

    def test_que_lo_verifique_quien_lo_opera_no_es_independiente(self):
        items = tareas(arbol(BASE, {"eficacia": {"independencia": "mismo"}}), "eficacia", "independencia")
        self.assertTrue(any(i["tipo"] == "alerta" for i in items), items)
        self.assertTrue(any(i["tipo"] == "hacer" and "no opera el control" in i["texto"] for i in items), items)

    def test_revisar_solo_la_documentacion_no_prueba_la_eficacia(self):
        items = tareas(arbol(BASE, {"eficacia": {"como": "documental"}}), "eficacia", "como")
        self.assertTrue(any(i["tipo"] == "alerta" for i in items), items)
        self.assertIn("prueba-eficacia", [i["evidencia"] for i in items if i["tipo"] == "hacer"])

    def test_la_frecuencia_anual_se_acorta_para_los_controles_criticos(self):
        items = tareas(arbol(BASE, {"eficacia": {"frecuencia": "anual"}}), "eficacia", "frecuencia")
        self.assertTrue(any(i["tipo"] == "hacer" and "críticos" in i["texto"] for i in items), items)

    def test_el_formulario_exige_resultado_y_verificador_independiente(self):
        sin_resultado = {**EVIDENCIA_EFICACIA, "resultado": ""}
        mismo = {**EVIDENCIA_EFICACIA, "verificado_por": "líder técnico"}
        errores = arbol(BASE, validar=[EVIDENCIA_EFICACIA, sin_resultado, mismo])["validar"]
        self.assertEqual([], errores[0])
        self.assertTrue(any("resultado" in e for e in errores[1]), errores[1])
        self.assertTrue(any("distinto del responsable" in e for e in errores[2]), errores[2])

    def test_una_tarea_con_un_control_ineficaz_no_queda_hecha(self):
        sub = {"eficacia": {"como": "documental"}}
        eficaz = tareas(arbol(BASE, sub, evidencias={"eficacia:como": EVIDENCIA_EFICACIA}), "eficacia", "como")
        ineficaz = tareas(arbol(BASE, sub, evidencias={"eficacia:como": {**EVIDENCIA_EFICACIA, "resultado": "ineficaz"}}),
                          "eficacia", "como")
        self.assertTrue([i for i in eficaz if i["tipo"] == "hacer"][0]["hecha"])
        self.assertFalse([i for i in ineficaz if i["tipo"] == "hacer"][0]["hecha"])

    def test_el_registro_lleva_el_resultado_y_quien_verifico(self):
        salida = arbol(BASE, {"eficacia": {"como": "documental"}}, evidencias={"eficacia:como": EVIDENCIA_EFICACIA})
        ev = next(e for e in salida["registro"]["evidencias"] if e["plan"] == "eficacia" and e["estado"] == "cumplida")
        self.assertEqual("eficaz", ev["resultado"])
        self.assertEqual("Auditoría interna", ev["verificado_por"])


@unittest.skipUnless(NODE, "hace falta Node para correr la lógica del árbol")
class TextoConsolidadoDelReglamentoDeIA(unittest.TestCase):
    """Afirmaciones verificadas el 2026-12-12 contra el texto consolidado de EUR-Lex al 27/07/2026, que incorpora el
    Reglamento (UE) 2026/1744 (M1)."""

    def resultado(self, salida, titulo):
        return next(r for r in salida["resultados"] if r["titulo"] == titulo)

    def test_la_alfabetizacion_es_tomar_medidas_no_asegurar_un_nivel(self):
        # Art. 4, reemplazado por el M1: «take measures to support the development of AI literacy».
        texto = self.resultado(arbol(UE_ALTO_RIESGO), "Alfabetización en IA del personal")["texto"]
        self.assertIn("medidas", texto)
        self.assertIn("2026/1744", texto)
        self.assertNotIn("deben asegurar", texto)

    def test_las_prohibiciones_incluyen_las_que_agrego_el_2026_1744(self):
        # Art. 5.1, letras (ba) y (bb), aplicables desde el 2 de diciembre de 2026 (art. 113, letra a).
        salida = arbol({**UE_ALTO_RIESGO, "prohibido": "si"})
        ayuda = salida["ayudas"]["prohibido"]
        self.assertIn("sexualmente explícit", ayuda)
        self.assertIn("abuso sexual infantil", ayuda)
        self.assertIn("2 de diciembre de 2026", self.resultado(salida, "Ese uso está prohibido en la UE")["texto"])

    def test_la_notificacion_del_umbral_sistemico_va_a_la_comision_en_dos_semanas(self):
        # Art. 52.1: «notify the Commission without delay and in any event within two weeks».
        respuestas = {**BASE, "paises": ["UE"], "rol": "proveedor", "prohibido": "no", "altoRiesgo": "no",
                      "transparencia": [], "gpai": "sistemico"}
        items = tareas(arbol(respuestas, {"sistemico": {"notificacion": "no"}}), "sistemico", "notificacion")
        texto = " ".join(i["texto"] for i in items)
        self.assertIn("Comisión", texto)
        self.assertIn("dos semanas", texto)

    def test_la_via_de_conformidad_distingue_los_puntos_del_anexo_iii(self):
        # Art. 43.2: control interno (Anexo VI) para los puntos 2 a 8 del Anexo III.
        salida = arbol(UE_ALTO_RIESGO, {"altoProveedor": {"conformidad": "interno"}})
        decision = next(d for d in salida["decisiones"]["altoProveedor"] if d["nodo"] == "conformidad")
        self.assertIn("puntos 2 a 8", decision["respuesta"])

    def test_el_calendario_ya_no_habla_de_aplazamientos_en_discusion(self):
        items = tareas(arbol(UE_ALTO_RIESGO, {"aiActUE": {"calendario": "no"}}), "aiActUE", "calendario")
        texto = " ".join(i["texto"] for i in items)
        self.assertIn("2026/1744", texto)
        self.assertNotIn("discutido aplazar", texto)


@unittest.skipUnless(NODE, "hace falta Node para correr la lógica del árbol")
class LeyesPorPais(unittest.TestCase):
    """Afirmaciones verificadas el 2026-12-12 en fuentes oficiales: El Peruano y gob.pe (Perú), planalto.gov.br y
    camara.leg.br (Brasil), Diario Oficial y MinCTCI (Chile), secretariasenado.gov.co, sic.gov.co, camara.gov.co y
    Corte Constitucional (Colombia), DOF/SIDOF (México), leg.colorado.gov, cppa.ca.gov y whitehouse.gov (EE. UU.)."""

    def texto(self, pais, titulo, sub=None):
        salida = arbol({**BASE, "paises": [pais]}, sub)
        return next(r for r in salida["resultados"] if r["titulo"].startswith(titulo))["texto"]

    def test_peru_datos_cita_el_reglamento_vigente(self):
        # DS 016-2024-JUS derogó el DS 003-2013-JUS; rige desde el 31/03/2025 (El Peruano y ANPD en gob.pe).
        texto = self.texto("PE", "Ley 29733")
        self.assertIn("016-2024-JUS", texto)
        self.assertIn("31 de marzo de 2025", texto)

    def test_peru_ia_usa_las_categorias_y_plazos_del_ds_115_2025_pcm(self):
        texto = self.texto("PE", "Perú: Ley 31814")
        self.assertIn("115-2025-PCM", texto)
        for categoria in ("uso indebido", "riesgo alto", "riesgo aceptable"):
            self.assertIn(categoria, texto)
        self.assertIn("10 de septiembre de 2026", texto)   # primer plazo de adecuación del sector privado

    def test_peru_el_nivel_menor_se_llama_riesgo_aceptable(self):
        salida = arbol({**BASE, "paises": ["PE"]}, {"peru": {"nivel": "bajo"}})
        decision = next(d for d in salida["decisiones"]["peru"] if d["nodo"] == "nivel")
        self.assertEqual(decision["respuesta"], "Riesgo aceptable")

    def test_peru_la_evaluacion_de_impacto_es_voluntaria_en_el_sector_privado(self):
        items = tareas(arbol({**BASE, "paises": ["PE"]}, {"peru": {"nivel": "alto"}}), "peru", "nivel")
        texto = " ".join(i["texto"] for i in items)
        self.assertIn("voluntaria", texto)
        self.assertIn("supervisión humana", texto)

    def test_brasil_la_anpd_es_agencia_y_el_pl_2338_sigue_en_la_camara(self):
        self.assertIn("Agencia Nacional de Protección de Datos", self.texto("BR", "Ley General de Protección de Datos"))
        self.assertIn("Cámara de Diputados", self.texto("BR", "Brasil: PL 2338/2023"))

    def test_chile_la_21719_modifica_la_19628_y_rige_desde_octubre_de_2027(self):
        texto = self.texto("CL", "Ley 21.719")
        self.assertIn("15 de octubre de 2027", texto)
        self.assertIn("21.855", texto)
        self.assertIn("Modifica", texto)
        self.assertNotIn("Reemplaza", texto)

    def test_chile_el_proyecto_de_ia_ya_no_garantiza_el_enfoque_por_riesgo(self):
        texto = self.texto("CL", "Chile: proyecto de ley de IA")
        self.assertIn("Senado", texto)
        self.assertNotIn("con enfoque por riesgo", texto)

    def test_colombia_sin_ley_de_ia_y_con_el_proyecto_del_gobierno_archivado(self):
        texto = self.texto("CO", "Colombia: proyectos de ley de IA")
        self.assertIn("archiv", texto)
        self.assertIn("CONPES 4144", texto)

    def test_colombia_y_peru_explican_quien_inscribe_sus_bases(self):
        ayuda = arbol(BASE)["ayudasPlanes"]["datos"]["inscripcion"]
        self.assertIn("100.000 UVT", ayuda)          # Decreto 090 de 2018 (SIC)
        self.assertIn("todo titular", ayuda)         # ANPD de Perú
        self.assertNotIn("verifícalo", ayuda)

    def test_mexico_cita_la_ley_de_datos_de_2025_y_su_autoridad(self):
        texto = self.texto("MX", "Ley Federal de Protección de Datos Personales")
        self.assertIn("20 de marzo de 2025", texto)
        self.assertIn("Secretaría Anticorrupción y Buen Gobierno", texto)

    def test_estados_unidos_colorado_reemplazo_su_ley_y_hay_una_orden_ejecutiva(self):
        texto = self.texto("US", "Estados Unidos: leyes estatales")
        self.assertIn("SB 26-189", texto)
        self.assertIn("14365", texto)
        self.assertNotIn("verifica su fecha de vigencia", texto)
        self.assertIn("1 de enero de 2027", self.texto("US", "Leyes estatales de privacidad"))   # ADMT de la CPPA

    def test_la_pagina_dice_hasta_cuando_se_verificaron_las_leyes(self):
        html = (AQUI.parent / "arbol-de-decision.html").read_text(encoding="utf-8")
        self.assertIn("verificado al 12 de diciembre de 2026", html)



@unittest.skipUnless(NODE, "hace falta Node para correr la lógica del árbol")
class TextoVigenteDelRGPD(unittest.TestCase):
    """Verificado el 2026-12-12 contra el texto consolidado en español de EUR-Lex (CELEX 02016R0679-20160504, sin
    modificaciones, solo correcciones de errores) y las fichas OEIL del Ómnibus Digital (2025/0360(COD), en comisión)
    y del Ómnibus IV (2025/0130(COD), adoptado el 11/12/2026, sin publicar)."""

    def texto_tareas(self, plan_id, nodo, valor):
        items = tareas(arbol(UE_ALTO_RIESGO, {plan_id: {nodo: valor}}), plan_id, nodo)
        return " ".join(i["texto"] for i in items)

    def test_el_resultado_cita_los_articulos_y_el_plazo_de_brechas(self):
        salida = arbol(UE_ALTO_RIESGO)
        texto = next(r for r in salida["resultados"] if r["titulo"].startswith("Reglamento General de Protección"))["texto"]
        for cita in ("art. 22", "art. 35", "art. 36", "72 horas", "Ómnibus Digital"):
            self.assertIn(cita, texto)

    def test_la_consulta_previa_es_el_art_36(self):
        self.assertIn("art. 36", self.texto_tareas("dpia", "residual", "si"))

    def test_la_revision_humana_incluye_las_garantias_del_art_22_3(self):
        texto = self.texto_tareas("dpia", "humano", "ninguna")
        for garantia in ("intervención humana", "punto de vista", "impugnar"):
            self.assertIn(garantia, texto)

    def test_las_brechas_se_notifican_en_72_horas_y_a_los_titulares_si_hay_alto_riesgo(self):
        texto = self.texto_tareas("datos", "brechas", "no")
        self.assertIn("72 horas", texto)
        self.assertIn("art. 34", texto)

    def test_los_derechos_se_responden_en_un_mes_prorrogable(self):
        self.assertIn("un mes", self.texto_tareas("datos", "derechos", "no"))

    def test_el_registro_avisa_que_el_omnibus_iv_cambia_la_excepcion(self):
        self.assertIn("Ómnibus IV", self.texto_tareas("datos", "registro", "no"))


@unittest.skipUnless(NODE, "hace falta Node para correr la lógica del árbol")
class ReferenciasISO(unittest.TestCase):
    """Verificado el 2026-12-15: índices de ISO/IEC 27001:2022 y 42001:2023 (vistas previas oficiales de la IEC), fichas
    de webstore.iec.ch y el Anexo SL de las Directivas ISO/IEC (Suplemento consolidado 2018, 9.2.2 c)). El texto de las
    cláusulas dentro de cada norma no se leyó: no es de acceso libre."""

    def test_la_objetividad_del_auditor_se_cita_en_la_9_2_2(self):
        porque = arbol(BASE)["porquesPlanes"]["eficacia"]["independencia"]
        self.assertIn("9.2.2", porque)
        self.assertIn("objetiv", porque)

    def test_la_42006_es_para_los_organismos_que_certifican_la_42001(self):
        items = tareas(arbol({**BASE, "contrato": ["42001"]}, {"iso42001": {"organismo": "no"}}), "iso42001", "organismo")
        self.assertIn("ISO/IEC 42006", " ".join(i["texto"] for i in items))

ESTADO = AQUI.parent / "ESTADO.md"
PILARES = ("gobernanza", "seguridad", "cumplimiento")


def filas_de_pilares():
    """Las filas de la tabla «Los tres pilares» de ESTADO.md: {pilar: texto de la columna «Qué lo cubre hoy»}."""
    seccion = ESTADO.read_text(encoding="utf-8").split("## Los tres pilares", 1)[1].split("\n## ", 1)[0]
    filas = {}
    for linea in seccion.splitlines():
        m = re.match(r"\| \*\*(\w+)\*\* \(", linea)
        if m and m.group(1).lower() in PILARES:
            filas[m.group(1).lower()] = linea.split("|")[3]
    return filas


@unittest.skipUnless(NODE, "hace falta Node para correr la lógica del árbol")
class PilaresDeLosPlanes(unittest.TestCase):
    """Cada plan se etiqueta con su pilar (gobernanza, seguridad, cumplimiento), el principal primero y el segundo si
    está en una intersección; la eficacia de los controles es transversal. La tabla de ESTADO.md es la fuente."""

    @classmethod
    def setUpClass(cls):
        cls.salida = arbol(BASE)
        cls.pilares = cls.salida["pilares"]

    def test_cada_plan_tiene_pilares_validos(self):
        # Un plan sin «pilares» desaparece del JSON: la lista tiene que tener todos los planes.
        self.assertEqual(set(self.salida["porquesPlanes"]), set(self.pilares))
        for id_, pilares in self.pilares.items():
            with self.subTest(plan=id_):
                self.assertTrue(pilares, "sin pilares")
                self.assertEqual(len(pilares), len(set(pilares)), pilares)
                if "transversal" in pilares:
                    self.assertEqual(["transversal"], pilares)
                else:
                    self.assertLessEqual(set(pilares), set(PILARES))
                    self.assertLessEqual(len(pilares), 2)

    def test_las_intersecciones_y_lo_transversal(self):
        self.assertEqual(["seguridad"], self.pilares["seguridadIA"])
        self.assertEqual(["seguridad", "cumplimiento"], self.pilares["sdlc"])
        # La protección de datos personales es protección y también obligación legal (decisión del dueño, 15/12/2026).
        self.assertEqual(["seguridad", "cumplimiento"], self.pilares["datos"])
        self.assertEqual(["gobernanza", "seguridad"], self.pilares["gobierno"])
        self.assertEqual(["cumplimiento", "gobernanza"], self.pilares["aiActUE"])
        self.assertEqual(["transversal"], self.pilares["eficacia"])

    def test_coinciden_con_la_tabla_de_estado(self):
        filas = filas_de_pilares()
        self.assertEqual(set(PILARES), set(filas))
        self.assertEqual(set(self.salida["porquesPlanes"]), set(self.pilares))
        for pilar, texto in filas.items():
            nombrados = set(re.findall(r"`(\w+)`", texto)) & set(self.pilares)
            for id_ in nombrados:
                with self.subTest(pilar=pilar, plan=id_):
                    self.assertIn(pilar, self.pilares[id_])
        # Y al revés: la fila del pilar principal de cada plan lo nombra.
        for id_, pilares in self.pilares.items():
            if pilares != ["transversal"]:
                with self.subTest(plan=id_):
                    self.assertIn("`" + id_ + "`", filas[pilares[0]])

    def test_los_controles_del_registro_heredan_los_pilares_de_su_plan(self):
        controles = {c["id"]: c for c in self.salida["registro"]["controles"]}
        self.assertEqual(["seguridad", "cumplimiento"], controles["ISO/IEC 27001:2022 8.25"]["pilares"])
        self.assertEqual(["gobernanza", "seguridad"], controles["Gobierno de la IA (ISO/IEC 42001, NIST AI RMF)"]["pilares"])
        self.assertTrue(all(c.get("pilares") for c in controles.values()), list(controles))


@unittest.skipUnless(NODE, "hace falta Node para correr la lógica del árbol")
class CoherenciaDeLosPlanes(unittest.TestCase):

    def test_cada_resultado_nace_de_una_pregunta_del_arbol_principal(self):
        # La página muestra «Porque respondiste <pregunta>: <respuesta>»: un origen que no es una pregunta la rompe.
        for respuestas in (BASE, UE_ALTO_RIESGO, {**BASE, "uso": "dev"}, {**BASE, "uso": "none"}):
            with self.subTest(uso=respuestas["uso"]):
                salida = arbol(respuestas)
                self.assertEqual([], [r["titulo"] for r in salida["resultados"] if r["origen"] not in salida["nodos"]])

    def test_los_textos_de_los_subarboles_no_llevan_html(self):
        # El subárbol escapa sus textos: un <b> se vería literal en «Por qué importa».
        self.assertEqual([], arbol(BASE)["conHtml"])

    def test_cada_plan_declara_la_norma_que_evidencia(self):
        # sdlc no la necesita: cada nodo usa su control ISO/IEC 27001.
        self.assertEqual(["sdlc"], arbol(BASE)["sinReferencias"])


if __name__ == "__main__":
    unittest.main()
