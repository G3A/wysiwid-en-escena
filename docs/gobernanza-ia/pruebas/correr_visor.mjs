// Ejecuta el núcleo de visor-auditoria.html con Node, para que las pruebas lo comparen con el verificador de Python.
// Toma el código del bloque <script id="nucleo"> tal como está en la página: no hay una copia aparte que pueda separarse.
//
// Uso: node correr_visor.mjs (--carpeta RAIZ | --zip ARCHIVO.zip) --hoy AAAA-MM-DD
// Imprime lo mismo que verificar_evidencias.py y termina con 1 si hay errores.
import fs from "node:fs";
import path from "node:path";

const html = fs.readFileSync(new URL("../visor-auditoria.html", import.meta.url), "utf8");
const bloque = html.match(/<script id="nucleo">\n([\s\S]*?)<\/script>/);
if (!bloque) { console.error("visor-auditoria.html no tiene el bloque <script id=\"nucleo\">"); process.exit(2); }
const Nucleo = new Function(bloque[1] + "\nreturn Nucleo;")();

const args = process.argv.slice(2);
const valor = nombre => { const i = args.indexOf(nombre); return i >= 0 ? args[i + 1] : undefined; };
const hoy = valor("--hoy");

let fuente;
if (valor("--zip")) {
  const mapa = await Nucleo.leerZip(new Uint8Array(fs.readFileSync(valor("--zip"))));
  let carpetas = [];
  if (mapa.has("expediente.json")) carpetas = JSON.parse(new TextDecoder().decode(mapa.get("expediente.json"))).directorios || [];
  fuente = Nucleo.fuenteDeMapa(mapa, carpetas);
} else {
  // Como el navegador con «Abrir carpeta»: todos los archivos, leídos solo cuando se piden.
  const raiz = valor("--carpeta");
  const mapa = new Map();
  const recorrer = dir => {
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
      const completo = path.join(dir, e.name);
      if (e.isDirectory()) recorrer(completo);
      else if (e.isFile()) mapa.set(path.relative(raiz, completo).split(path.sep).join("/"), () => new Uint8Array(fs.readFileSync(completo)));
    }
  };
  recorrer(raiz);
  fuente = Nucleo.fuenteDeMapa(mapa);
}

const resultado = await Nucleo.verificar(fuente, hoy);
process.stdout.write(Nucleo.lineas(resultado).join("\n") + "\n");
process.exitCode = resultado.errores.length ? 1 : 0;
