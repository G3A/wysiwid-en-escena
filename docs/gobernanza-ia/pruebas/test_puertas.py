"""Puertas del repositorio: los rulesets que protegen main y los flujos que les dan sus checks (controles 8.30 y 8.32).

Un check obligatorio que no corre deja el PR esperando para siempre, y los flujos solo trabajan si cambia su carpeta.
Por eso cada flujo corre en todo PR: un trabajo «cambios» decide si tocó su carpeta, los trabajos pesados corren solo
en ese caso y una «puerta», que corre siempre, es lo único que exige el ruleset. Estas pruebas ejecutan los scripts de
los flujos tal como están escritos: la detección, en un repositorio de git con un merge como el de un PR, y la puerta,
con cada combinación de resultados.
"""
import json
import os
import pathlib
import re
import shutil
import subprocess
import tempfile
import unittest

RAIZ = pathlib.Path(__file__).resolve().parents[3]
FLUJOS = RAIZ / ".github" / "workflows"
RULESETS = RAIZ / ".github" / "rulesets"
BASH = shutil.which("bash")
GIT = shutil.which("git")
GITHUB_ACTIONS = 15368          # id de la app GitHub Actions (gh api apps/github-actions, 21/12/2026)

# Flujo → (nombre de su puerta, trabajos pesados, rutas que lo activan).
PUERTAS = {
    "ejemplo-talleres.yml": ("puerta-ejemplo-talleres", ["especificaciones", "pruebas", "dependencias"],
                             ["ejemplo-talleres", ".github/workflows/ejemplo-talleres.yml"]),
    "gobernanza-ia.yml": ("puerta-gobernanza-ia", ["pruebas"],
                          ["docs/gobernanza-ia", ".github/workflows/gobernanza-ia.yml",
                           ".github/workflows/ejemplo-talleres.yml", ".github/rulesets"]),
}


def flujo(nombre):
    return (FLUJOS / nombre).read_text(encoding="utf-8")


def trabajo(texto, nombre):
    m = re.search(rf"(?ms)^  {nombre}:\n(.*?)(?=^  \S|\Z)", texto)
    return m.group(1) if m else None


def script(cuerpo_del_trabajo):
    """El bloque «run: |» del trabajo, sin la sangría."""
    m = re.search(r"(?ms)^        run: \|\n(.*?)(?=^      \S|\Z)", cuerpo_del_trabajo)
    return "\n".join(linea[10:] for linea in m.group(1).splitlines()) + "\n"


def ruleset(nombre):
    return json.loads((RULESETS / f"{nombre}.json").read_text(encoding="utf-8"))


class FlujosConPuerta(unittest.TestCase):

    def test_cada_flujo_corre_en_todo_pr(self):
        for nombre in PUERTAS:
            texto = flujo(nombre)
            bloque = re.search(r"(?ms)^  pull_request:(.*?)(?=^  \S|^\S)", texto).group(1)
            self.assertNotIn("paths", bloque, f"{nombre}: con filtro de rutas, su puerta no llegaría a todos los PR")

    def test_los_trabajos_pesados_dependen_de_los_cambios(self):
        for nombre, (_, pesados, _) in PUERTAS.items():
            texto = flujo(nombre)
            for t in pesados:
                cuerpo = trabajo(texto, t)
                self.assertIsNotNone(cuerpo, f"{nombre}: falta el trabajo {t}")
                self.assertRegex(cuerpo, r"(?m)^    needs: \[?cambios")
                self.assertIn("if: needs.cambios.outputs.tocado == 'true'", cuerpo)

    def test_la_puerta_corre_siempre_y_espera_a_todos(self):
        for nombre, (puerta, pesados, _) in PUERTAS.items():
            cuerpo = trabajo(flujo(nombre), "puerta")
            self.assertIsNotNone(cuerpo, f"{nombre}: falta la puerta")
            self.assertIn(f"name: {puerta}", cuerpo)
            self.assertIn("if: always()", cuerpo)
            self.assertEqual(f"needs: [{', '.join(['cambios'] + pesados)}]",
                             re.search(r"(?m)^    (needs: .*)$", cuerpo).group(1))
            self.assertNotIn("actions/checkout", cuerpo)

    def test_la_deteccion_mira_las_rutas_del_flujo(self):
        for nombre, (_, _, rutas) in PUERTAS.items():
            cuerpo = trabajo(flujo(nombre), "cambios")
            self.assertIn("fetch-depth: 2", cuerpo)
            diff = re.search(r"git diff --name-only HEAD\^1 HEAD -- ([^>\n]*)>", script(cuerpo)).group(1)
            self.assertEqual(rutas, diff.split())


