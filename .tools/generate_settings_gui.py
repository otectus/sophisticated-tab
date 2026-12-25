"""
Generates the 256x256 Settings GUI texture atlas and theme JSON for Sophisticated Tab:

  1. Default Vanilla style -> src/main/resources & _1.21.1/src/main/resources:
       - assets/sophisticatedtab/textures/gui/settings_screen.png
       - assets/sophisticatedtab/gui/theme.json
  2. Optional Stoneborn style (for Runecraft Textures) via --stoneborn-dir <dir>:
       - <dir>/assets/sophisticatedtab/textures/gui/settings_screen.png
       - <dir>/assets/sophisticatedtab/gui/theme.json

All sprites live at identical fixed UV coordinates on the 256x256 sheet so any
resource pack can reskin the UI either by replacing settings_screen.png alone or
by layering a custom gui/theme.json for text colors and shadows.

Run from the repo root:
  python3 .tools/generate_settings_gui.py
"""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path

from PIL import Image


def rgba(hex_color: str, alpha: int = 255) -> tuple[int, int, int, int]:
    h = hex_color.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), alpha)


TRANSPARENT = (0, 0, 0, 0)

SPRITES_SPEC = {
    "panel": {"uv": [0, 0, 32, 32], "border": 8},
    "context_panel": {"uv": [36, 0, 24, 24], "border": 6},
    "well": {"uv": [64, 0, 24, 24], "border": 2},
    "slot": {"uv": [92, 0, 18, 18], "border": 1},
    "section_header": {"uv": [0, 36, 32, 16], "border": [3, 2, 3, 2]},
    "row": {"uv": [36, 36, 32, 18], "border": 2},
    "row_hover": {"uv": [72, 36, 32, 18], "border": 2},
    "row_muted": {"uv": [108, 36, 32, 18], "border": 2},
    "row_muted_hover": {"uv": [144, 36, 32, 18], "border": 2},
    "toggle_visible": {"uv": [0, 58, 24, 14], "border": 3},
    "toggle_visible_hover": {"uv": [28, 58, 24, 14], "border": 3},
    "toggle_hidden": {"uv": [56, 58, 24, 14], "border": 3},
    "toggle_hidden_hover": {"uv": [84, 58, 24, 14], "border": 3},
    "toggle_disabled": {"uv": [112, 58, 24, 14], "border": 3},
    "scroll_track": {"uv": [0, 76, 14, 18], "border": 1},
    "scroller": {"uv": [18, 76, 12, 15], "border": 0},
    "scroller_hover": {"uv": [34, 76, 12, 15], "border": 0},
    "scroller_disabled": {"uv": [50, 76, 12, 15], "border": 0},
    "eye_visible": {"uv": [66, 76, 9, 9], "border": 0},
    "eye_hidden": {"uv": [78, 76, 9, 9], "border": 0},
}

VANILLA_COLORS = {
    "title": "#404040",
    "section_header": "#E8E8E8",
    "row_text": "#FFFFFF",
    "row_text_hidden": "#C0C0C0",
    "row_text_unknown": "#D0D0D0",
    "empty_text": "#D0D0D0",
    "toggle_visible_text": "#E6FFE4",
    "toggle_hidden_text": "#FFE4E4",
    "badge_muted_text": "#FFD866",
    "uuid_text": "#CCCCCC",
}

# All Stoneborn text colors maintain max(R, G, B) >= 172 (0xAC) so
# Runecraft Textures' global stoneborn_mca_text.glsl (peak <= 170) preserves them.
STONEBORN_COLORS = {
    "title": "#F2D27A",
    "section_header": "#E0B230",
    "row_text": "#EAE2D0",
    "row_text_hidden": "#ACA28E",
    "row_text_unknown": "#B8AC94",
    "empty_text": "#B8AC94",
    "toggle_visible_text": "#C9E8B0",
    "toggle_hidden_text": "#E8B0B0",
    "badge_muted_text": "#F2D27A",
    "uuid_text": "#B8AC94",
}


def fill_rect(px, x0: int, y0: int, w: int, h: int, color: tuple[int, int, int, int]) -> None:
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            px[x, y] = color


