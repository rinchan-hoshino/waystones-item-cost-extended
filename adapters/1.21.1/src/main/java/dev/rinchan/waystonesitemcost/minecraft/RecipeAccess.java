package dev.rinchan.waystonesitemcost.minecraft;

import dev.rinchan.waystonesitemcost.payment.CraftingDenominations;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderSet;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

public final class RecipeAccess {
    private static final MethodHandle INGREDIENT_IS_CUSTOM;
    private static final MethodHandle INGREDIENT_GET_VALUES;
    private static final Class<?> ITEM_VALUE_CLASS;
    private static final MethodHandle ITEM_VALUE_ITEM;
    private static final Class<?> TAG_VALUE_CLASS;
    private static final MethodHandle TAG_VALUE_TAG;
    private static final MethodHandle VALUE_GET_ITEMS;

    static {
        MethodHandle isCustom = null;
        MethodHandle getValues = null;
        Class<?> itemValueClass = null;
        MethodHandle itemValueItem = null;
        Class<?> tagValueClass = null;
        MethodHandle tagValueTag = null;
        MethodHandle valueGetItems = null;
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            try {
                isCustom = lookup.findVirtual(Ingredient.class, "isCustom", MethodType.methodType(boolean.class));
            } catch (Throwable ignored) {
                isCustom = null;
            }
            Method getValuesMethod = Ingredient.class.getMethod("getValues");
            Class<?> valueClass = getValuesMethod.getReturnType().getComponentType();
            if (valueClass != null) {
                MethodHandle rawGetValues = lookup.unreflect(getValuesMethod)
                    .asType(MethodType.methodType(Object[].class, Ingredient.class));
                MethodHandle rawValueGetItems = lookup.unreflect(valueClass.getMethod("getItems"))
                    .asType(MethodType.methodType(Collection.class, Object.class));
                Class<?> ivClass = Class.forName(Ingredient.class.getName() + "$ItemValue");
                MethodHandle rawItem = lookup.unreflect(ivClass.getMethod("item"))
                    .asType(MethodType.methodType(ItemStack.class, Object.class));
                Class<?> tvClass = Class.forName(Ingredient.class.getName() + "$TagValue");
                MethodHandle rawTag = lookup.unreflect(tvClass.getMethod("tag"))
                    .asType(MethodType.methodType(TagKey.class, Object.class));
                getValues = rawGetValues;
                itemValueClass = ivClass;
                itemValueItem = rawItem;
                tagValueClass = tvClass;
                tagValueTag = rawTag;
                valueGetItems = rawValueGetItems;
            }
        } catch (Throwable ignored) {
            // Fabric / vanilla 1.21.1 keeps Ingredient.Value private and has no getValues(); fall back to getItems().
        }
        INGREDIENT_IS_CUSTOM = isCustom;
        INGREDIENT_GET_VALUES = getValues;
        ITEM_VALUE_CLASS = itemValueClass;
        ITEM_VALUE_ITEM = itemValueItem;
        TAG_VALUE_CLASS = tagValueClass;
        TAG_VALUE_TAG = tagValueTag;
        VALUE_GET_ITEMS = valueGetItems;
    }

    private RecipeAccess() {}

    public static boolean isLegacy1201() {
        return false;
    }

    public static String configExampleSnippet() {
        return "warpRequirements = [\n    \"add_item_cost(minecraft:emerald, 1)\"\n]";
    }

    public static Object cacheKey(Player player) {
        return player.level().getRecipeManager();
    }

    public static Collection<RecipeHolder<?>> all(Player player) {
        return player.level().getRecipeManager().getRecipes();
    }

    public static RecipeCurrencies.Recipe read(RecipeHolder<?> holder, Player player) {
        var recipe = holder.value();
        if (recipe.getClass() != ShapedRecipe.class && recipe.getClass() != ShapelessRecipe.class) return null;
        return new RecipeCurrencies.Recipe(
            recipe.getResultItem(player.level().registryAccess()),
            recipe.getIngredients().stream().map(Ingredient::getItems).toList()
        );
    }

    public static CraftingDenominations.Recipe readDenomination(RecipeHolder<?> holder, Player player) {
        var recipe = holder.value();
        Class<?> cls = recipe.getClass();
        if (cls != ShapedRecipe.class && cls != ShapelessRecipe.class) return null;

        ItemStack resultStack = recipe.getResultItem(player.level().registryAccess());
        if (!plain(resultStack)) return null;

        NonNullList<Ingredient> ingredients = recipe.getIngredients();
        Item input = null;
        int count = 0;

        for (int i = 0, n = ingredients.size(); i < n; i++) {
            Ingredient ingredient = ingredients.get(i);
            if (ingredient == null || ingredient.isEmpty()) continue;

            Item single = extractSinglePlainItem(ingredient);
            if (single == Items.AIR) return null;
            if (single == null) continue;
            if (input != null && input != single) return null;
            input = single;
            count++;
        }

        if (input == null) return null;
        return new CraftingDenominations.Recipe(
            RecipeCurrencies.id(input),
            count,
            RecipeCurrencies.id(resultStack.getItem()),
            resultStack.getCount()
        );
    }

    /**
     * Returns:
     * - {@code null} if the ingredient resolves to 0 items (skip empty slot);
     * - {@link Items#AIR} if it resolves to &gt;1 items or any non-plain ItemStack;
     * - the single plain {@link Item} otherwise.
     */
    private static Item extractSinglePlainItem(Ingredient ingredient) {
        if (INGREDIENT_GET_VALUES != null) {
            try {
                boolean isCustom = INGREDIENT_IS_CUSTOM != null && (boolean) INGREDIENT_IS_CUSTOM.invokeExact(ingredient);
                if (!isCustom) {
                    Object[] values = (Object[]) INGREDIENT_GET_VALUES.invokeExact(ingredient);
                    return extractFromValues(values);
                }
            } catch (Throwable ignored) {
                // Fall back to getItems() below.
            }
        }
        ItemStack[] choices = ingredient.getItems();
        if (choices.length == 0) return null;
        if (choices.length != 1 || !plain(choices[0])) return Items.AIR;
        return choices[0].getItem();
    }

    @SuppressWarnings("unchecked")
    private static Item extractFromValues(Object[] values) throws Throwable {
        if (values == null || values.length == 0) return null;
        Item candidate = null;
        int matched = 0;

        for (Object value : values) {
            if (ITEM_VALUE_CLASS.isInstance(value)) {
                ItemStack stack = (ItemStack) ITEM_VALUE_ITEM.invokeExact(value);
                if (stack == null || stack.isEmpty()) continue;
                matched++;
                if (matched > 1 || !plain(stack)) return Items.AIR;
                candidate = stack.getItem();
            } else if (TAG_VALUE_CLASS.isInstance(value)) {
                TagKey<Item> tag = (TagKey<Item>) TAG_VALUE_TAG.invokeExact(value);
                Optional<HolderSet.Named<Item>> tagOpt = BuiltInRegistries.ITEM.getTag(tag);
                if (tagOpt.isEmpty()) continue;
                HolderSet.Named<Item> holders = tagOpt.get();
                int size = holders.size();
                if (size == 0) continue;
                if (size > 1) return Items.AIR;
                Item item = holders.get(0).value();
                if (item == Items.AIR) continue;
                matched++;
                if (matched > 1) return Items.AIR;
                candidate = item;
            } else {
                Collection<?> stacks = (Collection<?>) VALUE_GET_ITEMS.invokeExact(value);
                for (Object rawStack : stacks) {
                    if (!(rawStack instanceof ItemStack stack) || stack.isEmpty()) continue;
                    matched++;
                    if (matched > 1 || !plain(stack)) return Items.AIR;
                    candidate = stack.getItem();
                }
            }
        }
        return matched == 0 ? null : candidate;
    }

    public static boolean same(ItemStack left, ItemStack right) {
        return ItemStack.isSameItemSameComponents(left, right);
    }

    public static boolean plain(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getComponentsPatch().isEmpty()) return true;
        return same(stack, new ItemStack(stack.getItem()));
    }

    public static void sendOverlayMessage(Player player, Component message) {
        player.displayClientMessage(message, true);
    }

    public static Item item(String id) {
        var key = ResourceLocation.tryParse(id);
        return key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
    }

    public static List<ItemStack> readNestedItems(ItemStack container) {
        if (container.isEmpty()) return null;
        BundleContents bundle = container.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty()) {
            var out = new ArrayList<ItemStack>();
            for (var stack : bundle.itemsCopy()) {
                out.add(stack);
            }
            return out;
        }
        ItemContainerContents box = container.get(DataComponents.CONTAINER);
        if (box != null && box != ItemContainerContents.EMPTY) {
            NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
            box.copyInto(items);
            return new ArrayList<>(items);
        }
        return null;
    }

    public static void writeNestedItems(ItemStack container, List<ItemStack> items) {
        if (container.isEmpty() || items == null) return;
        if (container.has(DataComponents.BUNDLE_CONTENTS)) {
            var nonEmpty = new ArrayList<ItemStack>();
            for (var stack : items) {
                if (!stack.isEmpty()) nonEmpty.add(stack);
            }
            container.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(nonEmpty));
            return;
        }
        if (container.has(DataComponents.CONTAINER)) {
            container.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        }
    }
}
