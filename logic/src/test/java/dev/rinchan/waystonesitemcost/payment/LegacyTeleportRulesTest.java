package dev.rinchan.waystonesitemcost.payment;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rinchan.waystonesitemcost.config.PaymentConfig;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

final class LegacyTeleportRulesTest {
    @Test
    void defaultExemptListSkipsAllScrollsAndCustom() {
        var defaults = PaymentConfig.DEFAULT_LEGACY_EXEMPT_WARP_MODES;
        var from = UUID.randomUUID();
        var target = UUID.randomUUID();

        assertTrue(LegacyTeleportRules.isFreeTeleport("WARP_SCROLL", from, target, defaults));
        assertTrue(LegacyTeleportRules.isFreeTeleport("RETURN_SCROLL", from, target, defaults));
        assertTrue(LegacyTeleportRules.isFreeTeleport("BOUND_SCROLL", from, target, defaults));
        assertTrue(LegacyTeleportRules.isFreeTeleport("CUSTOM", from, target, defaults));

        assertFalse(LegacyTeleportRules.isFreeTeleport("WAYSTONE_TO_WAYSTONE", from, target, defaults));
        assertFalse(LegacyTeleportRules.isFreeTeleport("WARP_STONE", from, target, defaults));
        assertFalse(LegacyTeleportRules.isFreeTeleport("INVENTORY_BUTTON", from, target, defaults));
        assertFalse(LegacyTeleportRules.isFreeTeleport("SHARESTONE_TO_SHARESTONE", from, target, defaults));
        assertFalse(LegacyTeleportRules.isFreeTeleport("WARP_PLATE", from, target, defaults));
        assertFalse(LegacyTeleportRules.isFreeTeleport("PORTSTONE_TO_WAYSTONE", from, target, defaults));
    }

    @Test
    void matchesWarpModesCaseInsensitivelyAndTrimsWhitespace() {
        var exempt = List.of("warp_scroll", " Return_Scroll ", "bound_scroll");
        assertTrue(LegacyTeleportRules.isWarpModeExempt("WARP_SCROLL", exempt));
        assertTrue(LegacyTeleportRules.isWarpModeExempt("return_scroll", exempt));
        assertTrue(LegacyTeleportRules.isWarpModeExempt("  BOUND_SCROLL  ", exempt));
        assertFalse(LegacyTeleportRules.isWarpModeExempt("WARP_STONE", exempt));
    }

    @Test
    void emptyExemptListChargesScrollsAgain() {
        var from = UUID.randomUUID();
        var target = UUID.randomUUID();

        assertFalse(LegacyTeleportRules.isFreeTeleport("WARP_SCROLL", from, target, List.of()));
        assertFalse(LegacyTeleportRules.isFreeTeleport("RETURN_SCROLL", from, target, List.of()));
        assertFalse(LegacyTeleportRules.isFreeTeleport("BOUND_SCROLL", from, target, List.of()));
        assertFalse(LegacyTeleportRules.isFreeTeleport("CUSTOM", from, target, List.of()));
    }

    @Test
    void customExemptListCanExemptWarpStone() {
        var custom = List.of("WARP_SCROLL", "RETURN_SCROLL", "BOUND_SCROLL", "CUSTOM", "WARP_STONE");
        var from = UUID.randomUUID();
        var target = UUID.randomUUID();

        assertTrue(LegacyTeleportRules.isFreeTeleport("WARP_STONE", from, target, custom));
        assertFalse(LegacyTeleportRules.isFreeTeleport("WAYSTONE_TO_WAYSTONE", from, target, custom));
    }

    @Test
    void sameWaystoneTeleportIsAlwaysFreeEvenWhenExemptListIsEmpty() {
        var sameId = UUID.randomUUID();
        assertTrue(LegacyTeleportRules.isSameWaystone(sameId, UUID.fromString(sameId.toString())));
        assertTrue(LegacyTeleportRules.isFreeTeleport("WAYSTONE_TO_WAYSTONE", sameId, sameId, List.of()));
        assertTrue(LegacyTeleportRules.isFreeTeleport(null, sameId, sameId, List.of()));
    }

    @Test
    void handlesNullInputsSafelyWithoutNpe() {
        var target = UUID.randomUUID();
        assertFalse(LegacyTeleportRules.isSameWaystone(null, target));
        assertFalse(LegacyTeleportRules.isSameWaystone(target, null));
        assertFalse(LegacyTeleportRules.isSameWaystone(null, null));
        assertFalse(LegacyTeleportRules.isWarpModeExempt(null, PaymentConfig.DEFAULT_LEGACY_EXEMPT_WARP_MODES));
        assertFalse(LegacyTeleportRules.isWarpModeExempt(" ", PaymentConfig.DEFAULT_LEGACY_EXEMPT_WARP_MODES));
        assertFalse(LegacyTeleportRules.isWarpModeExempt("WARP_SCROLL", null));
        assertFalse(LegacyTeleportRules.isFreeTeleport(null, null, target, PaymentConfig.DEFAULT_LEGACY_EXEMPT_WARP_MODES));
    }
}
