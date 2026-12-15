#!/usr/bin/env bash
# Parte de terminal del recorrido (pasos 13 a 27): descomprime el paquete de cumplimiento en un repositorio de prueba,
# corre el verificador, gitleaks, osv-scanner y actionlint, y guarda la salida real de cada paso en terminal/tNN.txt.
#
# Uso: recorrido.sh <carpeta de trabajo> <fecha AAAA-MM-DD>
#   La carpeta debe tener paquete-cumplimiento.zip; la fecha es la misma que usó el arnés del navegador.
# Requiere: git, unzip, sha256sum, file, python 3 y Docker en marcha.
set -u
TRABAJO="${1:?falta la carpeta de trabajo}"; HOY="${2:?falta la fecha}"
R="$TRABAJO/mi-servicio"; T="$TRABAJO/terminal"; C="$TRABAJO/clon-windows"
rm -rf "${R:?}" "${T:?}" "${C:?}"; mkdir -p "$R" "$T"
export MSYS_NO_PATHCONV=1   # Git Bash en Windows: que no reescriba las rutas /repo y /src que van a Docker.

log() { local f="$T/$1.txt"; shift; { printf '$ %s\n' "$*"; (set -o pipefail; eval "$@") 2>&1; echo "[código de salida: $?]"; } \
        | sed 's/\x1b\[[0-9;]*m//g' > "$f"; }

cd "$R" || exit 1
W=$(pwd -W 2>/dev/null || pwd)   # Docker Desktop en Windows necesita la ruta con unidad (C:/…).
VERIFICAR="python -I cumplimiento/verificar_evidencias.py --hoy $HOY"
git init -q -b main; git config core.autocrlf false; git config user.email prueba@ejemplo.test; git config user.name "Equipo"
echo "print('hola')" > app.py; git add .; git commit -qm "Servicio inicial"

log t01 'unzip -o ../paquete-cumplimiento.zip'
# Los mismos textos cuyas huellas registra arnes.js.
printf '# Ciclo de desarrollo seguro\n\nAprobado por el CISO.\n' > cumplimiento/documentos/ciclo-desarrollo-seguro.md
printf '# Plan de formación en IA\n\nAprobado por el responsable de IA.\n' > cumplimiento/documentos/plan-formacion-ia.md
printf '# Revisión de requisitos\n' > cumplimiento/documentos/revision-requisitos.md
log t02 'sha256sum cumplimiento/documentos/*.md && git add . && git commit -qm "Agregar el paquete de cumplimiento" && git log --oneline'
log t03 "$VERIFICAR"

# Renovación de la evidencia vencida. En la práctica se registra en el árbol y se vuelve a exportar; aquí se edita el JSON.
python - "$HOY" <<'EOF' || exit 1
import datetime, json, sys
hoy = datetime.date.fromisoformat(sys.argv[1])
p = 'cumplimiento/evidencias.json'; r = json.load(open(p, encoding='utf-8'))
for e in r['evidencias']:
    if e.get('estado') == 'cumplida' and datetime.date.fromisoformat(e['revisar_antes_de']) < hoy:
        e['fecha'] = hoy.isoformat(); e['revisar_antes_de'] = hoy.replace(year=hoy.year + 1).isoformat()
