package dev.rinchan.waystonesitemcost.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rinchan.waystonesitemcost.payment.CraftingDenominations.Recipe;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

final class CraftingDenominationsTest {
    @Test
    void resolvesThreeTierReversibleChain() {
        var recipes = List.of(
            new Recipe("minecraft:iron_nugget", 9, "minecraft:iron_ingot", 1),
            new Recipe("minecraft:iron_ingot", 1, "minecraft:iron_nugget", 9),
            new Recipe("minecraft:iron_ingot", 9, "minecraft:iron_block", 1),
            new Recipe("minecraft:iron_block", 1, "minecraft:iron_ingot", 9)
        );
        var values = CraftingDenominations.resolve("minecraft:iron_ingot", recipes).orElseThrow();
        assertEquals(Map.of(
            "minecraft:iron_nugget", 1,
            "minecraft:iron_ingot", 9,
            "minecraft:iron_block", 81
        ), values);
    }

    @Test
    void ignoresOneWayAndLossyRecipes() {
        var recipes = List.of(
            new Recipe("minecraft:oak_log", 1, "minecraft:oak_planks", 4),
            new Recipe("minecraft:emerald", 9, "minecraft:emerald_block", 1),
            new Recipe("minecraft:emerald_block", 1, "minecraft:emerald", 8) // lossy!
        );
        var values = CraftingDenominations.resolve("minecraft:emerald", recipes).orElseThrow();
        assertEquals(Map.of("minecraft:emerald", 1), values);
    }

    @Test
    void rejectsConflictingCycle() {
        var recipes = List.of(
            new Recipe("a", 9, "b", 1),
            new Recipe("b", 1, "a", 9),
            new Recipe("a", 8, "b", 1),
            new Recipe("b", 1, "a", 8)
        );
        assertTrue(CraftingDenominations.resolve("a", recipes).isEmpty());
    }

    @Test
    void rejectsChainWithoutUnitDenomination() {
        // 2x A <-> 3x B: values are 2 and 3, neither is 1
        var recipes = List.of(
            new Recipe("a", 3, "b", 2),
            new Recipe("b", 2, "a", 3)
        );
        assertTrue(CraftingDenominations.resolve("a", recipes).isEmpty());
    }

    @Test
    void largeModpackRecipeTableMatchesUncachedAndRunsInMilliseconds() {
        var raw = new ArrayList<Recipe>(5200);
        // Reversible 3-tier iron chain
        raw.add(new Recipe("minecraft:iron_nugget", 9, "minecraft:iron_ingot", 1));
        raw.add(new Recipe("minecraft:iron_ingot", 1, "minecraft:iron_nugget", 9));
        raw.add(new Recipe("minecraft:iron_ingot", 9, "minecraft:iron_block", 1));
        raw.add(new Recipe("minecraft:iron_block", 1, "minecraft:iron_ingot", 9));
        // Reversible 2-tier emerald chain
        raw.add(new Recipe("minecraft:emerald", 9, "minecraft:emerald_block", 1));
        raw.add(new Recipe("minecraft:emerald_block", 1, "minecraft:emerald", 9));
        // Conflicting cycle
        raw.add(new Recipe("mod:bad_a", 9, "mod:bad_b", 1));
        raw.add(new Recipe("mod:bad_b", 1, "mod:bad_a", 9));
        raw.add(new Recipe("mod:bad_a", 4, "mod:bad_b", 1));
        raw.add(new Recipe("mod:bad_b", 1, "mod:bad_a", 4));
        // 5,000+ realistic modpack noise recipes (one-way + extra reversible chains)
        for (int i = 0; i < 4500; i++) {
            raw.add(new Recipe("modpack:raw_" + i, 1, "modpack:processed_" + i, 4));
        }
        for (int i = 0; i < 250; i++) {
            raw.add(new Recipe("modpack:coin_" + i, 9, "modpack:pile_" + i, 1));
            raw.add(new Recipe("modpack:pile_" + i, 1, "modpack:coin_" + i, 9));
        }
        List<Recipe> snapshot = List.copyOf(raw);

        // Exact equivalence against uncached baseline across diverse item classes
        var queries = List.of(
            "minecraft:iron_ingot",
            "minecraft:emerald",
            "mod:bad_a",
            "modpack:coin_42",
            "modpack:raw_100",
            "minecraft:diamond"
        );
        for (String id : queries) {
            assertEquals(
                CraftingDenominations.resolveUncached(id, snapshot),
                CraftingDenominations.resolve(id, snapshot),
                "Cached result must match uncached result for " + id
            );
        }

        // 10,000 high-frequency queries must complete in milliseconds
        long startNs = System.nanoTime();
        for (int i = 0; i < 10_000; i++) {
            String id = queries.get(i % queries.size());
            var res = CraftingDenominations.resolve(id, snapshot);
            if ("mod:bad_a".equals(id)) {
                assertTrue(res.isEmpty());
            } else {
                assertTrue(res.isPresent());
            }
        }
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        assertTrue(elapsedMs < 250, "Expected 10,000 cached resolve calls on 5,000+ recipes in <250ms, took " + elapsedMs + "ms");
    }

    @Test
    void newRecipeSnapshotInvalidatesPreviousResult() {
        var v1 = List.of(
            new Recipe("minecraft:emerald", 9, "minecraft:emerald_block", 1),
            new Recipe("minecraft:emerald_block", 1, "minecraft:emerald", 9)
        );
        var v2 = List.of(
            new Recipe("minecraft:emerald", 4, "minecraft:emerald_block", 1),
            new Recipe("minecraft:emerald_block", 1, "minecraft:emerald", 4)
        );
        assertEquals(Map.of("minecraft:emerald", 1, "minecraft:emerald_block", 9),
            CraftingDenominations.resolve("minecraft:emerald", v1).orElseThrow());
        assertEquals(Map.of("minecraft:emerald", 1, "minecraft:emerald_block", 4),
            CraftingDenominations.resolve("minecraft:emerald", v2).orElseThrow());
    }

    @Test
    void concurrentReadsAcrossSharedRecipeSnapshotAreConsistent() throws Exception {
        var raw = new ArrayList<Recipe>(1000);
        raw.add(new Recipe("minecraft:emerald", 9, "minecraft:emerald_block", 1));
        raw.add(new Recipe("minecraft:emerald_block", 1, "minecraft:emerald", 9));
        for (int i = 0; i < 998; i++) {
            raw.add(new Recipe("mod:in_" + i, 1, "mod:out_" + i, 2));
        }
        List<Recipe> snapshot = List.copyOf(raw);
        var expected = Map.of("minecraft:emerald", 1, "minecraft:emerald_block", 9);

        var pool = Executors.newFixedThreadPool(4);
        try {
            var tasks = new ArrayList<Callable<Void>>();
            for (int t = 0; t < 4; t++) {
                tasks.add(() -> {
                    for (int i = 0; i < 1000; i++) {
                        assertEquals(expected, CraftingDenominations.resolve("minecraft:emerald", snapshot).orElseThrow());
                    }
                    return null;
                });
            }
            for (var future : pool.invokeAll(tasks)) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
