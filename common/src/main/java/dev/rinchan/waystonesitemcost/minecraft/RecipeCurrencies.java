package dev.rinchan.waystonesitemcost.minecraft;

import dev.rinchan.waystonesitemcost.config.PaymentConfig;
import dev.rinchan.waystonesitemcost.payment.CraftingDenominations;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Normalizes active crafting recipes; Minecraft API differences live in RecipeAccess. */
public final class RecipeCurrencies {
    private RecipeCurrencies() {}

    private static final Map<Object, List<CraftingDenominations.Recipe>> cache = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Object, List<CraftingDenominations.Recipe>> client = Collections.synchronizedMap(new WeakHashMap<>());

    public static void receive(Player player, List<CraftingDenominations.Recipe> recipes) {
        client.put(player.level(), List.copyOf(recipes));
    }

    public static void invalidateAll() {
        cache.clear();
    }

    public static void invalidate(Object cacheKey) {
        if (cacheKey != null) {
            cache.remove(cacheKey);
        }
    }

    public record Recipe(ItemStack result, List<ItemStack[]> ingredients) {}

    public static List<CraftingDenominations.Recipe> recipes(Player player) {
        if (!PaymentConfig.recipePayments()) return List.of();
        if (player.level().isClientSide()) return client.getOrDefault(player.level(), List.of());
        Object key = RecipeAccess.cacheKey(player);
        if (key == null) return List.of();
        var previous = cache.get(key);
        if (previous != null) return previous;

        var source = RecipeAccess.all(player);
        var result = new ArrayList<CraftingDenominations.Recipe>();
        for (var holder : source) {
            var denomination = RecipeAccess.readDenomination(holder, player);
            if (denomination != null) {
                result.add(denomination);
            }
        }
        var immutable = List.copyOf(result);
        cache.put(key, immutable);
        return immutable;
    }

    public static boolean same(ItemStack left, ItemStack right) {
        return RecipeAccess.same(left, right);
    }

    public static boolean plain(ItemStack stack) {
        return RecipeAccess.plain(stack);
    }

    public static Item item(String id) {
        return RecipeAccess.item(id);
    }

    public static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
