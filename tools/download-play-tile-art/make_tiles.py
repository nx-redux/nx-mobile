"""Builds the DS and 3DS Download Play rows' tile art: a screenshot, square, portrait, landscape and 2D box picture each.

Usage: make_tiles.py <assets dir>   (androidApp/src/main/assets: writes nds-dlp/ and n3ds-dlp/)

The rows have no game to take a screenshot of, so without these Grid and Carousel show the generated abstract picture.
The look is the box art's (tools/nds-download-play/art, tools/n3ds-download-play/art): the grid paper cover, our
two-handheld icon and the rounded title. Tiles crop these pictures to their own shapes, so the icon and title stay in
the middle square. The 2D box is the portrait picture at the game case's shape (0.72), which the app
Crop-fills every 2D cover into. Fonts are macOS's, as the box art's.
"""
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ASSETS = sys.argv[1]
ROUNDED = '/System/Library/Fonts/Supplemental/Arial Rounded Bold.ttf'
INK = (40, 40, 40)


def centered(d, cx, y, text, f, fill, stroke=0, stroke_fill=None):
    left, top, right, bottom = d.textbbox((0, 0), text, font=f, stroke_width=stroke)
    d.text((cx - (right - left) / 2 - left, y - top), text, font=f, fill=fill, stroke_width=stroke, stroke_fill=stroke_fill)


def text_size(text, f, stroke=0):
    left, top, right, bottom = ImageDraw.Draw(Image.new('L', (1, 1))).textbbox((0, 0), text, font=f, stroke_width=stroke)
    return right - left, bottom - top


def pair_icon(size):
    """Our two-handheld Download Play icon, as the box art draws it."""
    s = 4
    W = size * s
    img = Image.new('RGBA', (W * 2, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for x0 in (0, int(W * 1.25)):
        w = int(W * 0.75)
        d.rounded_rectangle((x0, int(W * 0.08), x0 + w, int(W * 0.46)), radius=W // 14, fill=(60, 62, 70, 255))
        d.rounded_rectangle((x0 + w // 10, int(W * 0.52), x0 + w - w // 10, int(W * 0.92)), radius=W // 14, fill=(60, 62, 70, 255))
        d.rectangle((x0 + w // 8, int(W * 0.14), x0 + w - w // 8, int(W * 0.40)), fill=(120, 200, 255, 255))
        d.rectangle((x0 + w // 4, int(W * 0.58), x0 + w - w // 4, int(W * 0.84)), fill=(120, 200, 255, 255))
    cx, cy = W, int(W * 0.5)
    for r in (W * 0.12, W * 0.22, W * 0.32):
        d.arc((cx - r, cy - r, cx + r, cy + r), 300, 60, fill=(60, 62, 70, 255), width=W // 22)
        d.arc((cx - r, cy - r, cx + r, cy + r), 120, 240, fill=(60, 62, 70, 255), width=W // 22)
    return img.resize((size * 2, size), Image.LANCZOS)


def halo(img, px):
    """A white outline under [img], as the box art's icon has."""
    out = Image.new('RGBA', (img.width + 2 * px, img.height + 2 * px), (0, 0, 0, 0))
    out.paste((255, 255, 255, 255), (px, px), img.getchannel('A'))
    out = out.filter(ImageFilter.MaxFilter(px * 2 + 1))
    out.alpha_composite(img, (px, px))
    return out


def menu_paper(size, cell):
    """Lined paper with a grid and nodes, as the box art's cover, the grid centred on the picture."""
    w, h = size
    im = Image.new('RGB', size, (238, 238, 238))
    d = ImageDraw.Draw(im)
    for y in range(0, h, 3):
        d.line([(0, y), (w, y)], fill=(246, 246, 246))
    xs = range((w // 2) % cell, w, cell)
    ys = range((h // 2) % cell, h, cell)
    for x in xs:
        d.line([(x, 0), (x, h)], fill=(205, 205, 205), width=2)
    for y in ys:
        d.line([(0, y), (w, y)], fill=(205, 205, 205), width=2)
    for x in xs:
        for y in ys:
            d.rectangle([x - 4, y - 4, x + 4, y + 4], fill=(185, 185, 185))
    return im


def tile(size, title, lines):
    """The icon over the title in the middle of grid paper; [lines]: the title split over that many lines."""
    w, h = size
    side = min(w, h)   # the square every tile shape keeps
    im = menu_paper(size, max(48, side // 8))
    words = title.split(' ')
    rows = [title] if lines == 1 else [' '.join(words[:-2]), ' '.join(words[-2:])]
    stroke = max(4, side // 90)
    size = int(side * (0.105 if lines == 1 else 0.15))
    f = ImageFont.truetype(ROUNDED, size)
    while max(text_size(r, f, stroke)[0] for r in rows) > side * 0.84:
        size -= 1
        f = ImageFont.truetype(ROUNDED, size)
    row_h = max(text_size(r, f, stroke)[1] for r in rows)
    icon = halo(pair_icon(int(side * 0.24)), max(5, side // 80))
    gap, spacing = int(side * 0.07), int(row_h * 0.3)
    block = icon.height + gap + len(rows) * row_h + (len(rows) - 1) * spacing
    y = (h - block) // 2
    im.paste(icon, ((w - icon.width) // 2, y), icon)
    y += icon.height + gap
    d = ImageDraw.Draw(im)
    for r in rows:
        centered(d, w / 2, y, r, f, INK, stroke, (255, 255, 255))
        y += row_h + spacing
    return im


for folder, title in (('nds-dlp', 'DS Download Play'), ('n3ds-dlp', '3DS Download Play')):
    out = f'{ASSETS}/{folder}'
    tile((960, 540), title, 1).save(f'{out}/screenshot.png', optimize=True)
    tile((512, 512), title, 2).save(f'{out}/square.png', optimize=True)
    tile((400, 600), title, 2).save(f'{out}/portrait.png', optimize=True)
    tile((920, 430), title, 1).save(f'{out}/landscape.png', optimize=True)
    tile((432, 600), title, 2).save(f'{out}/boxart2d.png', optimize=True)
print('done')