def draw_bevel_box(
    px,
    x0: int,
    y0: int,
    w: int,
    h: int,
    fill: tuple[int, int, int, int],
    tl: tuple[int, int, int, int],
    br: tuple[int, int, int, int],
    corner_tl: tuple[int, int, int, int] | None = None,
    corner_br: tuple[int, int, int, int] | None = None,
) -> None:
    fill_rect(px, x0, y0, w, h, fill)
    for x in range(x0, x0 + w - 1):
        px[x, y0] = tl
    for y in range(y0 + 1, y0 + h - 1):
        px[x0, y] = tl
    for x in range(x0 + 1, x0 + w):
        px[x, y0 + h - 1] = br
    for y in range(y0 + 1, y0 + h - 1):
        px[x0 + w - 1, y] = br
    if corner_tl is not None:
        px[x0 + w - 1, y0] = corner_tl
        px[x0, y0 + h - 1] = corner_tl
    if corner_br is not None:
        px[x0 + w - 1, y0 + h - 1] = corner_br


def draw_notched_panel(
    px,
    x0: int,
    y0: int,
    w: int,
    h: int,
    body: tuple[int, int, int, int],
    outline: tuple[int, int, int, int],
    hi: tuple[int, int, int, int],
    sh: tuple[int, int, int, int],
    bevel_px: int = 2,
) -> None:
    """Draws a classic Minecraft container slab with 2px chamfered corners."""
    fill_rect(px, x0, y0, w, h, body)

    # Outer 1px black border, notched 2px at corners like vanilla demo_background.png
    for x in range(x0 + 2, x0 + w - 2):
        px[x, y0] = outline
        px[x, y0 + h - 1] = outline
    for y in range(y0 + 2, y0 + h - 2):
        px[x0, y] = outline
        px[x0 + w - 1, y] = outline

    # Corner outer transparent & chamfer diagonal pixels
    corners_transparent = [
        (x0, y0), (x0 + 1, y0), (x0, y0 + 1),
        (x0 + w - 1, y0), (x0 + w - 2, y0), (x0 + w - 1, y0 + 1),
        (x0, y0 + h - 1), (x0 + 1, y0 + h - 1), (x0, y0 + h - 2),
        (x0 + w - 1, y0 + h - 1), (x0 + w - 2, y0 + h - 1), (x0 + w - 1, y0 + h - 2),
    ]
    for cx, cy in corners_transparent:
        px[cx, cy] = TRANSPARENT

    # Corner diagonal outline pixels
    for cx, cy in [
        (x0 + 1, y0 + 1),
        (x0 + w - 2, y0 + 1),
        (x0 + 1, y0 + h - 2),
        (x0 + w - 2, y0 + h - 2),
    ]:
        px[cx, cy] = outline

    # Inner bevels (2px default on panels, 1px or 2px on context popups)
    for b in range(1, bevel_px + 1):
        # Top highlight and left highlight
        for x in range(x0 + 2, x0 + w - 1 - b):
            px[x, y0 + b] = hi
        for y in range(y0 + 2, y0 + h - 1 - b):
            px[x0 + b, y] = hi
        # Bottom shadow and right shadow
        for x in range(x0 + 1 + b, x0 + w - 2):
            px[x, y0 + h - 1 - b] = sh
        for y in range(y0 + 1 + b, y0 + h - 2):
            px[x0 + w - 1 - b, y] = sh

    # Clean corner bevel transitions
    px[x0 + 1 + bevel_px, y0 + 1 + bevel_px] = hi
    if bevel_px >= 2:
        px[x0 + w - 2, y0 + 1] = outline
        px[x0 + 1, y0 + h - 2] = outline
        # Top-right transition pixel
        px[x0 + w - 3, y0 + 2] = body
        # Bottom-left transition pixel
        px[x0 + 2, y0 + h - 3] = body


