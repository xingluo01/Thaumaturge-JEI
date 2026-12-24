package com.xingluo01.thaumaturgejei.client;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.compat.jei.category.AspectFromStacksCategory;
import com.leclowndu93150.thaumaturge.compat.jei.ingredient.AspectIngredientRenderer;
import com.leclowndu93150.thaumaturge.compat.jei.ingredient.AspectIngredientType;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.xingluo01.thaumaturgejei.aspect.AspectFromItemCatalog;
import com.xingluo01.thaumaturgejei.aspect.AspectFromItemRecipe;
import com.xingluo01.thaumaturgejei.jei.ResearchJeiPlugin;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * 「从物品提取要素」：一件物品 → 它蒸馏出的要素。
 *
 * <p>版式借用 Thaumaturge 自带的 {@link AspectFromStacksCategory}：同一张 {@code gui_inner.png} 内页、
 * 同一圈魔导手册书页纹样、同样半透明，只是槽位对调——物品占原来要素那一格，要素铺在原来物品那片九格里。
 * 要素图标沿用上游 {@link AspectIngredientRenderer}（魔导手册要素图标 + 数量）。
 *
 * <p>本类覆写 {@code draw}（签名含 {@link GuiGraphicsExtractor}），按本模组约定放 client 源集，
 * 由 main 侧 JEI 插件经 {@code ResearchAccess} 桥接创建，main 不引用客户端类型。
 */
public final class AspectFromItemCategory implements IRecipeCategory<AspectFromItemRecipe> {
    /** 原页面的要素槽：现在放蒸馏原料。 */
    private static final int INPUT_X = 80;
    private static final int INPUT_Y = 8;

    /** 原页面的物品九格：现在铺要素。 */
    private static final int GRID_X = 6;
    private static final int GRID_Y = 32;
    private static final int GRID_PITCH = 18;
    private static final int GRID_COLUMNS = 9;

    private final IDrawable icon;
    /** 只借用来画底纹与要素框，不注册它的 recipe type。 */
    private final AspectFromStacksCategory template;

    public AspectFromItemCategory(IGuiHelper helper) {
        this.icon = helper.createDrawableItemStack(new ItemStack(TTItems.SMELTER_BASIC.get()));
        this.template = new AspectFromStacksCategory(helper);
    }

    @Override
    public IRecipeType<AspectFromItemRecipe> getRecipeType() {
        return ResearchJeiPlugin.ASPECT_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.thaumaturge_jei.category.aspect_from_item");
    }

    @Override
    public int getWidth() {
        return template.getWidth();
    }

    @Override
    public int getHeight() {
        return template.getHeight();
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, AspectFromItemRecipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(INPUT_X, INPUT_Y).add(recipe.source());
        List<AspectInstance> aspects = recipe.aspects();
        for (int i = 0; i < aspects.size() && i < AspectFromItemCatalog.MAX_ASPECTS; i++) {
            int column = i % GRID_COLUMNS;
            int row = i / GRID_COLUMNS;
            builder.addOutputSlot(GRID_X + column * GRID_PITCH, GRID_Y + row * GRID_PITCH)
                    .setCustomRenderer(AspectIngredientType.INSTANCE, AspectIngredientRenderer.INSTANCE)
                    .add(AspectIngredientType.INSTANCE, aspects.get(i));
        }
    }

    @Override
    public void draw(
            AspectFromItemRecipe recipe,
            IRecipeSlotsView slots,
            GuiGraphicsExtractor graphics,
            double mouseX,
            double mouseY) {
        List<AspectInstance> aspects = recipe.aspects();
        if (aspects.isEmpty()) {
            return;
        }
        Holder<IAspect> decoration = aspects.get(0).aspect();
        template.draw(
                new AspectFromStacksCategory.Wrapper(decoration, List.of()),
                slots,
                graphics,
                mouseX,
                mouseY);
    }
}
