package dev.otectus.sophisticatedtab.client.host;

import java.util.Locale;

/**
 * Pure deterministic selection of at most one active tab host.
 *
 * <p>When both Legendary Tabs and Mod Tabs are installed simultaneously,
 * Legendary Tabs is chosen by default unless {@code -Dsophisticatedtab.host=modtabs}
 * explicitly requests Mod Tabs, leaving the unselected host untouched.
 */
public final class HostSelector {

    private HostSelector() {}

    public record Selection(HostKind selected, boolean bothPresent, String detail) {}

    public static Selection select(boolean hasLegendaryTabs, boolean hasModTabs, String overrideProperty) {
        if (!hasLegendaryTabs && !hasModTabs) {
            return new Selection(HostKind.NONE, false,
                    "Neither Legendary Tabs nor Mod Tabs is loaded.");
        }
        if (hasLegendaryTabs && !hasModTabs) {
            return new Selection(HostKind.LEGENDARY_TABS, false,
                    "Selected Legendary Tabs (only supported tab host present).");
        }
        if (!hasLegendaryTabs) {
            return new Selection(HostKind.MOD_TABS, false,
                    "Selected Mod Tabs (only supported tab host present).");
        }

        String normalized = overrideProperty == null ? "" : overrideProperty.trim().toLowerCase(Locale.ROOT);
        if ("modtabs".equals(normalized) || "mod_tabs".equals(normalized)) {
            return new Selection(HostKind.MOD_TABS, true,
                    "Both Legendary Tabs and Mod Tabs are loaded; selected Mod Tabs via -Dsophisticatedtab.host override.");
        }
        return new Selection(HostKind.LEGENDARY_TABS, true,
                "Both Legendary Tabs and Mod Tabs are loaded; selected Legendary Tabs as single owner and left Mod Tabs untouched.");
    }
}