def draw_stoneborn_corner_filigree(px, x0: int, y0: int, w: int, h: int, compact: bool = False) -> None:
    """Adds Stoneborn gold corner brackets cleanly inside the sprite's 9-slice border."""
    gold_hi = rgba("#E0B230")
    gold_mid = rgba("#BD862B")
    gold_dark = rgba("#8C6420")

    if compact:
        # Fits cleanly within border=6 (pixels 0..5) on 24x24 context_panel.
        tl_pts = [
            (2, 2, gold_hi), (3, 2, gold_hi), (4, 2, gold_mid), (5, 2, gold_dark),
            (2, 3, gold_hi), (3, 3, gold_dark),
            (2, 4, gold_mid),
            (2, 5, gold_dark),
        ]
    else:
        # Fits cleanly within border=8 (pixels 0..7) on 32x32 panel.
        tl_pts = [
            (3, 3, gold_hi), (4, 3, gold_hi), (5, 3, gold_hi), (6, 3, gold_mid), (7, 3, gold_dark),
            (3, 4, gold_hi), (4, 4, gold_dark),
            (3, 5, gold_hi),
            (3, 6, gold_mid),
            (3, 7, gold_dark),
        ]
    for dx, dy, col in tl_pts:
        px[x0 + dx, y0 + dy] = col
        px[x0 + w - 1 - dx, y0 + dy] = col
        px[x0 + dx, y0 + h - 1 - dy] = col
        px[x0 + w - 1 - dx, y0 + h - 1 - dy] = col


def draw_vanilla_scroller(
    px,
    x0: int,
    y0: int,
    hi: tuple[int, int, int, int],
    body: tuple[int, int, int, int],
    groove: tuple[int, int, int, int],
    sh: tuple[int, int, int, int],
    edge_tr: tuple[int, int, int, int],
) -> None:
    """Exact 12x15 vanilla stonecutter scroller thumb layout."""
    fill_rect(px, x0, y0, 12, 15, body)
    for x in range(11):
        px[x0 + x, y0] = hi
    for y in range(14):
        px[x0, y0 + y] = hi
    px[x0 + 11, y0] = edge_tr
    px[x0, y0 + 14] = edge_tr
    for x in range(1, 12):
        px[x0 + x, y0 + 14] = sh
    for y in range(1, 14):
        px[x0 + 11, y0 + y] = sh
    for gy in (2, 4, 6, 8, 10, 12):
        for gx in range(2, 10):
            px[x0 + gx, y0 + gy] = groove


def draw_stoneborn_scroller(
    px,
    x0: int,
    y0: int,
    bevel_light: tuple[int, int, int, int],
    body: tuple[int, int, int, int],
    bevel_dark: tuple[int, int, int, int],
    edge_dark: tuple[int, int, int, int],
    c1: tuple[int, int, int, int],
    c2: tuple[int, int, int, int],
    c3: tuple[int, int, int, int],
) -> None:
    """Exact 12x15 Stoneborn stonecutter scroller with double rune chevrons."""
    fill_rect(px, x0, y0, 12, 15, body)
    for x in range(11):
        px[x0 + x, y0] = bevel_light
    for y in range(14):
        px[x0, y0 + y] = bevel_light
    px[x0 + 11, y0] = bevel_dark
    px[x0, y0 + 14] = bevel_dark
    for x in range(1, 12):
        px[x0 + x, y0 + 14] = edge_dark
    for y in range(1, 14):
        px[x0 + 11, y0 + y] = edge_dark

    # Upper & lower chevron diamonds matching Stoneborn stonecutter.png (176,0)
    pattern = [
        (5, 2, c1), (6, 2, c2),
        (4, 3, c1), (7, 3, c2),
        (2, 4, c1), (3, 4, c1), (5, 4, c1), (6, 4, c3), (8, 4, c3), (9, 4, c3),
        (5, 6, c1), (6, 6, c2),
        (2, 7, c1), (3, 7, c1), (4, 7, c1), (7, 7, c3), (8, 7, c3), (9, 7, c3),
        (5, 8, c1), (6, 8, c3),
        (2, 10, c1), (3, 10, c1), (5, 10, c1), (6, 10, c3), (8, 10, c3), (9, 10, c3),
        (4, 11, c1), (7, 11, c2),
        (5, 12, c1), (6, 12, c2),
    ]
    for dx, dy, col in pattern:
        px[x0 + dx, y0 + dy] = col