json.dump(r, open(p, 'w', encoding='utf-8', newline='\n'), ensure_ascii=False, indent=2)
EOF
log t04 "git diff --stat && git commit -qam \"Renovar la revisión de requisitos\" && $VERIFICAR | grep -v '^AVISO'"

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
# el árbol; el verificador avisa que el control no tiene evidencia. Se completa, se aprueba y, como en t04, se registra
# editando el JSON (en la práctica, en el árbol).
log t14 "sed -n '/^## Sistema/,/^- Piezas/p' cumplimiento/plantillas/modelo-amenazas-ia.md && $VERIFICAR | grep 'Seguridad de la IA'"
python - "$HOY" <<'EOF3' || exit 1
import datetime, hashlib, json, re, sys
hoy = datetime.date.fromisoformat(sys.argv[1])
revisar = hoy.replace(year=hoy.year + (hoy.month + 5) // 12, month=(hoy.month + 5) % 12 + 1)   # cada seis meses
texto = open('cumplimiento/plantillas/modelo-amenazas-ia.md', encoding='utf-8').read()
campos = {'Versión': '1.0', 'Responsable': 'Responsable de seguridad', 'Aprobado por': 'CISO', 'Fecha de aprobación': hoy.isoformat()}
for campo, valor in campos.items():
    texto = re.sub(r'^\| ' + campo + r' \|[^|\n]*\|$', '| ' + campo + ' | ' + valor + ' |', texto, flags=re.M)
filas = {   # qué logra el atacante, mitigación, prueba que la verifica, responsable, estado
    'A1': ('Que el asistente ignore sus reglas', 'Instrucciones del sistema separadas del mensaje; el modelo no tiene herramientas',
           'Casos de inyección directa en el CI', 'Líder técnico', 'Abierta: faltan los casos'),
    'A2': ('Respuestas falsas a otros clientes', 'Los documentos del RAG son datos no confiables y solo los publica Producto',
           'Casos de inyección indirecta en el CI', 'Líder técnico', 'Abierta: faltan los casos'),
    'A3': ('Código en la página del cliente', 'La respuesta se escapa antes de mostrarla; sin enlaces ni imágenes',
           'Prueba de la interfaz con HTML en la respuesta', 'Líder técnico', 'Mitigada'),
    'A4': ('Ver documentos de otro cliente', 'El RAG filtra por los permisos del cliente antes de buscar',
           'Prueba de que un cliente no recupera documentos de otro', 'Líder técnico', 'Mitigada'),
    'A6': ('Cambiar lo que responde el asistente', 'Solo Producto publica documentos, con revisión',
           'Registro de cambios de la base de documentos', 'Producto', 'Mitigada'),
    'A8': ('Código malicioso en el servicio', 'Bibliotecas fijadas y revisadas por osv-scanner', 'Flujo seguridad-del-codigo',
           'Líder técnico', 'Mitigada'),
    'A9': ('Agotar el presupuesto o el servicio', 'Límite de mensajes por cliente y alerta de costo diario',
           'Configuración del proveedor del modelo', 'Operaciones', 'Abierta: falta la alerta'),
}
def fila(m):
    if m.group(1) not in filas:
        return m.group(0)
    celdas = [c.strip() for c in m.group(0).split('|')[1:4]]   # id, amenaza, por dónde entra
    return '| ' + ' | '.join(celdas + list(filas[m.group(1)])) + ' |'
texto = re.sub(r'^\| (A\d) \|.*$', fila, texto, flags=re.M)
texto = re.sub(r'^\| A[57] \|.*\n', '', texto, flags=re.M)
texto = texto.replace('| Id | Por qué no aplica |\n|---|---|\n', '| Id | Por qué no aplica |\n|---|---|\n'
                      '| A5 | El asistente no usa herramientas ni ejecuta acciones. |\n'
                      '| A7 | No hay pesos propios: el modelo es de un proveedor y se usa por su API. |\n')
texto = texto.replace('- Nombre y finalidad (como en el inventario de IA):', '- Nombre y finalidad (como en el inventario de IA): asistente de clientes del banco; responde dudas de productos.')
open('cumplimiento/documentos/modelo-amenazas-ia.md', 'w', encoding='utf-8', newline='\n').write(texto)
p = 'cumplimiento/evidencias.json'; r = json.load(open(p, encoding='utf-8'))
e = next(e for e in r['evidencias'] if e['plan'] == 'seguridadIA' and e['tarea'].startswith('Modela las amenazas'))
e.update(estado='cumplida', tipo='documento', ubicacion='cumplimiento/documentos/modelo-amenazas-ia.md', prueba='',
         responsable='Responsable de seguridad', aprobado_por='CISO', fecha=hoy.isoformat(), revisar_antes_de=revisar.isoformat(),
         sha256=hashlib.sha256(texto.encode('utf-8')).hexdigest(), notas='Asistente de clientes (modelo de un proveedor con RAG).')
json.dump(r, open(p, 'w', encoding='utf-8', newline='\n'), ensure_ascii=False, indent=2)
EOF3
log t15 "sed -n '/^| Id | Amenaza/,/^| A2 /p' cumplimiento/documentos/modelo-amenazas-ia.md && git add . && git commit -qm \"Aprobar el modelo de amenazas del asistente\" && $VERIFICAR | grep -E 'Seguridad de la IA|^Evidencias|^Resultado'"

# Prueba de eficacia del escáner de secretos (plan «eficacia»). Como en t04, se registra editando el JSON; en la práctica
# se registra en el árbol y se vuelve a exportar. La primera prueba resulta ineficaz y detiene el CI; la segunda, eficaz.
eficacia() {   # eficacia <resultado>: registra la prueba en la tarea pendiente de tipo prueba-eficacia
python - "$HOY" "$1" <<'EOF2' || exit 1
import datetime, json, sys
hoy, resultado = datetime.date.fromisoformat(sys.argv[1]), sys.argv[2]
p = 'cumplimiento/evidencias.json'; r = json.load(open(p, encoding='utf-8'))
e = next(e for e in r['evidencias'] if e['tipo'] == 'prueba-eficacia')
anio, mes = divmod(hoy.month + 2, 12)   # una prueba de eficacia vence a los 3 meses
e.update(estado='cumplida', ubicacion='cumplimiento/documentos/prueba-eficacia-secretos.md', prueba='', responsable='Líder técnico',
         aprobado_por='', fecha=hoy.isoformat(), revisar_antes_de=hoy.replace(year=hoy.year + anio, month=mes + 1).isoformat(),
         sha256='', notas='Control crítico: escáner de secretos en el CI.', resultado=resultado, verificado_por='Auditoría interna')
json.dump(r, open(p, 'w', encoding='utf-8', newline='\n'), ensure_ascii=False, indent=2)
EOF2
}
printf '# Prueba de eficacia: escáner de secretos\n\nPrueba: PR con un token falso.\n%s\n' \
  'Resultado: gitleaks lo marcó, pero el PR se pudo fusionar (el check no era obligatorio). Ineficaz.' \
  > cumplimiento/documentos/prueba-eficacia-secretos.md
eficacia ineficaz
log t12 "git status --short && $VERIFICAR | grep -v '^AVISO'"
printf '%s\n' 'Corrección: el check de gitleaks pasó a ser obligatorio en la protección de la rama.' \
  'Nueva prueba: el mismo PR quedó bloqueado. Eficaz.' >> cumplimiento/documentos/prueba-eficacia-secretos.md
eficacia eficaz
log t13 "tail -n 2 cumplimiento/documentos/prueba-eficacia-secretos.md && git add . && git commit -qm \"Registrar la prueba de eficacia del escáner de secretos\" && $VERIFICAR | grep -v '^AVISO'"

# El expediente para el auditor, como lo guarda el CI. Queda en la carpeta de trabajo para abrirlo en el visor.
log t11 "$VERIFICAR --expediente ../expediente-cumplimiento.zip | grep -v '^AVISO' && unzip -l ../expediente-cumplimiento.zip"

# La ruta local puede llevar el nombre de usuario: en la página se muestra como $PWD, que es lo que ejecuta el CI.
sed -i "s|$W|\$PWD|g" "$T"/*.txt
if grep -q "$W" "$T"/*.txt; then echo "quedó una ruta local en la salida" >&2; exit 1; fi
if grep -l "ghp_" "$T"/*.txt; then echo "el token quedó a la vista en la salida" >&2; exit 1; fi
echo "terminal: $(ls "$T" | wc -l) pasos"
