package dev.rinchan.waystonesitemcost.client;

/**
 * Pure geometric layout calculator for the 1.20.1 {@code WaystoneButton} custom item cost badge.
 *
 * <p>Waystones 1.20.1 renders:
 * <ul>
 *   <li>Centered button name across {@code [x + 2, x + width - 2]}</li>
 *   <li>Same-dimension distance text flush-right at {@code x + width - 4 - distanceWidth}</li>
 *   <li>Optional XP level orb on the left at {@code [x + 2, x + 18)}, plus a {@code "+"} marker at
 *       {@code x + 17} when {@code xpLevelCost > 3}, with an XP tooltip when hovering
 *       {@code mouseX <= x + 16}</li>
 * </ul>
 *
 * <p>To avoid colliding with right-aligned distance text and left-aligned XP indicators, the item
 * cost badge is placed on the left side after any XP indicator (mirroring Waystones 1.21.1+ and
 * 26.x {@code CombinedRequirementRenderer}), automatically switching to compact overlaid count
 * rendering when an inline count would collide with a long centered waystone name or button edge.
 */
public final class LegacyWaystoneButtonLayout {
    public static final int PADDING_X = 2;
    public static final int ICON_SIZE = 16;
    public static final int XP_PLUS_OFFSET_X = 17;
    public static final int XP_TOOLTIP_MAX_OFFSET_X = 16;
    public static final int ELEMENT_GAP = 2;
    public static final int INLINE_TEXT_OFFSET_Y = 6;
    public static final int OVERLAY_TEXT_OFFSET_Y = 8;

    private LegacyWaystoneButtonLayout() {}

    public record Layout(
        int xpLevelCost,
        int xpRightEdge,
        int iconX,
        int iconY,
        int countX,
        int countY,
        boolean countOverlaid,
        int itemRightEdge,
        int xpTooltipMaxX
    ) {
        /**
         * Returns whether our item-cost hover tooltip should render at {@code mouseX} without
         * colliding with Waystones 1.20.1's native XP level hover tooltip.
         */
        public boolean shouldRenderItemTooltip(int mouseX) {
            return xpLevelCost <= 0 || mouseX > xpTooltipMaxX;
        }
    }

    public static Layout compute(
        int buttonX,
        int buttonY,
        int buttonWidth,
        int buttonHeight,
        int xpLevelCost,
        int plusWidth,
        int countWidth,
        int nameWidth
    ) {
        int safeWidth = Math.max(0, buttonWidth);
        int safeHeight = Math.max(0, buttonHeight);
        int safePlusWidth = Math.max(0, plusWidth);
        int safeCountWidth = Math.max(0, countWidth);
        int safeNameWidth = Math.max(0, nameWidth);

        int xpRightEdge;
        int itemStartX;
        if (xpLevelCost <= 0) {
            xpRightEdge = buttonX + PADDING_X;
            itemStartX = buttonX + PADDING_X;
        } else if (xpLevelCost <= 3) {
            xpRightEdge = buttonX + PADDING_X + ICON_SIZE;
            itemStartX = xpRightEdge + ELEMENT_GAP;
        } else {
            xpRightEdge = Math.max(
                buttonX + PADDING_X + ICON_SIZE,
                buttonX + XP_PLUS_OFFSET_X + safePlusWidth
            );
            itemStartX = xpRightEdge + ELEMENT_GAP;
        }

        int maxRight = buttonX + Math.max(PADDING_X, safeWidth - PADDING_X);
        int maxIconX = Math.max(buttonX + PADDING_X, maxRight - ICON_SIZE);
        int iconX = Math.min(itemStartX, maxIconX);
        int iconY = buttonY + Math.max(0, (safeHeight - ICON_SIZE) / 2);

        int innerWidth = Math.max(0, safeWidth - PADDING_X * 2);
        int visibleNameWidth = Math.min(safeNameWidth, innerWidth);
        int nameLeft = buttonX + (safeWidth - visibleNameWidth) / 2;

        int inlineCountX = iconX + ICON_SIZE + ELEMENT_GAP;
        int inlineCountRight = inlineCountX + safeCountWidth;

        boolean fitsButton = inlineCountRight <= maxRight;
        boolean clearsName = safeNameWidth == 0 || inlineCountRight + ELEMENT_GAP <= nameLeft;
        boolean countOverlaid = !(fitsButton && clearsName);

        int countX;
        int countY;
        if (!countOverlaid) {
            countX = inlineCountX;
            countY = buttonY + INLINE_TEXT_OFFSET_Y;
        } else {
            int rawOverlayX = iconX + ICON_SIZE + 1 - safeCountWidth;
            int maxCountX = Math.max(iconX, maxRight - safeCountWidth);
            countX = Math.max(iconX, Math.min(rawOverlayX, maxCountX));
            countY = iconY + OVERLAY_TEXT_OFFSET_Y;
        }

        int itemRightEdge = Math.max(iconX + ICON_SIZE, countX + safeCountWidth);
        int xpTooltipMaxX = xpLevelCost > 0 ? buttonX + XP_TOOLTIP_MAX_OFFSET_X : buttonX - 1;

        return new Layout(
            xpLevelCost,
            xpRightEdge,
            iconX,
            iconY,
            countX,
            countY,
            countOverlaid,
            itemRightEdge,
            xpTooltipMaxX
        );
    }
}
