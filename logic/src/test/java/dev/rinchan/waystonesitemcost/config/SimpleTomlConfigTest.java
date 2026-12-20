package dev.rinchan.waystonesitemcost.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class SimpleTomlConfigTest {
    @Test
    void defaultsEnableRecipePaymentsNestedContainersAndTooltip() {
        var defaults = PaymentConfig.Data.defaults();
        assertTrue(defaults.recipePayments());
        assertTrue(defaults.searchNestedContainers());
        assertTrue(defaults.showPaymentPreviewTooltip());
        assertTrue(defaults.fixPhysicsShipDistance());
        assertFalse(defaults.legacyEnableCustomItemCosts());
        assertFalse(defaults.legacyWaiveVanillaXpCost());
        assertEquals(1, defaults.legacyItemCosts().size());
        assertEquals("minecraft:emerald", defaults.legacyItemCosts().get(0).itemId());
        assertEquals(
            List.of("WARP_SCROLL", "RETURN_SCROLL", "BOUND_SCROLL", "CUSTOM"),
            defaults.legacyExemptWarpModes()
        );
    }

    @Test
    void roundTripsTomlWithCommentsAndLegacySection() {
        var original = new PaymentConfig.Data(
            false,
            true,
            false,
            false,
            true,
            true,
            List.of(
                new LegacyCostEntry("minecraft:emerald", 2, 1, 3),
                new LegacyCostEntry("minecraft:ender_pearl", 1, 0, 1)
            ),
            List.of("WARP_SCROLL", "WARP_STONE")
        );
        String rendered = PaymentConfig.renderToml(original);
        assertTrue(rendered.contains("exemptWarpModes = ["));
        assertTrue(rendered.contains("PORTSTONE_TO_WAYSTONE"));
        var parsed = PaymentConfig.parseToml(rendered);
        assertEquals(original, parsed);
    }

    @Test
    void emptyExemptWarpModesRoundTripsAsEmptyWhileMissingKeyUsesDefaults() {
        String emptyListToml = """
            [legacy_1_20_1]
            enableCustomItemCosts = true
            exemptWarpModes = []
            """;
        var parsedEmpty = PaymentConfig.parseToml(emptyListToml);
        assertTrue(parsedEmpty.legacyExemptWarpModes().isEmpty());

        String missingKeyToml = """
            [legacy_1_20_1]
            enableCustomItemCosts = true
            """;
        var parsedMissing = PaymentConfig.parseToml(missingKeyToml);
        assertEquals(PaymentConfig.DEFAULT_LEGACY_EXEMPT_WARP_MODES, parsedMissing.legacyExemptWarpModes());
    }

    @Test
    void migratesLegacyPropertiesToTomlAndBacksUpOldFile(@TempDir Path tempDir) throws Exception {
        Path legacyProps = tempDir.resolve(PaymentConfig.LEGACY_PROPERTIES_FILENAME);
        Files.writeString(legacyProps, "# Old config\nrecipePayments=false\n");

        PaymentConfig.useConfigDir(tempDir);
        var loaded = PaymentConfig.get();

        assertFalse(loaded.recipePayments());
        assertTrue(loaded.searchNestedContainers());
        assertTrue(loaded.showPaymentPreviewTooltip());
        assertTrue(loaded.fixPhysicsShipDistance());
        assertTrue(Files.exists(tempDir.resolve(PaymentConfig.TOML_FILENAME)));
        assertFalse(Files.exists(legacyProps));
        assertTrue(Files.exists(tempDir.resolve(PaymentConfig.LEGACY_BACKUP_FILENAME)));

        // Hot-save updates immediately
        PaymentConfig.save(new PaymentConfig.Data(
            true,
            false,
            true,
            false,
            false,
            false,
            loaded.legacyItemCosts(),
            loaded.legacyExemptWarpModes()
        ));
        assertTrue(PaymentConfig.recipePayments());
        assertFalse(PaymentConfig.searchNestedContainers());
        assertFalse(PaymentConfig.fixPhysicsShipDistance());

        // Reload from disk matches saved values
        PaymentConfig.reload();
        assertTrue(PaymentConfig.recipePayments());
        assertFalse(PaymentConfig.searchNestedContainers());
    }

    @Test
    void calculatesLegacyCostWithDistanceAndCrossDimension() {
        var entry = LegacyCostEntry.parse("minecraft:emerald, 2, 1, 5").orElseThrow();
        assertEquals(2, entry.calculateCost(500, false));
        assertEquals(4, entry.calculateCost(2500, false));
        assertEquals(7, entry.calculateCost(0, true));
    }
}
