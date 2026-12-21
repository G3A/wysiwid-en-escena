# Estado de docs/gobernanza-ia (para retomar)

Última sesión: 21 de diciembre de 2026. Todo está en `main`: el PR #2 (la carpeta, su CI y los cambios de la raíz)
se fusionó el 15/12/2026, y la rama `proteger-main` (PR #3) trae la protección de `main` con dos rulesets y las
puertas de los flujos. Desde que se aplicaron los rulesets, a `main` solo se entra por PR con las dos puertas en verde.

## Para empezar la próxima sesión

1. Corre las pruebas: `python -m unittest discover -s docs/gobernanza-ia/pruebas` debe dar **243, OK** (las del visor
   y del árbol necesitan Node; las del navegador, Chrome y Firefox; la de cosign, Docker; y las de cada uno se saltan
   si no está). Si fallan muchas de golpe, mira primero los fines de línea (ver «Entorno»).
2. Parte de `main` actualizado (`git switch main && git pull`) en una rama nueva: `main` está protegida y todo
   cambio entra por PR (si el PR #3 sigue abierto, mira primero su estado). Haz commit y push solo si el dueño lo pide. **Antes de cada push**, comprueba que
   todos los commits nuevos usan la dirección noreply (`git log origin/main..HEAD --format='%ae %ce' | sort -u`; regla
   en «Reglas de trabajo» de `AGENTS.md`). Después de un push que toque la carpeta, espera el flujo `gobernanza-ia` y
   lee su log (`Ran N tests` y `OK`), no solo el color del check. Para fusionar un PR propio sin otra persona que
   apruebe: `gh pr merge N --merge --admin`, solo con las dos puertas en verde y solo si el dueño lo pide. Las capturas y los ZIP de ejemplo se regeneraron por
   última vez el 15/12/2026.
3. Ya están hechos 2, 3, 4, 5, 6, 7, 8, 9 y 11 (con lo que quedó abierto anotado en cada uno). **Lo que queda son
   decisiones del dueño**; pregúntale, no lo empieces por tu cuenta:
   - cualquier cambio a los rulesets (`.github/rulesets/`, el pendiente 1 de `AGENTS.md`): se cambia el JSON en un PR
     y se vuelve a aplicar en GitHub, con permiso explícito;
   - el **10** (opcional, no pedido): crear issues de GitHub desde las tareas; el 15/12/2026 dijo que no (no lo
     vuelvas a ofrecer salvo que él lo saque).
   Los demás pendientes de `AGENTS.md` (2 a 7) son del ejemplo Java, no de esta carpeta.
4. Si el dueño quiere seguir construyendo, ofrécele lo que quedó abierto (no hay trabajo pedido pendiente); que
   elija él:
   - probar el trabajo `firmar` (cosign) en GitHub real, en un repositorio privado temporal (pendiente 3; pide permiso
     antes de crearlo);
   - comprobar en GitHub que una prueba en rojo pone en rojo el check del flujo `gobernanza-ia` (hoy lo respaldan la
     prueba que exige `shell: bash` y una demostración local; en GitHub pide un commit roto a propósito y su reversión
     en el PR, o un repositorio temporal);
   - correr los casos de ataque también contra un modelo real cuando haya una clave de API (pendiente 7; el dueño
     eligió el 15/12/2026 solo el modelo simulado: pregúntale antes).
5. Si pasaron semanas, revisa primero las leyes que cambian rápido (ver el pendiente 5): el proyecto de IA de Chile, el
   PL 2338 de Brasil, el PL 025 de Colombia, el litigio de Colorado y la publicación del Ómnibus IV en el DOUE. Cada
   corrección, con su prueba en `LeyesPorPais` o `TextoVigenteDelRGPD`, y el recorrido regenerado si cambia p02 o p03.

Entorno (máquina del dueño, Windows):

- La CLI de GitHub está en `C:\Program Files\GitHub CLI\gh.exe` (no siempre en el PATH de la sesión: usa la ruta
  completa). Sesión de G3A con permisos `repo`, `workflow` y `delete_repo`; `gh auth setup-git` quedó configurado.
  Si falta un permiso, pide al dueño `! "C:\Program Files\GitHub CLI\gh.exe" auth refresh -h github.com -s <permiso>`
  y que pegue el código en el navegador enseguida (el comando corta a los 120 s).
- Para probar algo en GitHub real se usa un repositorio temporal en la cuenta G3A con el paquete de ejemplo
  (`recorrido/paquete-ejemplo.zip`) y se borra al terminar. **Pide permiso antes de crearlo y antes de hacerlo
  público**: la protección de rama y las atestaciones solo funcionan en repositorios públicos con su plan.
- Los archivos temporales van al scratchpad de la sesión, no al repo. `gh run download` descomprime los artefactos:
  para los bytes exactos usa `gh api repos/.../actions/artifacts/ID/zip`.
- Docker, Chrome y Firefox 162 están instalados (los usan el recorrido y las pruebas del navegador; Firefox, sin
  Selenium ni geckodriver: ver la cabecera de `pruebas/test_navegador.py`). Safari no existe en Windows.
- Regenerar el recorrido (después de cambiar el árbol, el verificador, `fuente/` o los textos de los pasos):
  `python docs/gobernanza-ia/fuente/construir_recorrido.py --chrome "C:/Program Files/Google/Chrome/Application/chrome.exe" --bash "C:/Program Files/Git/bin/bash.exe"`
  (menos de un minuto, Docker en marcha). Mira después las capturas nuevas o cambiadas: así se vio que la de `p13`
  contradecía la historia. Si agregas un paso, corrige los números de paso que citan `construir_recorrido.py`,
  `arnes.js`, `recorrido.sh` y `recorrido.plantilla.html`.
- Para editar archivos con texto en español o con comillas y barras, usa la herramienta de edición o un script de
  Python en el scratchpad; `sed` y los heredocs con escapes fallaron varias veces en Git Bash.
- `core.autocrlf=true`: en la copia de trabajo, los archivos de fuera de la carpeta (`README.md`, `AGENTS.md`,
  `.github/`) tienen CRLF y git los guarda con LF. Un script que busque `\n` en ellos no encuentra nada; usa la
  herramienta de edición. Los de `docs/gobernanza-ia/` son LF también en el disco gracias a su `.gitattributes`
  (escríbelos con `newline="\n"`). Si un `rebase` o un `checkout` los dejara con CRLF, fallan más de cien pruebas:
  `git ls-files --eol docs/gobernanza-ia | grep w/crlf` lo muestra.
- Identidad de git: la configuración local del repositorio usa `Gustavo A <4855379+G3A@users.noreply.github.com>`, y
  los ganchos locales `pre-commit` y `pre-push` (en `.git/hooks/`, no versionados) rechazan cualquier otro correo. Si
  trabajas en otro clon, recréalos antes del primer commit. Nunca escribas el correo global de la máquina en el repo.
- En GitHub Actions, un `run:` sin `shell: bash` corre con `bash -e`, sin pipefail: un fallo antes de una tubería se
  pierde. En los flujos, el último comando de cada tubería debe ser el que decide, o el paso debe declarar
  `shell: bash`.

Forma de trabajo acordada: primero la prueba que falla, luego el cambio, luego una falla introducida a propósito para
confirmar que la prueba la detecta; las referencias legales y normativas se verifican en fuentes oficiales (con
agentes en paralelo cuando son varias) y lo que no se pudo leer se anota como tal.

## Historial

- **21/12/2026 — protección de `main`** (rama `proteger-main`, PR #3): los flujos `ejemplo-talleres` y
  `gobernanza-ia` corren en todo PR. Un trabajo `cambios` mira con `git diff HEAD^1 HEAD` (el checkout de un PR es
  su merge con `main`) si el PR toca sus rutas; los trabajos pesados corren solo en ese caso, y una `puerta`
  (`puerta-ejemplo-talleres`, `puerta-gobernanza-ia`) corre siempre y se abre solo si la detección terminó bien y cada
  trabajo pasó (o se saltó porque no hubo cambios). Los rulesets `puertas` y `revision` están versionados en
  `.github/rulesets/`; «puertas» exige solo las dos puertas, con `integration_id` 15368 (GitHub Actions) para que
  otra integración no pueda publicar un check con el mismo nombre. `pruebas/test_puertas.py` ejecuta los scripts de
  los flujos: la detección en un repositorio de git con un merge como el de un PR (y con `main` avanzado), la puerta
  con cada combinación de resultados, y la detección sin el commit anterior (debe fallar). Falla introducida a
  propósito (la puerta aceptaba una detección vacía) detectada. La declaración de aplicabilidad (8.30, 8.32 y la
  sección 3) cita los rulesets como evidencia; `AplicabilidadTest` pasa y detecta una evidencia inexistente. La guía no
  cambia: dice que la protección se configura en GitHub y que el repositorio no la puede probar, y sigue siendo cierto.
  Hallazgo: una búsqueda de `mermaid.min.js` en todo el disco, que quedó en segundo plano, hizo que la suite tardara
  195 s y que las pruebas del árbol en Firefox fallaran por tiempo; sin ella, 77 s y todo OK.

- **15/12/2026 — CI de la carpeta**: `.github/workflows/gobernanza-ia.yml` corre toda la suite en cada PR o push que
  toque `docs/gobernanza-ia/` o el flujo, con Node 24 y Python 3.13 fijos; Chrome, Firefox y Docker los trae el runner
  de Ubuntu (según el README de la imagen 20261129). Falla si se salta alguna prueba: sin Node, `unittest` decía «OK
  (skipped=111)». Probado el paso tal cual con `bash -eo pipefail`, sin Node (falla) y con todo (231, OK). Pruebas en
  `CIDeLaCarpeta`. Hallazgo: el `rebase` que reescribió el autor sacó 17 archivos con CRLF (`core.autocrlf=true`) y
  110 pruebas fallaron en local (lo commiteado seguía en LF); `docs/gobernanza-ia/.gitattributes` fija ahora
  `eol=lf` y marca PNG y ZIP como binarios.
  En la primera ejecución en GitHub el check salió verde con una prueba en rojo: sin `shell: bash`, GitHub corre el
  paso con `bash -e`, sin pipefail, y el código de `tee` tapó el de `unittest`. El paso declara ahora `shell: bash`
  (prueba `test_una_prueba_fallida_no_se_pierde_en_la_tuberia`). La prueba que falló era la de cosign: en Linux la
  carpeta temporal es 0700 y la imagen corre con otro usuario; el contenedor usa ahora el de la prueba (`--user`).

- **15/12/2026 — pendiente 2, Rulesets**: en un repositorio público temporal (G3A/prueba-rulesets-rama, borrado al
  terminar), con un flujo mínimo de tres trabajos (`evidencias`, `secretos`, `dependencias`) y dos rulesets sobre la
  rama por omisión. «puertas»: PR obligatorio, los tres checks con la rama al día, sin push forzado ni borrado, sin
  `bypass_actors`. «revision»: una aprobación y CODEOWNERS, con el rol de administrador (`actor_id` 5) como
  `bypass_mode: pull_request`. La API aceptó los dos JSON tal cual. Resultado: push directo y forzado rechazados
  (GH013) también para el dueño; con un check en rojo, ni `gh pr merge --admin` («Required status check "evidencias"
  is failing»); con los checks en verde, sin `--admin` rechazado y con `--admin` fusionado sin aprobación; el autor
  sigue sin poder aprobar su PR. `rulesets/rule-suites` registró cada intento («fail») y la fusión («bypass»), con el
  detalle de qué regla se saltó. En un repositorio privado de cuenta gratuita (G3A/prueba-rulesets-privado, borrado)
  la API respondió 403. Primera fusión rechazada por una carrera: los checks del commit nuevo aún no aparecían; hay que
  esperar a que terminen. La plantilla `proteger-rama.md` tiene la sección «Con una sola persona», advierte que saltar
  la aprobación no es una revisión, y la evidencia incluye `rule-suites`. Pruebas en `RulesetsProbadosEnGitHub`;
  falla introducida a propósito (un `bypass_actors` en «puertas») detectada. `AGENTS.md` (pendiente 1) menciona la
  alternativa.

- **15/12/2026 — pendiente 3, firma en repositorios privados**: el flujo `cumplimiento` tiene un trabajo `firmar`
  (solo en `main` de un repositorio privado, también si la verificación falla) que firma el expediente con cosign
  v3.1.6 (`sigstore/cosign-installer@v4`, v4.1.4, que por omisión instala la v3.1.5) y una clave propia en los secretos
  `COSIGN_PRIVATE_KEY` y `COSIGN_PASSWORD`; sin ellos, solo avisa. Hallazgo: en cosign v3 ya no existe
  `--tlog-upload=false`, y `sign-blob --key` igual consulta TUF y por omisión anota en Rekor (comprobado sin red: falla
  al buscar `tuf-repo-cdn.sigstore.dev`). Con un signing config sin servicios (`signing-config create --no-default-*`)
  firma sin red y el bundle no trae el nombre del repositorio; para verificar hace falta `--insecure-ignore-tlog`.
  El trabajo no hace checkout, solo tiene `actions: read`, baja el ZIP con `skip-decompress: true` y comprueba su
  huella contra la que calculó `evidencias` antes de firmar; la clave no llega al trabajo que corre el verificador.
  `environment: firma-expediente` va comentado: según la documentación de GitHub, los entornos de un repositorio
  privado exigen Pro, Team o Enterprise. El README del paquete dice cómo crear la clave, entregar la huella de
  `cosign.pub` al auditor y verificar, y lo que la firma no prueba (quién, cuándo, una clave filtrada). El visor nombra
  también `cosign verify-blob`. Pruebas en `FirmaConClavePropia` y `FirmaConClavePropiaEnCosign`, que corre con la
  imagen oficial y sin red los comandos tal como están en el flujo y en el README. Fallas introducidas a propósito
  (sin `--signing-config`; sin `--insecure-ignore-tlog`) detectadas; la segunda, solo por la prueba con cosign.

- **15/12/2026 — pendiente 9, filtro «Vencidas»**: el visor tiene un filtro «Vencidas» (problema con clave `vencida`)
  entre «Con errores» y «Vencen pronto». Una vencida sigue también en «Con errores», porque es error del CI. La prueba
  del navegador agrega `e:7` (vencida, control B, sin pilar), así que B pasa a «Con observaciones»; la combinación
  vacía de filtros es ahora «Vencen pronto» + «Sin pilar». Falla introducida a propósito (el filtro buscaba
  `vence-pronto`) detectada en Chrome y Firefox. Recorrido regenerado (las capturas del visor muestran el botón).

- **15/12/2026 — pendiente 7, casos de ataque**: plantilla `cumplimiento/plantillas/casos-ataque-ia.py` en el paquete
  (nodo `seguridadIA:inyeccion`), un archivo Python fijo dentro del árbol, solo con biblioteca estándar. Sus casos
  corren contra `ModeloObediente`, un modelo simulado que, si la orden del atacante le llega, la cumple y repite todo
  lo que recibió (el peor caso; decisión del dueño, sin modelo real). Prueban que el daño queda contenido (canario con
  datos de otro usuario, HTML activo, enlaces e imágenes de Markdown, acciones del agente) y fallan si el ataque no
  llegó al modelo. Bloques `# <externo>` (con RAG o agentes) y `# <agentes>` según las piezas de IA. Ficha del nodo
  con criterio nuevo («con un modelo que siempre obedece»). Recorrido de 32 pasos: el 27 corre los casos contra el
  asistente del ejemplo (`fuente/asistente_ejemplo.py`) y fallan dos por imágenes de Markdown, aunque el modelo de
  amenazas daba A3 por mitigada; el 28 corrige (`asistente_ejemplo_corregido.py`), registra la ejecución del CI en el
  árbol y aprueba el modelo 1.1 (`con_casos_de_ataque` en `llenar_modelo_amenazas.py`): A1 y A2 «contenidas», con el
  riesgo residual declarado. Auditoría: pasos 29 a 32. Pruebas en `test_casos_ataque.py` (la plantilla contra
  variantes con un defecto cada una) y `CasosDeAtaqueEnElRecorrido`. Hallazgo al regenerar: al renovar en el
  formulario, la huella anterior seguía en el campo y el arnés guardaba la vieja; ahora la vacía antes de elegir el
  archivo. Falla introducida a propósito (sin la comprobación de que el ataque llegó) detectada. `correr_arbol.mjs`
  acepta `leer` para devolver el texto de un archivo del paquete.

- **15/12/2026 — pendiente 7, eficacia en el árbol**: los pasos 25 y 26 tampoco editan `evidencias.json`: el arnés
  registra la prueba de eficacia en el formulario (ineficaz y después, en la misma tarea, eficaz) y vuelve a exportar
  (`#zip-ineficaz`, `#zip-eficaz`); `recorrido.sh` copia el registro como en los pasos 16 y 24 y ya no tiene ningún
  `json.dump` (la prueba lo exige). La captura `p13` usa la misma función del arnés. El contenido de la evidencia en
  el expediente no cambió (fecha, vigencia de 3 meses, verificador y notas; hay prueba). Falla introducida a
  propósito (no registrar la prueba eficaz) detectada por cuatro pruebas. Recorrido regenerado.

- **15/12/2026 — tipo de evidencia en `seguridadIA`**: `FICHAS` acepta `tipo`, que fija el tipo de evidencia de todas
  las tareas de un nodo y manda sobre `tipoDe` (los textos no se tocan: el id de una tarea es la huella de su texto y
  cambiarlo despegaría las evidencias ya registradas). «Modelo de amenazas» pasa a documento aprobado (sus tres
  tareas, también «Completa el modelo…» de la respuesta «parcial», se demuestran con el modelo aprobado) y «Fuga de
  datos» a ejecución del CI («…antes de que el RAG recupere documentos» salía documento por la palabra «documentos»),
  con criterio propio. El modelado STRIDE de `sdlc` sigue como registro (se repite en cada cambio). El arnés ya no
  elige el tipo a mano: exige que el árbol proponga «Documento aprobado». Pruebas en `PlanDeSeguridadDeLaIA`; falla
  introducida a propósito detectada. Recorrido regenerado (`p15` muestra la ficha de un documento).

- **15/12/2026 — pendiente 7, registrar en el árbol**: la renovación del paso 16 y el modelo de amenazas del paso 24
  ya no editan `evidencias.json`: el arnés los registra en el formulario del árbol (el modelo, eligiendo el archivo,
  que es como el árbol calcula la huella) y vuelve a exportar el paquete (`#zip-renovado`, `#zip-amenazas`);
  `recorrido.sh` toma de ese paquete solo `evidencias.json` y `estado-arbol.json`. El llenado del modelo pasó a
  `fuente/llenar_modelo_amenazas.py` (da los mismos bytes que antes), porque el árbol lo necesita antes de la terminal.
  Capturas nuevas `p14` (tarea renovada) y `p15` (formulario con la huella calculada). Dos hallazgos: el Python
  renovaba el registro operativo por 12 meses y el árbol le da 6 (ahora vence el 2027-06-12); y el árbol propone
  «Registro operativo» para «Modela las amenazas…», aunque su plantilla lleva aprobación: el Python lo tapaba escribiendo
  `tipo='documento'`; en el formulario se elige «Documento aprobado» y la revisión es la «Próxima revisión» del
  documento (seis meses). Pruebas en `EvidenciasRegistradasEnElArbol`; falla introducida a propósito (renovación a 12
  meses) detectada. Recorrido regenerado.

- **15/12/2026 — filtro por pilar en el árbol**: arriba de la lista de planes, «Todos» y un botón por pilar con el
  número de planes de la hoja de ruta. Oculta las fases sin planes de ese pilar; si el plan abierto no es del pilar,
  abre el primero que sí. Si se llega a un plan de otro pilar («Requiere:», «Siguiente plan»), el filtro vuelve a
  «Todos», para que el plan abierto siempre esté en la lista. Es solo de la vista: no se guarda en `localStorage` ni
  cambia el Markdown, la impresión ni el paquete. Prueba en `ArbolEnElNavegador` (Chrome y Firefox). Recorrido
  regenerado.

- **15/12/2026 — filtro por pilar en Evidencias**: segunda fila de botones en la pestaña Evidencias del visor, con su
  propia selección y combinada con el filtro de estado (deben cumplirse los dos). Una evidencia no trae pilar: tiene
  los de los controles que cita en `referencias`; si no cita ninguno con pilar, cae en «Sin pilar». Los números de
  cada botón cuentan todas las evidencias de ese pilar, sin aplicar el filtro de estado. Prueba en
  `VisorEnElNavegador` (Chrome y Firefox). Recorrido regenerado.

- **15/12/2026 — filtro por pilar en el visor**: sobre la tabla «Aplicabilidad y cobertura», «Todos», un botón por
  cada pilar presente con su número de controles (un control con dos pilares cuenta en los dos), los valores
  desconocidos y «Sin pilar» si algún control no lo trae. Con un registro sin pilares (anterior a ellos) la fila no
  aparece. No cambia las cifras ni el informe. `datos` pasó a seguridad + cumplimiento (decisión del dueño). Prueba en
  `VisorEnElNavegador` (Chrome y Firefox). Recorrido regenerado (la captura `v1` muestra la fila).

- **15/12/2026 — pendiente 8, pilares**: cada plan de `PLANES` lleva `pilares` (el principal primero y el segundo si
  está en una intersección; `eficacia` es `["transversal"]`), según la tabla «Los tres pilares», a la que se sumaron
  `confirmarDatos` (cumplimiento) e `integracion` (gobernanza + seguridad). El árbol los muestra como etiquetas en la
  cabecera del plan (con la pregunta del pilar al pasar el mouse), en la impresión, en el Markdown y en el README del
  paquete. Cada control de `evidencias.json` lleva `pilares` (los de los planes que lo citan) y el visor los muestra
  bajo el control; un valor desconocido se ve tal cual, escapado. El verificador ignora el campo (no hay regla nueva).
  Pruebas en `PilaresDeLosPlanes` (incluye que el código coincida con la tabla de este archivo) y en
  `test_navegador.py`. Recorrido regenerado.

- **15/12/2026 — pendiente 11, menciones en la raíz**: `README.md` tiene una sección «Gobernanza de la IA» con
  enlaces a las tres páginas, y `AGENTS.md` una fila en «Qué hay en el repo» que remite a este archivo (cambios sin
  commit). Pruebas en `MencionesEnLaRaizDelRepositorio` (los enlaces existen y el número de pasos coincide con el
  recorrido). Antes se revisó que la carpeta no tenga datos personales ni rutas locales (tampoco los ZIP de ejemplo).
  Hallazgo fuera de esta carpeta: el pendiente 1 de `AGENTS.md` dice que `docs/`, `ejemplo-talleres/` y `.github/`
  no están commiteados, pero ya lo están (PR #1). Con permiso del dueño, ese mismo día se corrigió: el pendiente 1 de
  `AGENTS.md` ahora es «Proteger `main`» (el CI ya corrió en verde en GitHub; `main` sin protección ni rulesets al
  15/12/2026, verificado con `gh api`), su pendiente 3 (mencionar la guía y el ejemplo) quedó hecho con una sección
  del README y los demás se renumeraron.

- **15/12/2026 — pendiente 9, filtros del visor**: «Vencen pronto» mostraba también las pruebas de eficacia
  degradadas (filtraba por cualquier aviso). Ahora cada problema del núcleo lleva una clave (`vence-pronto`, `vencida`,
  `degradado`, `ineficaz`) y la interfaz filtra por ella, no por el texto: «Vencen pronto» solo muestra las que
  vencen pronto y el filtro nuevo «Degradadas o ineficaces» junta las pruebas de eficacia con problemas (una ineficaz
  aparece también en «Con errores»). Prueba en `VisorEnElNavegador` (Chrome y Firefox): qué evidencias deja ver cada
  filtro. Recorrido regenerado (la captura `v2` muestra la fila de filtros).

- **15/12/2026 — pendiente 7, recorrido**: 30 pasos (eran 27). Paso 12 (acto 2): el plan `seguridadIA` respondido
  para el asistente del ejemplo (modelo de un proveedor con RAG, defensa contra la inyección solo con el prompt, sin
  pruebas adversariales), con la captura `p12`. Pasos 23 y 24 (acto 3): la plantilla del modelo de amenazas llega
  prellenada con las piezas de IA y el verificador avisa que el control no tiene evidencia; se completa (7 amenazas,
  2 excluidas con su motivo, la inyección abierta hasta tener casos de ataque en el CI), se aprueba con su huella y el
  aviso desaparece. El paso 25 suma la captura `p13`: la prueba de eficacia registrada en el formulario del árbol deja
  la tarea «Control ineficaz: corrígelo». Numeración corregida en los textos y en la tabla del auditor (con una fila
  nueva para las amenazas de la IA). `recorrido.sh` ahora se detiene si falla uno de sus Python (antes seguía y
  publicaba una página rota; así apareció en una falla introducida a propósito). Pruebas en
  `SeguridadDeLaIAEnElRecorrido`.

- **15/12/2026 — pendiente 4, visor**: lee ZIP64 (fin ZIP64 y su localizador, y el campo extra 0x0001 con tamaños y
  posición, según APPNOTE 4.3.14, 4.3.15 y 4.5.3), con pruebas contra un expediente que el verificador escribe en
  ZIP64 (se bajan los límites de `zipfile`) y contra un ZIP real de 65 537 entradas. **Regla nueva** en el verificador
  y el visor: una evidencia que es una carpeta vacía es error («la carpeta está vacía…»), porque git no guarda
  carpetas vacías (en el CI daba «la ruta no existe» y en local pasaba) y no prueba nada. Al elegir una carpeta en el
  navegador una vacía no se ve, así que ahí sale «la ruta no existe»: también error. Las pruebas del navegador corren
  en Chrome y en Firefox 162 (sin Selenium: perfil temporal con `dump()` y `window.close()`), el árbol y el visor
  (ZIP, ZIP64, ver un documento, abrir la carpeta); todo pasó igual en los dos. Safari no se pudo probar (no hay en
  Windows); según MDN (`@mdn/browser-compat-data` 8.1.13) lo más exigente es `DecompressionStream("deflate-raw")`:
  Safari 16.4, Firefox 113, Chrome 103; el visor lo dice con palabras si falta, y también si falta `crypto.subtle`.
  Recorrido regenerado (lleva el verificador nuevo).

- **15/12/2026 — pendiente 3, autenticidad del expediente**: el flujo `cumplimiento` atesta el expediente con
  `actions/attest@v4` (v4.2.2; Sigstore), solo en `main`, en repositorios públicos y también si la verificación falla;
  permisos de escritura solo en el trabajo. El README del paquete explica cómo verificarlo con `gh attestation verify`
  (`--signer-workflow`, `--source-ref`, `--source-digest` con el commit de `expediente.json`) y el visor remite a eso.
  Probado en un repositorio público temporal (G3A/prueba-atestacion-expediente, borrado): la verificación pasó con el
  ZIP descargado por la API, falló con un byte alterado y con otro commit, y en un PR la firma se omitió. Hallazgo:
  `gh run download` descomprime el expediente aunque se subió con `archive: false`; hay que bajarlo con
  `gh api .../actions/artifacts/ID/zip`. En Free, Pro y Team solo hay atestaciones en repositorios públicos (privados:
  Enterprise Cloud). La atestación queda para siempre en el registro de transparencia público de Sigstore (Rekor), con
  el nombre del repositorio (así funciona la instancia pública de Sigstore; no se consultó Rekor). Pruebas en
  `AutenticidadDelExpediente`.

- **15/12/2026 — pendiente 2, GitHub real**: en un repositorio temporal (G3A/prueba-paquete-cumplimiento, público
  solo durante la prueba y borrado después) con el paquete de ejemplo: `seguridad-del-codigo` pasó (gitleaks «no leaks
  found», osv-scanner «No issues found»); `cumplimiento` falló (faltan los documentos) y aun así subió
  `expediente-cumplimiento.zip` (90 días) con `archive: false`. La API aceptó el JSON de `proteger-rama.md` tal cual;
  rechazó push directo y forzado a `main`; el autor no pudo aprobar su propio PR y ni con `--admin` pudo fusionarlo;
  en privado con cuenta gratuita respondió 403 (pide Pro o repositorio público); el push de los flujos con token OAuth
  exige el permiso `workflow`. La plantilla y el README del paquete lo avisan; pruebas en
  `ProteccionDeRamaProbadaEnGitHub`. Recorrido regenerado. `__pycache__/` agregado al `.gitignore` (sin commit).

- **15/12/2026 — pendiente 6, referencias ISO**: todas correctas; la objetividad del auditor se cita como cláusula
  9.2.2. Pruebas en `ReferenciasISO`; `correr_arbol.mjs` exporta `porquesPlanes`.
- **12/12/2026 — RGPD**: texto vigente sin modificaciones; el árbol cita los artículos y plazos de la UE (arts. 12.3,
  22.3, 33, 34, 35.7, 36) y avisa del Ómnibus Digital (en trámite) y del Ómnibus IV (art. 30.5, sin publicar). Pruebas
  en `TextoVigenteDelRGPD`.
- **12/12/2026 — pendiente 5, leyes por país**: corregidos Chile, Perú, Brasil, Colombia, México y Estados Unidos; el pie
  dice «verificado al 12 de diciembre de 2026». Pruebas en `LeyesPorPais`; `correr_arbol.mjs` exporta `ayudasPlanes`.
- **12/12/2026 — pendiente 7, recorrido**: pasos 22 y 23 (una prueba de eficacia ineficaz detiene el CI; se corrige y
  pasa). Pruebas en `test_recorrido.py`.
- **12/12/2026 — primera sesión**: marco de los tres pilares; planes `seguridadIA` y `eficacia` con el tipo de
  evidencia `prueba-eficacia`; pruebas del árbol con Node y en Chrome; Reglamento de IA verificado contra la
  consolidada de EUR-Lex al 27/07/2026 (Reglamento (UE) 2026/1744).

## Qué hay

| Ruta | Qué es |
|---|---|
| `arbol-de-decision.html` | Árbol de decisión de gobernanza de la IA (un solo archivo, sin servidor). Árbol principal de 13 preguntas, 26 planes (cada uno con su pilar y filtro por pilar) con subárbol propio (incluye ISO/IEC 27001 8.25 a 8.34), tareas con ficha («cómo hacerlo»), registro de evidencias con validación, vencimientos, plantillas prellenadas y descarga del paquete de cumplimiento (.zip). Estado en `localStorage` (`gobernanza-ia-estado-v3`). |
| `visor-auditoria.html` | Visor de solo lectura para el auditor: abre el expediente (.zip), una carpeta del repo o el paquete del árbol. Integridad contra el manifiesto, fecha de auditoría elegible, estado por control (con su pilar), filtros por estado y por pilar, ver documentos con su huella, notas y conclusiones exportables (.md, .json). CSP sin red. El núcleo (ZIP + reglas) está en `<script id="nucleo">`, sin DOM. |
| `recorrido.html` + `recorrido/` | Recorrido de 32 pasos en 4 actos (decidir, implementar, repositorio y CI, auditar) con capturas y salidas reales de terminal. `recorrido/paquete-ejemplo.zip` y `recorrido/expediente-ejemplo.zip` son los del ejemplo. |
| `fuente/` | Regenera el recorrido: `construir_recorrido.py`, `arnes.js`, `llenar_modelo_amenazas.py`, `recorrido.sh`, `recorrido.plantilla.html`. Ver `fuente/README.md`. |
| `pruebas/` | `test_verificar_evidencias.py` (115 pruebas), `correr_visor.mjs` (ejecuta el núcleo del visor con Node), `test_arbol.py` (58 pruebas de la lógica del árbol, incluidas las del texto vigente del Reglamento de IA, del RGPD, de las leyes por país, de las referencias ISO y de los pilares), `correr_arbol.mjs` (ejecuta el script principal del árbol con Node, sin navegador) `test_casos_ataque.py` (12 pruebas: la plantilla de casos de ataque contra asistentes con un defecto cada uno), `test_recorrido.py` (24 pruebas del recorrido ya generado: el paso del control ineficaz, el expediente de ejemplo, los pasos de seguridad de la IA, las evidencias registradas en el árbol (pasos 16, 24, 25 y 26) y las menciones en `README.md` y `AGENTS.md`) y `test_navegador.py` (16 pruebas: las mismas 8 en Chrome y en Firefox sin interfaz; dibuja cada plan y cada pregunta de su subárbol en 6 escenarios buscando excepciones y HTML a la vista, el filtro por pilar de la lista de planes, el formulario de evidencias, los estados del visor con un expediente normal y uno ZIP64, la vista de un documento y la apertura de una carpeta; busca los navegadores en `CHROME` y `FIREFOX`, el PATH o su ruta habitual, y se salta el que no encuentra). |

El paquete que genera el árbol incluye: `cumplimiento/evidencias.json`, `cumplimiento/verificar_evidencias.py`
(solo biblioteca estándar; opción `--expediente`), `cumplimiento/documentos/.gitattributes` (`* -text`, para que git no
cambie las huellas en Windows), `.github/workflows/cumplimiento.yml` (verifica y sube el expediente con
`actions/upload-artifact@v7`, también si falla, y en `main` de un repositorio público lo firma con `actions/attest@v4`), `.github/workflows/seguridad-del-codigo.yml` (gitleaks v8.30.1 en todo
el historial y osv-scanner v2.7.1 con `--allow-no-lockfiles`), plantillas, CODEOWNERS y guía de protección de rama.

## Los tres pilares: dirección, protección y prueba

Marco de referencia para ordenar el trabajo (tomado de una infografía de Rakesh Gohel, «AI Governance vs. AI Security
vs. AI Compliance»; resumido con palabras propias). Cada pilar responde a una pregunta distinta:

| Pilar | Pregunta | Qué lo cubre hoy |
|---|---|---|
| **Gobernanza** (dirección) | ¿Cómo debe usarse la IA, quién decide y qué es «responsable» aquí? | Árbol: preguntas `uso`, `rol`, `prohibido`, `altoRiesgo`, `demostrar`. Planes `rediseno`, `clasificar`, `gobierno`, `alfabetizacion`, `devIA`, `iso42001`, `integracion`, `nist`, `mejora`. |
| **Seguridad** (protección) | ¿Cómo protegemos modelos, datos e infraestructura? | Planes `sdlc` (27001 8.25 a 8.34), `iso27001`, `datos`; en el paquete, `seguridad-del-codigo.yml` (gitleaks, osv-scanner), CODEOWNERS y protección de rama. Para las amenazas propias de la IA, el plan `seguridadIA` (fase 1, depende de `gobierno`; obligatorio para el proveedor de alto riesgo en la UE, art. 15, y con riesgo sistémico, art. 55; recomendado en el resto de la IA en producción) y la pregunta `contenidoExterno` de `devIA` para los agentes de desarrollo. |
| **Cumplimiento** (prueba) | ¿Cómo demostramos con evidencias y trazabilidad que cumplimos? | Planes `confirmarDatos`, `aiActUE`, `dpia`, `altoProveedor`, `altoDespliegue`, `transparencia`, `gpai`, `sistemico`, `peru`, `sector`, `contratoOtra`, `vigilancia`. Registro de evidencias con vencimientos, `verificar_evidencias.py`, `cumplimiento.yml`, el expediente, el visor de auditoría y el recorrido. |

Intersecciones:

- **Gobernanza + Seguridad = supervisión consciente del riesgo**: `gobierno` (inventario y riesgos), `devIA` (permisos de
  agentes, herramientas aprobadas), `integracion` (42001 sobre la 27001).
- **Gobernanza + Cumplimiento = políticas alineadas con la regulación**: `clasificar`, `aiActUE`, `peru`, `sector`,
  `vigilancia`.
- **Seguridad + Cumplimiento = controles que demuestran el cumplimiento**: `sdlc` con su declaración de aplicabilidad,
  `datos` (proteger los datos personales es también una obligación legal; decisión del dueño, 15/12/2026),
  el CI que verifica evidencias y el expediente que abre el visor.
- **Transversal, eficacia de los controles (aseguramiento)**: cumplir no es asegurar. Que un control exista y tenga
  evidencia no demuestra que siga funcionando. Lo cubre el plan `eficacia` (fase 4; con IA en producción o con
  desarrollo propio) y el tipo de evidencia `prueba-eficacia`. La idea viene de comentarios a la infografía en
  LinkedIn (riesgo transversal y *AI Assurance*); se escribió con palabras propias.
- **Centro, IA responsable y confiable** (segura, protegida y demostrable): es lo que el paquete completo + el visor
  intentan mostrar.

**Relación con GRC** (gobierno, riesgo y cumplimiento; término propuesto por OCEG en 2007, según la página «¿Qué es
GRC?» de IBM, leída el 2026-12-12). No es lo mismo: GRC abarca toda la organización (finanzas, asuntos legales,
estrategia, TI) y su segundo pilar es el **riesgo**, con la seguridad como un tipo de riesgo más. Los tres pilares de
arriba son solo para la IA y hacen de la **seguridad** un pilar propio, porque la IA tiene amenazas técnicas que exigen
controles específicos; el riesgo queda dentro de la gobernanza y en la intersección gobernanza + seguridad. Lo habitual
es que convivan: GRC como paraguas de la organización, la gobernanza de la IA como su concreción, la seguridad de la IA
alimentando el registro de riesgos y el cumplimiento de la IA aportando evidencias al cumplimiento general. En el árbol,
el riesgo vive en `gobierno` (inventario y riesgos), `nist` (NIST AI RMF) e `iso42001`. Se mantiene el encuadre de tres
pilares porque deja a la vista la seguridad de la IA, que en GRC quedaría escondida dentro de «riesgo» (así se
descubrió que faltaba el plan `seguridadIA`).

## Referencias verificadas (2026-12-12)

Leídas en la fuente oficial, salvo donde se indica:

| Referencia | Qué se comprobó | Fuente |
|---|---|---|
| Reglamento (UE) 2024/1689, art. 15 | «Precisión, solidez y ciberseguridad», para sistemas de alto riesgo; el apartado 5 nombra envenenamiento de datos y de modelos, ejemplos adversarios o evasión de modelos, ataques a la confidencialidad y defectos en el modelo. Sin cambios en la consolidada. | EUR-Lex, DOUE y consolidada al 27/07/2026 |
| Mismo, art. 16 a) | El proveedor de alto riesgo vela por que su sistema cumpla la sección 2 (que incluye el art. 15). | EUR-Lex, DOUE |
| Mismo, art. 55.1 a) y d) | Proveedores de modelos de uso general con riesgo sistémico: evaluación con «pruebas de simulación de adversarios», realizadas y documentadas, y protección de la ciberseguridad. Sin cambios en la consolidada. | EUR-Lex, DOUE y consolidada |
| Mismo, art. 113 c) | **Cambió**: el Reglamento (UE) 2026/1744 (M1, de 8 de julio de 2026) fija el 2 de diciembre de 2027 (Anexo III) y el 2 de agosto de 2028 (Anexo I) para las obligaciones de alto riesgo. El árbol ya lo dice. | EUR-Lex, consolidada al 27/07/2026 (leída en inglés) |
| OWASP Top 10 para aplicaciones de LLM | Edición vigente: 2026 («2026 Top 10 Critical Security Risks for LLM Applications»). Incluye inyección de instrucciones, fuga de información sensible, agencia excesiva, cadena de suministro, envenenamiento de datos y modelos, consumo sin límites y manejo inseguro de salidas. La fuga del prompt del sistema estaba en 2025 (LLM07) y no figura con ese nombre en 2026. | genai.owasp.org |
| MITRE ATLAS | «Adversarial Threat Landscape for AI Systems», base de conocimiento pública de tácticas y técnicas de adversarios contra sistemas de IA. atlas.mitre.org carga con JavaScript y no se pudo leer. | README del repositorio oficial mitre-atlas/atlas-data |
| NIST AI 100-2 E2025 | «Adversarial Machine Learning: A Taxonomy and Terminology of Attacks and Mitigations», marzo de 2025; trata evasión, envenenamiento, privacidad e IA generativa. La inyección de instrucciones no se pudo confirmar (el PDF no se pudo extraer). | csrc.nist.gov |
| safetensors | El proyecto lo compara con pickle («Pickle: Unsafe, runs arbitrary code») y lo marca como seguro frente a código arbitrario; el formato es cabecera JSON más datos. Es la valoración del propio proyecto, no una auditoría. | huggingface.co, README de huggingface/safetensors |

