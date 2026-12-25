package com.xingluo01.thaumaturgejei.jei;

import com.xingluo01.thaumaturgejei.aspect.AspectFromItemRecipe;
import com.xingluo01.thaumaturgejei.golem.GolemMaterialCatalog;
import com.xingluo01.thaumaturgejei.research.ResearchLookup;
import com.xingluo01.thaumaturgejei.stability.StabilityCatalog;
import com.xingluo01.thaumaturgejei.wand.WandPartsCatalog;
import java.util.List;
import java.util.function.Supplier;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * main 与 client 源集之间的桥接。main 侧只持有接口与 Supplier，不引用 net.minecraft.client；
 * 真实的玩家查询与运行时 registry access 由 client 侧在 FMLClientSetupEvent 注入。
 */
public final class ResearchAccess {
    /** client 侧提供的运行时查询、控件工厂与配方兼容层注册能力。 */
    public interface ClientBridge {
        /** 当前客户端玩家；不在世界内时返回 null。 */
        Player player();

        /** 当前客户端注册表访问；不可用时返回 null。 */
        net.minecraft.core.RegistryAccess registryAccess();

        /** 当前客户端配方管理器；不在世界内时返回 null。 */
        RecipeManager recipeManager();

        /** 创建顶部标题与研究篇章副标题的客户端缩放绘制对象；不可用时返回 null。 */
        IDrawable createHeaderDrawable(int width, Component title, Component categoryLine);

        /** 创建覆写 draw（含 GuiGraphics）的要素参考页类别；不可用时返回 null。 */
        IRecipeCategory<AspectFromItemRecipe> createAspectFromItemCategory(IGuiHelper helper);

        /** 创建「杖端」参考页类别；不可用时返回 null。 */
        IRecipeCategory<WandPartsCatalog.WandPage> createWandCapCategory(IGuiHelper helper);

        /** 创建「杖柄与杖芯」参考页类别；不可用时返回 null。 */
        IRecipeCategory<WandPartsCatalog.WandPage> createWandRodCategory(IGuiHelper helper);

        /** 创建「傀儡材料」参考页类别；不可用时返回 null。 */
        IRecipeCategory<GolemMaterialCatalog.GolemPage> createGolemMaterialCategory(IGuiHelper helper);

        /** 根据当前 JEI 配方窗口与 GUI 缩放倍率计算研究页理想高度，避免非 4x 缩放下留白过多。 */
        int preferredPageHeight(int minHeight, int maxHeight, int defaultHeight);

        /** 在研究页左侧第三行添加魔导手册交互槽位（含灰度/问号覆盖层与点击跳转书页）。 */
        void addBookWidget(
                IRecipeExtrasBuilder extras, int x, int y, ResourceLocation entryId, int stageIndex);

        /** 在研究页左侧第四行及以下添加血缘最近前置研究快速跳转槽位（单条或末槽轮换）。 */
        void addPrerequisiteWidget(
                IRecipeExtrasBuilder extras,
                int x,
                int y,
                ResourceLocation currentEntryId,
                List<ResearchLookup.Reference> targets);

        /** 向 JEI 高级注册点挂接上游 Thaumaturge 配方页未达成前置的快捷键跳转兼容层。 */
        void registerAdvanced(IAdvancedRegistration registration);
    }

    private static final ResearchLookup LOOKUP = new ResearchLookup();
    private static final StabilityCatalog STABILITY_CATALOG = new StabilityCatalog();
    private static final WandPartsCatalog WAND_CATALOG = new WandPartsCatalog();
    private static final GolemMaterialCatalog GOLEM_CATALOG = new GolemMaterialCatalog();
    private static volatile ClientBridge bridge;
    private static volatile IJeiRuntime runtime;

    private ResearchAccess() {}

    public static void install(ClientBridge clientBridge) {
        bridge = clientBridge;
    }

