# Fuente del recorrido

`../recorrido.html`, las capturas de `../recorrido/`, el paquete de ejemplo `../recorrido/paquete-ejemplo.zip` y el
expediente de ejemplo `../recorrido/expediente-ejemplo.zip` se generan con estos archivos; no se editan a mano. El
expediente se puede abrir en `../visor-auditoria.html` para probarlo. El paquete trae las respuestas y evidencias del caso de ejemplo: sirve
para mirar qué contiene, no para usarlo tal cual (el tuyo sale del botón «Paquete de cumplimiento» del árbol).

| Archivo | Qué hace |
|---|---|
| `construir_recorrido.py` | Orquesta todo y escribe la página. Los textos de los 32 pasos están en su lista `PASOS`. |
| `arnes.js` | Se inyecta en una copia de `arbol-de-decision.html` y la deja en el estado de cada paso (`#p01`…`#p15`, `#zip`, y `#zip-renovado`, `#zip-amenazas`, `#zip-ineficaz` y `#zip-eficaz`, los paquetes que se vuelven a exportar en los pasos 16, 24, 25 y 26). Las capturas del visor (`v1`…`v3`) las arma `construir_recorrido.py`. |
| `llenar_modelo_amenazas.py` | Llena la plantilla del modelo de amenazas con el caso del ejemplo (paso 24), antes de abrir el árbol: el árbol necesita el archivo para calcular su huella. |
| `asistente_ejemplo.py`, `asistente_ejemplo_corregido.py` | El asistente de clientes del ejemplo (pasos 27 y 28): la versión inicial, que los casos de ataque hacen fallar, y la corregida. Solo cambia `mostrar()`. |
| `recorrido.sh` | Pasos de terminal: descomprime el paquete en un repositorio de prueba y corre el verificador, gitleaks, osv-scanner y actionlint. |
| `recorrido.plantilla.html` | Estilos, índice y cierre de la página. |

## Cómo regenerarlo

Desde la raíz del repositorio, con Docker en marcha:

```bash
python docs/gobernanza-ia/fuente/construir_recorrido.py --chrome "<ruta a chrome>"
# En Windows, indica el bash de Git (bash a secas puede ser el de WSL):
python docs/gobernanza-ia/fuente/construir_recorrido.py \
  --chrome "C:/Program Files/Google/Chrome/Application/chrome.exe" --bash "C:/Program Files/Git/bin/bash.exe"
```

Requiere Chrome o Chromium, Python 3, y en el bash: git, unzip, sha256sum, file y Docker. Tarda menos de un minuto.

- La fecha queda fija (`FECHA` en `construir_recorrido.py`) en el navegador y en el verificador, para que las
  evidencias del ejemplo no venzan según el día en que se regenere.
- El script se detiene si algún paso tiene un error de JavaScript, si la página no genera el paquete o si en la salida
  queda una ruta local o el token de prueba de gitleaks (se genera al azar en cada corrida y se muestra `REDACTED`).
- Las capturas pueden cambiar unos bytes entre corridas por el renderizado; el contenido es el mismo.
- Si cambias el texto de los documentos de ejemplo en `recorrido.sh`, actualiza sus huellas en `arnes.js`.
- Si cambias `arbol-de-decision.html` (preguntas, opciones o textos), regenera el recorrido y revisa las capturas.