@unittest.skipUnless(BASH and GIT, "hace falta bash y git para ejecutar los scripts de los flujos")
class ScriptsDeLosFlujos(unittest.TestCase):

    def correr(self, codigo, env, cwd=None):
        return subprocess.run([BASH, "-eo", "pipefail", "-c", codigo], cwd=cwd, capture_output=True, text=True,
                              env={**os.environ, **env}, timeout=60)

    def test_la_puerta_solo_se_abre_con_todo_en_orden(self):
        for nombre, (_, pesados, _) in PUERTAS.items():
            codigo = script(trabajo(flujo(nombre), "puerta"))
            n = len(pesados)
            casos = [
                ("success", "true", ["success"] * n, 0),
                ("success", "false", ["skipped"] * n, 0),
                ("success", "true", ["success"] * (n - 1) + ["failure"], 1),
                ("success", "true", ["cancelled"] + ["success"] * (n - 1), 1),
                ("success", "true", ["skipped"] * n, 1),             # tocó la carpeta y no corrió nada
                ("success", "false", ["success"] * n, 1),            # no debería haber corrido: algo no cuadra
                ("failure", "", ["skipped"] * n, 1),                 # no se supo qué cambió
                ("success", "", ["skipped"] * n, 1),                 # la detección no dijo nada
            ]
            for cambios, tocado, resultados, esperado in casos:
                with self.subTest(flujo=nombre, cambios=cambios, tocado=tocado, resultados=resultados):
                    r = self.correr(codigo, {"CAMBIOS": cambios, "TOCADO": tocado, "RESULTADOS": " ".join(resultados)})
                    self.assertEqual(esperado, r.returncode, r.stdout + r.stderr)
                    if esperado:
                        self.assertIn("::error::", r.stdout)

    def repositorio(self, carpeta, archivo_del_pr):
        """Un main con un commit y un PR fusionado como lo hace GitHub (refs/pull/N/merge): HEAD^1 es main."""
        git = lambda *a: subprocess.run([GIT, *a], cwd=carpeta, check=True, capture_output=True)
        git("init", "-q", "-b", "main")
        git("config", "user.email", "prueba@example.com"); git("config", "user.name", "Prueba")
        git("config", "core.autocrlf", "false")
        (carpeta / "LEEME.md").write_text("base\n")
        git("add", "."); git("commit", "-qm", "base")
        git("switch", "-q", "-c", "pr")
        destino = carpeta / archivo_del_pr
        destino.parent.mkdir(parents=True, exist_ok=True)
        destino.write_text("cambio\n")
        git("add", "."); git("commit", "-qm", "cambio")
        git("switch", "-q", "main")
        (carpeta / "otro.md").write_text("main avanzó\n")          # main se movió mientras el PR estaba abierto
        git("add", "."); git("commit", "-qm", "main avanzó")
        git("merge", "-q", "--no-ff", "-m", "merge del PR", "pr")

    def test_la_deteccion_ve_solo_los_cambios_del_pr(self):
        for nombre, (_, _, rutas) in PUERTAS.items():
            codigo = script(trabajo(flujo(nombre), "cambios"))
            dentro = rutas[0] + ("/archivo.txt" if "." not in pathlib.Path(rutas[0]).name else "")
            for archivo, evento, esperado in ((dentro, "pull_request", "true"), ("fuera/archivo.txt", "pull_request", "false"),
                                              ("fuera/archivo.txt", "push", "true")):
                with self.subTest(flujo=nombre, archivo=archivo, evento=evento), tempfile.TemporaryDirectory() as tmp:
                    carpeta = pathlib.Path(tmp)
                    self.repositorio(carpeta, archivo)
                    salida = carpeta / "salida-github"
                    r = self.correr(codigo, {"EVENTO": evento, "GITHUB_OUTPUT": str(salida), "RUNNER_TEMP": tmp}, cwd=carpeta)
                    self.assertEqual(0, r.returncode, r.stderr)
                    self.assertEqual(f"tocado={esperado}\n", salida.read_text())

    def test_sin_el_commit_anterior_la_deteccion_falla(self):
        # Con fetch-depth 1 no hay HEAD^1: la detección debe fallar (y la puerta quedar cerrada), no decir «sin cambios».
        codigo = script(trabajo(flujo("gobernanza-ia.yml"), "cambios"))
        with tempfile.TemporaryDirectory() as tmp:
            carpeta = pathlib.Path(tmp)
            subprocess.run([GIT, "init", "-q", "-b", "main"], cwd=carpeta, check=True)
            subprocess.run([GIT, "-c", "user.email=p@example.com", "-c", "user.name=P", "commit", "-q", "--allow-empty",
                            "-m", "solo"], cwd=carpeta, check=True)
            r = self.correr(codigo, {"EVENTO": "pull_request", "GITHUB_OUTPUT": str(carpeta / "salida"), "RUNNER_TEMP": tmp}, cwd=carpeta)
            self.assertNotEqual(0, r.returncode)


