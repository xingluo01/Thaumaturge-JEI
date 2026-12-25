package com.xingluo01.thaumaturgejei.client;

import com.leclowndu93150.thaumaturge.api.golems.GolemTrait;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.xingluo01.thaumaturgejei.golem.GolemMaterialCatalog;
import com.xingluo01.thaumaturgejei.jei.ResearchAccess;
import com.xingluo01.thaumaturgejei.research.DisclosureGate;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * 傀儡材料参考页：每种 {@link GolemMaterial} 一页。
 *
 * <p>版式延续杖端 / 杖柄与杖芯的紧凑信息页：空白画布 + 左上材料槽与机构槽、右上示例傀儡槽，
 * 标题居中带下划线，正文四行（生命、装甲、伤害、特性），行级 tooltip 说明基础值、生效条件与
 * 特性描述。内置材料均带研究解锁条件，页面沿用 {@link DisclosureGate} 的原生遮蔽文本；
 * 未完成对应研究时只保留隐形成分索引，不显示真实物品与数值。
 *
 * @see docs/GOLEM_MATERIALS.md
 */
public final class GolemMaterialCategory implements IRecipeCategory<GolemMaterialCatalog.GolemPage> {
    private static final int WIDTH = 180;
    private static final int HEIGHT = 88;
    private static final int LINE_HEIGHT = 10;
    private static final int TITLE_Y = 5;
    private static final int BODY_X = 4;
    private static final int BODY_Y = 24;
    private static final int TEXT_WIDTH = WIDTH - BODY_X * 2;
    private static final int BASE_SLOT_X = 2;
    private static final int MECHANISM_SLOT_X = 22;
    private static final int SLOT_Y = 2;
    private static final int PREVIEW_SIZE = 18;
    private static final int PREVIEW_X = WIDTH - PREVIEW_SIZE - 2;

    /** 正文一行：带颜色的文本 + 悬停提示（可为空列表）。 */
    private record Line(Component text, List<Component> tooltip) {}

    /** 排版后的可视行，用于把鼠标 Y 坐标映射回提示。 */
    private record RenderedLine(int y, FormattedCharSequence text, List<Component> tooltip) {}

    private final RecipeType<GolemMaterialCatalog.GolemPage> recipeType;
    private final Component title;
    private final IDrawable icon;

    public GolemMaterialCategory(
            IGuiHelper helper, RecipeType<GolemMaterialCatalog.GolemPage> recipeType) {
        this.recipeType = recipeType;
        this.title = Component.translatable("jei.thaumaturge_jei.category.golem_material");
        this.icon = helper.createDrawableItemStack(iconStack());
    }

    private static ItemStack iconStack() {
        List<GolemMaterialCatalog.GolemPage> pages = ResearchAccess.golemCatalog().pages();
        if (!pages.isEmpty()) {
            return pages.getFirst().preview();
        }
        return new ItemStack(TTItems.GOLEM_PLACER.get());
    }

