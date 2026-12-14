"""Outlines a word in a font into a white SVG for src/: one path, viewBox tight to the letters.

src/fbn.svg is ARCADE in Press Start 2P (SIL Open Font License, https://github.com/google/fonts/tree/main/ofl/pressstart2p):

    pip install fonttools
    python3 tools/console-logos/wordmark.py PressStart2P-Regular.ttf tools/console-logos/src/fbn.svg ARCADE
"""
import sys
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.boundsPen import BoundsPen


def draw(glyphs, cmap, hmtx, word, pen):
    x = 0
    for ch in word:
        g = cmap[ord(ch)]
        glyphs[g].draw(TransformPen(pen, (1, 0, 0, -1, x, 0)))  # font units are y-up, SVG is y-down
        x += hmtx[g][0]


def main(font_path, out, word):
    font = TTFont(font_path)
    glyphs, cmap, hmtx = font.getGlyphSet(), font.getBestCmap(), font['hmtx']
    bounds = BoundsPen(glyphs)
    draw(glyphs, cmap, hmtx, word, bounds)
    x0, y0, x1, y1 = bounds.bounds
    pen = SVGPathPen(glyphs)
    draw(glyphs, cmap, hmtx, word, TransformPen(pen, (1, 0, 0, 1, -x0, -y0)))
    with open(out, 'w') as f:
        f.write(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {x1 - x0:g} {y1 - y0:g}">'
                f'<path fill="#FFFFFF" d="{pen.getCommands()}"/></svg>\n')


if __name__ == '__main__':
    main(*sys.argv[1:4])
