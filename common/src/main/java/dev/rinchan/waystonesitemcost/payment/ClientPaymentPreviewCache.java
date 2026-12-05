package dev.rinchan.waystonesitemcost.payment;

import dev.rinchan.waystonesitemcost.config.PaymentConfig;
import dev.rinchan.waystonesitemcost.minecraft.RecipeAccess;
import dev.rinchan.waystonesitemcost.minecraft.RecipeCurrencies;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Client-only per-tick preview cache for UI rendering (button affordability and hover tooltips).
 * Server-side paths bypass this cache completely so authoritative payment deductions always
 * read live inventory state.
 *
 * Uses only common Minecraft APIs (zero client-only class references) to preserve Dedicated Server isolation.
 */
public final class ClientPaymentPreviewCache {
    private static final int MAIN_INVENTORY_SIZE = ChangeSlotPlanner.MAIN_INVENTORY_SIZE;
    private static final Object NESTED_SCAN_KEY = new Object();

    private static final TickPreviewCache<Object, ItemPayment> PREVIEW_CACHE = new TickPreviewCache<>();
    private static final TickPreviewCache<Object, List<ItemStack>[]> NESTED_SCAN_CACHE = new TickPreviewCache<>();

    private ClientPaymentPreviewCache() {
    }

    public record ItemCost(ItemStack stack, int count) {}

    private record SingleKey(String itemId, int count) {}

    public static ItemPayment previewSingle(Player player, ItemStack currency, int count) {
        if (player == null || !player.level().isClientSide()) {
            var payment = ItemPayment.previewOnly(player, null);
            payment.charge(currency, count);
            return payment;
        }
        var recipes = RecipeCurrencies.recipes(player);
        long fingerprint = stateFingerprint(player);
        var nested = preScannedNested(player, fingerprint, recipes);
        if (currency.isEmpty() || !RecipeCurrencies.plain(currency)) {
            var payment = ItemPayment.previewOnly(player, nested);
            payment.charge(currency, count);
            return payment;
        }
        var key = new SingleKey(RecipeCurrencies.id(currency.getItem()), count);
        return PREVIEW_CACHE.getOrCompute(player, player.tickCount, fingerprint, recipes, key, () -> {
            var payment = ItemPayment.previewOnly(player, nested);
            payment.charge(currency, count);
            return payment;
        });
    }

    public static ItemPayment previewBatch(Player player, List<ItemCost> costs) {
        if (costs.size() == 1) {
            var only = costs.get(0);
            return previewSingle(player, only.stack(), only.count());
        }
        if (player == null || !player.level().isClientSide()) {
            var payment = ItemPayment.previewOnly(player, null);
            for (var cost : costs) {
                if (!payment.charge(cost.stack(), cost.count())) {
                    break;
                }
            }
            return payment;
        }
        var recipes = RecipeCurrencies.recipes(player);
        long fingerprint = stateFingerprint(player);
        var nested = preScannedNested(player, fingerprint, recipes);
        var keys = new ArrayList<SingleKey>(costs.size());
        boolean allPlain = true;
        for (var cost : costs) {
            if (cost.stack().isEmpty() || !RecipeCurrencies.plain(cost.stack())) {
                allPlain = false;
                break;
            }
            keys.add(new SingleKey(RecipeCurrencies.id(cost.stack().getItem()), cost.count()));
        }
        if (!allPlain) {
            var payment = ItemPayment.previewOnly(player, nested);
            for (var cost : costs) {
                if (!payment.charge(cost.stack(), cost.count())) {
                    break;
                }
            }
            return payment;
        }
        var batchKey = List.copyOf(keys);
        return PREVIEW_CACHE.getOrCompute(player, player.tickCount, fingerprint, recipes, batchKey, () -> {
            var payment = ItemPayment.previewOnly(player, nested);
            for (var cost : costs) {
                if (!payment.charge(cost.stack(), cost.count())) {
                    break;
                }
            }
            return payment;
        });
    }

    public static ItemPayment createClientPreview(Player player) {
        if (player == null || !player.level().isClientSide()) {
            return new ItemPayment(player);
        }
        var recipes = RecipeCurrencies.recipes(player);
        long fingerprint = stateFingerprint(player);
        var nested = preScannedNested(player, fingerprint, recipes);
        return ItemPayment.previewOnly(player, nested);
    }

    @SuppressWarnings("unchecked")
    private static List<ItemStack>[] preScannedNested(Player player, long fingerprint, List<CraftingDenominations.Recipe> recipes) {
        if (!PaymentConfig.searchNestedContainers()) {
            return null;
        }
        return NESTED_SCAN_CACHE.getOrCompute(player, player.tickCount, fingerprint, recipes, NESTED_SCAN_KEY, () -> {
            var inv = player.getInventory();
            int size = inv.getContainerSize();
            List<ItemStack>[] scanned = (List<ItemStack>[]) new List<?>[size];
            for (int slot = 0; slot < size; slot++) {
                if (slot >= MAIN_INVENTORY_SIZE && slot != 40) continue;
                var stack = inv.getItem(slot);
                if (!stack.isEmpty()) {
                    scanned[slot] = RecipeAccess.readNestedItems(stack);
                }
            }
            return scanned;
        });
    }

    private static long stateFingerprint(Player player) {
        var inv = player.getInventory();
        long h = 0x9E3779B97F4A7C15L;
        h = mix(h, inv.getTimesChanged());
        h = mix(h, player.getAbilities().instabuild ? 1 : 0);
        h = mix(h, PaymentConfig.recipePayments() ? 1 : 0);
        h = mix(h, PaymentConfig.searchNestedContainers() ? 1 : 0);
        int size = inv.getContainerSize();
        h = mix(h, size);
        for (int slot = 0; slot < size; slot++) {
            var stack = inv.getItem(slot);
            if (stack.isEmpty()) {
                h = mix(h, 0);
            } else {
                h = mix(h, System.identityHashCode(stack));
                h = mix(h, System.identityHashCode(stack.getItem()));
                h = mix(h, stack.getCount());
            }
        }
        return h;
    }

    private static long mix(long hash, int value) {
        return hash * 31L + value;
    }
}
