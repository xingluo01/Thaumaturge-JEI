package com.xingluo01.thaumaturgejei.jei;

import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.xingluo01.thaumaturgejei.stability.StabilityGroup;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.widgets.IScrollBoxWidget;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.network.chat.FormattedText;

/**
 * JEI 注魔稳定物概览类别。
 *
 * <p>沿用研究页的侧栏与动态高度策略：左侧首个 18×18 标准槽自动轮换共享同一公式与衰减规则的稳定物，
 * 右侧省略标题与副标题，直接通过可滚动文本区先展示核心结论（基础值/上限/推荐数量与速查）、
 * 再说明镜像与归属规则，最后附简洁衰减公式。
 *
 * @see docs/INFUSION_STABILITY.md
 */
public final class StabilityCategory implements IRecipeCategory<StabilityGroup> {
    private static final int WIDTH = 180;
    private static final int DEFAULT_HEIGHT = 132;
    private static final int MIN_HEIGHT = 120;
    private static final int MAX_HEIGHT = 480;
    private static final int SLOT_X = 2;
    private static final int FIRST_SLOT_Y = 2;
    private static final int TEXT_X = SLOT_X + 22;
    private static final int TEXT_Y = 2;
    private static final int TEXT_WIDTH = WIDTH - TEXT_X - 4;
    private static final int MIN_BODY_HEIGHT = 24;
    /** 速查表展示的关键对数，与 docs/INFUSION_STABILITY.md 推导表保持一致。 */
    private static final int[] REFERENCE_PAIRS = {1, 5, 8, 10};
    private static final Component CATEGORY_TITLE =
            Component.translatable("jei.thaumaturge_jei.category.stability");

    private final IDrawable icon;

    public StabilityCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(TTItems.CANDLES.get(DyeColor.WHITE).get());
    }

    @Override
    public IRecipeType<StabilityGroup> getRecipeType() {
        return ResearchJeiPlugin.STABILITY_TYPE;
    }

    @Override
    public Component getTitle() {
        return CATEGORY_TITLE;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return ResearchAccess.preferredPageHeight(MIN_HEIGHT, MAX_HEIGHT, DEFAULT_HEIGHT);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, StabilityGroup group, IFocusGroup focuses) {
        if (group.items().isEmpty()) {
            return;
        }
        String baseText = StabilityGroup.formatCompact(group.baseAmount());
        builder.addInputSlot(SLOT_X, FIRST_SLOT_Y)
                .setStandardSlotBackground()
                .addItemStacks(group.items())
                .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(
                        Component.translatable("jei.thaumaturge_jei.stability.slot_hint", baseText)
                                .withStyle(ChatFormatting.AQUA)));
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder extras, StabilityGroup group, IFocusGroup focuses) {
        int currentHeight = Math.max(MIN_HEIGHT, getHeight());
        int bodyHeight = Math.max(MIN_BODY_HEIGHT, currentHeight - 6);
        // JEI 29 实参顺序为 (width, height, x, y)，详见 ResearchCategory 注释。
        IScrollBoxWidget scroll = extras.addScrollBoxWidget(TEXT_WIDTH, bodyHeight, TEXT_X, TEXT_Y);
        scroll.setContents(buildBodyLines(group));
    }

    private static List<FormattedText> buildBodyLines(StabilityGroup group) {
        String baseText = StabilityGroup.formatCompact(group.baseAmount());
        String limitText = StabilityGroup.formatCompact(group.asymptoticLimit());
        String missingPenaltyText = StabilityGroup.formatCompact(group.missingMirrorPenalty());

        List<FormattedText> lines = new ArrayList<>(18);
        lines.add(Component.translatable("jei.thaumaturge_jei.stability.summary", baseText, limitText)
                .withStyle(ChatFormatting.DARK_BLUE));
        lines.add(Component.translatable(
                "jei.thaumaturge_jei.stability.recommend.count",
                StabilityGroup.RECOMMENDED_MIN_PAIRS * 2,
                StabilityGroup.RECOMMENDED_MAX_PAIRS * 2));
        lines.add(Component.translatable("jei.thaumaturge_jei.stability.recommend.cap"));
        lines.add(Component.empty());

        lines.add(Component.translatable("jei.thaumaturge_jei.stability.table.header"));
        for (int pairs : REFERENCE_PAIRS) {
            String marginal = StabilityGroup.formatGain(group.marginalGain(pairs));
            String cumulative = StabilityGroup.formatGain(group.cumulativeGain(pairs));
            lines.add(Component.translatable(
                    "jei.thaumaturge_jei.stability.table.row", pairs, marginal, cumulative));
        }

        lines.add(Component.empty());
        lines.add(Component.translatable("jei.thaumaturge_jei.stability.rules.header"));
        lines.add(Component.translatable("jei.thaumaturge_jei.stability.rules.range"));
        lines.add(Component.translatable("jei.thaumaturge_jei.stability.rules.mirror", missingPenaltyText));
        for (String ruleKey : group.sharingRule().translationKeys()) {
            lines.add(Component.translatable(ruleKey));
        }

        lines.add(Component.empty());
        lines.add(Component.translatable("jei.thaumaturge_jei.stability.formula.header")
                .withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("jei.thaumaturge_jei.stability.formula.pair", baseText)
                .withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("jei.thaumaturge_jei.stability.formula.total", limitText)
                .withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
}