**Resto del Reglamento de IA** (texto consolidado al 27/07/2026, leído en inglés; la versión en español no cargó).
Correctos: arts. 9 a 17, 22, 26 (registros al menos 6 meses), 27, 47 a 49, 53, 54, 72, 73, 99.3 (35 millones o 7 %,
el mayor), 6.4 y 49.2 (registro de los sistemas exceptuados), 50 (aplica desde el 2 de agosto de 2026), 51 (10^25
FLOP), Anexo III (ocho ámbitos) y art. 6.3 sobre perfiles. **Corregidos en el árbol** (con su prueba en
`TextoConsolidadoDelReglamentoDeIA`): art. 4 (el M1 lo cambió a «tomar medidas para apoyar» la alfabetización, sin
garantizar un nivel), art. 5 (faltaban las letras ba y bb del M1, contenido sexual sin consentimiento y abuso sexual
infantil, vigentes desde el 2 de diciembre de 2026, y las excepciones de las letras f y h), art. 6.3 (son cuatro
condiciones, no «tarea acotada o preparatoria»), art. 43 (control interno para los puntos 2 a 8 del Anexo III;
biometría puede necesitar organismo notificado; el Anexo I sigue su legislación sectorial), art. 52 (se notifica a
la Comisión, en dos semanas, no a la Oficina de IA), Anexo I (enumera legislación, no productos) y el calendario.
El M1 también cambió los arts. 10, 11 (documentación simplificada para pymes), 17.2, 27.4-5, 43.3, 72.3 y el Anexo I
(la maquinaria pasó a la sección B); el árbol no entra en ese detalle.

