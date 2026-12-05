#!/usr/bin/env python3
"""Renders the README pictures in .github/readme/ from the HTML templates here.

Run after changing a template, a picture in src/ or a console logo in the app:
    python3 tools/readme-art/render.py
Needs Google Chrome (headless) and Pillow.
"""
from __future__ import annotations

import re
import subprocess
import tempfile
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
OUT = ROOT / ".github" / "readme"
DRAWABLES = ROOT / "shared" / "src" / "commonMain" / "composeResources" / "drawable"
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
SCALE = 2

def shoot(page: str, size: tuple[int, int]) -> Image.Image:
    url = (HERE / page).as_uri()
    with tempfile.TemporaryDirectory() as tmp:
        png = Path(tmp) / "shot.png"
        args = [CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars",
                "--allow-file-access-from-files", f"--force-device-scale-factor={SCALE}",
                "--virtual-time-budget=3000", f"--window-size={size[0]},{size[1]}",
                f"--screenshot={png}"]
        subprocess.run(args + [url], check=True, capture_output=True)
        return Image.open(png).copy()


def save(image: Image.Image, name: str) -> None:
    path = OUT / name
    image.save(path, optimize=True)
    print(f"{path.relative_to(ROOT)}  {image.width}x{image.height}  {path.stat().st_size // 1024} KB")


# Each logo sits centred in the same box, so the table's column lines up whatever the logo's shape.
LOGO_BOX = (120, 40)
# Fill per GitHub theme: the dark file is shown on a dark page.
LOGO_FILLS = {"dark": "#e6edf3", "light": "#1f2328"}


def logo_svg(drawable: str, fill: str) -> str:
    vw = float(re.search(r'android:viewportWidth="([\d.]+)"', drawable).group(1))
    vh = float(re.search(r'android:viewportHeight="([\d.]+)"', drawable).group(1))
    bw, bh = LOGO_BOX
    scale = min(bw / vw, bh / vh)
    dx, dy = (bw - vw * scale) / 2, (bh - vh * scale) / 2
    paths = []
    for block in re.findall(r"<path(.*?)/>", drawable, re.S):
        data = re.search(r'android:pathData="([^"]+)"', block).group(1)
        rule = "evenodd" if 'android:fillType="evenOdd"' in block else "nonzero"
        paths.append(f'<path fill-rule="{rule}" d="{data}"/>')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {bw} {bh}" width="{bw}" height="{bh}">'
            f'<g fill="{fill}" transform="translate({dx:.2f} {dy:.2f}) scale({scale:.4f})">{"".join(paths)}</g></svg>')


def render_logos() -> None:
    out = OUT / "logos"
    out.mkdir(exist_ok=True)
    for drawable in sorted(DRAWABLES.glob("menu_logo_*.xml")):
        tag = drawable.stem.removeprefix("menu_logo_")
        if tag == "android":
            continue
        xml = drawable.read_text()
        for theme, fill in LOGO_FILLS.items():
            (out / f"{tag}-{theme}.svg").write_text(logo_svg(xml, fill))
    print(f"{out.relative_to(ROOT)}  {len(list(out.glob('*.svg')))} files")


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    save(shoot("hero.html", (1280, 600)).convert("RGB"), "hero.png")
    render_logos()


if __name__ == "__main__":
    main()
