package com.xingluo01.thaumaturgejei.stability;

import com.leclowndu93150.thaumaturge.api.infusion.IInfusionStabiliser;
import com.leclowndu93150.thaumaturge.content.decor.BlockCandle;
import com.leclowndu93150.thaumaturge.content.decor.BlockCandleHolder;
import com.leclowndu93150.thaumaturge.registry.TTBlockTags;
import com.xingluo01.thaumaturgejei.ThaumaturgeJei;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.Block;

/**
 * 注魔稳定物动态收集目录。
 *
 * <p>不在代码中硬编码任何原生物品清单：每次重建时动态扫描 {@link BuiltInRegistries#BLOCK}，
 * 汇总命中 {@link TTBlockTags#INFUSION_STABILISERS} 方块标签（支持数据包扩展）或实现
 * {@link IInfusionStabiliser} 的全部方块，
 * 按基础稳定值与衰减归属规则分组，供 JEI 注魔稳定物概览类别展示。
 *
 * @see docs/INFUSION_STABILITY.md
 */
public final class StabilityCatalog {
    private record GroupKey(int scaledAmount, StabilityGroup.SharingRule rule) {}

    private record Snapshot(List<StabilityGroup> groups, int itemCount) {
        static final Snapshot EMPTY = new Snapshot(List.of(), 0);
    }

    /** 浮点基础值按 10000 倍取整量化，避免浮点微小误差把相同公式拆成两组。 */
    private static final float AMOUNT_QUANTIZATION = 10_000.0f;

    private volatile Snapshot snapshot = Snapshot.EMPTY;

    /** 重新扫描方块注册表与标签，构建最新稳定物分组快照。 */
    public void rebuild() {
        Map<GroupKey, List<Block>> groupedBlocks = new LinkedHashMap<>();

        for (Block block : BuiltInRegistries.BLOCK) {
            Holder<Block> holder = BuiltInRegistries.BLOCK.wrapAsHolder(block);
            boolean inTag = holder.is(TTBlockTags.INFUSION_STABILISERS);
            boolean isStabiliser = block instanceof IInfusionStabiliser;
            if (!inTag && !isStabiliser) {
                continue;
            }
            Item item = block.asItem();
            if (item == Items.AIR) {
                continue;
            }

            float baseAmount = isStabiliser
                    ? readBaseAmount((IInfusionStabiliser) block)
                    : IInfusionStabiliser.DEFAULT_STABILIZATION;
            if (!Float.isFinite(baseAmount) || baseAmount <= 0.0f) {
                continue;
            }

            StabilityGroup.SharingRule rule = classifyRule(block);
            int quantized = Math.round(baseAmount * AMOUNT_QUANTIZATION);
            if (quantized <= 0) {
                continue;
            }
            GroupKey key = new GroupKey(quantized, rule);
            groupedBlocks.computeIfAbsent(key, ignored -> new ArrayList<>()).add(block);
        }

        List<Map.Entry<GroupKey, List<Block>>> sortedEntries = new ArrayList<>(groupedBlocks.entrySet());
        sortedEntries.sort(Comparator.<Map.Entry<GroupKey, List<Block>>>comparingInt(
                        entry -> entry.getKey().scaledAmount())
                .reversed()
                .thenComparingInt(entry -> entry.getKey().rule().ordinal()));

        List<StabilityGroup> groups = new ArrayList<>(sortedEntries.size());
        Set<Item> allItems = new LinkedHashSet<>();

        for (Map.Entry<GroupKey, List<Block>> entry : sortedEntries) {
            GroupKey key = entry.getKey();
            float baseAmount = key.scaledAmount() / AMOUNT_QUANTIZATION;
            List<Item> dedupedItems = dedupeAndSortItems(entry.getValue());
            if (dedupedItems.isEmpty()) {
                continue;
            }
            List<ItemStack> stacks = new ArrayList<>(dedupedItems.size());
            for (Item item : dedupedItems) {
                stacks.add(new ItemStack(item));
                allItems.add(item);
            }
            String groupId = key.rule().name().toLowerCase(java.util.Locale.ROOT) + ":" + key.scaledAmount();
            groups.add(new StabilityGroup(groupId, baseAmount, key.rule(), stacks));
        }

        snapshot = new Snapshot(List.copyOf(groups), allItems.size());
    }

    /** 当前环境下全部稳定物公式分组。 */
    public List<StabilityGroup> groups() {
        return snapshot.groups();
    }

    /** 去重后的可展示稳定物物品总数。 */
    public int itemCount() {
        return snapshot.itemCount();
    }

    private static float readBaseAmount(IInfusionStabiliser stabiliser) {
        try {
            return stabiliser.getStabilizationAmount(null, null);
        } catch (RuntimeException exception) {
            // 第三方实现若在 getStabilizationAmount 中解引用 Level/BlockPos，则在无世界上下文时安全回退标准值 0.1。
            ThaumaturgeJei.LOGGER.debug(
                    "稳定物 {} 读取无上下文 getStabilizationAmount 失败，回退默认值 {}",
                    stabiliser.getClass().getName(),
                    IInfusionStabiliser.DEFAULT_STABILIZATION,
                    exception);
            return IInfusionStabiliser.DEFAULT_STABILIZATION;
        }
    }

    private static StabilityGroup.SharingRule classifyRule(Block block) {
        if (block instanceof AbstractSkullBlock) {
            return StabilityGroup.SharingRule.SKULL_SHARED;
        }
        if (block instanceof BlockCandleHolder) {
            return StabilityGroup.SharingRule.CANDLE_HOLDER;
        }
        if (block instanceof BlockCandle) {
            return StabilityGroup.SharingRule.CANDLE_PER_COLOR;
        }
        return StabilityGroup.SharingRule.BLOCK_INDIVIDUAL;
    }

    private static List<Item> dedupeAndSortItems(List<Block> blocks) {
        Set<Item> unique = new LinkedHashSet<>();
        for (Block block : blocks) {
            Item item = block.asItem();
            if (item != Items.AIR) {
                unique.add(item);
            }
        }
        List<Item> sorted = new ArrayList<>(unique);
        sorted.sort(Comparator.comparing(StabilityCatalog::itemIdString));
        return sorted;
    }

    private static String itemIdString(Item item) {
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        return key == null ? "" : key.toString();
    }
}
