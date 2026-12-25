package dev.otectus.sophisticatedtab.client.gui.theme;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Immutable, resource-pack-driven GUI theme: named nine-slice and glyph sprites
 * plus semantic text colors and shadow flags.
 */
public final class GuiTheme {

    public static final ResourceLocation DEFAULT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sophisticatedtab", "textures/gui/settings_screen.png");

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("context_panel", "panel"),
            Map.entry("section_header", "well"),
            Map.entry("row_hover", "row"),
            Map.entry("row_muted", "row"),
            Map.entry("row_muted_hover", "row_hover"),
            Map.entry("toggle_visible_hover", "toggle_visible"),
            Map.entry("toggle_hidden_hover", "toggle_hidden"),
            Map.entry("toggle_disabled", "toggle_hidden"),
            Map.entry("scroller_hover", "scroller"),
            Map.entry("scroller_disabled", "scroller")
    );

    public record Sprite(
            ResourceLocation texture,
            int textureWidth,
            int textureHeight,
            int u,
            int v,
            int width,
            int height,
            int borderLeft,
            int borderTop,
            int borderRight,
            int borderBottom,
            boolean tile
    ) {}

    private static final GuiTheme DEFAULT = buildDefaultTheme();
    private static volatile GuiTheme current = DEFAULT;

    private final Map<String, Sprite> sprites;
    private final Map<String, Integer> colors;
    private final boolean titleShadow;
    private final boolean rowTextShadow;

    GuiTheme(Map<String, Sprite> sprites, Map<String, Integer> colors, boolean titleShadow, boolean rowTextShadow) {
        this.sprites = Map.copyOf(sprites);
        this.colors = Map.copyOf(colors);
        this.titleShadow = titleShadow;
        this.rowTextShadow = rowTextShadow;
    }

    public static GuiTheme defaultTheme() {
        return DEFAULT;
    }

    public static GuiTheme get() {
        return current;
    }

    static void set(GuiTheme theme) {
        current = theme == null ? DEFAULT : theme;
    }

    public boolean titleShadow() {
        return titleShadow;
    }

    public boolean rowTextShadow() {
        return rowTextShadow;
    }

    public int color(ThemeColor key) {
        Integer value = colors.get(key.key());
        return value != null ? value : key.fallback();
    }

    public Sprite sprite(String name) {
        String key = resolve(sprites::containsKey, name);
        return key == null ? null : sprites.get(key);
    }

    public static String resolve(Predicate<String> defined, String name) {
        String key = name;
        for (int depth = 0; depth < 6 && key != null; depth++) {
            if (defined.test(key)) {
                return key;
            }
            key = ALIASES.get(key);
        }
        return null;
    }

    public boolean has(String name) {
        return sprite(name) != null;
    }

    public Map<String, Sprite> sprites() {
        return sprites;
    }

    public Map<String, Integer> colors() {
        return colors;
    }

    public boolean draw(GuiGraphics g, String name, int x, int y, int w, int h) {
        Sprite s = sprite(name);
        if (s == null || w <= 0 || h <= 0) {
            return false;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        int bl = s.borderLeft();
        int br = s.borderRight();
        int bt = s.borderTop();
        int bb = s.borderBottom();
        if (bl + br > w) {
            int total = Math.max(1, bl + br);
            bl = w * bl / total;
            br = w - bl;
        }
        if (bt + bb > h) {
            int total = Math.max(1, bt + bb);
            bt = h * bt / total;
            bb = h - bt;
        }
        int srcBl = Math.min(bl, s.borderLeft());
        int srcBr = Math.min(br, s.borderRight());
        int srcBt = Math.min(bt, s.borderTop());
        int srcBb = Math.min(bb, s.borderBottom());
        int midW = w - bl - br;
        int midH = h - bt - bb;
        int srcMidW = s.width() - s.borderLeft() - s.borderRight();
        int srcMidH = s.height() - s.borderTop() - s.borderBottom();

        int[] dx = {x, x + bl, x + w - br};
        int[] dw = {bl, midW, br};
        int[] su = {s.u(), s.u() + s.borderLeft(), s.u() + s.width() - srcBr};
        int[] sw = {srcBl, srcMidW, srcBr};
        int[] dy = {y, y + bt, y + h - bb};
        int[] dh = {bt, midH, bb};
        int[] sv = {s.v(), s.v() + s.borderTop(), s.v() + s.height() - srcBb};
        int[] sh = {srcBt, srcMidH, srcBb};

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                if (dw[col] <= 0 || dh[row] <= 0 || sw[col] <= 0 || sh[row] <= 0) {
                    continue;
                }
                boolean stretchX = col == 1;
                boolean stretchY = row == 1;
                if (s.tile() && (stretchX || stretchY)) {
                    drawTiledRect(g, s.texture(), dx[col], dy[row], dw[col], dh[row],
                            su[col], sv[row], sw[col], sh[row], s.textureWidth(), s.textureHeight());
                } else {
                    g.blit(s.texture(), dx[col], dy[row], dw[col], dh[row],
                            (float) su[col], (float) sv[row], sw[col], sh[row], s.textureWidth(), s.textureHeight());
                }
            }
        }
        return true;
    }

    private static void drawTiledRect(
            GuiGraphics g,
            ResourceLocation texture,
            int destX,
            int destY,
            int destW,
            int destH,
            int u,
            int v,
            int tileW,
            int tileH,
            int texW,
            int texH) {
        for (int ox = 0; ox < destW; ox += tileW) {
            int cw = Math.min(tileW, destW - ox);
            for (int oy = 0; oy < destH; oy += tileH) {
                int ch = Math.min(tileH, destH - oy);
                g.blit(texture, destX + ox, destY + oy, cw, ch,
                        (float) u, (float) v, cw, ch, texW, texH);
            }
        }
    }

    public boolean drawNatural(GuiGraphics g, String name, int x, int y) {
        Sprite s = sprite(name);
        if (s == null) {
            return false;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(s.texture(), x, y, s.width(), s.height(),
                (float) s.u(), (float) s.v(), s.width(), s.height(), s.textureWidth(), s.textureHeight());
        return true;
    }

    private static GuiTheme buildDefaultTheme() {
        Map<String, Sprite> s = new LinkedHashMap<>();
        putNine(s, "panel", 0, 0, 32, 32, 8);
        putNine(s, "context_panel", 36, 0, 24, 24, 6);
        putNine(s, "well", 64, 0, 24, 24, 2);
        putNine(s, "slot", 92, 0, 18, 18, 1);
        putNine(s, "section_header", 0, 36, 32, 16, 3, 2, 3, 2);
        putNine(s, "row", 36, 36, 32, 18, 2);
        putNine(s, "row_hover", 72, 36, 32, 18, 2);
        putNine(s, "row_muted", 108, 36, 32, 18, 2);
        putNine(s, "row_muted_hover", 144, 36, 32, 18, 2);
        putNine(s, "toggle_visible", 0, 58, 24, 14, 3);
        putNine(s, "toggle_visible_hover", 28, 58, 24, 14, 3);
        putNine(s, "toggle_hidden", 56, 58, 24, 14, 3);
        putNine(s, "toggle_hidden_hover", 84, 58, 24, 14, 3);
        putNine(s, "toggle_disabled", 112, 58, 24, 14, 3);
        putNine(s, "scroll_track", 0, 76, 14, 18, 1);
        putNine(s, "scroller", 18, 76, 12, 15, 0);
        putNine(s, "scroller_hover", 34, 76, 12, 15, 0);
        putNine(s, "scroller_disabled", 50, 76, 12, 15, 0);
        putNine(s, "eye_visible", 66, 76, 9, 9, 0);
        putNine(s, "eye_hidden", 78, 76, 9, 9, 0);

        Map<String, Integer> c = new LinkedHashMap<>();
        for (ThemeColor color : ThemeColor.values()) {
            c.put(color.key(), color.fallback());
        }
        return new GuiTheme(s, c, false, true);
    }

    private static void putNine(Map<String, Sprite> map, String key, int u, int v, int w, int h, int b) {
        putNine(map, key, u, v, w, h, b, b, b, b);
    }

    private static void putNine(Map<String, Sprite> map, String key, int u, int v, int w, int h,
                                int bl, int bt, int br, int bb) {
        map.put(key, new Sprite(DEFAULT_TEXTURE, 256, 256, u, v, w, h, bl, bt, br, bb, false));
    }
}
