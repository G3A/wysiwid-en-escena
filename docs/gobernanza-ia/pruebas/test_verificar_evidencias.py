"""Pruebas del verificador de evidencias, del expediente de auditoría y del visor.

El verificador vive dentro de arbol-de-decision.html como plantilla (para que la página siga siendo un solo
archivo). Estas pruebas lo extraen de ahí, arman un repositorio de prueba en una carpeta temporal y comprueban
qué acepta y qué rechaza.

El visor de auditoría (visor-auditoria.html) repite las mismas reglas en JavaScript. Para que no se separen, las
pruebas del verificador corren dos veces: contra Python (la referencia) y contra el visor, con Node
(correr_visor.mjs). Si Node no está instalado, las del visor se saltan.

Correr:  python -m unittest discover -s docs/gobernanza-ia/pruebas -v
"""
import hashlib
import io
import json
import os
import pathlib
import re
import shlex
import shutil
import subprocess
import sys
import tempfile
import unittest
import zipfile

AQUI = pathlib.Path(__file__).resolve().parent
HTML = AQUI.parent / "arbol-de-decision.html"
VISOR = AQUI.parent / "visor-auditoria.html"
CORRER_VISOR = AQUI / "correr_visor.mjs"
PAQUETE_DEL_ARBOL = AQUI.parent / "recorrido" / "paquete-ejemplo.zip"
HOY = "2026-12-12"
NODE = shutil.which("node")
GIT = shutil.which("git")


def plantilla(ruta):
    """Devuelve el contenido de una plantilla incrustada en el HTML."""
    texto = HTML.read_text(encoding="utf-8")
    m = re.search(r'<script type="text/plain" data-archivo="' + re.escape(ruta) + r'">\n(.*?)</script>', texto, re.S)
    if not m:
        raise AssertionError("El HTML no incluye la plantilla " + ruta)
    return m.group(1)


def sha256(ruta):
    return hashlib.sha256(ruta.read_bytes()).hexdigest()


