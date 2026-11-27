package com.xingluo01.thaumaturgejei.aspect;

import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.world.item.ItemStack;

/**
 * 「从物品提取要素」页的只读目录：按物品读取上游 {@link AspectIndexAccess}，不做研究状态判定。
 *
 * <p>数据源与 Thaumaturge 自己的要素页、要素蒸馏编码器完全相同，因此 JEI 上显示的数量就是
 * 编码器会用到的数量。本目录不复制要素表，也不缓存跨世界状态；JEI 注册或 reload 时重建一次即可。
 */
public final class AspectFromItemCatalog {
    /** 一页最多排 18 个要素：两行九列，再多截断。 */
    public static final int MAX_ASPECTS = 18;

    private static List<AspectFromItemRecipe> recipes = List.of();

    private AspectFromItemCatalog() {}

    /** 重建目录；返回本轮条目，同时更新供布局自检使用的快照。 */
    public static List<AspectFromItemRecipe> rebuild(IRecipeRegistration registration) {
        List<AspectFromItemRecipe> rebuilt = collect(registration);
        recipes = rebuilt;
        return rebuilt;
    }

    /** 当前目录快照；未注册时为空列表。 */
    public static List<AspectFromItemRecipe> recipes() {
        return recipes;
    }

    private static List<AspectFromItemRecipe> collect(IRecipeRegistration registration) {
        List<AspectFromItemRecipe> collected = new ArrayList<>();
        for (ItemStack stack : registration.getIngredientManager().getAllIngredients(VanillaTypes.ITEM_STACK)) {
            if (stack.isEmpty()) {
                continue;
            }
            AspectList composition = AspectIndexAccess.of(stack);
            if (composition == null || composition.isEmpty()) {
                continue;
            }
            List<AspectInstance> aspects = new ArrayList<>(composition.entries().size());
            for (AspectInstance entry : composition.entries()) {
                if (entry.amount() > 0 && aspects.size() < MAX_ASPECTS) {
                    aspects.add(new AspectInstance(entry.aspect(), entry.amount()));
                }
            }
            if (!aspects.isEmpty()) {
                collected.add(new AspectFromItemRecipe(stack.copyWithCount(1), List.copyOf(aspects)));
            }
        }
        return List.copyOf(collected);
    }
}