class RulesetsDelRepositorio(unittest.TestCase):
    """Los dos rulesets de main, versionados: «puertas», que nadie se salta, y «revision», que el administrador se salta
    solo dentro de un PR (con una sola persona no hay quien apruebe). Son los mismos que la plantilla proteger-rama.md
    del árbol, con los checks de este repositorio."""

    def test_puertas_exige_las_dos_puertas_de_github_actions(self):
        puertas = ruleset("puertas")
        checks = next(r["parameters"] for r in puertas["rules"] if r["type"] == "required_status_checks")
        self.assertEqual(sorted(p for p, _, _ in PUERTAS.values()),
                         sorted(c["context"] for c in checks["required_status_checks"]))
        for c in checks["required_status_checks"]:
            self.assertEqual(GITHUB_ACTIONS, c.get("integration_id"), "otra integración podría publicar el mismo check")
        self.assertTrue(checks["strict_required_status_checks_policy"])

    def test_nadie_se_salta_las_puertas(self):
        puertas = ruleset("puertas")
        self.assertEqual([], puertas["bypass_actors"])
        self.assertEqual({"deletion", "non_fast_forward", "pull_request", "required_status_checks"},
                         {r["type"] for r in puertas["rules"]})

    def test_el_administrador_solo_se_salta_la_aprobacion_y_solo_en_un_pr(self):
        revision = ruleset("revision")
        self.assertEqual([{"actor_id": 5, "actor_type": "RepositoryRole", "bypass_mode": "pull_request"}],
                         revision["bypass_actors"])
        self.assertEqual(["pull_request"], [r["type"] for r in revision["rules"]])
        self.assertEqual(1, revision["rules"][0]["parameters"]["required_approving_review_count"])
        self.assertTrue(revision["rules"][0]["parameters"]["require_code_owner_review"])

    def test_los_dos_protegen_la_rama_por_omision(self):
        for nombre in ("puertas", "revision"):
            r = ruleset(nombre)
            self.assertEqual(nombre, r["name"])
            self.assertEqual(("branch", "active"), (r["target"], r["enforcement"]))
            self.assertEqual({"ref_name": {"include": ["~DEFAULT_BRANCH"], "exclude": []}}, r["conditions"])


if __name__ == "__main__":
    unittest.main()
