package com.xingluo01.thaumaturgejei.jei;

import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.IResearchStage;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.xingluo01.thaumaturgejei.research.DisclosureGate;
import com.xingluo01.thaumaturgejei.research.ResearchLookup;
import com.xingluo01.thaumaturgejei.research.ResearchPage;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.widgets.IScrollBoxWidget;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * JEI 研究页类别。研究前物品（U 键）、研究后解锁物品（R 键）与魔导手册跳转槽各自独立成行。
 *
 * <p>版面：左侧三行独立槽（第 1 行为研究前物品槽，第 2 行为研究后解锁物品槽，第 3 行为魔导手册槽），
 * 右侧顶部为固定标题头（加粗下划线 +2 字号标题与灰色 -1 字号大章副标题），标题头下方为独立可滚动正文区。
 * 直接实现 {@link IRecipeCategory} 以按当前窗口与 GUI 缩放动态返回页面高度，避免非 4x 缩放下浪费行高。
 * 当研究阶段尚未完成（含“未完成仅解锁”与“前置封锁”）时，研究后物品不放入可见槽，
 * 由神秘使原生未知问号纹理（{@code thaumaturge:textures/aspects/_unknown.png}）作为占位符，
 * 避免悬停或快捷键泄露未解锁成果；玩家完成该阶段后重新打开页面即立即可见真实物品。
 *
 * @see docs/RESEARCH_DISCLOSURE.md
 */
public final class ResearchCategory implements IRecipeCategory<ResearchPage> {
    private static final int WIDTH = 180;
    /** 动态高度范围与无客户端桥接时的保底高度。 */
    private static final int DEFAULT_HEIGHT = 132;
    private static final int MIN_HEIGHT = 120;
    private static final int MAX_HEIGHT = 480;
    /** 左侧纵向独立槽坐标：第 1 行研究前物品，第 2 行研究后物品，第 3 行魔导手册，第 4 行起为血缘最近前置研究。 */
    private static final int SLOT_X = 2;
    private static final int BEFORE_SLOT_Y = 2;
    private static final int AFTER_SLOT_Y = 24;
    private static final int BOOK_SLOT_Y = 46;
    private static final int PREREQ_SLOT_START_Y = 68;
    private static final int SLOT_STEP_Y = 22;
    /** 单个标准槽下边缘相对 16x16 图标顶部的偏移（含 1px 底边框）加底部留白。 */
    private static final int SLOT_BOTTOM_SPAN = 19;
    private static final int TEXT_X = SLOT_X + 22;
    private static final int TEXT_Y = 2;
    private static final int TEXT_WIDTH = WIDTH - TEXT_X - 4;
    /** 顶部标题头与下方滚动正文之间的留白。 */
    private static final int HEADER_BODY_GAP = 4;
    /** 滚动正文最小保底高度，避免极端字体配置导致负高度异常。 */
    private static final int MIN_BODY_HEIGHT = 24;
    /** 借用上游神秘使的未知问号纹理（原图 32x32，按全纹理 UV 等比缩放至 16x16）。 */
    private static final ResourceLocation UNKNOWN_ICON_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("thaumaturge", "textures/aspects/_unknown.png");
    private static final Component CATEGORY_TITLE =
            Component.translatable("jei.thaumaturge_jei.category.research");

    private final IDrawable icon;
    private final IDrawable slotBackground;
    private final IDrawable unknownIcon;

