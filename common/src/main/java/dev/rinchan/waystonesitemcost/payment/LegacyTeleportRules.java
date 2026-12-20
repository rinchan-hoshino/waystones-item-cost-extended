package dev.rinchan.waystonesitemcost.payment;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Pure eligibility rules for Minecraft 1.20.1 custom item teleport costs.
 * Shared by both server-side teleport charging and client-side WaystoneButton rendering.
 */
public final class LegacyTeleportRules {
    private LegacyTeleportRules() {
    }

    public static boolean isSameWaystone(UUID fromWaystoneUid, UUID targetWaystoneUid) {
        return fromWaystoneUid != null && fromWaystoneUid.equals(targetWaystoneUid);
    }

    public static boolean isWarpModeExempt(String warpModeName, List<String> exemptWarpModes) {
        if (warpModeName == null || warpModeName.isBlank() || exemptWarpModes == null || exemptWarpModes.isEmpty()) {
            return false;
        }
        String normalized = warpModeName.trim().toUpperCase(Locale.ROOT);
        for (String entry : exemptWarpModes) {
            if (entry != null && normalized.equals(entry.trim().toUpperCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public static boolean isFreeTeleport(
        String warpModeName,
        UUID fromWaystoneUid,
        UUID targetWaystoneUid,
        List<String> exemptWarpModes
    ) {
        return isSameWaystone(fromWaystoneUid, targetWaystoneUid)
            || isWarpModeExempt(warpModeName, exemptWarpModes);
    }
}
