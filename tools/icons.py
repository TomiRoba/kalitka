"""Draws the launcher icon in the colours of every theme.

    python tools/icons.py          writes the Android resources for DESIGN
    python tools/icons.py sheet F  writes an HTML sheet with all designs to F
"""
import re, sys
from pathlib import Path

DESIGN = "picket"
ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"

# Colours come from the app itself, so the icon cannot drift away from the theme.
NAMES = "ground raised line cream muted sage ink moss gold clay d0 d1 d2 d3 d4".split()
source = (ROOT / "app/src/main/java/io/github/tomiroba/kalitka/ui/Palette.kt").read_text(encoding="utf-8")
THEMES = {
    m[1]: dict(zip(NAMES, ["#" + c for c in re.findall(r"0xFF([0-9A-F]{6})", m[2])]), sky="#F5F2E8")
    for m in re.finditer(r"ThemeId\.(\w+) -> Colors\((.*?)\n    \)", source, re.S)
}

def arch(x0, x1, top, bottom):
    r = (x1 - x0) / 2
    return f"M{x0},{bottom}V{top + r}A{r},{r} 0,0 1,{x1} {top + r}V{bottom}Z"

def circle(x, y, r):
    return f"M{x - r},{y}A{r},{r} 0,1 0,{x + r} {y}A{r},{r} 0,1 0,{x - r} {y}Z"

# Canvas 108x108, visible 72x72 in the middle. Each design: background, then (path, colour) from back to front.
DESIGNS = {
    "gate": ("ground", [
        (arch(35, 73, 30, 80), "d1"), ("M35,50H73V80H35Z", "d2"), ("M35,60H73V80H35Z", "d3"), ("M35,70H73V80H35Z", "d4"),
        (circle(62, 60, 5), "sky"), ("M35,44L52,50V86L35,80Z", "sage"), (circle(47.5, 67, 1.9), "ground"),
    ]),
    "light": ("ground", [
        (arch(34, 74, 28, 76), "moss"), ("M64,30.7A20,20 0,0 1,74 48V76H64Z", "gold"), ("M64,76H74L90,90H70Z", "gold"),
        (circle(58, 56, 2.2), "sage"),
    ]),
    "picket": ("moss", [
        ("M31,47H77V53H31Z", "sage"), ("M31,66H77V72H31Z", "sage"),
        *[(f"M{x},{t + 5}L{x + 4.5},{t}L{x + 9},{t + 5}V80H{x}Z", "sky") for x, t in ((32, 38), (43.7, 31), (55.3, 31), (67, 38))],
    ]),
    "letter": ("ground", [
        ("M36,30H45V78H36Z", "sage"), ("M48,54L66,30H77L59,54Z", "gold"), ("M48,54H59L77,78H66Z", "cream"),
    ]),
    "arches": ("d0", [
        (arch(30, 78, 28, 80), "d1"), (arch(36, 72, 36, 80), "d2"), (arch(42, 66, 44, 80), "d3"), (arch(48, 60, 52, 80), "d4"),
    ]),
    "keyhole": ("sage", [
        (circle(54, 45, 14), "ink"), ("M47.5,52H60.5L66,82H42Z", "ink"), (circle(54, 45, 5.5), "gold"),
    ]),
}

def svg(design, theme, size, radius=16):
    c = THEMES[theme]
    background, shapes = DESIGNS[design]
    paths = "".join(f'<path d="{d}" fill="{c[k]}"/>' for d, k in shapes)
    return (f'<svg width="{size}" height="{size}" viewBox="18 18 72 72" style="border-radius:{radius * size / 72:.0f}px">'
            f'<path d="M0,0H108V108H0Z" fill="{c[background]}"/>{paths}</svg>')

def vector(shapes):
    head = ('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" '
            'android:viewportWidth="108" android:viewportHeight="108">\n')
    return head + "".join(f'    <path android:fillColor="{k}" android:pathData="{d}" />\n' for d, k in shapes) + "</vector>\n"

def write(path, text):
    path.write_text(text, encoding="utf-8", newline="\n")

def main():
    background, shapes = DESIGNS[DESIGN]
    # Android tints this one itself when themed icons are on.
    write(RES / "drawable/ic_gate_mono.xml", vector([(d, "#FFF") for d, k in shapes if k != background]))
    for theme, c in THEMES.items():
        suffix = "" if theme == "FOREST" else "_" + theme.lower()
        write(RES / f"drawable/ic_gate{suffix}.xml", vector([(d, c[k]) for d, k in shapes]))
        write(RES / f"drawable/ic_gate_back{suffix}.xml", vector([("M0,0H108V108H0Z", c[background])]))
        write(RES / f"mipmap-anydpi/ic_launcher{suffix}.xml", f'''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_gate_back{suffix}" />
    <foreground android:drawable="@drawable/ic_gate{suffix}" />
    <monochrome android:drawable="@drawable/ic_gate_mono" />
</adaptive-icon>
''')

if __name__ == "__main__":
    if sys.argv[1:2] == ["sheet"]:
        rows = "".join("<div>" + "".join(svg(d, t, 150) for t in THEMES) + "</div>" for d in DESIGNS)
        write(Path(sys.argv[2]), f"<style>body{{margin:12px;background:#777}}svg{{margin:5px}}</style>{rows}")
    else:
        main()
