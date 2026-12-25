package dev.otectus.sophisticatedtab.client.gui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsLayoutMathTest {

    @Test
    void clampsPanelWidthWithinResponsiveBounds() {
        assertEquals(SettingsLayoutMath.TARGET_WIDTH, SettingsLayoutMath.computePanelWidth(640));
        assertEquals(SettingsLayoutMath.TARGET_WIDTH, SettingsLayoutMath.computePanelWidth(320));
        assertEquals(292, SettingsLayoutMath.computePanelWidth(300));
        assertEquals(SettingsLayoutMath.MIN_WIDTH, SettingsLayoutMath.computePanelWidth(200));
    }

    @Test
    void leavesTabHeadroomOnCompactAndStandardViewports() {
        assertEquals(3, SettingsLayoutMath.computeVisibleRows(180));
        int compactHeight = SettingsLayoutMath.computePanelHeight(180);
        assertEquals(128, compactHeight);
        assertTrue((180 - compactHeight) / 2 >= 24,
                "Expected at least 24px top headroom on 320x180 viewport");

        assertEquals(7, SettingsLayoutMath.computeVisibleRows(360));
        int standardHeight = SettingsLayoutMath.computePanelHeight(360);
        assertEquals(200, standardHeight);
        assertTrue((360 - standardHeight) / 2 >= 24);
    }

    @Test
    void scrollbarThumbAndDragMathHandleBounds() {
        int trackInnerY = 40;
        int trackInnerH = 128;

        assertEquals(trackInnerY, SettingsLayoutMath.computeThumbY(trackInnerY, trackInnerH, 3, 0));
        assertEquals(trackInnerY, SettingsLayoutMath.computeThumbY(trackInnerY, trackInnerH, -5, 10));

        int maxThumbY = trackInnerY + (trackInnerH - SettingsLayoutMath.THUMB_HEIGHT);
        assertEquals(maxThumbY, SettingsLayoutMath.computeThumbY(trackInnerY, trackInnerH, 10, 10));
        assertEquals(maxThumbY, SettingsLayoutMath.computeThumbY(trackInnerY, trackInnerH, 99, 10));

        assertEquals(0, SettingsLayoutMath.computeScrollOffsetFromDrag(0, 7, trackInnerY, trackInnerH, 10));
        assertEquals(10, SettingsLayoutMath.computeScrollOffsetFromDrag(500, 7, trackInnerY, trackInnerH, 10));

        for (int s = 0; s <= 12; s++) {
            int thumbY = SettingsLayoutMath.computeThumbY(trackInnerY, trackInnerH, s, 12);
            int roundTrip = SettingsLayoutMath.computeScrollOffsetFromDrag(
                    thumbY, 0, trackInnerY, trackInnerH, 12);
            assertEquals(s, roundTrip);
        }
    }
}