**Leyes por país** (verificadas el 2026-12-12; cada una tiene su prueba en `LeyesPorPais`):

| País | Qué se comprobó | Fuente |
|---|---|---|
| Perú | Ley 29733; reglamento DS 016-2024-JUS (derogó el DS 003-2013-JUS), vigente desde el 31/03/2025; todo titular inscribe sus bancos de datos (en línea, gratuito). Ley 31814 (05/07/2023; el título no dice «enfoque por riesgo», lo dicen sus principios); reglamento DS 115-2025-PCM con uso indebido, riesgo alto y riesgo aceptable; adecuación gradual de 1 a 4 años por sector y tamaño (la primera venció el 10/09/2026); evaluación de impacto obligatoria en el sector público y voluntaria en el privado. | busquedas.elperuano.pe, elperuano.pe, gob.pe (ANPD) |
| Brasil | LGPD (Lei 13.709/2018) art. 20; la ANPD pasó a «Agência Nacional de Proteção de Dados» y agencia reguladora (Lei 15.352, 25/02/2026). PL 2338/2023: en comisión especial de la Cámara de Diputados, no es ley. | planalto.gov.br, camara.leg.br |
| Chile | Ley 21.719 (DO 13/12/2024) modifica la 19.628, crea la Agencia y tiene el art. 8° bis (decisiones automatizadas); la Ley 21.855 (DO 23/11/2026) cambió su vigencia al 15/10/2027. Boletín 16821-19: segundo trámite en el Senado; la indicación sustitutiva 779-374 (04/12/2026) elimina la clasificación por riesgo. | Diario Oficial; minuta de MinCTCI (la ficha del Senado respondió 403) |
| Colombia | Ley 1581 (SIC, art. 19); RNBD solo para sociedades y ESAL con activos > 100.000 UVT y entidades públicas (Decreto 090 de 2018). Sin ley de IA (Sentencia C-212 de 2026); el PL 043/2025 Senado del Gobierno se archivó (art. 190 de la Ley 5 de 1992); el PL 025 de 2026 Cámara tiene ponencia para primer debate; CONPES 4144 (14/02/2025). | secretariasenado.gov.co, sic.gov.co, camara.gov.co, corteconstitucional.gov.co |
| México | Nueva LFPDPPP (DOF 20/03/2025, vigente el 21/03/2025) que abrogó la de 2010; autoridad: Secretaría Anticorrupción y Buen Gobierno. Sin ley federal de IA publicada; solo iniciativas. | SIDOF/DOF |
| Estados Unidos | CPPA: reglamento ADMT vigente desde el 01/01/2026 y exigible desde el 01/01/2027. Colorado: la SB 26-189 (firmada el 14/05/2026) derogó y reemplazó la SB 24-205; documentación de desarrolladores desde el 01/01/2027. Orden Ejecutiva 14365 (11/12/2025): grupo del Departamento de Justicia para impugnar leyes estatales de IA. | cppa.ca.gov, leg.colorado.gov, whitehouse.gov |

