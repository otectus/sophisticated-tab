"""
Generates the two 18x18 tab icons this mod ships:

  assets/sophisticatedtab/textures/gui/settings.png    - gear glyph for SettingsTab
  assets/sophisticatedtab/textures/gui/blank_icon.png  - fully transparent, for BackpackTab

Why 18x18 exactly: LegendaryTabs' TabBase.render blits getIconTexture() with the
source dimensions hard-coded to 18x18. Any other size makes GuiGraphics.blit
compute UVs against the wrong sheet and smear the whole image across the icon
slot -- that is what the 64x64 button sheet looked like during 0.8.0 development.

BackpackTab draws a live ItemStack, so it has no static icon; it returns the
transparent PNG to turn LegendaryTabs' unconditional icon blit into a no-op
while still letting TabBase.render own the button chrome.

Style notes: LegendaryTabs' own icons seat their glyph at a 2px inset inside the
18x18 sheet, shade directionally (light rims up-left, dark rims down-right)
rather than using a flat outline, and carry a 1px drop shadow in (137, 137, 137)
offset down-right. This reproduces all three so the gear does not read as a
foreign asset in the row.

Run from the repo root:  python .tools/generate_tab_icons.py
"""
import os

from PIL import Image

OUT_DIR = os.path.join("src", "main", "resources", "assets", "sophisticatedtab", "textures", "gui")

SHEET = 18
INSET = 2   # LegendaryTabs' glyph inset within the 18x18 sheet

# Hand-authored 14x14 cog: 8 teeth (2 per side), 10x10 rounded body, 4x4 hub
# hole. Drawn by hand rather than generated from circles and angles because
# procedural teeth alias into an unreadable blob at this size.
GEAR = [
    "....XX..XX....",
    "....XX..XX....",
    "...XXXXXXXX...",
    "..XXXXXXXXXX..",
    "XXXXXXXXXXXXXX",
    "XXXXXX..XXXXXX",
    "..XXX....XXX..",
    "..XXX....XXX..",
    "XXXXXX..XXXXXX",
    "XXXXXXXXXXXXXX",
    "..XXXXXXXXXX..",
    "...XXXXXXXX...",
    "....XX..XX....",
    "....XX..XX....",
]

OUTLINE = (43, 44, 50, 255)     # rim facing down-right (in shadow)
HILIGHT = (206, 209, 219, 255)  # rim facing up-left (lit)
BODY = (138, 141, 150, 255)
SHADE = (91, 93, 101, 255)
LT_SHADOW = (137, 137, 137, 255)  # the drop-shadow colour LegendaryTabs uses


def build_gear():
    mask = [[False] * SHEET for _ in range(SHEET)]
    for y, row in enumerate(GEAR):
        for x, ch in enumerate(row):
            if ch == "X":
                mask[y + INSET][x + INSET] = True

    img = Image.new("RGBA", (SHEET, SHEET), (255, 255, 255, 0))
    px = img.load()

    # Drop shadow first, so the glyph paints over it.
    for y in range(SHEET):
        for x in range(SHEET):
            if mask[y][x] and x + 1 < SHEET and y + 1 < SHEET and not mask[y + 1][x + 1]:
                px[x + 1, y + 1] = LT_SHADOW

    def off(x, y):
        """True when (x, y) falls outside the glyph silhouette (or off-sheet)."""
        return not (0 <= x < SHEET and 0 <= y < SHEET) or not mask[y][x]

    centre = INSET + (len(GEAR) - 1) / 2
    for y in range(SHEET):
        for x in range(SHEET):
            if not mask[y][x]:
                continue
            if off(x + 1, y) or off(x, y + 1):
                px[x, y] = OUTLINE
            elif off(x - 1, y) or off(x, y - 1):
                px[x, y] = HILIGHT
            else:
                px[x, y] = BODY if (x - centre) + (y - centre) < 1.0 else SHADE
    return img


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    build_gear().save(os.path.join(OUT_DIR, "settings.png"))
    Image.new("RGBA", (SHEET, SHEET), (255, 255, 255, 0)).save(
        os.path.join(OUT_DIR, "blank_icon.png"))
    print(f"wrote settings.png and blank_icon.png to {OUT_DIR}")


if __name__ == "__main__":
    main()
