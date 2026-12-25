package com.xingluo01.thaumaturgejei.client;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.xingluo01.thaumaturgejei.jei.ResearchAccess;
import com.xingluo01.thaumaturgejei.wand.WandPartsCatalog;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 法杖部件参考页：杖端 / 杖柄与杖芯。
 *
 * <p>法杖体系包含法杖、手杖、权杖三类：杖端与杖柄/杖芯是所有可装配法杖共用的部件。
 * 版式以紧凑信息为主：空白画布 + 左上部件槽、右上示例成品槽，标题居中，正文 3–4 行；
 * 不展示合成系数、装配 Vis、搭配数量或研究门槛等次要信息，减少噪声。
 *
 * <p>研究披露与本页无关：这里只展示上游公开的部件数值与机制，不读取或展示任何研究标题。
 */
public final class WandPartsCategory implements IRecipeCategory<WandPartsCatalog.WandPage> {
    private static final int WIDTH = 180;
    private static final int LINE_HEIGHT = 10;
    private static final int TITLE_Y = 5;
    private static final int BODY_X = 4;
    private static final int BODY_Y = 24;
    private static final int TEXT_WIDTH = WIDTH - BODY_X * 2;
    private static final int SLOT_X = 2;
    private static final int SLOT_Y = 2;
    private static final int PREVIEW_SIZE = 18;
    private static final int PREVIEW_X = WIDTH - PREVIEW_SIZE - 2;

    private static final int CAP_HEIGHT = 120;
    private static final int ROD_HEIGHT = 96;

    /** 正文一行：带颜色的文本 + 悬停提示（可为空列表）。 */
    private record Line(Component text, List<Component> tooltip) {}

    /** 排版后的可视行，用于把鼠标 Y 坐标映射回提示。 */
    private record RenderedLine(int y, FormattedCharSequence text, List<Component> tooltip) {}

    private final WandPartsCatalog.Kind kind;
    private final IRecipeType<WandPartsCatalog.WandPage> recipeType;
    private final Component title;
    private final IDrawable icon;

    public WandPartsCategory(IGuiHelper helper, WandPartsCatalog.Kind kind, IRecipeType<WandPartsCatalog.WandPage> recipeType) {
        this.kind = kind;
        this.recipeType = recipeType;
        this.title = Component.translatable(titleKey(kind));
        this.icon = helper.createDrawableItemStack(iconStack(kind));
    }

    private static String titleKey(WandPartsCatalog.Kind kind) {
        return switch (kind) {
            case CAP -> "jei.thaumaturge_jei.category.wand_cap";
            case ROD -> "jei.thaumaturge_jei.category.wand_rod";
        };
    }

    private static ItemStack iconStack(WandPartsCatalog.Kind kind) {
        WandPartsCatalog.Snapshot snapshot = ResearchAccess.wandCatalog().snapshot();
        List<WandPartsCatalog.WandPage> pages = switch (kind) {
            case CAP -> snapshot.caps();
            case ROD -> snapshot.rods();
        };
        if (!pages.isEmpty()) {
            return pages.getFirst().item();
        }
        return switch (kind) {
            case CAP -> new ItemStack(TTItems.WAND_CAP_IRON.get());
            case ROD -> new ItemStack(TTItems.WAND_ROD_GREATWOOD.get());
        };
    }

    @Override
    public IRecipeType<WandPartsCatalog.WandPage> getRecipeType() {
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
        return switch (kind) {
            case CAP -> CAP_HEIGHT;
            case ROD -> ROD_HEIGHT;
        };
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(
            IRecipeLayoutBuilder builder, WandPartsCatalog.WandPage page, IFocusGroup focuses) {
        // 左侧部件槽不追加提示：保持物品默认 tooltip，避免出现多余的第二行。
        builder.addSlot(RecipeIngredientRole.INPUT, SLOT_X, SLOT_Y)
                .setStandardSlotBackground()
                .add(page.item());
        if (!page.preview().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.RENDER_ONLY, PREVIEW_X, SLOT_Y)
                    .setStandardSlotBackground()
                    .add(page.preview())
                    .addRichTooltipCallback((view, tooltip) -> tooltip.add(
                            Component.translatable("jei.thaumaturge_jei.wand.preview.hint")
                                    .withStyle(ChatFormatting.GRAY)));
        }
    }

    @Override
    public void draw(
            WandPartsCatalog.WandPage page,
            IRecipeSlotsView slots,
            GuiGraphicsExtractor graphics,
            double mouseX,
            double mouseY) {
        Font font = Minecraft.getInstance().font;
        Component styledTitle = page.item().getHoverName().copy().withStyle(ChatFormatting.GOLD, ChatFormatting.UNDERLINE);
        graphics.text(font, styledTitle, (WIDTH - font.width(styledTitle)) / 2, TITLE_Y, 0xFFFFFFFF, false);
        for (RenderedLine line : layoutLines(font, page)) {
            graphics.text(font, line.text(), BODY_X, line.y(), 0xFFFFFFFF, false);
        }
    }

    @Override
    public void getTooltip(
            ITooltipBuilder tooltips,
            WandPartsCatalog.WandPage page,
            IRecipeSlotsView slots,
            double mouseX,
            double mouseY) {
        if (mouseY < BODY_Y) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        for (RenderedLine line : layoutLines(font, page)) {
            if (!line.tooltip().isEmpty() && mouseY >= line.y() && mouseY < line.y() + LINE_HEIGHT) {
                tooltips.addAll(line.tooltip());
                return;
            }
        }
    }

