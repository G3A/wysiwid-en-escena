#!/usr/bin/env bash
# Parte de terminal del recorrido (pasos 13 a 29): descomprime el paquete de cumplimiento en un repositorio de prueba,
# corre el verificador, gitleaks, osv-scanner y actionlint, y guarda la salida real de cada paso en terminal/tNN.txt.
#
# Uso: recorrido.sh <carpeta de trabajo> <fecha AAAA-MM-DD>
#   La carpeta debe tener paquete-cumplimiento.zip, los que el árbol volvió a exportar en los pasos 16, 24, 25 y 26
#   (paquete-renovado.zip, paquete-amenazas.zip, paquete-ineficaz.zip y paquete-eficaz.zip) y modelo-amenazas-ia.md;
#   la fecha es la misma que usó el arnés.
# Requiere: git, unzip, sha256sum, file, python 3 y Docker en marcha.
set -u
TRABAJO="${1:?falta la carpeta de trabajo}"; HOY="${2:?falta la fecha}"
R="$TRABAJO/mi-servicio"; T="$TRABAJO/terminal"; C="$TRABAJO/clon-windows"
FUENTE="$(cd "$(dirname "$0")" && pwd)"
rm -rf "${R:?}" "${T:?}" "${C:?}"; mkdir -p "$R" "$T"
export MSYS_NO_PATHCONV=1   # Git Bash en Windows: que no reescriba las rutas /repo y /src que van a Docker.

log() { local f="$T/$1.txt"; shift; { printf '$ %s\n' "$*"; (set -o pipefail; eval "$@") 2>&1; echo "[código de salida: $?]"; } \
        | sed 's/\x1b\[[0-9;]*m//g' > "$f"; }

cd "$R" || exit 1
W=$(pwd -W 2>/dev/null || pwd)   # Docker Desktop en Windows necesita la ruta con unidad (C:/…).
VERIFICAR="python -I cumplimiento/verificar_evidencias.py --hoy $HOY"
git init -q -b main; git config core.autocrlf false; git config user.email prueba@ejemplo.test; git config user.name "Equipo"
echo "print('hola')" > app.py; cp "$FUENTE/asistente_ejemplo.py" asistente.py   # el asistente de clientes (pasos 27 y 28)
git add .; git commit -qm "Servicio inicial"

log t01 'unzip -o ../paquete-cumplimiento.zip'
# Los mismos textos cuyas huellas registra arnes.js.
printf '# Ciclo de desarrollo seguro\n\nAprobado por el CISO.\n' > cumplimiento/documentos/ciclo-desarrollo-seguro.md
printf '# Plan de formación en IA\n\nAprobado por el responsable de IA.\n' > cumplimiento/documentos/plan-formacion-ia.md
printf '# Revisión de requisitos\n' > cumplimiento/documentos/revision-requisitos.md
log t02 'sha256sum cumplimiento/documentos/*.md && git add . && git commit -qm "Agregar el paquete de cumplimiento" && git log --oneline'
log t03 "$VERIFICAR"

# Renovación de la evidencia vencida (paso 16): se registró en el árbol, que volvió a exportar el paquete. Del paquete
# nuevo solo se toman el registro y el estado del árbol: el resto ya está en el repositorio.
REEXPORTADO="cumplimiento/evidencias.json cumplimiento/estado-arbol.json"
log t04 "unzip -o -q ../paquete-renovado.zip $REEXPORTADO && git diff --stat && git commit -qam \"Renovar la revisión de requisitos\" && $VERIFICAR | grep -v '^AVISO'"

printf '# Ciclo de desarrollo seguro\n\nAprobado por el CISO.\nPaso extra agregado sin revisión.\n' > cumplimiento/documentos/ciclo-desarrollo-seguro.md
log t05 "git diff --stat && $VERIFICAR | grep -v '^AVISO'"
git checkout -q -- cumplimiento/documentos/ciclo-desarrollo-seguro.md

log t06 "cd .. && git -c core.autocrlf=true clone -q mi-servicio clon-windows && cd clon-windows && file cumplimiento/documentos/ciclo-desarrollo-seguro.md app.py && $VERIFICAR | grep -v '^AVISO'"

# Un token falso, distinto en cada corrida, que entra en un commit y sale en el siguiente.
python -c "
import secrets, string
t = 'ghp_' + ''.join(secrets.choice(string.ascii_letters + string.digits) for _ in range(36))
open('config.py', 'w').write('TOKEN = \"' + t + '\"\n')"
git add config.py; git commit -qm "Agregar configuración"; git rm -q config.py; git commit -qm "Quitar la configuración"
log t07 "ls config.py; git log --oneline && docker run --rm -v \"$W:/repo\" ghcr.io/gitleaks/gitleaks:v8.30.1 git /repo --redact --verbose"

