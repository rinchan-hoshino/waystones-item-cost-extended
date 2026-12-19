package dev.rinchan.waystonesitemcost.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class LegacyWaystoneButtonLayoutTest {
    private static final int BTN_X = 100;
    private static final int BTN_Y = 50;
    private static final int BTN_W = 200;
    private static final int BTN_H = 20;
    private static final int PLUS_W = 6;

    @Test
    void pureItemCostPlacesOnLeftAndClearsRightDistanceText() {
        var layout = LegacyWaystoneButtonLayout.compute(
            BTN_X, BTN_Y, BTN_W, BTN_H, 0, PLUS_W, 6, 24
        );

        assertEquals(BTN_X + 2, layout.iconX());
        assertEquals(BTN_Y + 2, layout.iconY());
        assertEquals(BTN_X + 20, layout.countX());
        assertEquals(BTN_Y + 6, layout.countY());
        assertFalse(layout.countOverlaid());
        assertEquals(BTN_X + 26, layout.itemRightEdge());

        // Right-aligned distance text (e.g. "12.3km" ~36px) starts at BTN_X + 160
        int distanceLeft = BTN_X + BTN_W - 4 - 36;
        assertTrue(layout.itemRightEdge() < distanceLeft, "Item cost must not overlap right-aligned distance text");

        // No XP cost -> item tooltip allowed everywhere on the button
        assertTrue(layout.shouldRenderItemTooltip(BTN_X + 4));
        assertTrue(layout.shouldRenderItemTooltip(BTN_X + 100));
    }

    @Test
    void dualCostSmallXpSeparatesXpOrbAndItemBadge() {
        var layout = LegacyWaystoneButtonLayout.compute(
            BTN_X, BTN_Y, BTN_W, BTN_H, 2, PLUS_W, 12, 64
        );

        assertEquals(BTN_X + 18, layout.xpRightEdge());
        assertEquals(BTN_X + 20, layout.iconX());
        assertEquals(BTN_X + 38, layout.countX());
        assertFalse(layout.countOverlaid());
        assertTrue(layout.iconX() >= layout.xpRightEdge() + LegacyWaystoneButtonLayout.ELEMENT_GAP);

        // Centered name "WAYSTONE 2" (64px) starts at BTN_X + 68
        int nameLeft = BTN_X + (BTN_W - 64) / 2;
        assertTrue(layout.itemRightEdge() + LegacyWaystoneButtonLayout.ELEMENT_GAP <= nameLeft);

        // Tooltip defers to Waystones XP tooltip while hovering XP orb (<= BTN_X + 16)
        assertFalse(layout.shouldRenderItemTooltip(BTN_X + 2));
        assertFalse(layout.shouldRenderItemTooltip(BTN_X + 16));
        assertTrue(layout.shouldRenderItemTooltip(BTN_X + 17));
        assertTrue(layout.shouldRenderItemTooltip(layout.iconX() + 4));
    }

    @Test
    void dualCostHighXpWithPlusSignClearsPlusMarker() {
        var layout = LegacyWaystoneButtonLayout.compute(
            BTN_X, BTN_Y, BTN_W, BTN_H, 5, PLUS_W, 18, 24
        );

        // "+" at BTN_X + 17 with width 6 ends at BTN_X + 23
        assertEquals(BTN_X + 23, layout.xpRightEdge());
        assertEquals(BTN_X + 25, layout.iconX());
        assertEquals(BTN_X + 43, layout.countX());
        assertFalse(layout.countOverlaid());
        assertEquals(BTN_X + 61, layout.itemRightEdge());
        assertTrue(layout.iconX() >= layout.xpRightEdge() + LegacyWaystoneButtonLayout.ELEMENT_GAP);
    }

    @Test
    void multiDigitCountWithLongNameSwitchesToCompactOverlay() {
        // Long name (120px) starts at BTN_X + 40; dual cost (xp=5) starts item icon at BTN_X + 25
        var layout = LegacyWaystoneButtonLayout.compute(
            BTN_X, BTN_Y, BTN_W, BTN_H, 5, PLUS_W, 24, 120
        );

        assertTrue(layout.countOverlaid(), "Should switch to compact overlay when inline count would collide with name");
        assertEquals(BTN_X + 25, layout.iconX());
        assertTrue(layout.countX() >= layout.iconX(), "Overlaid count must never spill left into XP indicator");
        assertEquals(layout.iconY() + LegacyWaystoneButtonLayout.OVERLAY_TEXT_OFFSET_Y, layout.countY());
        assertTrue(layout.itemRightEdge() <= BTN_X + BTN_W - LegacyWaystoneButtonLayout.PADDING_X);
    }

    @Test
    void narrowButtonClampsWithinBoundsWithoutOverflow() {
        var layout = LegacyWaystoneButtonLayout.compute(
            BTN_X, BTN_Y, 44, BTN_H, 5, PLUS_W, 18, 30
        );

        assertTrue(layout.countOverlaid());
        assertTrue(layout.iconX() >= BTN_X + LegacyWaystoneButtonLayout.PADDING_X);
        assertTrue(layout.iconX() + LegacyWaystoneButtonLayout.ICON_SIZE <= BTN_X + 44 - LegacyWaystoneButtonLayout.PADDING_X);
        assertTrue(layout.countX() >= layout.iconX());
    }
}
