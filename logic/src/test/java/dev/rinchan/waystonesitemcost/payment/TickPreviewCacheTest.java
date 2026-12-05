package dev.rinchan.waystonesitemcost.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

final class TickPreviewCacheTest {
    @Test
    void reusesComputedPreviewWithinSameTickAndInvalidatesOnChange() {
        var cache = new TickPreviewCache<String, Integer>();
        var player = new Object();
        var recipesV1 = List.of("r1");
        var recipesV2 = List.of("r2");
        var computes = new AtomicInteger();

        // 10,000 high-frequency queries across 20 buttons in the same tick should only compute 20 times
        long startNs = System.nanoTime();
        for (int i = 0; i < 10_000; i++) {
            String key = "emerald:" + (i % 20);
            int val = cache.getOrCompute(player, 100, 0x1234L, recipesV1, key, () -> {
                computes.incrementAndGet();
                return key.length();
            });
            assertEquals(key.length(), val);
        }
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        assertEquals(20, computes.get());
        assertTrue(elapsedMs < 250, "Expected 10,000 cached preview queries in <250ms, took " + elapsedMs + "ms");

        // Inventory fingerprint change within the same tick invalidates immediately
        cache.getOrCompute(player, 100, 0x5678L, recipesV1, "emerald:0", () -> {
            computes.incrementAndGet();
            return 99;
        });
        assertEquals(21, computes.get());

        // Tick advance invalidates immediately
        cache.getOrCompute(player, 101, 0x5678L, recipesV1, "emerald:0", () -> {
            computes.incrementAndGet();
            return 100;
        });
        assertEquals(22, computes.get());

        // Recipe snapshot replacement invalidates immediately
        cache.getOrCompute(player, 101, 0x5678L, recipesV2, "emerald:0", () -> {
            computes.incrementAndGet();
            return 101;
        });
        assertEquals(23, computes.get());

        // Different player instance invalidates immediately
        var otherPlayer = new Object();
        cache.getOrCompute(otherPlayer, 101, 0x5678L, recipesV2, "emerald:0", () -> {
            computes.incrementAndGet();
            return 102;
        });
        assertEquals(24, computes.get());
    }

    @Test
    void enforcesMaxEntriesPerTickBound() {
        var cache = new TickPreviewCache<Integer, Integer>();
        var player = new Object();
        var recipes = List.of();
        var computes = new AtomicInteger();

        for (int i = 0; i < TickPreviewCache.MAX_ENTRIES_PER_TICK + 50; i++) {
            int key = i;
            cache.getOrCompute(player, 1, 42L, recipes, key, () -> {
                computes.incrementAndGet();
                return key;
            });
        }
        assertEquals(TickPreviewCache.MAX_ENTRIES_PER_TICK + 50, computes.get());

        // First cached entry is still cached
        cache.getOrCompute(player, 1, 42L, recipes, 0, () -> {
            computes.incrementAndGet();
            return 0;
        });
        assertEquals(TickPreviewCache.MAX_ENTRIES_PER_TICK + 50, computes.get());
    }
}