    /** 按面板宽度自动折行，保持每页紧凑高度。 */
    private static List<RenderedLine> layoutLines(Font font, WandPartsCatalog.WandPage page) {
        List<RenderedLine> rendered = new ArrayList<>();
        int row = 0;
        for (Line line : buildLines(page)) {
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

    private static List<Line> buildLines(WandPartsCatalog.WandPage page) {
        return switch (page.kind()) {
            case CAP -> buildCapLines(page);
            case ROD -> buildRodLines(page);
        };
    }

    private static List<Line> buildCapLines(WandPartsCatalog.WandPage page) {
        List<Line> lines = new ArrayList<>(8);
        lines.add(new Line(
                Component.translatable("jei.thaumaturge_jei.wand.cap.cost_header").withStyle(ChatFormatting.GOLD),
                List.of()));
        for (ResourceKey<IAspect> primal : TTAspects.PRIMALS) {
            float modifier = page.cap().costModifier(primal);
            int percent = Math.round(modifier * 100.0F);
            int delta = percent - 100;
            Component line = Component.empty()
                    .append(Component.literal("• ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(aspectName(primal))
                    .append(Component.literal(" " + percent + "%").withStyle(ChatFormatting.WHITE));
            if (delta != 0) {
                String key = delta < 0
                        ? "jei.thaumaturge_jei.wand.percent.discount"
                        : "jei.thaumaturge_jei.wand.percent.surcharge";
                line = line.copy()
                        .append(Component.literal(" "))
                        .append(Component.translatable(key, Math.abs(delta))
                                .withStyle(delta < 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            lines.add(new Line(line, List.of()));
        }
        lines.add(redModifier());
        return lines;
    }

    private static List<Line> buildRodLines(WandPartsCatalog.WandPage page) {
        List<Line> lines = new ArrayList<>(4);
        int capacity = page.rod().capacity();
        lines.add(new Line(
                Component.translatable("jei.thaumaturge_jei.wand.capacity", capacity).withStyle(ChatFormatting.WHITE),
                grayTip("jei.thaumaturge_jei.wand.capacity.tip")));

        boolean canSceptre = !page.rod().staff();
        lines.add(new Line(
                Component.translatable(canSceptre
                                ? "jei.thaumaturge_jei.wand.sceptre.can"
                                : "jei.thaumaturge_jei.wand.sceptre.cannot")
                        .withStyle(ChatFormatting.WHITE),
                canSceptre
                        ? List.of(
                                Component.translatable("jei.thaumaturge_jei.wand.sceptre.tip.capacity")
                                        .withStyle(ChatFormatting.GRAY),
                                Component.translatable("jei.thaumaturge_jei.wand.sceptre.tip.cost")
                                        .withStyle(ChatFormatting.GRAY))
                        : List.of()));

        lines.add(buildSelfChargeLine(page));
        lines.add(redModifier());
        return lines;
    }

    private static Line buildSelfChargeLine(WandPartsCatalog.WandPage page) {
        WandPartsCatalog.SelfCharge selfCharge = page.selfCharge();
        if (selfCharge == null) {
            return new Line(
                    Component.translatable("jei.thaumaturge_jei.wand.selfcharge.no").withStyle(ChatFormatting.WHITE),
                    List.of());
        }
        List<Component> tooltip = grayTip("jei.thaumaturge_jei.wand.selfcharge.tip");
        if (selfCharge.randomPrimal()) {
            return new Line(
                    Component.translatable(
                                    "jei.thaumaturge_jei.wand.selfcharge.random",
                                    selfCharge.visPerCharge(),
                                    selfCharge.intervalTicks())
                            .withStyle(ChatFormatting.WHITE),
                    tooltip);
        }
        if (selfCharge.aspect() != null) {
            return new Line(
                    Component.translatable(
                                    "jei.thaumaturge_jei.wand.selfcharge.aspect",
                                    aspectName(selfCharge.aspect()),
                                    selfCharge.visPerCharge(),
                                    selfCharge.intervalTicks())
                            .withStyle(ChatFormatting.WHITE),
                    tooltip);
        }
        return new Line(
                Component.translatable("jei.thaumaturge_jei.wand.selfcharge.yes").withStyle(ChatFormatting.WHITE),
                tooltip);
    }

    private static Line redModifier() {
        return new Line(
                Component.translatable("jei.thaumaturge_jei.wand.modifier.no_disassemble").withStyle(ChatFormatting.RED),
                List.of());
    }

    /** 读取原初要素名称与上游着色；注册表尚未同步时回退为灰色翻译名。 */
    private static Component aspectName(ResourceKey<IAspect> key) {
        ChatFormatting color = ChatFormatting.GRAY;
        RegistryAccess access = ResearchAccess.registryAccess();
        if (access != null) {
            @SuppressWarnings("deprecation")
            var holder = access.lookupOrThrow(IAspect.REGISTRY_KEY).get(key);
            if (holder.isPresent()) {
                String code = holder.get().value().chatColor().orElse(null);
                if (code != null && !code.isEmpty()) {
                    ChatFormatting resolved = ChatFormatting.getByCode(code.charAt(0));
                    if (resolved != null) {
                        color = resolved;
                    }
                }
            }
        }
        return Component.translatable("aspect.thaumaturge." + key.identifier().getPath()).withStyle(color);
    }

    private static List<Component> grayTip(String key) {
        return List.of(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }
}