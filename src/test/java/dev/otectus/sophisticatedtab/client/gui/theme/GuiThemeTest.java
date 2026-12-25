package dev.otectus.sophisticatedtab.client.gui.theme;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GuiThemeTest {

    @Test
    void defaultThemeDefinesAllExpectedSpritesAndValidNineSlices() {
        GuiTheme def = GuiTheme.defaultTheme();
        List<String> required = List.of(
                "panel", "context_panel", "well", "slot", "section_header",
                "row", "row_hover", "row_muted", "row_muted_hover",
                "toggle_visible", "toggle_visible_hover", "toggle_hidden", "toggle_hidden_hover",
                "toggle_disabled", "scroll_track", "scroller", "scroller_hover", "scroller_disabled",
                "eye_visible", "eye_hidden");
        for (String name : required) {
            GuiTheme.Sprite sprite = def.sprite(name);
            assertNotNull(sprite, "Missing default sprite: " + name);
            assertTrue(sprite.borderLeft() + sprite.borderRight() <= sprite.width(), name);
            assertTrue(sprite.borderTop() + sprite.borderBottom() <= sprite.height(), name);
        }
        assertFalse(def.titleShadow());
        assertTrue(def.rowTextShadow());
    }

    @Test
    void bundledThemeJsonMatchesDefaultsAndParsesCleanly() throws Exception {
        try (var stream = getClass().getResourceAsStream("/assets/sophisticatedtab/gui/theme.json")) {
            assertNotNull(stream, "Missing bundled theme.json on test classpath");
            JsonObject root = JsonParser.parseReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            GuiTheme parsed = GuiThemeLoader.buildFromLayers(List.of(root), Set.of(), mod -> false);
            assertNotNull(parsed.sprite("panel"));
            assertEquals(0xFF404040, parsed.color(ThemeColor.TITLE));
        }
    }

    @Test
    void resolvesAliasChainWithoutCycle() {
        assertEquals("panel", GuiTheme.resolve(Set.of("panel")::contains, "context_panel"));
        assertEquals("row", GuiTheme.resolve(Set.of("row")::contains, "row_muted_hover"));
        assertEquals("row_hover", GuiTheme.resolve(Set.of("row", "row_hover")::contains, "row_muted_hover"));
        assertNull(GuiTheme.resolve(Set.of("panel")::contains, "scroller"));
    }

    @Test
    void appliesConditionalLayersColorFormatsAndSpriteRemoval() {
        JsonObject activeLayer = JsonParser.parseString("""
                {
                  "conditions": {
                    "packs_enabled": ["file/Runecraft Textures.zip"],
                    "mods_loaded": ["sophisticatedtab"]
                  },
                  "texture": "sophisticatedtab:textures/gui/settings_screen.png",
                  "texture_size": [256, 256],
                  "title_shadow": true,
                  "row_text_shadow": false,
                  "colors": {
                    "title": "#FFD8AA",
                    "row_text": "0xFF112233",
                    "empty_text": "80AABBCC"
                  },
                  "sprites": {
                    "eye_hidden": { "remove": true },
                    "custom": { "uv": [0, 0, 16, 16], "border": [2, 3, 4, 5], "tile": true }
                  }
                }
                """).getAsJsonObject();

        JsonObject skippedLayer = JsonParser.parseString("""
                {
                  "conditions": { "packs_enabled": ["file/OtherPack.zip"] },
                  "colors": { "title": "#000000" }
                }
                """).getAsJsonObject();

        GuiTheme theme = GuiThemeLoader.buildFromLayers(
                List.of(activeLayer, skippedLayer),
                Set.of("file/Runecraft Textures"),
                "sophisticatedtab"::equals);

        assertTrue(theme.titleShadow());
        assertFalse(theme.rowTextShadow());
        assertEquals(0xFFFFD8AA, theme.color(ThemeColor.TITLE));
        assertEquals(0xFF112233, theme.color(ThemeColor.ROW_TEXT));
        assertEquals(0x80AABBCC, theme.color(ThemeColor.EMPTY_TEXT));
        assertNull(theme.sprite("eye_hidden"));
        GuiTheme.Sprite custom = theme.sprite("custom");
        assertNotNull(custom);
        assertEquals(2, custom.borderLeft());
        assertEquals(3, custom.borderTop());
        assertEquals(4, custom.borderRight());
        assertEquals(5, custom.borderBottom());
        assertTrue(custom.tile());
    }

    @Test
    void malformedSingleSpriteDoesNotAbortHealthyEntriesInSameLayer() {
        JsonObject mixedLayer = JsonParser.parseString("""
                {
                  "texture": "sophisticatedtab:textures/gui/settings_screen.png",
                  "texture_size": [256, 256],
                  "colors": {
                    "title": "#112233",
                    "row_text": "not-a-color"
                  },
                  "sprites": {
                    "broken_missing_uv": { "border": 2 },
                    "broken_short_uv": { "uv": [0, 0, 16] },
                    "broken_zero_tex": { "texture_size": [0, 256], "uv": [0, 0, 16, 16] },
                    "broken_short_border": { "uv": [0, 0, 16, 16], "border": [1, 2] },
                    "healthy_custom": { "uv": [0, 0, 16, 16], "border": 2 }
                  }
                }
                """).getAsJsonObject();

        GuiTheme theme = GuiThemeLoader.buildFromLayers(List.of(mixedLayer), Set.of(), mod -> false);
        assertNotNull(theme.sprite("healthy_custom"));
        assertNull(theme.sprite("broken_missing_uv"));
        assertNull(theme.sprite("broken_short_uv"));
        assertNull(theme.sprite("broken_zero_tex"));
        assertNull(theme.sprite("broken_short_border"));
        assertEquals(0xFF112233, theme.color(ThemeColor.TITLE));
        assertEquals(ThemeColor.ROW_TEXT.fallback(), theme.color(ThemeColor.ROW_TEXT));
    }
}