    public ResearchCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(TTItems.THAUMONOMICON_CHEAT.get());
        this.slotBackground = guiHelper.getSlotDrawable();
        this.unknownIcon = guiHelper.drawableBuilder(UNKNOWN_ICON_TEXTURE, 0, 0, 16, 16)
                .setTextureSize(16, 16)
                .build();
    }

    @Override
    public RecipeType<ResearchPage> getRecipeType() {
        return ResearchJeiPlugin.TYPE;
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
    public void setRecipe(IRecipeLayoutBuilder builder, ResearchPage page, IFocusGroup focuses) {
        if (!page.hasBeforeItems() && !page.hasAfterItems()) {
            return;
        }
        if (page.hasBeforeItems()) {
            builder.addInputSlot(SLOT_X, BEFORE_SLOT_Y)
                    .setStandardSlotBackground()
                    .addItemStacks(page.beforeItems())
                    .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(DisclosureGate.beforeSlotLabel()));
        }
        if (!page.hasAfterItems()) {
            return;
        }

        Player player = ResearchAccess.player();
        IResearchEntry entry = ResearchAccess.lookup().entry(page.entryId());
        IResearchStage stage = resolveStage(entry, page.stageIndex());
        if (DisclosureGate.isAfterItemsVisible(player, page.entryId(), page.stageIndex(), entry, stage)) {
            builder.addOutputSlot(SLOT_X, AFTER_SLOT_Y)
                    .setStandardSlotBackground()
                    .addItemStacks(page.afterItems())
                    .addRichTooltipCallback((slotView, tooltip) -> tooltip.add(DisclosureGate.afterSlotLabel()));
        } else {
            // 未完成（含仅解锁待完成）时绝不把研究后物品放进可见槽，杜绝悬停与快捷键剧透；
            // 仅以隐形成分保留 JEI 输出索引，玩家完成研究后再次打开本页即自动切换为可见槽。
            builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStacks(page.afterItems());
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder extras, ResearchPage page, IFocusGroup focuses) {
        Player player = ResearchAccess.player();
        IResearchEntry entry = ResearchAccess.lookup().entry(page.entryId());
        int stageIndex = page.stageIndex();
        IResearchStage stage = resolveStage(entry, stageIndex);
        int currentHeight = Math.max(MIN_HEIGHT, getHeight());

        if (page.hasAfterItems()
                && !DisclosureGate.isAfterItemsVisible(player, page.entryId(), stageIndex, entry, stage)) {
            // 标准槽背景比 16x16 物品区四周各宽 1px，与 setStandardSlotBackground() 对齐；固定位于第 2 格。
            extras.addDrawableWidget(slotBackground).setPosition(SLOT_X - 1, AFTER_SLOT_Y - 1);
            extras.addDrawableWidget(unknownIcon)
                    .setPosition(SLOT_X, AFTER_SLOT_Y)
                    .setTooltip(DisclosureGate.unknownItemTooltip());
        }

        // 左侧固定第三行：魔导手册跳转槽（可读时点亮可点击，无需携带手册；未解锁叠问号层）。
        extras.addDrawableWidget(slotBackground).setPosition(SLOT_X - 1, BOOK_SLOT_Y - 1);
        ResearchAccess.addBookWidget(extras, SLOT_X, BOOK_SLOT_Y, page.entryId(), stageIndex);

        // 左侧第四行及以下：血缘最近前置研究快速跳转槽（按当前动态高度垂直铺开，超出容量时末槽轮换）。
        addPrerequisiteSlots(extras, page, currentHeight);

        DisclosureGate.PageHeader header =
                DisclosureGate.pageHeader(player, page.entryId(), stageIndex, entry, stage);
        IDrawable headerDrawable =
                ResearchAccess.createHeaderDrawable(TEXT_WIDTH, header.title(), header.category());

        // JEI 19.70 的实参顺序是 (width, height, x, y)，不是 (x, y, width, height)：
        // ScrollBoxRecipeWidget 内部按 ImmutableRect2i(p3, p4, p1, p2) 构造，传反会把宽高当成坐标，
        // contentsArea 宽度变成 width-16 后抛 IllegalArgumentException: width must be >= 0。
        if (headerDrawable != null && headerDrawable.getHeight() > 0) {
            int bodyY = TEXT_Y + headerDrawable.getHeight() + HEADER_BODY_GAP;
            int bodyHeight = currentHeight - bodyY - 4;
            if (bodyHeight >= MIN_BODY_HEIGHT) {
                extras.addDrawableWidget(headerDrawable).setPosition(TEXT_X, TEXT_Y);
                IScrollBoxWidget scroll = extras.addScrollBoxWidget(TEXT_WIDTH, bodyHeight, TEXT_X, bodyY);
                scroll.setContents(DisclosureGate.bodyLines(player, page.entryId(), stageIndex, entry, stage));
                return;
            }
        }
        int fallbackTextHeight = Math.max(MIN_BODY_HEIGHT, currentHeight - 6);
        IScrollBoxWidget scroll = extras.addScrollBoxWidget(TEXT_WIDTH, fallbackTextHeight, TEXT_X, TEXT_Y);
        scroll.setContents(DisclosureGate.pageLines(player, page.entryId(), stageIndex, entry, stage));
    }

    private void addPrerequisiteSlots(IRecipeExtrasBuilder extras, ResearchPage page, int currentHeight) {
        List<ResearchLookup.Reference> prereqs =
                ResearchAccess.lookup().nearestPrerequisites(page.entryId(), page.stageIndex());
        if (prereqs.isEmpty()) {
            return;
        }
        int maxSlots = maxPrereqSlots(currentHeight);
        if (prereqs.size() <= maxSlots) {
            for (int i = 0; i < prereqs.size(); i++) {
                int slotY = PREREQ_SLOT_START_Y + i * SLOT_STEP_Y;
                extras.addDrawableWidget(slotBackground).setPosition(SLOT_X - 1, slotY - 1);
                ResearchAccess.addPrerequisiteWidget(
                        extras, SLOT_X, slotY, page.entryId(), List.of(prereqs.get(i)));
            }
            return;
        }
        int directCount = maxSlots - 1;
        for (int i = 0; i < directCount; i++) {
            int slotY = PREREQ_SLOT_START_Y + i * SLOT_STEP_Y;
            extras.addDrawableWidget(slotBackground).setPosition(SLOT_X - 1, slotY - 1);
            ResearchAccess.addPrerequisiteWidget(
                    extras, SLOT_X, slotY, page.entryId(), List.of(prereqs.get(i)));
        }
        int tailY = PREREQ_SLOT_START_Y + directCount * SLOT_STEP_Y;
        extras.addDrawableWidget(slotBackground).setPosition(SLOT_X - 1, tailY - 1);
        ResearchAccess.addPrerequisiteWidget(
                extras, SLOT_X, tailY, page.entryId(), prereqs.subList(directCount, prereqs.size()));
    }

    private static int maxPrereqSlots(int currentHeight) {
        int count = 0;
        while (PREREQ_SLOT_START_Y + count * SLOT_STEP_Y + SLOT_BOTTOM_SPAN <= currentHeight) {
            count++;
        }
        return Math.max(1, count);
    }

    private static IResearchStage resolveStage(IResearchEntry entry, int stageIndex) {
        if (entry == null || stageIndex < 0 || stageIndex >= entry.stages().size()) {
            return null;
        }
        return entry.stages().get(stageIndex);
    }
}