    @Override
    public RecipeType<GolemMaterialCatalog.GolemPage> getRecipeType() {
        return recipeType;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    private static boolean isUnlocked(GolemMaterialCatalog.GolemPage page) {
        return DisclosureGate.isMaterialUnlocked(ResearchAccess.player(), page.research());
    }

    @Override
    public void setRecipe(
            IRecipeLayoutBuilder builder,
            GolemMaterialCatalog.GolemPage page,
            IFocusGroup focuses) {
        if (!isUnlocked(page)) {
            // 锁定页只以隐形成分保留 U 查询索引，不把真实物品或数量放进可见槽。
            List<ItemStack> hidden = new ArrayList<>(2);
            if (!page.base().isEmpty()) {
                hidden.add(page.base());
            }
            if (!page.mechanism().isEmpty()) {
                hidden.add(page.mechanism());
            }
            if (!hidden.isEmpty()) {
                builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStacks(hidden);
            }
            return;
        }
        // 左侧材料与机构槽只保留物品默认 tooltip，不追加额外行。
        if (!page.base().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.INPUT, BASE_SLOT_X, SLOT_Y)
                    .setStandardSlotBackground()
                    .addItemStack(page.base());
        }
        if (!page.mechanism().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.INPUT, MECHANISM_SLOT_X, SLOT_Y)
                    .setStandardSlotBackground()
                    .addItemStack(page.mechanism());
        }
        if (!page.preview().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.RENDER_ONLY, PREVIEW_X, SLOT_Y)
                    .setStandardSlotBackground()
                    .addItemStack(page.preview())
                    .addRichTooltipCallback((view, tooltip) -> {
                        // 上游中文缺少 material 名称格式键，默认提示会混入英文 Golem；此处统一改为
                        // 材料名 + 单行预览标注，特性已由正文列出。
                        tooltip.clear();
                        tooltip.add(Component.translatable(GolemMaterial.nameKey(page.id())));
                        tooltip.add(Component.translatable("jei.thaumaturge_jei.golem.preview.hint")
                                .withStyle(ChatFormatting.GRAY));
                    });
        }
    }

    @Override
    public void draw(
            GolemMaterialCatalog.GolemPage page,
            IRecipeSlotsView slots,
            GuiGraphics graphics,
            double mouseX,
            double mouseY) {
        Font font = Minecraft.getInstance().font;
        boolean unlocked = isUnlocked(page);
        Component titleText = unlocked
                ? Component.translatable(GolemMaterial.nameKey(page.id()))
                : DisclosureGate.unknownTitle();
        Component styledTitle = titleText.copy().withStyle(ChatFormatting.GOLD, ChatFormatting.UNDERLINE);
        graphics.drawString(font, styledTitle, (WIDTH - font.width(styledTitle)) / 2, TITLE_Y, 0xFFFFFFFF, false);
        for (RenderedLine line : layoutLines(font, page, unlocked)) {
            graphics.drawString(font, line.text(), BODY_X, line.y(), 0xFFFFFFFF, false);
        }
    }

    @Override
    public void getTooltip(
            ITooltipBuilder tooltips,
            GolemMaterialCatalog.GolemPage page,
            IRecipeSlotsView slots,
            double mouseX,
            double mouseY) {
        if (mouseY < BODY_Y || !isUnlocked(page)) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        for (RenderedLine line : layoutLines(font, page, true)) {
            if (!line.tooltip().isEmpty() && mouseY >= line.y() && mouseY < line.y() + LINE_HEIGHT) {
                tooltips.addAll(line.tooltip());
                return;
            }
        }
    }

    /** 按面板宽度自动折行，保持每页紧凑高度。 */
    private static List<RenderedLine> layoutLines(
            Font font, GolemMaterialCatalog.GolemPage page, boolean unlocked) {
        List<RenderedLine> rendered = new ArrayList<>();
        List<Line> lines =
                unlocked ? buildLines(page) : List.of(new Line(DisclosureGate.unknownBody(), List.of()));
        int row = 0;
        for (Line line : lines) {
            if (line.text().getString().isEmpty()) {
                row++;
                continue;
            }
            for (FormattedCharSequence sequence : font.split(line.text(), TEXT_WIDTH)) {
                rendered.add(new RenderedLine(BODY_Y + row * LINE_HEIGHT, sequence, line.tooltip()));
                row++;
            }
        }
        return rendered;
    }

    private static List<Line> buildLines(GolemMaterialCatalog.GolemPage page) {
        List<Line> lines = new ArrayList<>(4);
        lines.add(new Line(
                Component.translatable("jei.thaumaturge_jei.golem.health", page.health())
                        .withStyle(ChatFormatting.WHITE),
                List.of(Component.translatable(
                                "jei.thaumaturge_jei.golem.health.tip",
                                page.health() - page.healthBonus(),
                                page.healthBonus())
                        .withStyle(ChatFormatting.GRAY))));
        lines.add(new Line(
                Component.translatable("jei.thaumaturge_jei.golem.armor", page.armor())
                        .withStyle(ChatFormatting.WHITE),
                List.of()));
        lines.add(new Line(
                Component.translatable("jei.thaumaturge_jei.golem.damage", page.damage())
                        .withStyle(ChatFormatting.WHITE),
                List.of(Component.translatable("jei.thaumaturge_jei.golem.damage.tip")
                        .withStyle(ChatFormatting.GRAY))));
        if (!page.traits().isEmpty()) {
            MutableComponent names = Component.empty();
            List<Component> traitTips = new ArrayList<>(page.traits().size());
            for (int index = 0; index < page.traits().size(); index++) {
                var traitId = page.traits().get(index);
                if (index > 0) {
                    names.append(Component.translatable("jei.thaumaturge_jei.golem.trait.delimiter"));
                }
                names.append(Component.translatable(GolemTrait.nameKey(traitId)));
                traitTips.add(Component.translatable(
                                "jei.thaumaturge_jei.golem.trait.tip",
                                Component.translatable(GolemTrait.nameKey(traitId)),
                                Component.translatable(GolemTrait.descriptionKey(traitId)))
                        .withStyle(ChatFormatting.GRAY));
            }
            lines.add(new Line(
                    Component.translatable("jei.thaumaturge_jei.golem.traits", names)
                            .withStyle(ChatFormatting.WHITE),
                    List.copyOf(traitTips)));
        }
        return lines;
    }
}