Solo con fuentes secundarias o sin confirmar: la fecha de publicación del DS 115-2025-PCM (09/09/2025) y su vigencia
general; los artículos exactos del DS 115-2025-PCM (leídos con extracción automática, por eso el árbol no los cita);
la ficha del Senado de Chile; el texto oficial del Decreto 090 de 2018 (funcionpublica no cargó; se usó la página de
la SIC); la ausencia de ley federal de IA en México y de ley federal de privacidad en EE. UU. (afirmaciones negativas);
desde cuándo rigen las obligaciones de los implementadores en Colorado y la suspensión judicial en el caso xAI contra
Colorado (abril de 2026).

**RGPD** (Reglamento (UE) 2016/679; verificado el 2026-12-12 contra el texto consolidado en español de EUR-Lex,
CELEX 02016R0679-20160504, el único: solo tiene correcciones de errores). Correctos y sin modificar: arts. 3.2 (dice
«que se encuentren en la Unión», no «que residan»), 12.3, 22, 28, 30, 33, 34, 35 (la letra b del apartado 3 incluye
también los datos penales del art. 10), 36, 37.1, 45 y 46.2 c). En trámite o pendientes (fichas OEIL): el **Ómnibus
Digital** (2025/0360(COD); el Parlamento sin votar en comisión, el Consejo con mandato del 21/10/2026 según fuentes
secundarias, sin trílogos) proponía brechas en 96 horas solo con alto riesgo y un punto único de notificación; el
**Ómnibus IV** (2025/0130(COD); adoptado por el Consejo el 11/12/2026, sin publicar) reemplaza el art. 30.5: la
excepción del registro pasa a menos de 1000 personas y solo obliga para actividades de alto riesgo. Cuando se publique,
actualiza la tarea del registro con su número y fecha. El Reglamento (UE) 2025/2518 (normas procesales, aplicable desde
el 02/04/2027) no modifica el RGPD. Sin verificar: el estado de las cláusulas tipo (2021/914) y de las decisiones de
adecuación; el art. 22 en la propuesta del Ómnibus Digital (la propuesta no se pudo leer).

