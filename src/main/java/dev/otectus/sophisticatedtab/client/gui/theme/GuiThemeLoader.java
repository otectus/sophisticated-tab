package dev.otectus.sophisticatedtab.client.gui.theme;

import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Builds the active {@link GuiTheme} from every {@code sophisticatedtab:gui/theme.json}
 * in the active resource-pack stack, layered over {@link GuiTheme#defaultTheme()}.
 */
public final class GuiThemeLoader extends SimplePreparableReloadListener<GuiTheme> {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/theme");

    public static final ResourceLocation THEME_LOCATION =
            ResourceLocation.fromNamespaceAndPath("sophisticatedtab", "gui/theme.json");

    @Override
    protected GuiTheme prepare(ResourceManager manager, ProfilerFiller profiler) {
        Set<String> enabledPacks = manager.listPacks().map(PackResources::packId).collect(Collectors.toSet());
        List<Resource> stack = manager.getResourceStack(THEME_LOCATION);
        ThemeBuilder builder = new ThemeBuilder();

        for (Resource resource : stack) {
            try (Reader reader = resource.openAsReader()) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                builder.applyLayer(root, enabledPacks, modId -> ModList.get().isLoaded(modId));
            } catch (Exception ex) {
                LOG.error("Skipping malformed Sophisticated Tab theme layer from pack '{}': {}",
                        resource.sourcePackId(), ex.toString());
            }
        }
        return builder.build();
    }

    @Override
    protected void apply(GuiTheme theme, ResourceManager manager, ProfilerFiller profiler) {
        GuiTheme.set(theme);
    }

    static GuiTheme buildFromLayers(List<JsonObject> layers, Set<String> enabledPacks, Predicate<String> modLoaded) {
        ThemeBuilder builder = new ThemeBuilder();
        for (JsonObject layer : layers) {
            builder.applyLayer(layer, enabledPacks, modLoaded);
        }
        return builder.build();
    }

    static boolean conditionsPass(JsonObject root, Set<String> enabledPacks, Predicate<String> modLoaded) {
        if (!root.has("conditions")) {
            return true;
        }
        JsonObject conditions = root.getAsJsonObject("conditions");
        if (conditions.has("packs_enabled")) {
            for (JsonElement pack : conditions.getAsJsonArray("packs_enabled")) {
                if (!matchesEnabledPack(pack.getAsString(), enabledPacks)) {
                    return false;
                }
            }
        }
        if (conditions.has("mods_loaded")) {
            for (JsonElement mod : conditions.getAsJsonArray("mods_loaded")) {
                if (!modLoaded.test(mod.getAsString())) {
                    return false;
                }
            }
        }
        return true;
    }

    static boolean matchesEnabledPack(String requiredId, Set<String> enabledPacks) {
        if (enabledPacks.contains(requiredId)) {
            return true;
        }
        if (requiredId.endsWith(".zip")) {
            return enabledPacks.contains(requiredId.substring(0, requiredId.length() - 4));
        }
        return enabledPacks.contains(requiredId + ".zip");
    }

    static GuiTheme.Sprite parseSprite(JsonObject json, ResourceLocation layerTexture, int[] layerSize) {
        if (json.has("remove") && json.get("remove").getAsBoolean()) {
            return null;
        }
        ResourceLocation texture = json.has("texture")
                ? ResourceLocation.tryParse(json.get("texture").getAsString())
                : layerTexture;
        if (texture == null) {
            throw new IllegalArgumentException("sprite has no valid texture and its layer sets none");
        }
        int[] size = json.has("texture_size")
                ? readSize(json, 256, 256)
                : (json.has("texture") ? new int[] { 256, 256 } : layerSize);
        if (size[0] <= 0 || size[1] <= 0) {
            throw new IllegalArgumentException("invalid texture_size for sprite on " + texture);
        }
        if (!json.has("uv") || !json.get("uv").isJsonArray()) {
            throw new IllegalArgumentException("sprite missing uv array on " + texture);
        }
        JsonArray uv = json.getAsJsonArray("uv");
        if (uv.size() != 4) {
            throw new IllegalArgumentException("sprite uv must have 4 elements on " + texture);
        }
        int u = uv.get(0).getAsInt();
        int v = uv.get(1).getAsInt();
        int w = uv.get(2).getAsInt();
        int h = uv.get(3).getAsInt();
        int l = 0;
        int t = 0;
        int r = 0;
        int b = 0;
        if (json.has("border")) {
            JsonElement border = json.get("border");
            if (border.isJsonArray()) {
                JsonArray arr = border.getAsJsonArray();
                if (arr.size() != 4) {
                    throw new IllegalArgumentException("sprite border array must have 4 elements on " + texture);
                }
                l = arr.get(0).getAsInt();
                t = arr.get(1).getAsInt();
                r = arr.get(2).getAsInt();
                b = arr.get(3).getAsInt();
            } else {
                l = t = r = b = border.getAsInt();
            }
        }
        if (w <= 0 || h <= 0 || l < 0 || t < 0 || r < 0 || b < 0 || l + r > w || t + b > h) {
            throw new IllegalArgumentException("invalid uv/border for sprite on " + texture);
        }
        boolean tile = json.has("tile") && json.get("tile").getAsBoolean();
        return new GuiTheme.Sprite(texture, size[0], size[1], u, v, w, h, l, t, r, b, tile);
    }

    private static int[] readSize(JsonObject json, int defW, int defH) {
        if (!json.has("texture_size")) {
            return new int[] { defW, defH };
        }
        JsonElement element = json.get("texture_size");
        if (!element.isJsonArray()) {
            throw new IllegalArgumentException("texture_size must be a 2-element array");
        }
        JsonArray arr = element.getAsJsonArray();
        if (arr.size() < 2) {
            throw new IllegalArgumentException("texture_size must have 2 elements");
        }
        int w = arr.get(0).getAsInt();
        int h = arr.get(1).getAsInt();
        if (w <= 0 || h <= 0) {
            throw new IllegalArgumentException("texture_size dimensions must be positive");
        }
        return new int[] { w, h };
    }

    static Integer parseColor(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("#")) {
            s = s.substring(1);
        } else if (s.startsWith("0x")) {
            s = s.substring(2);
        }
        try {
            if (s.length() == 6) {
                return 0xFF000000 | Integer.parseInt(s, 16);
            }
            if (s.length() == 8) {
                return (int) Long.parseLong(s, 16);
            }
        } catch (NumberFormatException ignored) {
        }
        return null;
    }

    private static final class ThemeBuilder {
        private final Map<String, GuiTheme.Sprite> sprites = new LinkedHashMap<>(GuiTheme.defaultTheme().sprites());
        private final Map<String, Integer> colors = new LinkedHashMap<>(GuiTheme.defaultTheme().colors());
        private boolean titleShadow = GuiTheme.defaultTheme().titleShadow();
        private boolean rowTextShadow = GuiTheme.defaultTheme().rowTextShadow();

        void applyLayer(JsonObject root, Set<String> enabledPacks, Predicate<String> modLoaded) {
            if (!conditionsPass(root, enabledPacks, modLoaded)) {
                return;
            }
            ResourceLocation layerTexture = root.has("texture") && root.get("texture").isJsonPrimitive()
                    ? ResourceLocation.tryParse(root.get("texture").getAsString())
                    : null;
            int[] layerSize = new int[] { 256, 256 };
            try {
                layerSize = readSize(root, 256, 256);
            } catch (Exception ex) {
                LOG.warn("Ignoring malformed layer texture_size in theme layer: {}", ex.toString());
            }
            if (root.has("sprites") && root.get("sprites").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("sprites").entrySet()) {
                    try {
                        if (!e.getValue().isJsonObject()) {
                            LOG.warn("Skipping malformed sprite '{}' in theme layer: expected JSON object", e.getKey());
                            continue;
                        }
                        GuiTheme.Sprite sprite = parseSprite(e.getValue().getAsJsonObject(), layerTexture, layerSize);
                        if (sprite != null) {
                            sprites.put(e.getKey(), sprite);
                        } else {
                            sprites.remove(e.getKey());
                        }
                    } catch (Exception ex) {
                        LOG.warn("Skipping malformed sprite '{}' in theme layer: {}", e.getKey(), ex.toString());
                    }
                }
            }
            if (root.has("colors") && root.get("colors").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("colors").entrySet()) {
                    try {
                        if (!e.getValue().isJsonPrimitive()) {
                            LOG.warn("Skipping malformed color '{}' in theme layer: expected string", e.getKey());
                            continue;
                        }
                        Integer color = parseColor(e.getValue().getAsString());
                        if (color != null) {
                            colors.put(e.getKey(), color);
                        }
                    } catch (Exception ex) {
                        LOG.warn("Skipping malformed color '{}' in theme layer: {}", e.getKey(), ex.toString());
                    }
                }
            }
            if (root.has("title_shadow") && root.get("title_shadow").isJsonPrimitive()) {
                titleShadow = root.get("title_shadow").getAsBoolean();
            }
            if (root.has("row_text_shadow") && root.get("row_text_shadow").isJsonPrimitive()) {
                rowTextShadow = root.get("row_text_shadow").getAsBoolean();
            }
        }

        GuiTheme build() {
            return new GuiTheme(sprites, colors, titleShadow, rowTextShadow);
        }
    }
}
