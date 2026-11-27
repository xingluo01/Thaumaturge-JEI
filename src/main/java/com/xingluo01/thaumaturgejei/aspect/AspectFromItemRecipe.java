package com.xingluo01.thaumaturgejei.aspect;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * JEI「从物品提取要素」页的一条参考数据：一件物品，以及它蒸馏时能给出的要素与数量。
 *
 * <p>与 Thaumaturge 自带的「从物品堆提取要素」页方向相反：那边按要素归组、列出含有它的物品，
 * 这里按物品归组、列出它能提出的要素。数量与 {@code AspectIndexAccess} 给要素蒸馏编码器的同一套数据一致。
 *
 * @param source 蒸馏原料
 * @param aspects 蒸馏产物（已过滤非正数量并截断到每页上限）
 */
public record AspectFromItemRecipe(ItemStack source, List<AspectInstance> aspects) {
}
