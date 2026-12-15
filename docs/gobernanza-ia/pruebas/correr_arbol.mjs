// Ejecuta la lógica de arbol-de-decision.html con Node, sin navegador, para probar qué planes, preguntas y tareas
// produce cada combinación de respuestas. Toma el <script> principal tal como está en la página y descarta solo el
// final que dibuja y conecta botones; el DOM se reemplaza por un mínimo que sirve las plantillas incrustadas.
//
// Uso: node correr_arbol.mjs '<json>'   con { "respuestas": {...}, "sub": { "plan": { "nodo": valor } }, "hoy": "AAAA-MM-DD",
//        "evidencias": { "plan:nodo": {...} } (se asigna a la primera tarea de ese nodo), "validar": [ {...}, ... ],
//        "leer": [ "ruta del paquete", ... ] }
// Imprime un JSON con: resultados, planes, preguntas (aplicables por plan), decisiones, registro, archivos del paquete
// y, por cada evidencia de «validar», los errores que mostraría el formulario.
import fs from "node:fs";

const html = fs.readFileSync(new URL("../arbol-de-decision.html", import.meta.url), "utf8");
const inicio = html.indexOf('<script>\n"use strict";');
if (inicio < 0) { console.error("arbol-de-decision.html no tiene el <script> principal"); process.exit(2); }
let codigo = html.slice(inicio + "<script>\n".length, html.indexOf("</script>", inicio));
const corte = codigo.indexOf('\n$("descargar-md")');
if (corte < 0) { console.error("No encontré el final del script principal ($(\"descargar-md\"))"); process.exit(2); }
codigo = codigo.slice(0, corte);

const plantillas = new Map();
for (const m of html.matchAll(/<script type="text\/plain" data-archivo="([^"]+)">([\s\S]*?)<\/script>/g)) plantillas.set(m[1], m[2]);
const documento = {
  getElementById: () => null,
  querySelector: sel => {
    const m = sel.match(/data-archivo="([^"]+)"/);
    return m && plantillas.has(m[1]) ? { textContent: plantillas.get(m[1]) } : null;
  },
  querySelectorAll: () => [],
};
const almacen = { getItem: () => null, setItem: () => {} };

const entrada = JSON.parse(process.argv[2] || "{}");
const ventana = { HOY_PRUEBA: entrada.hoy || "2026-12-12" };
const api = new Function("document", "window", "localStorage", codigo + `
;return { resultados, hojaDeRuta, decisiones, aplicables, subAplica, registroEvidencias, archivosPaquete, referenciasDe,
          fichaDe, estado, respuestas, PLANES, REFS, validarEvidencia, tareaHecha, NODOS };`)(documento, ventana, almacen);

Object.assign(api.respuestas, entrada.respuestas || {});
for (const [plan, r] of Object.entries(entrada.sub || {})) api.estado.sub[plan] = { r, actual: null };

const s = api.aplicables();
const planes = api.hojaDeRuta(s);
for (const [clave, ev] of Object.entries(entrada.evidencias || {})) {
  const [planId, nodoId] = clave.split(":");
  const p = planes.find(x => x.id === planId);
  const d = p && api.decisiones(p, s).find(x => x.n.id === nodoId);
  const item = d && d.items.find(i => i.tipo !== "alerta");
  if (!item) { console.error("No hay tarea para la evidencia " + clave); process.exit(2); }
  api.estado.evidencias[item.id] = ev;
}
const salida = {
  resultados: api.resultados(s),
  planes: planes.map(p => ({ id: p.id, fase: p.fase, nombre: p.nombre, depende: p.depende, motivos: p.motivos })),
  preguntas: {},
  decisiones: {},
  registro: api.registroEvidencias(),
  archivos: api.archivosPaquete().map(a => a.ruta),
  sinReferencias: Object.keys(api.PLANES).filter(id => !api.REFS[id]),
  nodos: api.NODOS.map(n => n.id),
  ayudas: Object.fromEntries(api.NODOS.map(n => [n.id, n.ayuda || ""])),
  porquesPlanes: Object.fromEntries(Object.entries(api.PLANES).map(([id, p]) => [id, Object.fromEntries(p.arbol.map(n => [n.id, n.porque || ""]))])),
  ayudasPlanes: Object.fromEntries(Object.entries(api.PLANES).map(([id, p]) => [id, Object.fromEntries(p.arbol.map(n => [n.id, n.ayuda || ""]))])),
  // Los textos de los subárboles se muestran escapados: una etiqueta HTML aparecería literal.
  conHtml: Object.entries(api.PLANES).flatMap(([id, p]) => p.arbol.filter(n => [n.p, n.ayuda, n.porque, n.c]
    .some(t => /<[a-z]/i.test(t || ""))).map(n => id + ":" + n.id)),
  validar: (entrada.validar || []).map(ev => api.validarEvidencia(ev)),
  // Texto de los archivos del paquete pedidos en «leer» (por ruta); null si el paquete no lo trae.
  textos: Object.fromEntries((entrada.leer || []).map(r => [r, (api.archivosPaquete().find(a => a.ruta === r) || { texto: null }).texto])),
  pilares: Object.fromEntries(Object.entries(api.PLANES).map(([id, p]) => [id, p.pilares])),
};
for (const p of planes) {
  const r = (api.estado.sub[p.id] || { r: {} }).r;
  salida.preguntas[p.id] = p.arbol.filter(n => api.subAplica(n, r, s)).map(n => n.id);
  salida.decisiones[p.id] = api.decisiones(p, s).map(d => ({ nodo: d.n.id, respuesta: d.respuesta,
    items: d.items.map(i => ({ tipo: i.tipo, texto: i.texto, evidencia: i.tipo === "alerta" ? null : api.fichaDe(p, d.n, i).tipo,
      hecha: api.tareaHecha(i.id) })) }));
}
process.stdout.write(JSON.stringify(salida, null, 2) + "\n");