**Referencias ISO** (verificadas el 2026-12-15; iso.org responde 403, así que se usaron fuentes oficiales de la IEC,
que coedita estas normas, y el Anexo SL de las Directivas ISO/IEC):

| Referencia | Qué se comprobó | Fuente |
|---|---|---|
| ISO/IEC 27001:2022 y 42001:2023, cláusulas 4 a 10, 7.5, 9.1, 9.2 (9.2.1 y 9.2.2) | Títulos, en el índice de cada norma. Ambas declaran aplicar el texto idéntico del Anexo SL. | Vistas previas oficiales de la IEC (servidas por VDE Verlag) |
| Objetividad e imparcialidad del auditor | Anexo SL, Apéndice 2, 9.2.2 c): «select auditors and conduct audits to ensure objectivity and the impartiality of the audit process». | Directivas ISO/IEC, Suplemento consolidado 2018 (copia de JSA) |
| ISO/IEC 27001:2022 | Vigente, con la enmienda 1:2024 (cambio climático) y sin revisión en curso. 93 controles y títulos de 8.25 a 8.34, vía el índice de ISO/IEC 27002:2022. | webstore.iec.ch (fichas 79694 y 92579) |
| ISO/IEC 42001:2023 | Vigente, sin enmienda ni revisión; tiene Anexo A (controles) y Anexo B (orientación). | webstore.iec.ch (ficha 90574) |
| ISO/IEC 42006:2025 | Publicada el 2025-07-07: requisitos para organismos que auditan y certifican sistemas de gestión de IA según 42001 (adicionales a ISO/IEC 17021-1). | webstore.iec.ch (ficha 108460) |
| ISO/IEC 23894:2023 y 42005:2025 | Orientación sobre gestión de riesgos de IA (2023-02-06) y evaluación de impacto de sistemas de IA (2025-05-28). | webstore.iec.ch (fichas 82914 y 107659) |
| NIST AI RMF 1.0 (AI 100-1) | Cuatro funciones: Govern, Map, Measure, Manage. | nvlpubs.nist.gov |

