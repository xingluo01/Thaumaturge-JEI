package com.xingluo01.thaumaturgejei.golem;

import com.leclowndu93150.thaumaturge.api.golems.GolemTrait;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.content.golem.GolemProperties;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTGolemParts;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 傀儡材料的只读目录。
 *
 * <p>材料数据都来自上游 {@code TTGolemParts.materials()} 注册表：生命加成、护甲、基础近战伤害、
 * 基础材料、机构、材料特性与解锁研究。这里不复制材料表，也不缓存跨世界状态；页面只展示
 * 材料自身贡献，最终傀儡数值仍由头部、臂部、腿部、附加组件与等级共同决定。
 *
 * <p>示例成品使用傀儡放置物品（{@code TTItems.GOLEM_PLACER}）搭配默认部件生成，只用于在
 * JEI 的预览槽里展示材料外观与特性，不代表实际产出物品。
 *
 * @see docs/GOLEM_MATERIALS.md
 */
public final class GolemMaterialCatalog {
    /**
     * 上游 {@code GolemProperties.BASE_SHARE} 的镜像：每种材料固定消耗 2 份基础材料。
     * 该常量为私有，项目硬约定不反射上游，因此在此同步并注明来源。
     */
    private static final int BASE_ITEM_COUNT = 2;

    /**
     * 上游 {@code GolemStats.BASE_HEALTH} 的镜像：材料生命加成叠加在该基础值上。
     * 该常量为私有，项目硬约定不反射上游，因此在此同步并注明来源。
     */
    private static final int BASE_HEALTH = 10;

    /**
     * 一页傀儡材料参考。只读快照；{@code base} 已按上游倍率放大数量。
     *
     * @param id          材料注册 id
     * @param health      仅材料参与时的生命上限（基础生命 + 材料加成）
     * @param healthBonus 材料生命加成
     * @param armor       材料基础护甲
     * @param damage      材料基础近战伤害（需具备战斗能力才生效）
     * @param base        基础材料（数量已按上游材料倍率放大）
     * @param mechanism   机构
     * @param preview     示例傀儡（默认部件，仅作预览）
     * @param research    解锁该材料的研究条目；为空表示始终可用
     * @param traits      材料提供的特性 id
     */
    public record GolemPage(
            ResourceLocation id,
            int health,
            int healthBonus,
            int armor,
            int damage,
            ItemStack base,
            ItemStack mechanism,
            ItemStack preview,
            List<ResourceLocation> research,
            List<ResourceLocation> traits) {
        public GolemPage {
            base = base == null || base.isEmpty() ? ItemStack.EMPTY : base.copy();
            mechanism = mechanism == null || mechanism.isEmpty() ? ItemStack.EMPTY : mechanism.copy();
            preview = single(preview);
            research = research == null ? List.of() : List.copyOf(research);
            traits = traits == null ? List.of() : List.copyOf(traits);
        }
    }

    private volatile List<GolemPage> pages = List.of();

    public List<GolemPage> pages() {
        return pages;
    }

    /** 重建目录快照。只扫描上游材料注册表，不访问世界与玩家状态。 */
    public List<GolemPage> rebuild() {
        List<GolemPage> next = new ArrayList<>();
        for (GolemMaterial material : TTGolemParts.materials()) {
            ResourceLocation id = TTGolemParts.materials().getKey(material);
            if (id == null) {
                continue;
            }
            int healthBonus = material.healthMod();
            ItemStack base = material.base();
            ItemStack baseStack = base.isEmpty()
                    ? ItemStack.EMPTY
                    : base.copyWithCount(base.getCount() * BASE_ITEM_COUNT);
            next.add(new GolemPage(
                    id,
                    BASE_HEALTH + healthBonus,
                    healthBonus,
                    material.armor(),
                    material.damage(),
                    baseStack,
                    material.mechanism(),
                    previewStack(material),
                    material.research(),
                    traitIds(material)));
        }
        List<GolemPage> snapshot = List.copyOf(next);
        pages = snapshot;
        return snapshot;
    }

    private static ItemStack previewStack(GolemMaterial material) {
        ItemStack stack = new ItemStack(TTItems.GOLEM_PLACER.get());
        stack.set(
                TTDataComponents.GOLEM_PROPERTIES.get(),
                GolemProperties.createDefault().withMaterial(material).withRank(0));
        return stack;
    }

    private static List<ResourceLocation> traitIds(GolemMaterial material) {
        LinkedHashSet<ResourceLocation> ids = new LinkedHashSet<>();
        for (Holder<GolemTrait> trait : material.traits()) {
            trait.unwrapKey().map(ResourceKey::location).ifPresent(ids::add);
        }
        return List.copyOf(ids);
    }

    private static ItemStack single(ItemStack stack) {
        return stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
    }
}