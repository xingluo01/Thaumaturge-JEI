package com.xingluo01.thaumaturgejei.research;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * JEI 研究页的 recipe 载体：一个 (条目, 阶段) 对应一页，分离持有研究前与研究后两类关联物品。
 *
 * <p>{@code beforeItems} 为推进研究前的需求材料或非成果展示图标（绑定 INPUT 槽，U 键命中）；
 * {@code afterItems} 为研究解锁后的配方产出与成果物品（绑定 OUTPUT 槽，R 键命中，
 * 在阶段未完成前临时不可见并由上游未知问号占位）。页面标题与正文全部由 {@link DisclosureGate}
 * 在绘制时按当前玩家状态实时判定，不预渲染任何可剧透文本。
 */
public record ResearchPage(
        ResourceLocation entryId,
        int stageIndex,
        List<ItemStack> beforeItems,
        List<ItemStack> afterItems) {
    public ResearchPage {
        beforeItems = List.copyOf(beforeItems);
        afterItems = List.copyOf(afterItems);
    }

    public boolean hasBeforeItems() {
        return !beforeItems.isEmpty();
    }

    public boolean hasAfterItems() {
        return !afterItems.isEmpty();
    }
}