No leído (el texto de las normas no es de acceso libre): el texto de 9.1 y 9.2.2 dentro de 27001 y 42001 (solo el del
Anexo SL de 2018; desde 2021 el Apéndice 2 está detrás de iso.org), el Anexo A de 27001 (sí el índice de 27002) y el
número de controles del Anexo A de 42001 (38 según fuentes secundarias; el árbol no lo cita). La 9.1 del Anexo SL no
incluye «quién» mide (la 27001 lo agregaría, sin verificar); el árbol no lo afirma. Revisar a mano: según nist.gov,
el 2026-12-09 NIST publicó un borrador «SI Risk Management Framework 2.0» (NIST SP 2400-101 ipd) como primera
actualización del AI RMF, con las mismas cuatro funciones y comentarios hasta el 2027-02-08; la versión vigente sigue
siendo la 1.0 y el árbol no cita el borrador.

## Cómo validar

```bash
python -m unittest discover -s docs/gobernanza-ia/pruebas          # 243 pruebas; las del visor y del árbol necesitan Node, las del navegador Chrome y Firefox
python docs/gobernanza-ia/fuente/construir_recorrido.py --chrome "<chrome>" [--bash "<bash de Git en Windows>"]   # Docker en marcha
```

Las plantillas (verificador, flujos) viven dentro de `arbol-de-decision.html` como
`<script type="text/plain" data-archivo="...">`; las pruebas las extraen de ahí. El verificador de Python es la
referencia: si cambias una regla, cámbiala también en el núcleo del visor (mismos mensajes y orden) y corre las pruebas.

