package com.xingluo01.thaumaturgejei.client;

import com.xingluo01.thaumaturgejei.aspect.AspectFromItemRecipe;
import com.xingluo01.thaumaturgejei.golem.GolemMaterialCatalog;
import com.xingluo01.thaumaturgejei.jei.ResearchAccess;
import com.xingluo01.thaumaturgejei.jei.ResearchJeiPlugin;
import com.xingluo01.thaumaturgejei.research.ResearchLookup;
import com.xingluo01.thaumaturgejei.wand.WandPartsCatalog;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * main / client 桥接实现。只在客户端执行，负责把当前玩家、注册表访问与配方管理器交给 main 侧。
 *
 * <p>索引在配方同步后重建：登录瞬间客户端 {@code RecipeManager} 还没有完整配方，等到
 * {@code RecipesUpdatedEvent} 才能把阶段配方与 {@code ResearchGated} 产出纳入反向索引。
 * JEI 启动时 {@link ResearchJeiPlugin} 会再重建一次并注册页面。
 */
@EventBusSubscriber(modid = "thaumaturge_jei", value = Dist.CLIENT)
public final class ResearchClientBridge implements ResearchAccess.ClientBridge {
    /** JEI 19.70 RecipesGui 面板纵向开销：顶部导航头 32 + 布局边距 8 + 配方边框 8 + 4px 缓冲。 */
    private static final int JEI_RECIPE_CHROME_HEIGHT = 52;
    /** JEI 19.70 RecipeGuiSizing 的最小/默认最大面板高度与居中搜索栏预留。 */
    private static final int JEI_DEFAULT_MIN_PANEL_HEIGHT = 175;
    private static final int JEI_DEFAULT_MAX_PANEL_HEIGHT = 350;
    private static final int JEI_VERTICAL_MARGIN = 76;

    private static Minecraft minecraft() {
        return Minecraft.getInstance();
    }

    @Override
    public Player player() {
        Minecraft client = minecraft();
        return client == null ? null : client.player;
    }

    @Override
    public RegistryAccess registryAccess() {
        Minecraft client = minecraft();
        if (client == null || client.level == null) {
            return null;
        }
        return client.level.registryAccess();
    }

    @Override
    public RecipeManager recipeManager() {
        Minecraft client = minecraft();
        if (client == null || client.level == null) {
            return null;
        }
        return client.level.getRecipeManager();
    }

    @Override
    public IDrawable createHeaderDrawable(int width, Component title, Component categoryLine) {
        return ResearchHeaderDrawable.create(width, title, categoryLine);
    }

    @Override
    public IRecipeCategory<AspectFromItemRecipe> createAspectFromItemCategory(IGuiHelper helper) {
        return new AspectFromItemCategory(helper);
    }

    @Override
    public IRecipeCategory<WandPartsCatalog.WandPage> createWandCapCategory(IGuiHelper helper) {
        return new WandPartsCategory(helper, WandPartsCatalog.Kind.CAP, ResearchJeiPlugin.WAND_CAP_TYPE);
    }

    @Override
    public IRecipeCategory<WandPartsCatalog.WandPage> createWandRodCategory(IGuiHelper helper) {
        return new WandPartsCategory(helper, WandPartsCatalog.Kind.ROD, ResearchJeiPlugin.WAND_ROD_TYPE);
    }

    @Override
    public IRecipeCategory<GolemMaterialCatalog.GolemPage> createGolemMaterialCategory(IGuiHelper helper) {
        return new GolemMaterialCategory(helper, ResearchJeiPlugin.GOLEM_MATERIAL_TYPE);
    }

    @Override
    public int preferredPageHeight(int minHeight, int maxHeight, int defaultHeight) {
        Minecraft client = minecraft();
        if (client == null || client.getWindow() == null) {
            return defaultHeight;
        }
        int panelHeight = resolveJeiPanelHeight(client);
        int contentHeight = panelHeight - JEI_RECIPE_CHROME_HEIGHT;
        return Math.clamp(contentHeight, minHeight, maxHeight);
    }

    @Override
    public void addBookWidget(
            IRecipeExtrasBuilder extras, int x, int y, ResourceLocation entryId, int stageIndex) {
        if (extras == null || entryId == null) {
            return;
        }
        ThaumonomiconSlotWidget widget = new ThaumonomiconSlotWidget(x, y, entryId, stageIndex);
        extras.addWidget(widget);
        extras.addInputHandler(widget);
    }

    @Override
    public void addPrerequisiteWidget(
            IRecipeExtrasBuilder extras,
            int x,
            int y,
            ResourceLocation currentEntryId,
            List<ResearchLookup.Reference> targets) {
        if (extras == null || targets == null || targets.isEmpty()) {
            return;
        }
        PrerequisiteSlotWidget widget = new PrerequisiteSlotWidget(x, y, currentEntryId, targets);
        extras.addWidget(widget);
        extras.addInputHandler(widget);
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        ThaumaturgePrerequisiteCompat.registerDecorators(registration);
    }

    private static int resolveJeiPanelHeight(Minecraft client) {
        IJeiRuntime runtime = ResearchAccess.runtime();
        Screen screen = client.screen;
        if (runtime != null && screen instanceof IRecipesGui) {
            Optional<IGuiProperties> properties = runtime.getScreenHelper().getGuiProperties(screen);
            if (properties.isPresent() && properties.get().guiYSize() > 0) {
                return properties.get().guiYSize();
            }
        }
        int screenHeight = client.getWindow().getGuiScaledHeight();
        return Math.clamp(
                screenHeight - JEI_VERTICAL_MARGIN,
                JEI_DEFAULT_MIN_PANEL_HEIGHT,
                JEI_DEFAULT_MAX_PANEL_HEIGHT);
    }

    /** 在客户端初始化阶段注入桥接，此时 main 侧 JEI 类别尚未判定任何页面。 */
    @SubscribeEvent
    public static void onClientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        ResearchAccess.install(new ResearchClientBridge());
    }

    /**
     * 配方同步完成后重建索引：此时客户端 {@code RecipeManager} 已有完整配方，
     * 阶段配方与 {@code ResearchGated} 产出才能进入反向索引。
     */
    @SubscribeEvent
    public static void onRecipesUpdated(net.neoforged.neoforge.client.event.RecipesUpdatedEvent event) {
        rebuild();
    }

    /** 标签同步或数据包重载后刷新注魔稳定物目录，使数据包新增的 tag 稳定物立即生效。 */
    @SubscribeEvent
    public static void onTagsUpdated(net.neoforged.neoforge.event.TagsUpdatedEvent event) {
        if (event.getUpdateCause() == net.neoforged.neoforge.event.TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) {
            ResearchAccess.rebuildStabilityCatalog();
            ResearchJeiPlugin.refreshStabilityRecipes();
        }
    }

    /** JEI 运行时可用后要等一 tick 才能建布局，自检挂在这里消费待办。 */
    @SubscribeEvent
    public static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        ResearchJeiPlugin.tickPendingLayoutCheck();
    }

    private static void rebuild() {
        if (ResearchAccess.rebuildIndex()) {
            ResearchJeiPlugin.refreshRecipes();
        }
        ResearchAccess.rebuildStabilityCatalog();
        ResearchJeiPlugin.refreshStabilityRecipes();
    }
}
