package com.xingluo01.thaumaturgejei.wand;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandCap;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandEconomy;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * 杖端与杖柄/杖芯的只读目录。
 *
 * <p>法杖体系分法杖、手杖、权杖三类：法杖与权杖使用杖柄，手杖使用杖芯。部件数据都在上游
 * 注册表里（{@code TTWandParts.caps()} / {@code TTWandParts.rods()}），不复制部件表也不缓存
 * 跨世界状态；物品只用于在 JEI 里展示与检索。木杖柄在上游没有对应物品，装配配方映射为原版
 * {@code minecraft:stick}，本目录采用同一映射。
 *
 * <p>{@code pech_wand} 不属于法杖体系，也不参与杖端/杖柄组合，因此不进入本目录。
 *
 * @see docs/WAND_PARTS.md
 */
public final class WandPartsCatalog {
    /** 页面类型：杖端、杖柄与杖芯。 */
    public enum Kind {
        CAP,
        ROD
    }

    /**
     * 杖柄/杖芯的自充描述。
     *
     * @param aspect        固定自充的原初要素；随机或无法确定时为 null
     * @param randomPrimal  是否每次随机一种原初要素
     * @param visPerCharge  每次自充补充的 Vis 数（上游固定补 1 Vis）
     * @param intervalTicks 两次自充之间的 tick 间隔
     */
    public record SelfCharge(
            @Nullable ResourceKey<IAspect> aspect,
            boolean randomPrimal,
            int visPerCharge,
            int intervalTicks) {}

    /**
     * 一页法杖部件参考。只读快照，{@code item} / {@code preview} 均只含 1 个。
     *
     * @param id         部件注册 id
     * @param kind       页面类型
     * @param item       杖端或杖柄/杖芯物品
     * @param preview    示例成品（装配配方不存在时仅作展示）
     * @param cap        杖端数据（仅 {@link Kind#CAP}）
     * @param rod        杖柄/杖芯数据（仅 {@link Kind#ROD}）
     * @param selfCharge 自充描述（仅 {@link Kind#ROD}，无自充为 null）
     */
    public record WandPage(
            Identifier id,
            Kind kind,
            ItemStack item,
            ItemStack preview,
            @Nullable WandCap cap,
            @Nullable WandRod rod,
            @Nullable SelfCharge selfCharge) {
        public WandPage {
            item = single(item);
            preview = single(preview);
        }
    }

    /** 不可变目录快照。 */
    public record Snapshot(List<WandPage> caps, List<WandPage> rods) {
        public static final Snapshot EMPTY = new Snapshot(List.of(), List.of());

        public int capCount() {
            return caps.size();
        }

        public int rodCount() {
            return rods.size();
        }
    }

    private volatile Snapshot snapshot = Snapshot.EMPTY;

    public Snapshot snapshot() {
        return snapshot;
    }

    /**
     * 重建目录快照。只扫描物品与部件注册表，不访问世界与玩家状态。
     */
    public Snapshot rebuild() {
        Map<Identifier, WandCap> capsById = new LinkedHashMap<>();
        Map<Identifier, ItemStack> capStacks = new LinkedHashMap<>();
        Map<Identifier, WandRod> rodsById = new LinkedHashMap<>();
        Map<Identifier, ItemStack> rodStacks = new LinkedHashMap<>();

        // 木杖柄没有对应的 ItemWandRod，装配配方用原版木棍代替；先放入以保持“木→大木→…”的展示顺序。
        Identifier woodId = TTWandParts.rods().getKey(TTWandParts.ROD_WOOD.get());
        if (woodId != null) {
            rodsById.put(woodId, TTWandParts.ROD_WOOD.get());
            rodStacks.put(woodId, new ItemStack(Items.STICK));
        }

        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof ItemWandCap capItem) {
                WandCap cap = capItem.cap();
                Identifier id = cap == null ? null : TTWandParts.caps().getKey(cap);
                if (id != null) {
                    capsById.putIfAbsent(id, cap);
                    capStacks.putIfAbsent(id, new ItemStack(item));
                }
            } else if (item instanceof ItemWandRod rodItem) {
                WandRod rod = rodItem.rod();
                Identifier id = rod == null ? null : TTWandParts.rods().getKey(rod);
                if (id != null) {
                    rodsById.putIfAbsent(id, rod);
                    rodStacks.putIfAbsent(id, new ItemStack(item));
                }
            }
        }

        WandRod woodRod = TTWandParts.ROD_WOOD.get();
        WandCap ironCap = TTWandParts.CAP_IRON.get();

        List<WandPage> caps = new ArrayList<>(capsById.size());
        for (Map.Entry<Identifier, WandCap> entry : capsById.entrySet()) {
            ItemStack preview = ItemWand.create(TTItems.WAND.get(), entry.getValue(), woodRod, false);
            caps.add(new WandPage(
                    entry.getKey(),
                    Kind.CAP,
                    capStacks.get(entry.getKey()),
                    preview,
                    entry.getValue(),
                    null,
                    null));
        }

        List<WandPage> rods = new ArrayList<>(rodsById.size());
        for (Map.Entry<Identifier, WandRod> entry : rodsById.entrySet()) {
            WandRod rod = entry.getValue();
            ItemStack preview = ItemWand.create(TTItems.WAND.get(), ironCap, rod, false);
            rods.add(new WandPage(
                    entry.getKey(),
                    Kind.ROD,
                    rodStacks.get(entry.getKey()),
                    preview,
                    null,
                    rod,
                    selfChargeOf(entry.getKey(), rod)));
        }

        Snapshot next = new Snapshot(List.copyOf(caps), List.copyOf(rods));
        snapshot = next;
        return next;
    }

    /**
     * 读取杖柄/杖芯的自充行为。
     *
     * <p>上游 {@code WandRod.onUpdate()} 只暴露回调对象，未公开具体要素与周期字段；
     * 内置杖柄/杖芯按注册 id 对应到 {@link TTAspects} 的原初要素并读 {@link WandEconomy} 周期，
     * 未知的第三方自充部件降级为通用“有自充”描述。
     */
    private static @Nullable SelfCharge selfChargeOf(Identifier id, WandRod rod) {
        if (rod.onUpdate() == null) {
            return null;
        }
        int visPerCharge = 1;
        if (rod == TTWandParts.STAFF_PRIMAL.get()) {
            return new SelfCharge(
                    null, true, visPerCharge, WandEconomy.PRIMAL_SELF_CHARGE_INTERVAL_TICKS);
        }
        ResourceKey<IAspect> aspect = switch (id.getPath()) {
            case "obsidian", "obsidian_staff" -> TTAspects.TERRA;
            case "blaze", "blaze_staff" -> TTAspects.IGNIS;
            case "ice", "ice_staff" -> TTAspects.AQUA;
            case "quartz", "quartz_staff" -> TTAspects.ORDO;
            case "bone", "bone_staff" -> TTAspects.PERDITIO;
            case "reed", "reed_staff" -> TTAspects.AER;
            default -> null;
        };
        return new SelfCharge(aspect, false, visPerCharge, WandEconomy.ROD_SELF_CHARGE_INTERVAL_TICKS);
    }

    private static ItemStack single(ItemStack stack) {
        return stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
    }
}