## Para agregar o cambiar un plan del árbol

Todo vive en `arbol-de-decision.html`. Pasos, en este orden:

1. Escribe primero las pruebas en `pruebas/test_arbol.py` (qué respuestas lo activan, qué preguntas aplican, qué tareas
   y avisos produce) y comprueba que fallan.
2. En `resultados(s)`, agrega el resultado con `add(grupo, origen, titulo, texto, { fuente })`. **El `origen` tiene
   que ser el id de una pregunta del árbol principal** (`uso`, `desarrollo`…): la página muestra «Porque
   respondiste…» con esa pregunta y, si no existe, se rompe.
3. En `planDe(i)`, asigna ese resultado al plan, por `origen` y por el comienzo del título.
4. En `PLANES`, define el plan (`fase`, `nombre`, `resp`, `esfuerzo`, `depende`, `entregables`, `evidencia`, `arbol`).
   Los nodos usan `op(...)` y `tengo(...)`; `aplica: (r, s) => ...` decide si la pregunta aparece. **Los textos de los
   subárboles van sin HTML**: se muestran escapados.
5. Agrega su referencia en `REFS` (una prueba lo exige) y, si hace falta, criterios en `FICHAS`, plantillas en
   `PLANTILLA_NODO` y `PLANTILLAS`, y su inclusión en `archivosPaquete()`.