class RepositorioDePrueba(unittest.TestCase):
    """Un repositorio con el verificador, una política aprobada, un flujo de CI y su registro de evidencias."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.afuera = pathlib.Path(self.tmp.name)       # lo que está fuera del repositorio
        self.raiz = self.afuera / "repo"
        (self.raiz / "cumplimiento" / "documentos").mkdir(parents=True)
        (self.raiz / "cumplimiento" / "verificar_evidencias.py").write_text(
            plantilla("cumplimiento/verificar_evidencias.py"), encoding="utf-8", newline="\n")
        self.politica = self.raiz / "cumplimiento" / "documentos" / "politica-ia.md"
        self.politica.write_text("# Política de IA\n\nAprobada.\n", encoding="utf-8", newline="\n")
        self.ci = self.raiz / ".github" / "workflows" / "ci.yml"
        self.ci.parent.mkdir(parents=True)
        self.ci.write_text("name: ci\n", encoding="utf-8", newline="\n")
        self.registro = {
            "version": 1,
            "exigir_cobertura": False,
            "controles": [
                {"id": "ISO/IEC 27001:2022 8.25", "titulo": "Ciclo de desarrollo seguro", "aplica": True, "justificacion": ""},
                {"id": "ISO/IEC 27001:2022 8.28", "titulo": "Codificación segura", "aplica": True, "justificacion": ""},
                {"id": "ISO/IEC 27001:2022 8.34", "titulo": "Pruebas de auditoría", "aplica": False,
                 "justificacion": "No hay sistemas en operación."},
            ],
            "evidencias": [
                self.evidencia("gobierno:politica:1", tipo="documento", ubicacion="cumplimiento/documentos/politica-ia.md",
                               referencias=["ISO/IEC 27001:2022 8.25"], aprobado_por="Dirección", sha256=sha256(self.politica)),
                self.evidencia("sdlc:c828:secretos", tipo="ejecucion-ci", ubicacion=".github/workflows/ci.yml",
                               referencias=["ISO/IEC 27001:2022 8.28"], prueba="https://ci.example/runs/1"),
                {"id": "sdlc:c831:1", "plan": "sdlc", "tarea": "Separar ambientes", "referencias": ["ISO/IEC 27001:2022 8.31"],
                 "criterio": "", "tipo": "configuracion", "estado": "pendiente"},
            ],
        }

    def tearDown(self):
        self.tmp.cleanup()

    @staticmethod
    def evidencia(id_, **campos):
        base = {"id": id_, "plan": id_.split(":")[0], "tarea": "Tarea " + id_, "referencias": [], "criterio": "Criterio",
                "estado": "cumplida", "prueba": "", "responsable": "Líder técnico", "aprobado_por": "",
                "fecha": "2026-12-01", "revisar_antes_de": "2027-06-01", "sha256": ""}
        base.update(campos)
        return base

    def escribir_registro(self):
        (self.raiz / "cumplimiento" / "evidencias.json").write_text(
            json.dumps(self.registro, ensure_ascii=False, indent=2), encoding="utf-8", newline="\n")

    def verificador(self, *args, cwd=None, zip64=False):
        # Con más de 65 535 archivos o más de 4 GiB, zipfile escribe el expediente en ZIP64. Para no generar gigabytes,
        # zip64=True baja esos límites de zipfile y corre el mismo verificador: el ZIP es el que escribiría con uno grande.
        forzar = ["-c", "import runpy, sys, zipfile; zipfile.ZIP64_LIMIT = zipfile.ZIP_FILECOUNT_LIMIT = 1;"
                        " sys.argv = sys.argv[1:]; runpy.run_path(sys.argv[0], run_name='__main__')"] if zip64 else []
        r = subprocess.run([sys.executable, "-I", *forzar, str(self.raiz / "cumplimiento" / "verificar_evidencias.py"),
                            "--raiz", str(self.raiz), "--hoy", HOY, *args],
                           capture_output=True, text=True, encoding="utf-8", cwd=cwd)
        return r.returncode, r.stdout + r.stderr


def visor(*args):
    r = subprocess.run([NODE, str(CORRER_VISOR), *args, "--hoy", HOY], capture_output=True, text=True, encoding="utf-8")
    return r.returncode, r.stdout + r.stderr


class VerificadorDeEvidencias(RepositorioDePrueba):
    """Las reglas, contra el verificador de Python."""

    def correr(self, escribir=True):
        if escribir:
            self.escribir_registro()
        return self.verificador()

    def assertFalla(self, mensaje):
        codigo, salida = self.correr()
        self.assertEqual(1, codigo, salida)
        self.assertIn(mensaje, salida)

    # --------------------------------------------------------------------------------------- lo que pasa

    def test_un_registro_correcto_pasa(self):
        codigo, salida = self.correr()
        self.assertEqual(0, codigo, salida)
        self.assertIn("2 cumplidas", salida)
        self.assertIn("1 pendiente", salida)

    def test_las_tareas_pendientes_no_detienen_el_ci(self):
        self.registro["evidencias"].append({"id": "x:1", "plan": "x", "tarea": "Algo", "referencias": [], "criterio": "",
                                            "tipo": "registro", "estado": "pendiente"})
        self.assertEqual(0, self.correr()[0])

    def test_sin_cobertura_exigida_un_control_sin_evidencia_solo_avisa(self):
        self.registro["controles"].append({"id": "ISO/IEC 27001:2022 8.29", "titulo": "Pruebas", "aplica": True, "justificacion": ""})
        codigo, salida = self.correr()
        self.assertEqual(0, codigo, salida)
        self.assertIn("8.29", salida)

    def test_avisa_las_evidencias_que_vencen_pronto(self):
        self.registro["evidencias"][1]["revisar_antes_de"] = "2026-12-30"
        codigo, salida = self.correr()
        self.assertEqual(0, codigo, salida)
        self.assertIn("vence pronto", salida)

    # ----------------------------------------------------------------- pruebas de eficacia (aseguramiento)
    # Cumplir no es asegurar: que un control exista y tenga evidencia no dice que siga funcionando. Una prueba de
    # eficacia lo enfrenta a un intento real o simulado, la verifica alguien distinto de quien lo opera, y su resultado
    # cuenta: un control ineficaz detiene el CI y no cubre su control.

    def prueba_eficacia(self, **campos):
        base = dict(tipo="prueba-eficacia", ubicacion=".github/workflows/ci.yml", referencias=["ISO/IEC 27001:2022 8.28"],
                    prueba="https://ci.example/runs/2", responsable="Líder técnico", verificado_por="Auditoría interna",
                    resultado="eficaz", revisar_antes_de="2027-03-01")
        base.update(campos)
        return self.evidencia("eficacia:prueba:1", **base)

    def test_una_prueba_de_eficacia_correcta_pasa(self):
        self.registro["evidencias"].append(self.prueba_eficacia())
        codigo, salida = self.correr()
        self.assertEqual(0, codigo, salida)
        self.assertIn("3 cumplidas", salida)

    def test_una_prueba_de_eficacia_sin_resultado_falla(self):
        self.registro["evidencias"].append(self.prueba_eficacia(resultado=""))
        self.assertFalla("una prueba-eficacia necesita resultado (eficaz, degradado o ineficaz)")

    def test_una_prueba_de_eficacia_con_un_resultado_desconocido_falla(self):
        self.registro["evidencias"].append(self.prueba_eficacia(resultado="bien"))
        self.assertFalla("una prueba-eficacia necesita resultado (eficaz, degradado o ineficaz)")

    def test_una_prueba_de_eficacia_sin_verificador_falla(self):
        self.registro["evidencias"].append(self.prueba_eficacia(verificado_por=""))
        self.assertFalla("una prueba-eficacia necesita verificado_por, distinto del responsable")

    def test_quien_opera_el_control_no_puede_verificar_su_eficacia(self):
        self.registro["evidencias"].append(self.prueba_eficacia(verificado_por=" líder técnico "))
        self.assertFalla("una prueba-eficacia necesita verificado_por, distinto del responsable")

    def test_un_control_ineficaz_falla(self):
        self.registro["evidencias"].append(self.prueba_eficacia(resultado="ineficaz"))
        self.assertFalla("el control resultó ineficaz en su prueba del 2026-12-01: corrígelo y vuelve a probarlo")

    def test_un_control_degradado_solo_avisa(self):
        self.registro["evidencias"].append(self.prueba_eficacia(resultado="degradado"))
        codigo, salida = self.correr()
        self.assertEqual(0, codigo, salida)
        self.assertIn("el control se degradó en su prueba del 2026-12-01: revisa sus indicadores", salida)

    def test_un_control_ineficaz_no_cuenta_como_cubierto(self):
        self.registro["exigir_cobertura"] = True
        self.registro["controles"].append({"id": "Eficacia", "titulo": "Eficacia", "aplica": True, "justificacion": ""})
        self.registro["evidencias"].append(self.prueba_eficacia(referencias=["Eficacia"], resultado="ineficaz"))
        self.assertFalla("[Eficacia] aplica y todavía no tiene ninguna evidencia cumplida")

    # --------------------------------------------------------------------------------------- lo que falla

    def test_sin_registro_falla(self):
        (self.raiz / "cumplimiento" / "evidencias.json").unlink(missing_ok=True)
        codigo, salida = self.correr(escribir=False)
        self.assertEqual(1, codigo, salida)
        self.assertIn("evidencias.json", salida)

    def test_un_registro_que_no_es_un_objeto_falla(self):
        self.registro = ["no", "es", "un", "objeto"]
        self.assertFalla("debe ser un objeto")

    def test_una_ruta_que_no_existe_falla(self):
        self.registro["evidencias"][1]["ubicacion"] = ".github/workflows/no-existe.yml"
        self.assertFalla("no existe")

    def test_una_carpeta_con_archivos_es_evidencia(self):
        (self.raiz / "cumplimiento" / "documentos" / "actas" / "2026").mkdir(parents=True)
        (self.raiz / "cumplimiento" / "documentos" / "actas" / "2026" / "11.md").write_text("# Acta\n", encoding="utf-8")
        self.registro["evidencias"].append(self.evidencia("gobierno:comite:1", tipo="registro",
                                                          ubicacion="cumplimiento/documentos/actas"))
        codigo, salida = self.correr()
        self.assertEqual(0, codigo, salida)

    def test_una_carpeta_vacia_no_es_evidencia(self):
        # git no guarda carpetas vacías: en el CI la ruta no existiría, y una carpeta sin archivos no prueba nada.
        (self.raiz / "cumplimiento" / "documentos" / "actas" / "2026").mkdir(parents=True)
        self.registro["evidencias"].append(self.evidencia("gobierno:comite:1", tipo="registro",
                                                          ubicacion="cumplimiento/documentos/actas"))
        self.assertFalla("[gobierno:comite:1] la carpeta está vacía: cumplimiento/documentos/actas"
                         " (git no guarda carpetas vacías: agrega los archivos de la evidencia)")

    def test_una_ruta_fuera_del_repositorio_falla(self):
        self.registro["evidencias"][1]["ubicacion"] = "../fuera.txt"
        self.assertFalla("fuera del repositorio")

    def test_una_ruta_absoluta_falla(self):
        self.registro["evidencias"][1]["ubicacion"] = "/etc/passwd"
        self.assertFalla("fuera del repositorio")

    def test_una_fecha_en_otro_formato_falla(self):
        # Python acepta «20270601» y hasta semanas ISO; el formato del registro es AAAA-MM-DD y nada más.
        self.registro["evidencias"][1]["revisar_antes_de"] = "20270601"
        self.assertFalla("revisar_antes_de inválida")

    def test_una_evidencia_vencida_falla(self):
        self.registro["evidencias"][1]["revisar_antes_de"] = "2026-12-01"
        self.assertFalla("vencida")

    def test_una_fecha_futura_falla(self):
        self.registro["evidencias"][1]["fecha"] = "2027-01-01"
        self.assertFalla("futura")

    def test_un_documento_modificado_despues_de_aprobado_falla(self):
        self.politica.write_text("# Política de IA\n\nCambiada sin aprobación.\n", encoding="utf-8", newline="\n")
        self.assertFalla("huella")
        self.assertNotIn("fines de línea", self.correr()[1])

    def test_si_solo_cambiaron_los_fines_de_linea_lo_dice(self):
        # Pasa al clonar en Windows con core.autocrlf=true: los bytes cambian aunque nadie tocó el documento.
        self.politica.write_bytes(self.politica.read_bytes().replace(b"\n", b"\r\n"))
        self.assertFalla("solo cambiaron los fines de línea")

    def test_un_documento_sin_huella_falla(self):
        self.registro["evidencias"][0]["sha256"] = ""
        self.assertFalla("huella")

    def test_un_documento_sin_aprobador_falla(self):
        self.registro["evidencias"][0]["aprobado_por"] = ""
        self.assertFalla("aprobado_por")

    def test_una_evidencia_cumplida_sin_responsable_falla(self):
        self.registro["evidencias"][1]["responsable"] = ""
        self.assertFalla("responsable")

    def test_un_tipo_desconocido_falla(self):
        self.registro["evidencias"][1]["tipo"] = "rumor"
        self.assertFalla("tipo")

    def test_un_id_repetido_falla(self):
        self.registro["evidencias"].append(dict(self.registro["evidencias"][1]))
        self.assertFalla("repetido")

    def test_un_control_que_no_aplica_sin_justificacion_falla(self):
        self.registro["controles"][2]["justificacion"] = ""
        self.assertFalla("justificación")

    def test_con_cobertura_exigida_un_control_sin_evidencia_falla(self):
        self.registro["exigir_cobertura"] = True
        self.registro["controles"].append({"id": "ISO/IEC 27001:2022 8.29", "titulo": "Pruebas", "aplica": True, "justificacion": ""})
        self.assertFalla("8.29")

    def test_con_cobertura_exigida_y_todo_cubierto_pasa(self):
        self.registro["exigir_cobertura"] = True
        self.assertEqual(0, self.correr()[0])


@unittest.skipUnless(NODE, "hace falta Node para probar las reglas del visor")
class ReglasDelVisor(VerificadorDeEvidencias):
    """Las mismas pruebas, contra las reglas de visor-auditoria.html leyendo la carpeta del repositorio."""

    def correr(self, escribir=True):
        if escribir:
            self.escribir_registro()
        return visor("--carpeta", str(self.raiz))

    def test_una_carpeta_vacia_no_es_evidencia(self):
        # Al elegir una carpeta, el navegador entrega solo archivos: una carpeta vacía no se ve y la ruta «no existe».
        # El mensaje cambia, pero sigue siendo un error, como en el verificador y en el CI (donde git no la guarda).
        (self.raiz / "cumplimiento" / "documentos" / "actas" / "2026").mkdir(parents=True)
        self.registro["evidencias"].append(self.evidencia("gobierno:comite:1", tipo="registro",
                                                          ubicacion="cumplimiento/documentos/actas"))
        self.assertFalla("[gobierno:comite:1] la ruta no existe: cumplimiento/documentos/actas")


class ExpedienteDeAuditoria(RepositorioDePrueba):
    """verificar_evidencias.py --expediente: un ZIP con lo que el auditor necesita, fechado y con su commit."""

    def generar(self):
        self.escribir_registro()
        destino = self.afuera / "expediente.zip"
        codigo, salida = self.verificador("--expediente", str(destino))
        self.assertTrue(destino.exists(), salida)
        z = zipfile.ZipFile(destino)
        return codigo, salida, z, json.loads(z.read("expediente.json"))

    def test_trae_el_registro_las_evidencias_el_verificador_y_el_resultado(self):
        (self.raiz / "cumplimiento" / "documentos" / "borrador.md").write_text("sin registrar\n", encoding="utf-8")
        codigo, salida, z, _ = self.generar()
        self.assertEqual(0, codigo, salida)
        self.assertEqual({"expediente.json", "verificacion.txt", "cumplimiento/evidencias.json",
                          "cumplimiento/verificar_evidencias.py", "cumplimiento/documentos/politica-ia.md",
                          ".github/workflows/ci.yml"}, set(z.namelist()))
        self.assertIn("Resultado: OK", z.read("verificacion.txt").decode("utf-8"))

    def test_el_manifiesto_tiene_fecha_resultado_y_huellas(self):
        _, _, z, m = self.generar()
        self.assertEqual(HOY, m["generado"])
        self.assertEqual("OK", m["resultado"])
        self.assertEqual([], m["errores"])
        self.assertIsNone(m["commit"])                    # la carpeta de prueba no es un repositorio git
        for ruta, huella in m["archivos"].items():
            self.assertEqual(hashlib.sha256(z.read(ruta)).hexdigest(), huella, ruta)

    def test_si_la_verificacion_falla_igual_genera_el_expediente(self):
        self.registro["evidencias"][1]["revisar_antes_de"] = "2026-12-01"
        codigo, _, _, m = self.generar()
        self.assertEqual(1, codigo)
        self.assertEqual("FALLA", m["resultado"])
        self.assertTrue(any("vencida" in e for e in m["errores"]), m["errores"])

    def test_no_incluye_rutas_fuera_del_repositorio_y_anota_los_enlaces(self):
        (self.afuera / "secreto.txt").write_text("no debe salir\n", encoding="utf-8")
        self.registro["evidencias"][1]["ubicacion"] = "../secreto.txt"
        self.registro["evidencias"].append(self.evidencia("sdlc:c832:1", tipo="registro",
                                                          ubicacion="https://ci.example/runs/2"))
        _, _, z, m = self.generar()
        self.assertFalse(any("secreto" in n for n in z.namelist()), z.namelist())
        self.assertIn({"id": "sdlc:c832:1", "url": "https://ci.example/runs/2"}, m["enlaces"])

    def test_una_evidencia_que_es_una_carpeta_incluye_sus_archivos(self):
        actas = self.raiz / "cumplimiento" / "documentos" / "actas"
        actas.mkdir()
        (actas / "2026-11.md").write_text("# Acta\n", encoding="utf-8")
        self.registro["evidencias"].append(self.evidencia("gobierno:comite:1", tipo="registro",
                                                          ubicacion="cumplimiento/documentos/actas"))
        _, _, z, m = self.generar()
        self.assertIn("cumplimiento/documentos/actas/2026-11.md", z.namelist())
        self.assertIn("cumplimiento/documentos/actas", m["directorios"])

    def test_el_auditor_puede_volver_a_verificar_con_lo_que_trae(self):
        _, _, z, _ = self.generar()
        copia = self.afuera / "copia"
        z.extractall(copia)
        r = subprocess.run([sys.executable, "-I", str(copia / "cumplimiento" / "verificar_evidencias.py"),
                            "--raiz", str(copia), "--hoy", HOY], capture_output=True, text=True, encoding="utf-8")
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)

    def test_dos_expedientes_del_mismo_estado_son_identicos(self):
        destino = self.afuera / "expediente.zip"
        self.generar()
        primero = destino.read_bytes()
        self.verificador("--expediente", str(destino))
        self.assertEqual(primero, destino.read_bytes())
        # Mismos bytes porque la fecha de cada entrada es la de referencia, no la hora del reloj.
        for info in zipfile.ZipFile(destino).infolist():
            self.assertEqual((2026, 12, 12, 0, 0, 0), info.date_time, info.filename)

    @unittest.skipUnless(GIT, "hace falta git")
    def test_en_un_repositorio_git_registra_el_commit_y_los_cambios_sin_commit(self):
        git = ["git", "-C", str(self.raiz), "-c", "user.name=Prueba", "-c", "user.email=prueba@ejemplo.test"]
        subprocess.run([*git, "init", "-q"], check=True)
        self.escribir_registro()
        subprocess.run([*git, "add", "."], check=True)
        subprocess.run([*git, "commit", "-qm", "inicial"], check=True)
        head = subprocess.run([*git, "rev-parse", "HEAD"], capture_output=True, text=True, check=True).stdout.strip()
        _, _, _, m = self.generar()
        self.assertEqual(head, m["commit"])
        self.assertFalse(m["cambios_sin_commit"])
        self.politica.write_text("# Política de IA\n\nOtra.\n", encoding="utf-8", newline="\n")
        _, _, _, m = self.generar()
        self.assertTrue(m["cambios_sin_commit"])


@unittest.skipUnless(NODE, "hace falta Node para probar el visor")
class VisorLeeElExpediente(RepositorioDePrueba):
    """El visor, leyendo el ZIP, llega exactamente a lo mismo que el verificador de Python."""

    def comparar(self, zip64=False):
        self.escribir_registro()
        destino = self.afuera / "expediente.zip"
        codigo_py, salida_py = self.verificador("--expediente", str(destino), zip64=zip64)
        codigo_js, salida_js = visor("--zip", str(destino))
        python = [l for l in salida_py.strip().splitlines() if not l.startswith("Expediente: ")]
        self.assertEqual(python, salida_js.strip().splitlines())
        self.assertEqual(codigo_py, codigo_js)
        return destino

    def test_mismo_resultado_cuando_todo_esta_bien(self):
        self.comparar()

    def test_mismo_resultado_con_errores_y_avisos(self):
        self.registro["evidencias"][1]["revisar_antes_de"] = "2026-12-20"     # vence pronto
        self.registro["controles"].append({"id": "ISO/IEC 27001:2022 8.29", "titulo": "Pruebas", "aplica": True,
                                           "justificacion": ""})
        self.politica.write_text("# Política de IA\n\nCambiada.\n", encoding="utf-8", newline="\n")
        self.comparar()

    def test_mismo_resultado_con_una_carpeta_como_evidencia(self):
        actas = self.raiz / "cumplimiento" / "documentos" / "actas"
        actas.mkdir()
        (actas / "2026-11.md").write_text("# Acta\n", encoding="utf-8")
        self.registro["evidencias"].append(self.evidencia("gobierno:comite:1", tipo="acta", aprobado_por="Comité",
                                                          ubicacion="cumplimiento/documentos/actas"))
        self.comparar()

    def test_mismo_resultado_con_una_carpeta_vacia_como_evidencia(self):
        # El expediente la anota en «directorios» sin archivos debajo: el visor la reconoce como carpeta vacía.
        (self.raiz / "cumplimiento" / "documentos" / "actas").mkdir()
        self.registro["evidencias"].append(self.evidencia("gobierno:comite:1", tipo="registro",
                                                          ubicacion="cumplimiento/documentos/actas"))
        self.comparar()

    def test_mismo_resultado_con_un_expediente_zip64(self):
        actas = self.raiz / "cumplimiento" / "documentos" / "actas"
        actas.mkdir()
        (actas / "2026-11.md").write_text("# Acta\n", encoding="utf-8")
        self.registro["evidencias"].append(self.evidencia("gobierno:comite:1", tipo="registro",
                                                          ubicacion="cumplimiento/documentos/actas"))
        self.politica.write_text("# Política de IA\n\nCambiada.\n", encoding="utf-8", newline="\n")
        destino = self.comparar(zip64=True)
        bytes_ = destino.read_bytes()
        self.assertIn(b"PK\x06\x06", bytes_)              # fin del directorio central en ZIP64
        self.assertIn(b"PK\x06\x07", bytes_)              # y su localizador
        self.assertIsNone(zipfile.ZipFile(destino).testzip())

    def test_lee_un_zip64_con_mas_de_65535_archivos(self):
        # El fin clásico solo cuenta hasta 65 535 entradas; el resto lo dice el fin ZIP64. La evidencia es la última.
        ultimo = b"# Acta 65535\n"
        self.registro["evidencias"] = [self.evidencia("gobierno:comite:1", tipo="registro", ubicacion="actas/65535.md",
                                                      sha256=hashlib.sha256(ultimo).hexdigest())]
        self.registro["controles"] = []
        destino = self.afuera / "grande.zip"
        with zipfile.ZipFile(destino, "w", zipfile.ZIP_STORED) as z:
            z.writestr("cumplimiento/evidencias.json", json.dumps(self.registro, ensure_ascii=False))
            for n in range(65535):
                z.writestr(f"actas/{n}.md", b"")
            z.writestr("actas/65535.md", ultimo)
        self.assertIn(b"PK\x06\x06", destino.read_bytes())
        codigo, salida = visor("--zip", str(destino))
        self.assertEqual(0, codigo, salida)
        self.assertIn("Evidencias: 1 cumplidas", salida)

    @unittest.skipUnless(PAQUETE_DEL_ARBOL.exists(), "falta el paquete de ejemplo")
    def test_lee_el_paquete_que_descarga_el_arbol(self):
        # El árbol escribe ZIP sin compresión; el verificador, comprimido. El visor lee los dos.
        codigo, salida = visor("--zip", str(PAQUETE_DEL_ARBOL))
        self.assertIn("Evidencias: 7 cumplidas", salida)
        self.assertIn("la ruta no existe: cumplimiento/documentos/", salida)   # el paquete no trae los documentos


@unittest.skipUnless(NODE, "hace falta Node para probar el visor")
class VisorEnUnNavegadorSinLoQueNecesita(unittest.TestCase):
    """Sin DecompressionStream (Safari < 16.4, Firefox < 113, Chrome < 103, según MDN) o sin crypto.subtle (fuera de
    un contexto seguro), el visor lo dice con palabras, en vez de un error de JavaScript."""

    def correr_sin(self, nombre, expresion):
        guion = ("const fs = require('fs'); const html = fs.readFileSync(process.argv[1], 'utf8');"
                 "const nucleo = html.match(/<script id=\"nucleo\">\\n([\\s\\S]*?)<\\/script>/)[1];"
                 f"const Nucleo = new Function('{nombre}', nucleo + '\\nreturn Nucleo;')(undefined);"
                 f"{expresion}.then(() => console.log('sin error'), e => console.log(e.message));")
        r = subprocess.run([NODE, "-e", guion, str(VISOR)], capture_output=True, text=True, encoding="utf-8")
        return r.stdout + r.stderr

    def test_sin_descompresion(self):
        zip_ = io.BytesIO()
        with zipfile.ZipFile(zip_, "w", zipfile.ZIP_DEFLATED) as z:
            z.writestr("a.txt", "hola " * 50)
        bytes_ = ",".join(str(b) for b in zip_.getvalue())
        salida = self.correr_sin("DecompressionStream", f"Nucleo.leerZip(new Uint8Array([{bytes_}]))")
        self.assertIn("este navegador no puede descomprimir el expediente: usa Chrome 103, Firefox 113, Safari 16.4"
                      " o posteriores", salida)

    def test_sin_huellas(self):
        salida = self.correr_sin("crypto", "Nucleo.sha256(new Uint8Array([1]))")
        self.assertIn("este navegador no calcula huellas SHA-256 aquí: abre el visor como archivo local o por https", salida)


class PlantillasDelPaquete(unittest.TestCase):

    def test_el_flujo_de_ci_corre_el_verificador_con_versiones_fijas(self):
        flujo = plantilla(".github/workflows/cumplimiento.yml")
        self.assertIn("python cumplimiento/verificar_evidencias.py", flujo)
        for uso in re.findall(r"uses:\s*(\S+)", flujo):
            self.assertRegex(uso, r"@v\d", "versión sin fijar: " + uso)

    def test_el_flujo_de_seguridad_fija_las_imagenes(self):
        flujo = plantilla(".github/workflows/seguridad-del-codigo.yml")
        self.assertIn("ghcr.io/gitleaks/gitleaks:v8.30.1", flujo)
        self.assertIn("ghcr.io/google/osv-scanner:v2.7.1", flujo)
        self.assertNotIn(":latest", flujo)

    def test_git_no_cambia_los_bytes_de_los_documentos_aprobados(self):
        # Comprobado: un clon con core.autocrlf=true convierte a CRLF y rompe las huellas SHA-256. Va en la carpeta de
        # documentos y no en la raíz, para no pisar un .gitattributes que el repositorio ya tenga.
        atributos = plantilla("cumplimiento/documentos/.gitattributes")
        self.assertRegex(atributos, r"(?m)^\* -text$")

    def test_el_ci_guarda_el_expediente_aunque_la_verificacion_falle(self):
        flujo = plantilla(".github/workflows/cumplimiento.yml")
        self.assertIn("--expediente", flujo)
        self.assertIn("actions/upload-artifact@v7", flujo)
        self.assertIn("if: always()", flujo)

    def test_gitleaks_revisa_todo_el_historial(self):
        # Probado con Docker: un secreto borrado en un commit posterior solo se detecta en modo git con fetch-depth 0.
        flujo = plantilla(".github/workflows/seguridad-del-codigo.yml")
        self.assertIn("fetch-depth: 0", flujo)
        self.assertRegex(flujo, r"gitleaks:v[\d.]+ git /repo")

    def test_osv_scanner_no_falla_en_un_repositorio_sin_dependencias(self):
        # Probado con Docker: sin archivos de dependencias, osv-scanner v2.7.1 termina con código 128 y el CI quedaría
        # en rojo sin ninguna vulnerabilidad. --allow-no-lockfiles lo evita y sigue fallando ante una vulnerable.
        flujo = plantilla(".github/workflows/seguridad-del-codigo.yml")
        self.assertIn("--allow-no-lockfiles", flujo)


class AutenticidadDelExpediente(unittest.TestCase):
    """El manifiesto del expediente detecta cambios accidentales, no una falsificación: quien lo edite puede rehacer
    el manifiesto. La atestación de GitHub (actions/attest, firmada con Sigstore) liga la huella del ZIP al
    repositorio, al flujo, a la rama y al commit que lo produjeron; el auditor la comprueba con gh attestation verify.
    Fuentes: README de actions/attest v4 y ayuda de gh attestation verify (gh 2.106.1), leídos el 15/12/2026.
    """

    def flujo(self):
        return plantilla(".github/workflows/cumplimiento.yml")

    def paso_de_atestacion(self):
        m = re.search(r"(?ms)^      - uses: actions/attest@v4\n(.*?)(?=^      - |\Z)", self.flujo())
        self.assertIsNotNone(m, "el flujo no atesta el expediente")
        return m.group(1)

    def test_el_ci_atesta_el_expediente(self):
        self.assertIn("subject-path: expediente-cumplimiento.zip", self.paso_de_atestacion())

    def test_solo_el_trabajo_tiene_los_permisos_de_firma(self):
        flujo = self.flujo()
        global_ = re.search(r"(?ms)^permissions:\n(.*?)^\S", flujo).group(1)
        self.assertEqual(global_.split(), ["contents:", "read"])
        trabajo = re.search(r"(?ms)^    permissions:\n(.*?)^    \S", flujo).group(1)
        for permiso in ("contents: read", "id-token: write", "attestations: write", "artifact-metadata: write"):
            self.assertIn(permiso, trabajo)

    def test_atesta_solo_main_en_repositorios_publicos_tambien_si_falla(self):
        # Un PR no firma (de un fork ni siquiera puede pedir el token OIDC). En un repositorio privado la atestación
        # exige GitHub Enterprise Cloud: sin la condición, el CI fallaría en todos los demás planes.
        condicion = re.search(r"if: (.*)", self.paso_de_atestacion()).group(1)
        for parte in ("always()", "github.ref == 'refs/heads/main'", "!github.event.repository.private",
                      "hashFiles('expediente-cumplimiento.zip') != ''"):
            self.assertIn(parte, condicion)

    def test_el_readme_explica_como_verificarla(self):
        html = HTML.read_text(encoding="utf-8")
        inicio = html.index("## Para la auditoría")
        seccion = html[inicio:html.index("## Qué mira el auditor", inicio)]
        for texto in ("gh attestation verify expediente-cumplimiento.zip", "--signer-workflow", "--source-ref refs/heads/main",
                      "--source-digest", "GitHub Enterprise Cloud"):
            self.assertIn(texto, seccion)

    def test_el_readme_advierte_que_gh_run_download_descomprime(self):
        # Probado el 15/12/2026: aun con archive: false, gh run download deja una carpeta con el contenido del ZIP, y
        # su huella ya no es la atestada. La API del artefacto devuelve los bytes exactos.
        html = HTML.read_text(encoding="utf-8")
        inicio = html.index("## Para la auditoría")
        seccion = html[inicio:html.index("## Qué mira el auditor", inicio)]
        self.assertIn("gh run download", seccion)
        self.assertIn("gh api repos/ORGANIZACION/REPOSITORIO/actions/artifacts/ID/zip > expediente-cumplimiento.zip", seccion)

    def test_el_visor_remite_a_la_atestacion(self):
        self.assertIn("gh attestation verify", VISOR.read_text(encoding="utf-8"))


def seccion_de_auditoria():
    html = HTML.read_text(encoding="utf-8")
    inicio = html.index("## Para la auditoría")
    return html[inicio:html.index("## Qué mira el auditor", inicio)]


def trabajo(flujo, nombre):
    m = re.search(rf"(?ms)^  {nombre}:\n(.*?)(?=^  \S|\Z)", flujo)
    return m.group(1) if m else None


class FirmaConClavePropia(unittest.TestCase):
    """En un repositorio privado sin GitHub Enterprise Cloud no hay atestación: el flujo firma el expediente con cosign y
    una clave propia, sin usar ningún servicio de Sigstore (ni Rekor, ni TUF, ni Fulcio). En un repositorio privado, el
    registro público de transparencia guardaría para siempre que ese repositorio firmó algo. Fuentes: ayuda de cosign
    v3.1.6 (sign-blob, verify-blob, signing-config create), README de sigstore/cosign-installer v4.1.4 y de
    actions/download-artifact v8, y la documentación de GitHub sobre entornos, leídos el 15/12/2026.
    """

    def flujo(self):
        return plantilla(".github/workflows/cumplimiento.yml")

    def firmar(self):
        cuerpo = trabajo(self.flujo(), "firmar")
        self.assertIsNotNone(cuerpo, "el flujo no tiene el trabajo «firmar»")
        return cuerpo

    def test_firma_solo_main_en_repositorios_privados_tambien_si_falla(self):
        cuerpo = self.firmar()
        self.assertIn("needs: evidencias", cuerpo)
        condicion = re.search(r"(?m)^    if: (.*)", cuerpo).group(1)
        for parte in ("always()", "github.ref == 'refs/heads/main'", "github.event.repository.private",
                      "needs.evidencias.outputs.huella != ''"):
            self.assertIn(parte, condicion)
        self.assertNotIn("!github.event.repository.private", condicion)   # el caso contrario es el de la atestación

    def test_la_clave_solo_llega_al_trabajo_de_firma(self):
        # El trabajo que corre el verificador (código del repositorio) no ve ningún secreto; el de firma no hace checkout.
        flujo = self.flujo()
        self.assertNotIn("secrets.", trabajo(flujo, "evidencias"))
        self.assertIn("secrets.COSIGN_PRIVATE_KEY", self.firmar())
        self.assertNotIn("actions/checkout", self.firmar())
        self.assertEqual(re.search(r"(?ms)^    permissions:\n(.*?)^    \S", self.firmar()).group(1).split(),
                         ["actions:", "read"])

    def test_firma_los_mismos_bytes_que_se_subieron(self):
        # download-artifact descomprime un ZIP «si lo detecta»: se baja tal cual y se compara con la huella que calculó
        # el trabajo que lo generó. Si no coincide, no se firma.
        flujo = self.flujo()
        self.assertIn("huella: ${{ steps.huella.outputs.sha256 }}", trabajo(flujo, "evidencias"))
        cuerpo = self.firmar()
        self.assertIn("skip-decompress: true", cuerpo)
        self.assertIn('echo "${{ needs.evidencias.outputs.huella }}  expediente-cumplimiento.zip" | sha256sum -c', cuerpo)
        self.assertLess(cuerpo.index("sha256sum -c"), cuerpo.index("cosign sign-blob"))

    def test_no_usa_ningun_servicio_de_sigstore(self):
        cuerpo = self.firmar()
        for opcion in ("--no-default-fulcio", "--no-default-rekor", "--no-default-oidc", "--no-default-tsa"):
            self.assertIn(opcion, cuerpo)
        firma = re.search(r"cosign sign-blob .*", cuerpo).group(0)
        for parte in ("--key env://COSIGN_PRIVATE_KEY", "--signing-config sin-servicios.json",
                      "--bundle expediente-cumplimiento.zip.sigstore.json"):
            self.assertIn(parte, firma)
        self.assertNotIn("id-token", cuerpo)

    def test_cosign_con_version_fija(self):
        cuerpo = self.firmar()
        self.assertIn("uses: sigstore/cosign-installer@v4", cuerpo)
        self.assertIn("cosign-release: v3.1.6", cuerpo)

    def test_sin_clave_avisa_y_no_falla(self):
        # Un repositorio privado que todavía no creó la clave no debe quedar con el CI en rojo en main.
        cuerpo = self.firmar()
        self.assertIn("HAY_CLAVE: ${{ secrets.COSIGN_PRIVATE_KEY != '' }}", cuerpo)
        self.assertIn("if: env.HAY_CLAVE != 'true'", cuerpo)
        self.assertIn("::warning::", cuerpo)
        pasos = re.findall(r"(?m)^      - ", cuerpo)
        self.assertEqual(len(pasos), cuerpo.count("if: env.HAY_CLAVE"), "cada paso debe depender de si hay clave")

    def test_sube_la_firma_junto_al_expediente(self):
        self.assertIn("path: expediente-cumplimiento.zip.sigstore.json", self.firmar())

    def test_el_readme_explica_como_crear_la_clave_y_verificarla(self):
        seccion = seccion_de_auditoria()
        for texto in ("cosign generate-key-pair", "COSIGN_PRIVATE_KEY", "COSIGN_PASSWORD", "cosign.pub",
                      "cosign verify-blob", "--insecure-ignore-tlog", "skip-decompress", "Settings > Environments"):
            self.assertIn(texto, seccion)
        # Lo que la firma no prueba, dicho con todas las letras.
        for texto in ("no prueba la fecha", "cualquiera con permiso de escritura"):
            self.assertIn(texto, seccion)

    def test_el_visor_remite_tambien_a_la_firma(self):
        self.assertIn("cosign verify-blob", VISOR.read_text(encoding="utf-8"))


DOCKER = shutil.which("docker")


@unittest.skipUnless(DOCKER, "hace falta Docker para correr cosign")
class FirmaConClavePropiaEnCosign(unittest.TestCase):
    """Corre con la imagen oficial de cosign, sin red, los comandos tal como están escritos en el flujo y en el README:
    si alguien cambia uno por otro que necesita Sigstore, que no verifica o que no detecta un cambio, falla."""

    def cosign(self, carpeta, linea, env=None):
        version = re.search(r"cosign-release: (v[\d.]+)", plantilla(".github/workflows/cumplimiento.yml")).group(1)
        argumentos = shlex.split(linea)
        self.assertEqual("cosign", argumentos[0])
        variables = [x for nombre in (env or {}) for x in ("-e", nombre)]
        # En Linux la carpeta temporal es 0700 y la imagen corre con un usuario sin privilegios que no podría leerla
        # (falló así en el CI): el contenedor usa el mismo usuario que la prueba. Docker Desktop en Windows no lo exige.
        usuario = ["--user", f"{os.getuid()}:{os.getgid()}"] if hasattr(os, "getuid") else []
        return subprocess.run([DOCKER, "run", "--rm", "--network", "none", *usuario, *variables, "-v", f"{carpeta}:/w", "-w", "/w",
                               f"ghcr.io/sigstore/cosign/cosign:{version}", *argumentos[1:]],
                              capture_output=True, text=True, encoding="utf-8", errors="replace",
                              env={**os.environ, **(env or {})}, timeout=300)

    def test_los_comandos_del_flujo_y_del_readme_firman_y_verifican_sin_red(self):
        firmar = trabajo(plantilla(".github/workflows/cumplimiento.yml"), "firmar")
        comandos = re.findall(r"(?m)^\s+(cosign (?:signing-config|sign-blob) .*)$", firmar)
        self.assertEqual(2, len(comandos))
        verificar = re.search(r"(?m)^cosign verify-blob .*$", seccion_de_auditoria()).group(0)
        with tempfile.TemporaryDirectory() as tmp:
            carpeta = pathlib.Path(tmp)
            (carpeta / "expediente-cumplimiento.zip").write_bytes(b"PK\x05\x06" + bytes(18))
            clave = self.cosign(carpeta, "cosign generate-key-pair", {"COSIGN_PASSWORD": "prueba"})
            self.assertEqual(0, clave.returncode, clave.stderr)
            secretos = {"COSIGN_PRIVATE_KEY": (carpeta / "cosign.key").read_text(), "COSIGN_PASSWORD": "prueba"}
            for comando in comandos:
                r = self.cosign(carpeta, comando, secretos)
                self.assertEqual(0, r.returncode, f"{comando}\n{r.stderr}")
            (carpeta / "cosign.key").unlink()          # el auditor solo tiene la clave pública
            r = self.cosign(carpeta, verificar)
            self.assertEqual(0, r.returncode, r.stderr)
            self.assertIn("Verified OK", r.stdout + r.stderr)
            expediente = carpeta / "expediente-cumplimiento.zip"
            expediente.write_bytes(expediente.read_bytes()[:-1] + b"\x01")   # un byte alterado
            r = self.cosign(carpeta, verificar)
            self.assertNotEqual(0, r.returncode)
            self.assertIn("invalid signature", r.stderr)


class ProteccionDeRamaProbadaEnGitHub(unittest.TestCase):
    """Lo que mostró la prueba en GitHub real del 15 de diciembre de 2026 (controles 8.30 y 8.32).

    Repositorio temporal con el paquete de ejemplo: GitHub aceptó el JSON tal cual; rechazó el push directo y el
    forzado a main; el autor no pudo aprobar su propio PR y ni con --admin pudo fusionarlo; en un repositorio privado
    de una cuenta gratuita la API respondió 403; y el push de los flujos con un token OAuth sin el permiso `workflow`
    fue rechazado.
    """

    def guia(self):
        return plantilla("cumplimiento/plantillas/github/proteger-rama.md")

    def test_el_json_es_el_que_acepto_la_api(self):
        bloque = re.search(r"```json\n(.*?)```", self.guia(), re.S).group(1)
        self.assertEqual(json.loads(bloque), {
            "required_status_checks": {"strict": True, "contexts": ["evidencias", "secretos", "dependencias"]},
            "enforce_admins": True,
            "required_pull_request_reviews": {"require_code_owner_reviews": True, "required_approving_review_count": 1},
            "restrictions": None,
        })
        self.assertIn("Probado contra la API de GitHub el 15 de diciembre de 2026", self.guia())
        self.assertNotIn("Antes de usarlo, confirma el formato", self.guia())

    def test_los_checks_exigidos_son_los_trabajos_de_los_flujos(self):
        # El nombre de un check es el id del trabajo: si se renombra uno, la protección espera un check que no llega.
        trabajos = set()
        for flujo in (".github/workflows/cumplimiento.yml", ".github/workflows/seguridad-del-codigo.yml"):
            trabajos |= set(re.findall(r"(?m)^  ([a-z-]+):\n    runs-on:", plantilla(flujo)))
        bloque = json.loads(re.search(r"```json\n(.*?)```", self.guia(), re.S).group(1))
        self.assertEqual(set(bloque["required_status_checks"]["contexts"]), trabajos)

    def test_avisa_que_un_repositorio_privado_gratuito_no_se_puede_proteger(self):
        self.assertIn("Upgrade to GitHub Pro or make this repository public", self.guia())

    def test_avisa_que_hace_falta_otra_persona_para_aprobar(self):
        guia = self.guia()
        self.assertIn("no puede aprobar su propio PR", guia)
        self.assertIn("otra persona con permiso de escritura", guia)

    def test_el_readme_avisa_del_permiso_workflow(self):
        html = HTML.read_text(encoding="utf-8")
        inicio = html.index("1. Descomprime el paquete en la raíz del repositorio")
        self.assertIn("permiso `workflow`".replace("`", "\\`"), html[inicio:inicio + 800])


class RulesetsProbadosEnGitHub(unittest.TestCase):
    """Lo que mostró la prueba de Rulesets en GitHub real del 15 de diciembre de 2026 (controles 8.30 y 8.32).

    Repositorio público temporal, borrado al terminar, con dos rulesets sobre main: «puertas» (PR obligatorio, los tres
    checks, sin push forzado ni borrado; nadie se lo salta) y «revision» (una aprobación y CODEOWNERS; el administrador
    se la salta solo dentro de un PR). El push directo y el forzado se rechazaron; con un check en rojo, el PR no se
    fusionó ni con --admin («Required status check "evidencias" is failing»); con los checks en verde, sin --admin no
    se fusionó y con --admin sí, sin aprobación. La API de rule-suites registró cada intento como «fail» y la fusión
    como «bypass», con la regla que se saltó. En un repositorio privado de una cuenta gratuita, la API respondió 403.
    """

    def guia(self):
        return plantilla("cumplimiento/plantillas/github/proteger-rama.md")

    def rulesets(self):
        bloques = [json.loads(b) for b in re.findall(r"```json\n(.*?)```", self.guia(), re.S)]
        return {b["name"]: b for b in bloques if "name" in b}

    def test_los_rulesets_son_los_que_acepto_la_api(self):
        rulesets = self.rulesets()
        self.assertEqual({"puertas", "revision"}, set(rulesets))
        for r in rulesets.values():
            self.assertEqual("branch", r["target"])
            self.assertEqual("active", r["enforcement"])
            self.assertEqual({"ref_name": {"include": ["~DEFAULT_BRANCH"], "exclude": []}}, r["conditions"])

    def test_nadie_se_salta_las_puertas(self):
        puertas = self.rulesets()["puertas"]
        self.assertEqual([], puertas["bypass_actors"])
        reglas = {r["type"]: r.get("parameters") for r in puertas["rules"]}
        self.assertEqual({"deletion", "non_fast_forward", "pull_request", "required_status_checks"}, set(reglas))
        self.assertEqual(0, reglas["pull_request"]["required_approving_review_count"])
        self.assertTrue(reglas["required_status_checks"]["strict_required_status_checks_policy"])

    def test_los_checks_de_las_puertas_son_los_trabajos_de_los_flujos(self):
        trabajos = set()
        for flujo in (".github/workflows/cumplimiento.yml", ".github/workflows/seguridad-del-codigo.yml"):
            trabajos |= set(re.findall(r"(?m)^  ([a-z-]+):\n    runs-on:", plantilla(flujo)))
        checks = next(r["parameters"]["required_status_checks"] for r in self.rulesets()["puertas"]["rules"]
                      if r["type"] == "required_status_checks")
        self.assertEqual(trabajos, {c["context"] for c in checks})

    def test_el_administrador_solo_se_salta_la_aprobacion_y_solo_en_un_pr(self):
        revision = self.rulesets()["revision"]
        self.assertEqual([{"actor_id": 5, "actor_type": "RepositoryRole", "bypass_mode": "pull_request"}],
                         revision["bypass_actors"])
        self.assertEqual(["pull_request"], [r["type"] for r in revision["rules"]])
        parametros = revision["rules"][0]["parameters"]
        self.assertEqual(1, parametros["required_approving_review_count"])
        self.assertTrue(parametros["require_code_owner_review"])

    def test_la_guia_cuenta_lo_que_se_probo(self):
        guia = self.guia()
        for texto in ("gh api -X POST repos/ORGANIZACION/REPOSITORIO/rulesets --input puertas.json",
                      "gh api -X POST repos/ORGANIZACION/REPOSITORIO/rulesets --input revision.json",
                      'Required status check "evidencias" is failing', "gh pr merge --admin",
                      "Probado contra la API de GitHub el 15 de diciembre de 2026 («Create a repository ruleset»)"):
            self.assertIn(texto, guia)

    def test_el_salto_queda_registrado_para_el_auditor(self):
        guia = self.guia()
        inicio = guia.index("## Evidencia para la auditoría")
        evidencia = guia[inicio:]
        self.assertIn("gh api repos/ORGANIZACION/REPOSITORIO/rulesets/rule-suites", evidencia)
        self.assertIn("«bypass»", evidencia)
        self.assertIn("gh api repos/ORGANIZACION/REPOSITORIO/rulesets", evidencia)

    def test_no_presenta_el_salto_como_revision(self):
        # Con una persona, el salto deja las puertas del CI pero no la revisión por otra persona: la guía lo dice.
        self.assertIn("no es una revisión", self.guia())


if __name__ == "__main__":
    unittest.main()
