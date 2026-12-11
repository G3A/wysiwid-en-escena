"""Arma la guía: reemplaza {{inc RUTA | desde | hasta}} por el código real del ejemplo validado.

Uso: python construir.py <ruta-a-mermaid.min.js>
Genera guia.html junto a este archivo; luego se imprime a PDF con Chrome headless.
"""
import html
import pathlib
import re
import sys

AQUI = pathlib.Path(__file__).parent
EJEMPLO = AQUI.parent.parent / "ejemplo-talleres"


def extraer(ruta: str, desde: str | None, hasta: str | None) -> str:
    lineas = (EJEMPLO / ruta).read_text(encoding="utf-8").splitlines()
    ini = 0
    if desde:
        ini = next(i for i, l in enumerate(lineas) if desde in l)
    fin = len(lineas) - 1
    if hasta:
        fin = next(i for i, l in enumerate(lineas) if i >= ini and hasta in l)
    bloque = lineas[ini:fin + 1]
    sangria = min((len(l) - len(l.lstrip()) for l in bloque if l.strip()), default=0)
    return "\n".join(l[sangria:] for l in bloque)


def incluir(m: re.Match) -> str:
    partes = [p.strip() for p in m.group(1).split("|")]
    ruta, desde, hasta = (partes + [None, None])[:3]
    codigo = html.escape(extraer(ruta, desde or None, hasta or None))
    codigo = re.sub(r"(//[^\n]*|--[^\n]*)", r'<span class="c">\1</span>', codigo)
    return f'<pre><span class="origen">{ruta}</span>\n{codigo}</pre>'


plantilla = (AQUI / "guia.plantilla.html").read_text(encoding="utf-8")
salida = re.sub(r"^\s*\{\{inc (.*)\}\}\s*$", incluir, plantilla, flags=re.M)
salida = salida.replace("{{MERMAID}}", pathlib.Path(sys.argv[1]).as_uri())
(AQUI / "guia.html").write_text(salida, encoding="utf-8", newline="")   # LF también en Windows
print("guia.html generado")