    public static void setRuntime(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    public static IJeiRuntime runtime() {
        return runtime;
    }

    public static ResearchLookup lookup() {
        return LOOKUP;
    }

    /** 注魔稳定物动态目录，供 JEI 稳定物类别与数据包重载刷新使用。 */
    public static StabilityCatalog stabilityCatalog() {
        return STABILITY_CATALOG;
    }

    /** 杖端 / 杖柄与杖芯目录，供 JEI 法杖参考类别与页面布局使用。 */
    public static WandPartsCatalog wandCatalog() {
        return WAND_CATALOG;
    }

    /** 傀儡材料目录，供 JEI 傀儡材料参考类别与页面布局使用。 */
    public static GolemMaterialCatalog golemCatalog() {
        return GOLEM_CATALOG;
    }

    /** 当前玩家，供门控判定使用；未接入客户端时返回 null（一律遮蔽）。 */
    public static Player player() {
        ClientBridge current = bridge;
        return current == null ? null : current.player();
    }

    /** 当前注册表访问，供索引构建使用。 */
    public static net.minecraft.core.RegistryAccess registryAccess() {
        ClientBridge current = bridge;
        return current == null ? null : current.registryAccess();
    }

    /** 当前客户端配方管理器，供解析阶段配方与 ResearchGated 配方使用。 */
    public static RecipeManager recipeManager() {
        ClientBridge current = bridge;
        return current == null ? null : current.recipeManager();
    }

    /** 创建顶部标题头控件（含加粗下划线 +2 字号标题与灰色 -1 字号大章行）；未接客户端时返回 null。 */
    public static IDrawable createHeaderDrawable(int width, Component title, Component categoryLine) {
        ClientBridge current = bridge;
        return current == null ? null : current.createHeaderDrawable(width, title, categoryLine);
    }

    /** 创建「从物品提取要素」客户端类别；未接客户端时返回 null，调用方跳过注册。 */
    public static IRecipeCategory<AspectFromItemRecipe> createAspectFromItemCategory(IGuiHelper helper) {
        ClientBridge current = bridge;
        return current == null ? null : current.createAspectFromItemCategory(helper);
    }

    /** 创建「杖端」客户端类别；未接客户端时返回 null，调用方跳过注册。 */
    public static IRecipeCategory<WandPartsCatalog.WandPage> createWandCapCategory(IGuiHelper helper) {
        ClientBridge current = bridge;
        return current == null ? null : current.createWandCapCategory(helper);
    }

    /** 创建「杖柄与杖芯」客户端类别；未接客户端时返回 null，调用方跳过注册。 */
    public static IRecipeCategory<WandPartsCatalog.WandPage> createWandRodCategory(IGuiHelper helper) {
        ClientBridge current = bridge;
        return current == null ? null : current.createWandRodCategory(helper);
    }

    /** 创建「傀儡材料」客户端类别；未接客户端时返回 null，调用方跳过注册。 */
    public static IRecipeCategory<GolemMaterialCatalog.GolemPage> createGolemMaterialCategory(IGuiHelper helper) {
        ClientBridge current = bridge;
        return current == null ? null : current.createGolemMaterialCategory(helper);
    }

    /** 根据当前窗口与 GUI 缩放计算研究页动态高度；未接客户端时回退默认值。 */
    public static int preferredPageHeight(int minHeight, int maxHeight, int defaultHeight) {
        ClientBridge current = bridge;
        return current == null ? defaultHeight : current.preferredPageHeight(minHeight, maxHeight, defaultHeight);
    }

    /** 在左侧第三行添加魔导手册槽位与点击跳转处理器；未接客户端时安全跳过。 */
    public static void addBookWidget(
            IRecipeExtrasBuilder extras, int x, int y, ResourceLocation entryId, int stageIndex) {
        ClientBridge current = bridge;
        if (current != null) {
            current.addBookWidget(extras, x, y, entryId, stageIndex);
        }
    }

    /** 在左侧添加前置研究跳转槽位与点击处理器；未接客户端或无目标时安全跳过。 */
    public static void addPrerequisiteWidget(
            IRecipeExtrasBuilder extras,
            int x,
            int y,
            ResourceLocation currentEntryId,
            List<ResearchLookup.Reference> targets) {
        ClientBridge current = bridge;
        if (current != null && targets != null && !targets.isEmpty()) {
            current.addPrerequisiteWidget(extras, x, y, currentEntryId, targets);
        }
    }

    /** 委托客户端挂接上游配方页未达成前置的 JEI 装饰器兼容层。 */
    public static void registerAdvanced(IAdvancedRegistration registration) {
        ClientBridge current = bridge;
        if (current != null && registration != null) {
            current.registerAdvanced(registration);
        }
    }

    /** 有注册表访问时重建研究索引；客户端登录与 JEI 初始化两条路径共用。 */
    public static boolean rebuildIndex() {
        net.minecraft.core.RegistryAccess access = registryAccess();
        if (access == null) {
            return false;
        }
        int beforePages = LOOKUP.pages().size();
        int beforeItems = LOOKUP.linkedItemCount();
        int beforeRecipes = LOOKUP.linkedRecipeCount();
        LOOKUP.rebuild(access, recipeManager());
        int pages = LOOKUP.pages().size();
        int items = LOOKUP.linkedItemCount();
        int recipes = LOOKUP.linkedRecipeCount();
        // 同一次登录里配方同步与 JEI 启动都会重建，只有结果变化时才打日志。
        if (pages != beforePages || items != beforeItems || recipes != beforeRecipes) {
            com.xingluo01.thaumaturgejei.ThaumaturgeJei.LOGGER.info(
                    "研究索引重建完成：{} 个研究页，{} 个关联物品，{} 条封锁配方，覆盖 {} 个命名空间",
                    pages, items, recipes, LOOKUP.namespaceCount());
        }
        return true;
    }

    /** 重建注魔稳定物动态目录（扫描标签与 AltarStabiliser 实现），结果变化时输出日志。 */
    public static boolean rebuildStabilityCatalog() {
        int beforeGroups = STABILITY_CATALOG.groups().size();
        int beforeItems = STABILITY_CATALOG.itemCount();
        STABILITY_CATALOG.rebuild();
        int groups = STABILITY_CATALOG.groups().size();
        int items = STABILITY_CATALOG.itemCount();
        if (groups != beforeGroups || items != beforeItems) {
            com.xingluo01.thaumaturgejei.ThaumaturgeJei.LOGGER.info(
                    "注魔稳定物目录重建完成：{} 组公式，{} 种稳定物", groups, items);
        }
        return groups > 0;
    }

    /** 重建杖端与杖柄/杖芯目录（扫描物品与上游部件注册表），返回是否至少发现一个可展示页面。 */
    public static boolean rebuildWandCatalog() {
        WandPartsCatalog.Snapshot before = WAND_CATALOG.snapshot();
        WandPartsCatalog.Snapshot after = WAND_CATALOG.rebuild();
        if (after.capCount() != before.capCount() || after.rodCount() != before.rodCount()) {
            com.xingluo01.thaumaturgejei.ThaumaturgeJei.LOGGER.info(
                    "法杖参考目录重建完成：{} 种杖端，{} 种杖柄与杖芯",
                    after.capCount(), after.rodCount());
        }
        return after.capCount() > 0 || after.rodCount() > 0;
    }

    /** 重建傀儡材料目录（扫描上游材料注册表），返回是否至少发现一种材料。 */
    public static boolean rebuildGolemCatalog() {
        int before = GOLEM_CATALOG.pages().size();
        List<GolemMaterialCatalog.GolemPage> after = GOLEM_CATALOG.rebuild();
        if (after.size() != before) {
            com.xingluo01.thaumaturgejei.ThaumaturgeJei.LOGGER.info(
                    "傀儡材料参考目录重建完成：{} 种材料", after.size());
        }
        return !after.isEmpty();
    }

    /** 供扩展点使用的只读 supplier 视图。 */
    public static Supplier<Player> playerSupplier() {
        return ResearchAccess::player;
    }
}
