package dev.otectus.sophisticatedtab.client.host;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HostSelectorTest {

    @Test
    void selectsOnlyPresentHostOrDeterministicDefaultOnCoexistence() {
        assertEquals(HostKind.LEGENDARY_TABS, HostSelector.select(true, false, null).selected());
        assertEquals(HostKind.MOD_TABS, HostSelector.select(false, true, null).selected());

        var bothDefault = HostSelector.select(true, true, null);
        assertEquals(HostKind.LEGENDARY_TABS, bothDefault.selected());
        assertTrue(bothDefault.bothPresent());

        var bothOverride = HostSelector.select(true, true, "modtabs");
        assertEquals(HostKind.MOD_TABS, bothOverride.selected());
        assertTrue(bothOverride.bothPresent());

        var neither = HostSelector.select(false, false, null);
        assertEquals(HostKind.NONE, neither.selected());
        assertFalse(neither.bothPresent());
    }
}