6. El tipo de evidencia de cada tarea sale de `tipoDe(texto)` según cómo empieza la frase («Define…» da documento,
   «…en el CI» da ejecución del CI, «Prueba la eficacia…» da prueba de eficacia). Si no acierta, fíjalo para el nodo
   con `tipo` en `FICHAS` (manda sobre `tipoDe`).
7. Asegúrate de que algún escenario de `pruebas/test_navegador.py` recorra el plan (la prueba lo exige), corre todas
   las pruebas y regenera el recorrido.

Si cambias una regla del verificador, cámbiala igual en el núcleo del visor: las pruebas de `VerificadorDeEvidencias`
corren contra los dos (`ReglasDelVisor` hereda de ella).

## Decisiones tomadas

- Registro en JSON (no YAML) y verificador en Python solo con biblioteca estándar: sin dependencias en el CI y con
  `zipfile` para el expediente. Costo: reglas duplicadas en JS; se mitiga corriendo las mismas pruebas contra ambos.
- Los problemas del núcleo del visor llevan una clave estable; los filtros usan la clave, nunca el texto del mensaje
  (que debe ser idéntico al de Python y puede cambiar).
- Pilares: el plan es la fuente; el control los hereda de los planes que lo citan. Etiquetas con borde neutro, nunca
  con los colores de estado (verde, ámbar, rojo). Si cambias la tabla «Los tres pilares», cambia `pilares` en el árbol
  (la prueba compara los dos).
- Fechas solo `AAAA-MM-DD` en ambos (Python aceptaba `20261212`).
- Un control con respuesta «sí» pero sin evidencia se muestra «Declarado · faltan N evidencias», no «Cumple».
- Tipo de evidencia `prueba-eficacia` (vence a los 3 meses): exige `resultado` (`eficaz`, `degradado`, `ineficaz`) y
  `verificado_por` distinto del `responsable` (sin distinguir mayúsculas). `ineficaz` es error del CI y no cubre su
  control; `degradado` solo avisa. En el árbol, la tarea queda «Control ineficaz» y no cuenta como hecha; en el visor,
  el control se muestra «Control ineficaz» aunque tenga otras evidencias en regla.
- Una evidencia que es una carpeta vacía es error (git no la guarda: pasaría en local y fallaría en el CI).
- El recorrido usa la fecha fija 2026-12-12 en navegador y verificador para ser reproducible.

## Pendiente

1. **PR de la rama `gobernanza-ia`**: el PR #2 se fusionó el 15/12/2026 (merge `ba06e95`; CI en `main`, 232, OK). Sus checks son los del flujo `gobernanza-ia` (`ejemplo-talleres` solo corre si
   cambia `ejemplo-talleres/` o su archivo). Antes de subirla se reescribió el
   autor de los commits a la dirección noreply de GitHub (ver «Reglas de trabajo» en `AGENTS.md`). `__pycache__/`
   está en el `.gitignore`.
2. **GitHub real**: hecho el 15/12/2026 (ver Historial), también con Rulesets. Sin probar: la protección en una
   organización con equipos en CODEOWNERS, y que otra persona con escritura (no administradora) siga necesitando la
   aprobación con los rulesets (lo dice la documentación; con una sola cuenta no se pudo probar).
3. **Autenticidad del expediente**: hecho el 15/12/2026 (ver Historial), con la firma por cosign para repositorios
   privados. Sin probar en GitHub real: el trabajo `firmar` (solo se probaron sus comandos con cosign en Docker); en
   particular, que `download-artifact` con `skip-decompress` deje el ZIP intacto, y qué pasa con `environment:` en un
   repositorio privado con Free (por eso va comentado). El visor no verifica la atestación ni la firma
   por sí mismo (sin red no puede); no se probó la descarga desde la interfaz web ni la verificación sin conexión
   (`--bundle`).
4. **Visor**: hecho el 15/12/2026 (ver Historial). Sin probar: Safari (solo con los datos de MDN; nadie lo abrió) y
   si Safari expone `crypto.subtle` al abrir el visor como `file://`; ZIP cifrados o con otros métodos de compresión
   siguen sin soporte (el verificador no los escribe).
5. **Referencias legales**: el Reglamento de IA de la UE y las leyes de los seis países están verificados (ver
   «Referencias verificadas»). El RGPD también (ver «RGPD»). Falta lo que quedó solo con fuentes secundarias.
   Cuando se publique el Ómnibus IV en el DOUE, cita su número en la tarea del registro de tratamientos. Estas leyes cambian rápido: revisa de nuevo Chile (proyecto de IA en el Senado), Brasil (PL 2338 en
   la Cámara), Colombia (PL 025 de 2026) y Colorado (litigio con el Gobierno federal) antes de publicar, y si EUR-Lex
   publica una nueva consolidada (M2), vuelve a revisar fechas y artículos.
6. **Referencias ISO**: verificadas el 2026-12-15 en lo que es de acceso libre (ver «Referencias ISO»). Si se
   consigue acceso a las normas, confirma el texto de 9.1 y 9.2.2 dentro de 27001 y 42001. Si NIST publica la versión
   final del borrador 2.0 de su marco de riesgos, revisa si cambian las funciones que cita el árbol.
7. **Recorrido**: hecho el 15/12/2026 (ver Historial); toda evidencia del recorrido se registra en el árbol (pasos
   16, 24, 25, 26 y 28) y llega con el paquete reexportado, y los casos de ataque (pasos 27 y 28) cierran A1 y A2.
   Sin hacer: probar que el modelo real resiste la inyección (los casos usan un modelo simulado que siempre obedece;
   el recorrido lo dice en «Lo que este recorrido no muestra»). `tipoDe` decide por palabras: si una tarea sale con un tipo raro, fíjalo con `tipo` en su
   ficha (ver Historial), no cambiando el texto.
8. **Pilares**: hecho el 15/12/2026 (ver Historial), con filtro por pilar en el visor (Controles y Evidencias)
   y en la lista de planes del árbol. `datos` es seguridad + cumplimiento (lo decidió el dueño). En el visor, al imprimir
   con un filtro activo sale solo lo filtrado; en el árbol, la impresión no depende del filtro.
9. **Filtros del visor**: hecho el 15/12/2026 (ver Historial), con «Vencidas» propio. Nada pendiente.
10. Opcional: capa 3 propuesta y no pedida (crear issues de GitHub desde las tareas).
11. **Menciones en la raíz**: hecho el 15/12/2026 (ver Historial). Si cambia el número de pasos del recorrido,
   actualiza `README.md` y `AGENTS.md` (la prueba lo exige).
12. Las capturas cambian unos bytes en cada regeneración y los ZIP de ejemplo también (fecha de commit en el
   expediente): en git se verán como cambios.
