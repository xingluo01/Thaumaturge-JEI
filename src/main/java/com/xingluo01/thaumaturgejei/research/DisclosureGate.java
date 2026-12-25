package com.xingluo01.thaumaturgejei.research;

import com.leclowndu93150.thaumaturge.api.capability.PlayerResearch;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.research.CategoryComponents;
import com.leclowndu93150.thaumaturge.api.research.IResearchCategory;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.IResearchStage;
import com.leclowndu93150.thaumaturge.api.research.ResearchParent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 研究披露的单一门控判定。所有 JEI 页的标题行、正文行、独立槽位可见性与占位提示都从这里取，
 * 禁止在类别、tooltip 里另写一套。
 *
 * <p>结合前置封锁链与阶段进度，每页对当前玩家落入三种明确状态（{@link DisclosureState}）：
 * <ul>
 *   <li>{@link DisclosureState#LOCKED}：前置封锁未通或尚未进入该阶段，整页遮蔽且研究后物品隐藏；</li>
 *   <li>{@link DisclosureState#UNLOCKED_INCOMPLETE}：前置已通或已解锁该阶段但尚未完成，
 *       研究后物品临时不可见（由上游未知问号图标占位）；尚未在手册解锁时标题与正文仍保持遮蔽；</li>
 *   <li>{@link DisclosureState#COMPLETED}：本阶段已完成（整条完成或阶段进度已越过本阶段），
 *       标题、正文与研究后物品全部可见。</li>
 * </ul>
 *
 * <p>上游研究正文用字面 {@code <BR>} 作段落分隔（`assets/thaumaturge/lang/*.json` 里有 285 处），
 * 这里按它切行交给 JEI 的换行绘制，避免把标记原样显示出来。
 *
 * @see docs/RESEARCH_DISCLOSURE.md
 */
public final class DisclosureGate {
    /** 单个研究页对当前玩家的披露状态。 */
    public enum DisclosureState {
        /** 前置研究未满足、前序阶段未达或玩家研究数据不可用。 */
        LOCKED,
        /** 前置封锁链已满足或已解锁当前阶段，但本阶段尚未完成；研究后物品临时不可见。 */
        UNLOCKED_INCOMPLETE,
        /** 本阶段已完成，研究文本与研究后物品全部可见。 */
        COMPLETED
    }

    /** 研究页顶部标题与所属研究篇章（大章）文本载体；未解锁时均为原生遮蔽文本。 */
    public record PageHeader(Component title, Component category) {}

    /** 上游研究正文的段落分隔标记。 */
    private static final String PARAGRAPH_BREAK = "<BR>";
    /** 未解锁标题：上游原生 key，不自造占位符。 */
    private static final Component UNKNOWN_TITLE =
            Component.translatable("tooltip.thaumaturge.aspect.unknown.short");
    /** 未解锁正文：上游原生 key。 */
    private static final Component UNKNOWN_BODY =
            Component.translatable("tooltip.thaumaturge.aspect.unknown.desc");
    /** 前置已满足但尚未在手册解锁时的通用状态提示（不泄露任何条目名或数值）。 */
    private static final Component PREREQUISITES_MET_HINT =
            Component.translatable("jei.thaumaturge_jei.status.prerequisites_met")
                    .withStyle(ChatFormatting.GRAY);
    /** 独立槽位角色标注（外置 i18n）。 */
    private static final Component SLOT_BEFORE_LABEL =
            Component.translatable("jei.thaumaturge_jei.slot.before").withStyle(ChatFormatting.GRAY);
    private static final Component SLOT_AFTER_LABEL =
            Component.translatable("jei.thaumaturge_jei.slot.after").withStyle(ChatFormatting.GRAY);
    /** 标题行与正文之间的空行。 */
    private static final Component BLANK = Component.literal("");
    /** 未知研究后物品占位槽的悬停提示（复用上游原生 key）。 */
    private static final List<Component> UNKNOWN_ITEM_TOOLTIP = List.of(UNKNOWN_TITLE, UNKNOWN_BODY);

    private DisclosureGate() {}

    /** 判定某研究页对当前玩家的披露三态。 */
    public static DisclosureState stateOf(
            Player player, ResourceLocation entryId, int stageIndex, IResearchEntry entry, IResearchStage stage) {
        if (entryId == null || entry == null || stage == null || stageIndex < 0 || stageIndex >= entry.stages().size()) {
            return DisclosureState.LOCKED;
        }
        PlayerResearch research = researchOf(player);
        if (research == null) {
            return DisclosureState.LOCKED;
        }
        if (isStageCompleted(research, entryId, stageIndex)) {
            return DisclosureState.COMPLETED;
        }
        if (research.hasReachedStage(entryId, stageIndex)) {
            return DisclosureState.UNLOCKED_INCOMPLETE;
        }
        // 仅在第 0 阶段且前置封锁链全部通过时标为"可研习但未完成"；后续阶段必须先推进前序阶段。
        if (stageIndex == 0 && prerequisitesSatisfied(research, entry, stage)) {
            return DisclosureState.UNLOCKED_INCOMPLETE;
        }
        return DisclosureState.LOCKED;
    }

    /**
     * 研究后物品（产出/成果）是否对当前玩家可见。
     *
     * <p>未完成仅解锁（{@link DisclosureState#UNLOCKED_INCOMPLETE}）与未解锁（{@link DisclosureState#LOCKED}）
     * 均返回 {@code false}，对应独立槽临时以神秘使未知问号图标占位。
     */
    public static boolean isAfterItemsVisible(
            Player player, ResourceLocation entryId, int stageIndex, IResearchEntry entry, IResearchStage stage) {
        return stateOf(player, entryId, stageIndex, entry, stage) == DisclosureState.COMPLETED;
    }

    /**
     * 标题与正文是否可读：仅当阶段已完成，或玩家已在手册中达到该阶段时可读。
     * 仅满足前置但尚未解锁条目时仍走遮蔽文本，避免泄露条目标题与正文。
     */
    public static boolean isTextReadable(
            Player player, ResourceLocation entryId, int stageIndex, IResearchEntry entry, IResearchStage stage) {
        DisclosureState state = stateOf(player, entryId, stageIndex, entry, stage);
        if (state == DisclosureState.COMPLETED) {
            return true;
        }
        if (state != DisclosureState.UNLOCKED_INCOMPLETE) {
            return false;
        }
        PlayerResearch research = researchOf(player);
        return research != null && research.hasReachedStage(entryId, stageIndex);
    }

    /**
     * 研究页顶部标题与所属研究篇章（大章）名称。
     *
     * <p>未达可读阶段时标题与大章均返回上游原生 {@code ???}，绝不触碰 {@code entry.nameKey()} 或
     * {@code entry.category()}，防止通过大章名泄露未解锁条目信息。
     */
    public static PageHeader pageHeader(
            Player player, ResourceLocation entryId, int stageIndex, IResearchEntry entry, IResearchStage stage) {
        if (!isTextReadable(player, entryId, stageIndex, entry, stage)) {
            return new PageHeader(UNKNOWN_TITLE, UNKNOWN_TITLE);
        }
        return new PageHeader(Component.translatable(entry.nameKey()), resolveCategoryName(entry));
    }

    /**
     * 研究页正文段落（不含顶部标题与大章行），用于固定标题头下方的滚动文本区。
     *
     * <p>未达可读条件时返回上游原生遮蔽正文；前置已满足但尚未在手册解锁时附一行通用提示。
     */
    public static List<FormattedText> bodyLines(
            Player player, ResourceLocation entryId, int stageIndex, IResearchEntry entry, IResearchStage stage) {
        DisclosureState state = stateOf(player, entryId, stageIndex, entry, stage);
        if (!isTextReadable(player, entryId, stageIndex, entry, stage)) {
            if (state == DisclosureState.UNLOCKED_INCOMPLETE) {
                return List.of(UNKNOWN_BODY, BLANK, PREREQUISITES_MET_HINT);
            }
            return List.of(UNKNOWN_BODY);
        }
        List<FormattedText> lines = new ArrayList<>(4);
        for (String paragraph : resolve(stage.textKey()).split(PARAGRAPH_BREAK)) {
            lines.add(Component.literal(paragraph));
        }
        return List.copyOf(lines);
    }

    /**
     * 一页的完整合并行（标题 + 大章 + 空行 + 正文），作为客户端标题头控件不可用时的降级视图。
     */
    public static List<FormattedText> pageLines(
            Player player, ResourceLocation entryId, int stageIndex, IResearchEntry entry, IResearchStage stage) {
        PageHeader header = pageHeader(player, entryId, stageIndex, entry, stage);
        List<FormattedText> body = bodyLines(player, entryId, stageIndex, entry, stage);
        List<FormattedText> lines = new ArrayList<>(body.size() + 3);
        lines.add(header.title());
        lines.add(header.category());
        lines.add(BLANK);
        lines.addAll(body);
        return List.copyOf(lines);
    }

    private static Component resolveCategoryName(IResearchEntry entry) {
        Holder<IResearchCategory> category = entry.category();
        if (category == null) {
            return UNKNOWN_TITLE;
        }
        return category.unwrapKey()
                .<Component>map(CategoryComponents::name)
                .orElse(UNKNOWN_TITLE);
    }

    /** 研究后物品未解锁时占位问号槽的悬停提示（纯上游原生 key）。 */
    public static List<Component> unknownItemTooltip() {
        return UNKNOWN_ITEM_TOOLTIP;
    }

    /** 未解锁标题：上游原生 {@code ???} key。 */
    public static Component unknownTitle() {
        return UNKNOWN_TITLE;
    }

    /** 未解锁正文：上游原生未知描述 key。 */
    public static Component unknownBody() {
        return UNKNOWN_BODY;
    }

    /**
     * 材料是否已可展示：要求列表中的研究全部完成，与上游傀儡工坊筛选材料的口径一致
     * （{@code PlayerResearch.hasCompleted}）。研究列表为空表示材料没有研究门槛、始终可用；
     * 有研究要求但玩家研究数据未绑定时按未解锁处理。
     */
    public static boolean isMaterialUnlocked(Player player, List<ResourceLocation> research) {
        if (research == null || research.isEmpty()) {
            return true;
        }
        PlayerResearch knowledge = researchOf(player);
        if (knowledge == null) {
            return false;
        }
        for (ResourceLocation id : research) {
            if (id != null && !knowledge.hasCompleted(id)) {
                return false;
            }
        }
        return true;
    }

    /** 研究前独立槽位的角色标注。 */
    public static Component beforeSlotLabel() {
        return SLOT_BEFORE_LABEL;
    }

    /** 研究后独立槽位的角色标注。 */
    public static Component afterSlotLabel() {
        return SLOT_AFTER_LABEL;
    }

    /** 解析语言键为当前语言的纯文本；键缺失时返回键本身，便于发现漏翻。 */
    private static String resolve(String translationKey) {
        return Component.translatable(translationKey).getString();
    }

    /** 该页在当前玩家下是否已达可读阶段；页面绘制与运行期自检共用同一个判定。 */
    public static boolean isReadable(Player player, ResourceLocation entryId, int stageIndex) {
        PlayerResearch research = researchOf(player);
        return research != null && research.hasReachedStage(entryId, stageIndex);
    }

    /**
     * 已解锁条目数。返回 {@code -1} 表示玩家研究数据不可用，
     * 用来区分"玩家确实没研究"和"数据没绑定上"——两者都会让所有页显示遮蔽。
     */
    public static int knownCount(Player player) {
        PlayerResearch research = researchOf(player);
        return research == null ? -1 : research.knownEntries().size();
    }

    private static boolean isStageCompleted(PlayerResearch research, ResourceLocation entryId, int stageIndex) {
        return research.hasCompleted(entryId) || research.stageOf(entryId) > stageIndex;
    }

    private static boolean prerequisitesSatisfied(
            PlayerResearch research, IResearchEntry entry, IResearchStage stage) {
        Holder<IResearchCategory> category = entry.category();
        if (category != null) {
            // 分类 Holder 未绑定时按 fail-closed 处理，不放行门控。
            if (!category.isBound()) {
                return false;
            }
            ResourceLocation categoryReq = category.value().requiredResearch().orElse(null);
            if (categoryReq != null && !research.hasCompleted(categoryReq)) {
                return false;
            }
        }
        for (ResearchParent parent : entry.parents()) {
            if (!parent.isSatisfiedBy(research)) {
                return false;
            }
        }
        for (ResourceLocation required : stage.requiredResearch()) {
            if (!research.hasCompleted(required)) {
                return false;
            }
        }
        return true;
    }

    /** 玩家研究数据；玩家不存在或未绑定数据时返回 null，调用方一律按未解锁处理。 */
    private static PlayerResearch researchOf(Player player) {
        return player == null ? null : PlayerResearchAccess.of(player);
    }
}