def draw_eye_icon(
    px,
    x0: int,
    y0: int,
    visible: bool,
    rim: tuple[int, int, int, int],
    sclera: tuple[int, int, int, int],
    pupil: tuple[int, int, int, int],
    glint: tuple[int, int, int, int],
    shadow: tuple[int, int, int, int],
    slash: tuple[int, int, int, int],
) -> None:
    if visible:
        art = [
            ".........",
            "..RRRRR..",
            ".RSSSSSR.",
            "RSSPPPRSR",
            "RSSPGPRSR",
            "RSSPPPRSR",
            ".RSSSSSR.",
            "..RRRRR..",
            ".........",
        ]
    else:
        art = [
            "......./.",
            "..RRRR/R.",
            ".RSSS/SR.",
            "RSSP/PRSR",
            "RSS/PPRSR",
            "RS/PPPRSR",
            "./SSSSSR.",
            "./RRRRR..",
            "/........",
        ]

    palette = {
        "R": rim,
        "S": sclera,
        "P": pupil,
        "G": glint,
        "/": slash,
    }
    # 1px drop shadow first
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            if ch != "." and dx + 1 < 9 and dy + 1 < 9 and art[dy + 1][dx + 1] == ".":
                px[x0 + dx + 1, y0 + dy + 1] = shadow
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            if ch in palette:
                px[x0 + dx, y0 + dy] = palette[ch]


def build_vanilla_atlas() -> Image.Image:
    img = Image.new("RGBA", (256, 256), TRANSPARENT)
    px = img.load()

    # Main vanilla panel & floating context popup
    draw_notched_panel(px, 0, 0, 32, 32, rgba("#C6C6C6"), rgba("#000000"), rgba("#FFFFFF"), rgba("#555555"), bevel_px=2)
    draw_notched_panel(px, 36, 0, 24, 24, rgba("#C6C6C6"), rgba("#000000"), rgba("#FFFFFF"), rgba("#555555"), bevel_px=2)

    # Recessed container list well & standard 18x18 vanilla item slot
    draw_bevel_box(px, 64, 0, 24, 24, rgba("#585858"), rgba("#373737"), rgba("#FFFFFF"), rgba("#8B8B8B"))
    for x in range(65, 87):
        px[x, 1] = rgba("#474747")
    for y in range(1, 23):
        px[65, y] = rgba("#474747")
    draw_bevel_box(px, 92, 0, 18, 18, rgba("#8B8B8B"), rgba("#373737"), rgba("#FFFFFF"), rgba("#8B8B8B"))

    # Section header bar (32x16)
    draw_bevel_box(px, 0, 36, 32, 16, rgba("#444444"), rgba("#5D5D5D"), rgba("#2E2E2E"), rgba("#444444"))

    # Row plates (32x18)
    draw_bevel_box(px, 36, 36, 32, 18, rgba("#8B8B8B"), rgba("#B8B8B8"), rgba("#555555"), rgba("#8B8B8B"))
    draw_bevel_box(px, 72, 36, 32, 18, rgba("#9CA4BE"), rgba("#DCE1F5"), rgba("#58607A"), rgba("#9CA4BE"))
    draw_bevel_box(px, 108, 36, 32, 18, rgba("#666666"), rgba("#7A7A7A"), rgba("#454545"), rgba("#666666"))
    draw_bevel_box(px, 144, 36, 32, 18, rgba("#7B8296"), rgba("#9AA1B8"), rgba("#4C5162"), rgba("#7B8296"))

    # Toggle pills (24x14)
    draw_bevel_box(px, 0, 58, 24, 14, rgba("#396C35"), rgba("#5EA358"), rgba("#1F3F1D"), rgba("#396C35"))
    draw_bevel_box(px, 28, 58, 24, 14, rgba("#488643"), rgba("#78C471"), rgba("#244921"), rgba("#488643"))
    draw_bevel_box(px, 56, 58, 24, 14, rgba("#743636"), rgba("#AC5A5A"), rgba("#421C1C"), rgba("#743636"))
    draw_bevel_box(px, 84, 58, 24, 14, rgba("#8F4545"), rgba("#C97171"), rgba("#4E2222"), rgba("#8F4545"))
    draw_bevel_box(px, 112, 58, 24, 14, rgba("#505050"), rgba("#6A6A6A"), rgba("#323232"), rgba("#505050"))

    # Scroll track (14x18) & 12x15 vanilla scroller thumbs
    draw_bevel_box(px, 0, 76, 14, 18, rgba("#444444"), rgba("#373737"), rgba("#FFFFFF"), rgba("#8B8B8B"))
    draw_vanilla_scroller(px, 18, 76, rgba("#FFFFFF"), rgba("#C6C6C6"), rgba("#8B8B8B"), rgba("#555555"), rgba("#8B8B8B"))
    draw_vanilla_scroller(px, 34, 76, rgba("#FFFFFF"), rgba("#D6DCF0"), rgba("#9299B0"), rgba("#565D73"), rgba("#9299B0"))
    draw_vanilla_scroller(px, 50, 76, rgba("#FFFFFF"), rgba("#8B8B8B"), rgba("#555555"), rgba("#555555"), rgba("#8B8B8B"))

    # 9x9 Eye icons
    draw_eye_icon(
        px, 66, 76, True,
        rim=rgba("#D5FAD2"), sclera=rgba("#F5FFF4"), pupil=rgba("#2D6B2A"),
        glint=rgba("#FFFFFF"), shadow=rgba("#1B3B19"), slash=rgba("#F5D0D0"),
    )
    draw_eye_icon(
        px, 78, 76, False,
        rim=rgba("#E5C4C4"), sclera=rgba("#F5E2E2"), pupil=rgba("#703030"),
        glint=rgba("#FFFFFF"), shadow=rgba("#3B1919"), slash=rgba("#FFD0D0"),
    )
    return img


