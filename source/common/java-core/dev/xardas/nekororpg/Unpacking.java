package dev.xardas.nekororpg;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Items that can be packed into a block of themselves (9 carrots into a crate, dried kelp into a block...).
 * Crafting them is mostly unpacking such a block, so it gives no Cooking XP and no extra output: otherwise
 * packing and unpacking again and again would make XP and food from nothing.
 */
public final class Unpacking {
    private static final Map<Item, Boolean> CACHE = new ConcurrentHashMap<>();

    private Unpacking() { }

    static void clearCache() {
        CACHE.clear();
    }

    public static boolean packable(ServerLevel level, ItemStack stack) {
        return CACHE.computeIfAbsent(stack.getItem(), item -> scan(level, item));
    }

    /** A crafting recipe whose ingredients (at least two) are all this item. */
    private static boolean scan(ServerLevel level, Item item) {
        ItemStack probe = new ItemStack(item);
        for (RecipeHolder<?> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            int count = 0;
            boolean all = true;
            for (Ingredient ingredient : holder.value().getIngredients()) {
                if (ingredient.isEmpty()) continue;
                count++;
                if (!ingredient.test(probe)) {
                    all = false;
                    break;
                }
            }
            if (all && count >= 2) return true;
        }
        return false;
    }
}
