package dev.otectus.sophisticatedtab.client.prefs;

/**
 * How many of the Legendary Tabs strip's limited slots this mod should claim.
 *
 * <p>The strip is a shared, width-limited resource: Legendary Tabs stops building
 * tab buttons once the screen's declared width minus its X offset drops below
 * 27 pixels, and every integration that registered a tab draws from the same
 * budget. On a vanilla 176-pixel-wide inventory that is six 27-pixel slots in
 * total, for <em>all</em> mods combined — not eight for this mod alone.
 */
public enum TabLayoutMode {

    /**
     * Show as many individual backpack tabs as the measured budget allows, and
     * surface everything that did not fit behind one overflow selector.
     */
    ADAPTIVE,

    /**
     * Always show exactly one backpack selector tab regardless of how many
     * backpacks are carried. Best in heavily modded packs where several other
     * integrations compete for the same strip.
     */
    COMPACT,

    /**
     * Show individual tabs only, with no overflow selector. Backpacks beyond the
     * budget stay reachable through the settings panel and Sophisticated
     * Backpacks' own keybind.
     */
    INDIVIDUAL;

    public static TabLayoutMode parse(String raw, TabLayoutMode fallback) {
        if (raw == null) {
            return fallback;
        }
        for (TabLayoutMode mode : values()) {
            if (mode.name().equalsIgnoreCase(raw.trim())) {
                return mode;
            }
        }
        return fallback;
    }

    public TabLayoutMode next() {
        TabLayoutMode[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public String translationKey() {
        return "gui.sophisticatedtab.settings.layout." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
