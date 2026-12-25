package dev.otectus.sophisticatedtab.client.gui.theme;

/**
 * Semantic text colors resolved from {@link GuiTheme}, with vanilla defaults as fallback.
 */
public enum ThemeColor {
    TITLE("title", 0xFF404040),
    SECTION_HEADER("section_header", 0xFFE8E8E8),
    ROW_TEXT("row_text", 0xFFFFFFFF),
    ROW_TEXT_HIDDEN("row_text_hidden", 0xFFC0C0C0),
    ROW_TEXT_UNKNOWN("row_text_unknown", 0xFFD0D0D0),
    EMPTY_TEXT("empty_text", 0xFFD0D0D0),
    TOGGLE_VISIBLE_TEXT("toggle_visible_text", 0xFFE6FFE4),
    TOGGLE_HIDDEN_TEXT("toggle_hidden_text", 0xFFFFE4E4),
    BADGE_MUTED_TEXT("badge_muted_text", 0xFFFFD866),
    UUID_TEXT("uuid_text", 0xFFCCCCCC);

    private final String key;
    private final int fallback;

    ThemeColor(String key, int fallback) {
        this.key = key;
        this.fallback = fallback;
    }

    public String key() {
        return key;
    }

    public int fallback() {
        return fallback;
    }
}