def build_stoneborn_atlas() -> Image.Image:
    img = Image.new("RGBA", (256, 256), TRANSPARENT)
    px = img.load()

    # Main Stoneborn chiseled stone panel & context popup with gold corner filigree
    draw_notched_panel(px, 0, 0, 32, 32, rgba("#4F473C"), rgba("#000000"), rgba("#675D4E"), rgba("#221E19"), bevel_px=2)
    draw_stoneborn_corner_filigree(px, 0, 0, 32, 32, compact=False)
    draw_notched_panel(px, 36, 0, 24, 24, rgba("#37322A"), rgba("#000000"), rgba("#675D4E"), rgba("#151310"), bevel_px=1)
    draw_stoneborn_corner_filigree(px, 36, 0, 24, 24, compact=True)

    # Recessed dark slate well & Stoneborn 18x18 item slot
    draw_bevel_box(px, 64, 0, 24, 24, rgba("#151310"), rgba("#0C0B09"), rgba("#675D4E"), rgba("#37322A"))
    for x in range(65, 87):
        px[x, 1] = rgba("#0C0B09")
    for y in range(1, 23):
        px[65, y] = rgba("#0C0B09")
    draw_bevel_box(px, 92, 0, 18, 18, rgba("#2B2620"), rgba("#0C0B09"), rgba("#675D4E"), rgba("#37322A"))

    # Section header bar (32x16) with brass underline
    draw_bevel_box(px, 0, 36, 32, 16, rgba("#25201A"), rgba("#4F473C"), rgba("#8C6420"), rgba("#37322A"))

    # Stoneborn chiseled slate row plates (32x18)
    draw_bevel_box(px, 36, 36, 32, 18, rgba("#37322A"), rgba("#5B5244"), rgba("#151310"), rgba("#221E19"))
    draw_bevel_box(px, 72, 36, 32, 18, rgba("#463E33"), rgba("#D4A74A"), rgba("#8C6420"), rgba("#BD862B"))
    draw_bevel_box(px, 108, 36, 32, 18, rgba("#24201B"), rgba("#3B352C"), rgba("#100E0C"), rgba("#1B1815"))
    draw_bevel_box(px, 144, 36, 32, 18, rgba("#342E26"), rgba("#BD862B"), rgba("#6B4D19"), rgba("#8C6420"))

    # Stoneborn rune toggle pills (24x14)
    draw_bevel_box(px, 0, 58, 24, 14, rgba("#283C26"), rgba("#527A4D"), rgba("#142013"), rgba("#223220"))
    draw_bevel_box(px, 28, 58, 24, 14, rgba("#344F31"), rgba("#D4A74A"), rgba("#8C6420"), rgba("#BD862B"))
    draw_bevel_box(px, 56, 58, 24, 14, rgba("#3F2525"), rgba("#7A4949"), rgba("#1E1010"), rgba("#331D1D"))
    draw_bevel_box(px, 84, 58, 24, 14, rgba("#533131"), rgba("#D4A74A"), rgba("#8C6420"), rgba("#BD862B"))
    draw_bevel_box(px, 112, 58, 24, 14, rgba("#27231E"), rgba("#4F473C"), rgba("#110F0D"), rgba("#221E19"))

    # Scroll track (14x18) & 12x15 Stoneborn stonecutter scroller thumbs
    draw_bevel_box(px, 0, 76, 14, 18, rgba("#151310"), rgba("#0C0B09"), rgba("#675D4E"), rgba("#37322A"))
    draw_stoneborn_scroller(
        px, 18, 76,
        bevel_light=rgba("#675D4E"), body=rgba("#4F473C"), bevel_dark=rgba("#37322A"), edge_dark=rgba("#221E19"),
        c1=rgba("#E0B230"), c2=rgba("#BD862B"), c3=rgba("#8C6420"),
    )
    draw_stoneborn_scroller(
        px, 34, 76,
        bevel_light=rgba("#D4A74A"), body=rgba("#5B5144"), bevel_dark=rgba("#4F473C"), edge_dark=rgba("#221E19"),
        c1=rgba("#F2D27A"), c2=rgba("#E0B230"), c3=rgba("#BD862B"),
    )
    draw_stoneborn_scroller(
        px, 50, 76,
        bevel_light=rgba("#675D4E"), body=rgba("#37322A"), bevel_dark=rgba("#221E19"), edge_dark=rgba("#221E19"),
        c1=rgba("#151310"), c2=rgba("#0B0A08"), c3=rgba("#0B0A08"),
    )

    # 9x9 Stoneborn Rune Eye icons
    draw_eye_icon(
        px, 66, 76, True,
        rim=rgba("#C9E8B0"), sclera=rgba("#EAE2D0"), pupil=rgba("#E0B230"),
        glint=rgba("#FFF6D6"), shadow=rgba("#0C0B09"), slash=rgba("#E8B0B0"),
    )
    draw_eye_icon(
        px, 78, 76, False,
        rim=rgba("#B8AC94"), sclera=rgba("#D8CFBC"), pupil=rgba("#8C6420"),
        glint=rgba("#EAE2D0"), shadow=rgba("#0C0B09"), slash=rgba("#E8B0B0"),
    )
    return img


