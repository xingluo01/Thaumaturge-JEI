package com.xingluo01.thaumaturgejei.client;

import com.leclowndu93150.thaumaturge.api.capability.PlayerResearch;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.recipe.DustTrigger;
import com.leclowndu93150.thaumaturge.api.recipe.IInfusionRecipe;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGated;
import com.leclowndu93150.thaumaturge.compat.jei.category.ArcaneWorkbenchCategory;
import com.leclowndu93150.thaumaturge.compat.jei.category.CrucibleCategory;
import com.leclowndu93150.thaumaturge.compat.jei.category.DustTriggerCategory;
import com.leclowndu93150.thaumaturge.compat.jei.category.InfusionCategory;
import com.leclowndu93150.thaumaturge.compat.jei.category.MultiblockCategory;
import com.leclowndu93150.thaumaturge.compat.jei.category.ResearchConstructCategory;
import com.leclowndu93150.thaumaturge.compat.jei.category.ResearchConstructRecipe;
import com.mojang.blaze3d.platform.InputConstants;
import com.xingluo01.thaumaturgejei.ThaumaturgeJei;
import com.xingluo01.thaumaturgejei.jei.ResearchAccess;
import com.xingluo01.thaumaturgejei.jei.ResearchJeiPlugin;
import java.util.Optional;
import java.util.function.Function;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.category.extensions.IRecipeCategoryDecorator;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.runtime.IJeiKeyMapping;
import mezz.jei.api.runtime.IJeiKeyMappings;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * 神秘使原版 JEI 配方页「未达成前置」快捷键跳转兼容层。
 *
 * <p>通过 JEI 官方 {@link IRecipeCategoryDecorator} 挂接到神秘使 8 个带研究前置门控的配方类别上，
 * 在不修改、不反射上游实现的前提下：
 * <ol>
 *   <li>当鼠标悬停在未达成前置的屏障（BARRIER）区域时，记录当前帧的未达成 {@link ResearchGate}
 *       并在原生「缺少研究」悬停提示下方追加按键跳转提示；</li>
 *   <li>当玩家按下 JEI 查配方（Show Recipe，默认 R）或查用途（Show Uses，默认 U）快捷键时，
 *       直接调用 {@link ResearchJeiPlugin#openResearchPages} 跳转到本模组 JEI 研究页中的对应页，
 *       即使该研究尚未解锁也能跳转（页面披露仍由 {@code DisclosureGate} 严格门控）。</li>
 * </ol>
 */
@EventBusSubscriber(modid = ThaumaturgeJei.MOD_ID, value = Dist.CLIENT)
final class ThaumaturgePrerequisiteCompat {
    /** 当前帧鼠标悬停命中的未达成研究门控；每帧渲染前清空，避免切屏或移出后残留误触发。 */
    private static ResearchGate hoveredGate;
    private static Screen hoveredScreen;

    private ThaumaturgePrerequisiteCompat() {}

    /** 向 JEI 注册所有神秘使原版带未达成前置标识的配方类别装饰器。 */
    static void registerDecorators(IAdvancedRegistration registration) {
        // 坐标范围与 Thaumaturge 1.1.0 各 Category.getTooltip() 内的未达成前置屏障判定区一一对应。
        registerGatedHolder(registration, ArcaneWorkbenchCategory.RECIPE_TYPE, 10.0, 34.0, 4.0, 28.0);
        registerGatedHolder(registration, CrucibleCategory.RECIPE_TYPE, 22.0, 40.0, 14.0, 30.0);
        registerGatedHolder(registration, DustTriggerCategory.RECIPE_TYPE, 87.0, 105.0, 20.0, 36.0);
        registerInfusionHolder(registration, InfusionCategory.RECIPE_TYPE);
        registerInfusionHolder(registration, InfusionCategory.ENCHANTMENT_RECIPE_TYPE);
        registerInfusionHolder(registration, InfusionCategory.RUNIC_RECIPE_TYPE);
        // MultiblockCategory: x in (72 - arrowWidth/2 - 14, 72 - arrowWidth/2 + 4), arrowWidth=26 -> (45, 63)
        registerGatedHolder(registration, MultiblockCategory.RECIPE_TYPE, 45.0, 63.0, 4.0, 20.0);
        registerDecorator(
                registration,
                ResearchConstructCategory.RECIPE_TYPE,
                122.0,
                142.0,
                36.0,
                56.0,
                ThaumaturgePrerequisiteCompat::missingGateForConstruct);
    }

    private static <R extends Recipe<?> & ResearchGated> void registerGatedHolder(
            IAdvancedRegistration registration,
            RecipeType<RecipeHolder<R>> recipeType,
            double minX,
            double maxX,
            double minY,
            double maxY) {
        registerDecorator(
                registration,
                recipeType,
                minX,
                maxX,
                minY,
                maxY,
                holder -> missingGateForGated(holder == null ? null : holder.value()));
    }

    private static <R extends Recipe<?> & IInfusionRecipe> void registerInfusionHolder(
            IAdvancedRegistration registration, RecipeType<RecipeHolder<R>> recipeType) {
        registerDecorator(
                registration,
                recipeType,
                92.0,
                108.0,
                9.0,
                25.0,
                holder -> {
                    if (holder != null && holder.value() instanceof ResearchGated gated) {
                        return missingGateForGated(gated);
                    }
                    return Optional.empty();
                });
    }

    private static <T> void registerDecorator(
            IAdvancedRegistration registration,
            RecipeType<T> recipeType,
            double minX,
            double maxX,
            double minY,
            double maxY,
            Function<T, Optional<ResearchGate>> missingGateExtractor) {
        registration.addRecipeCategoryDecorator(recipeType, new IRecipeCategoryDecorator<>() {
            @Override
            public void draw(
                    T recipe,
                    IRecipeCategory<T> recipeCategory,
                    IRecipeSlotsView recipeSlotsView,
                    GuiGraphics guiGraphics,
                    double mouseX,
                    double mouseY) {
                if (!isInside(mouseX, mouseY, minX, maxX, minY, maxY)) {
                    return;
                }
                missingGateExtractor.apply(recipe).ifPresent(gate -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client != null && client.screen != null) {
                        hoveredGate = gate;
                        hoveredScreen = client.screen;
                    }
                });
            }

            @Override
            public void decorateTooltips(
                    ITooltipBuilder tooltip,
                    T recipe,
                    IRecipeCategory<T> recipeCategory,
                    IRecipeSlotsView recipeSlotsView,
                    double mouseX,
                    double mouseY) {
                if (!isInside(mouseX, mouseY, minX, maxX, minY, maxY)) {
                    return;
                }
                if (missingGateExtractor.apply(recipe).isEmpty()) {
                    return;
                }
                resolveJumpKeyLabel().ifPresent(keyName -> tooltip.add(
                        Component.translatable("jei.thaumaturge_jei.compat.jump_research", keyName)
                                .withStyle(ChatFormatting.AQUA)));
            }
        });
    }

    /** 每帧渲染开始前清空悬停缓存，确保只记录本帧真实命中的未达成前置。 */
    @SubscribeEvent
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        hoveredGate = null;
        hoveredScreen = null;
    }

    /**
     * 以 LOW 优先级监听按键：仅当 JEI 搜索框或常规物品槽未消费该按键，且鼠标正悬停于
     * 神秘使原版配方页的未达成前置图标上时，触发跳转至本模组 JEI 研究页。
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        ResearchGate gate = hoveredGate;
        if (gate == null || event.getScreen() != hoveredScreen) {
            return;
        }
        IJeiRuntime runtime = ResearchAccess.runtime();
        if (runtime == null) {
            return;
        }
        IJeiKeyMappings keys = runtime.getKeyMappings();
        InputConstants.Key pressed = InputConstants.getKey(event.getKeyCode(), event.getScanCode());
        if (!matchesJumpKey(keys, pressed)) {
            return;
        }
        if (ResearchJeiPlugin.openResearchPages(gate.entry(), gate.stage())) {
            hoveredGate = null;
            hoveredScreen = null;
            event.setCanceled(true);
        }
    }

    private static Optional<ResearchGate> missingGateForGated(ResearchGated gated) {
        if (gated == null) {
            return Optional.empty();
        }
        Player player = currentPlayer();
        if (player == null) {
            return Optional.empty();
        }
        Optional<ResearchGate> gateOpt = gated.researchGate();
        if (gateOpt.isEmpty() || gateOpt.get().negate()) {
            return Optional.empty();
        }
        if (gated.doesPassGate(player)) {
            return Optional.empty();
        }
        return gateOpt;
    }

    private static Optional<ResearchGate> missingGateForConstruct(ResearchConstructRecipe recipe) {
        if (recipe == null || recipe.entryId() == null) {
            return Optional.empty();
        }
        Player player = currentPlayer();
        if (player == null) {
            return Optional.empty();
        }
        ResourceLocation entryId = recipe.entryId();
        int stageIndex = recipe.stageIndex();
        PlayerResearch research = PlayerResearchAccess.of(player);
        boolean passed = research != null
                && (research.hasCompleted(entryId) || research.hasReachedStage(entryId, stageIndex));
        if (passed) {
            return Optional.empty();
        }
        return Optional.of(new ResearchGate(entryId, Optional.of(stageIndex), false));
    }

    private static boolean matchesJumpKey(IJeiKeyMappings keys, InputConstants.Key pressed) {
        if (keys == null || pressed == null) {
            return false;
        }
        IJeiKeyMapping showRecipe = keys.getShowRecipe();
        IJeiKeyMapping showUses = keys.getShowUses();
        return (showRecipe != null && !showRecipe.isUnbound() && showRecipe.isActiveAndMatches(pressed))
                || (showUses != null && !showUses.isUnbound() && showUses.isActiveAndMatches(pressed));
    }

    private static Optional<Component> resolveJumpKeyLabel() {
        IJeiRuntime runtime = ResearchAccess.runtime();
        if (runtime == null) {
            return Optional.empty();
        }
        IJeiKeyMappings keys = runtime.getKeyMappings();
        if (keys == null) {
            return Optional.empty();
        }
        IJeiKeyMapping showRecipe = keys.getShowRecipe();
        if (showRecipe != null && !showRecipe.isUnbound()) {
            return Optional.of(showRecipe.getTranslatedKeyMessage());
        }
        IJeiKeyMapping showUses = keys.getShowUses();
        if (showUses != null && !showUses.isUnbound()) {
            return Optional.of(showUses.getTranslatedKeyMessage());
        }
        return Optional.empty();
    }

    private static Player currentPlayer() {
        Minecraft client = Minecraft.getInstance();
        return client == null ? null : client.player;
    }

    private static boolean isInside(double x, double y, double minX, double maxX, double minY, double maxY) {
        return x > minX && x < maxX && y > minY && y < maxY;
    }
}
