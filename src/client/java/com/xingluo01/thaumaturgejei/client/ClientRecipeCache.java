package com.xingluo01.thaumaturgejei.client;

import net.minecraft.world.item.crafting.RecipeMap;

/**
 * 客户端配方集缓存（仅客户端）。
 *
 * <p>26.1.2 客户端不再持有完整 {@code RecipeManager}，配方由 NeoForge 的
 * {@code RecipesReceivedEvent} 下发；这里保存最近一次同步到的 {@link RecipeMap}，
 * 供 main 侧索引重建读取。
 */
final class ClientRecipeCache {
    private static volatile RecipeMap recipeMap = RecipeMap.EMPTY;

    private ClientRecipeCache() {}

    static void update(RecipeMap map) {
        recipeMap = map == null ? RecipeMap.EMPTY : map;
    }

    static void clear() {
        recipeMap = RecipeMap.EMPTY;
    }

    static RecipeMap recipeMap() {
        return recipeMap;
    }
}