def build_theme_json(colors: dict[str, str], title_shadow: bool, row_text_shadow: bool, conditions: dict | None = None) -> dict:
    doc: dict = {}
    if conditions is not None:
        doc["conditions"] = conditions
    doc["texture"] = "sophisticatedtab:textures/gui/settings_screen.png"
    doc["texture_size"] = [256, 256]
    doc["sprites"] = SPRITES_SPEC
    doc["colors"] = colors
    doc["title_shadow"] = title_shadow
    doc["row_text_shadow"] = row_text_shadow
    return doc


def write_pack_assets(root: Path, atlas: Image.Image, theme: dict) -> None:
    tex_path = root / "assets" / "sophisticatedtab" / "textures" / "gui" / "settings_screen.png"
    theme_path = root / "assets" / "sophisticatedtab" / "gui" / "theme.json"
    tex_path.parent.mkdir(parents=True, exist_ok=True)
    theme_path.parent.mkdir(parents=True, exist_ok=True)
    atlas.save(tex_path)
    theme_path.write_text(json.dumps(theme, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {tex_path} and {theme_path}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate Sophisticated Tab Settings GUI assets.")
    parser.add_argument("--stoneborn-dir", type=Path, default=None,
                        help="Optional output directory for Stoneborn resource-pack assets.")
    parser.add_argument("--stoneborn-pack-condition", type=str, default=None,
                        help="Optional packId to emit under conditions.packs_enabled for Stoneborn theme.json.")
    args = parser.parse_args()

    vanilla_atlas = build_vanilla_atlas()
    vanilla_theme = build_theme_json(VANILLA_COLORS, title_shadow=False, row_text_shadow=True)

    for res_root in (Path("src/main/resources"), Path("_1.21.1/src/main/resources")):
        if res_root.parent.exists():
            write_pack_assets(res_root, vanilla_atlas, vanilla_theme)

    if args.stoneborn_dir is not None:
        stoneborn_atlas = build_stoneborn_atlas()
        cond = {"packs_enabled": [args.stoneborn_pack_condition]} if args.stoneborn_pack_condition else None
        stoneborn_theme = build_theme_json(STONEBORN_COLORS, title_shadow=True, row_text_shadow=True, conditions=cond)
        write_pack_assets(args.stoneborn_dir, stoneborn_atlas, stoneborn_theme)


if __name__ == "__main__":
    main()