log t08 "docker run --rm -v \"$W:/src:ro\" ghcr.io/google/osv-scanner:v2.7.1 scan source --allow-no-lockfiles -r /src"
echo "jinja2==2.10" > requirements.txt
log t09 "cat requirements.txt && docker run --rm -v \"$W:/src:ro\" ghcr.io/google/osv-scanner:v2.7.1 scan source --allow-no-lockfiles -r /src"
rm requirements.txt
log t10 "ls .github/workflows && docker run --rm -v \"$W:/repo\" -w /repo rhysd/actionlint:1.7.12 -no-color .github/workflows/cumplimiento.yml .github/workflows/seguridad-del-codigo.yml"

# Seguridad de la IA: la plantilla del modelo de amenazas llega prellenada con las piezas de IA que se respondieron en
# el árbol; el verificador avisa que el control no tiene evidencia. Se completa (llenar_modelo_amenazas.py), se aprueba y,
# como en t04, se registra en el árbol, que calcula su huella y vuelve a exportar el paquete.
log t14 "sed -n '/^## Sistema/,/^- Piezas/p' cumplimiento/plantillas/modelo-amenazas-ia.md && $VERIFICAR | grep 'Seguridad de la IA'"
cp ../modelo-amenazas-ia.md cumplimiento/documentos/
log t15 "unzip -o -q ../paquete-amenazas.zip $REEXPORTADO && sed -n '/^| Id | Amenaza/,/^| A2 /p' cumplimiento/documentos/modelo-amenazas-ia.md && git add . && git commit -qm \"Aprobar el modelo de amenazas del asistente\" && $VERIFICAR | grep -E 'Seguridad de la IA|^Evidencias|^Resultado'"

# Prueba de eficacia del escáner de secretos (plan «eficacia»). Como en t04 y t15, se registra en el árbol, que vuelve a
# exportar el paquete. La primera prueba resulta ineficaz y detiene el CI; la segunda, eficaz.
printf '# Prueba de eficacia: escáner de secretos\n\nPrueba: PR con un token falso.\n%s\n' \
  'Resultado: gitleaks lo marcó, pero el PR se pudo fusionar (el check no era obligatorio). Ineficaz.' \
  > cumplimiento/documentos/prueba-eficacia-secretos.md
log t12 "unzip -o -q ../paquete-ineficaz.zip $REEXPORTADO && git status --short && $VERIFICAR | grep -v '^AVISO'"
printf '%s\n' 'Corrección: el check de gitleaks pasó a ser obligatorio en la protección de la rama.' \
  'Nueva prueba: el mismo PR quedó bloqueado. Eficaz.' >> cumplimiento/documentos/prueba-eficacia-secretos.md
log t13 "unzip -o -q ../paquete-eficaz.zip $REEXPORTADO && tail -n 2 cumplimiento/documentos/prueba-eficacia-secretos.md && git add . && git commit -qm \"Registrar la prueba de eficacia del escáner de secretos\" && $VERIFICAR | grep -v '^AVISO'"

# Casos de ataque contra el asistente (pasos 27 y 28): la plantilla del paquete, copiada a las pruebas, falla con el
# asistente inicial; se corrige, se registra en el árbol la ejecución del CI y el modelo de amenazas 1.1 (paquete
# reexportado) y el verificador vuelve a OK. De la salida de unittest se muestra una línea por caso y el resumen.
CASOS="python -m unittest -v pruebas/test_ataques_ia.py 2>&1 | grep -E '[.][.][.] (ok|FAIL|ERROR)\$|^Ran |^(OK|FAILED)'"
mkdir -p pruebas
log t16 "cp cumplimiento/plantillas/casos-ataque-ia.py pruebas/test_ataques_ia.py && $CASOS"
cp "$FUENTE/asistente_ejemplo_corregido.py" asistente.py
log t17 "git diff asistente.py && $CASOS && git add . && git commit -qm \"Quitar enlaces e imágenes de la respuesta del asistente\""
cp ../modelo-amenazas-ia-1.1.md cumplimiento/documentos/modelo-amenazas-ia.md
log t18 "unzip -o -q ../paquete-ataques.zip $REEXPORTADO && sed -n '/^| A1 /,/^| A2 /p' cumplimiento/documentos/modelo-amenazas-ia.md && git add . && git commit -qm \"Registrar los casos de ataque y aprobar el modelo de amenazas 1.1\" && $VERIFICAR | grep -E 'Seguridad de la IA|^Evidencias|^Resultado'"

# El expediente para el auditor, como lo guarda el CI. Queda en la carpeta de trabajo para abrirlo en el visor.
log t11 "$VERIFICAR --expediente ../expediente-cumplimiento.zip | grep -v '^AVISO' && unzip -l ../expediente-cumplimiento.zip"

# La ruta local puede llevar el nombre de usuario: en la página se muestra como $PWD, que es lo que ejecuta el CI.
sed -i "s|$W|\$PWD|g" "$T"/*.txt
if grep -q "$W" "$T"/*.txt; then echo "quedó una ruta local en la salida" >&2; exit 1; fi
if grep -l "ghp_" "$T"/*.txt; then echo "el token quedó a la vista en la salida" >&2; exit 1; fi
echo "terminal: $(ls "$T" | wc -l) pasos"
