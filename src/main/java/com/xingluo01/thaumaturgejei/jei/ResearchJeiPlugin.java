package com.xingluo01.thaumaturgejei.jei;

import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.IResearchStage;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.xingluo01.thaumaturgejei.ThaumaturgeJei;
import com.xingluo01.thaumaturgejei.aspect.AspectFromItemCatalog;
import com.xingluo01.thaumaturgejei.aspect.AspectFromItemRecipe;
import com.xingluo01.thaumaturgejei.golem.GolemMaterialCatalog;
import com.xingluo01.thaumaturgejei.research.DisclosureGate;
import com.xingluo01.thaumaturgejei.research.ResearchLookup;
import com.xingluo01.thaumaturgejei.research.ResearchPage;
import com.xingluo01.thaumaturgejei.stability.StabilityGroup;
import com.xingluo01.thaumaturgejei.wand.WandPartsCatalog;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 本模组的 JEI 入口，注册「魔导手册研究」「注魔稳定物」「从物品提取要素」「杖端 / 杖柄与杖芯」与「傀儡材料」等自定义 recipe 类别。
 *
 * <p>本类位于 main 源集且不引用 net.minecraft.client：类别绘制只覆写 createRecipeExtras，
 * 其签名不含 GuiGraphics。玩家与注册表访问由 client 源集注入。
 *
 * @see docs/ARCHITECTURE.md
 * @see docs/RESEARCH_DISCLOSURE.md
 * @see docs/INFUSION_STABILITY.md
 */
@JeiPlugin
public final class ResearchJeiPlugin implements IModPlugin {
    /** 研究页 recipe 类型。 */
    public static final RecipeType<ResearchPage> TYPE =
            RecipeType.create(ThaumaturgeJei.MOD_ID, "research_page", ResearchPage.class);

    /** 注魔稳定物概览 recipe 类型。 */
    public static final RecipeType<StabilityGroup> STABILITY_TYPE =
            RecipeType.create(ThaumaturgeJei.MOD_ID, "infusion_stability", StabilityGroup.class);

    /** 「从物品提取要素」参考页 recipe 类型。 */
    public static final RecipeType<AspectFromItemRecipe> ASPECT_TYPE =
            RecipeType.create(ThaumaturgeJei.MOD_ID, "aspect_from_item", AspectFromItemRecipe.class);

    /** 「杖端」参考页 recipe 类型。 */
    public static final RecipeType<WandPartsCatalog.WandPage> WAND_CAP_TYPE =
            RecipeType.create(ThaumaturgeJei.MOD_ID, "wand_cap", WandPartsCatalog.WandPage.class);

    /** 「杖柄与杖芯」参考页 recipe 类型。 */
    public static final RecipeType<WandPartsCatalog.WandPage> WAND_ROD_TYPE =
            RecipeType.create(ThaumaturgeJei.MOD_ID, "wand_rod", WandPartsCatalog.WandPage.class);

    /** 「傀儡材料」参考页 recipe 类型。 */
    public static final RecipeType<GolemMaterialCatalog.GolemPage> GOLEM_MATERIAL_TYPE =
            RecipeType.create(ThaumaturgeJei.MOD_ID, "golem_material", GolemMaterialCatalog.GolemPage.class);

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ThaumaturgeJei.MOD_ID, "jei");

    /** 已交给 JEI 的页面映射，按内容比对支持重载时替换过时页面、避免重复注册。 */
    private static final Map<String, ResearchPage> REGISTERED = new HashMap<>();

    /** 已交给 JEI 的注魔稳定物分组映射，供标签/数据包重载时增量刷新。 */
    private static final Map<String, StabilityGroup> REGISTERED_STABILITY = new HashMap<>();

    /** 布局自检抽查的页数。 */
    private static final int LAYOUT_SAMPLE = 8;

    /** 已注册的研究页类别实例，供前置快捷键跳转兼容层直开指定研究页。 */
    private static volatile ResearchCategory researchCategory;

    /** 待执行的布局自检标记；由 {@link #tickPendingLayoutCheck()} 消费。 */
    private static volatile boolean layoutCheckPending;

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IJeiHelpers helpers = registration.getJeiHelpers();
        ResearchCategory category = new ResearchCategory(helpers.getGuiHelper());
        StabilityCategory stabilityCategory = new StabilityCategory(helpers.getGuiHelper());
        researchCategory = category;
        registration.addRecipeCategories(category, stabilityCategory);
        IRecipeCategory<AspectFromItemRecipe> aspectCategory =
                ResearchAccess.createAspectFromItemCategory(helpers.getGuiHelper());
        if (aspectCategory == null) {
            ThaumaturgeJei.LOGGER.warn("JEI 要素参考页类别未注册：客户端桥接尚未接入");
        } else {
            registration.addRecipeCategories(aspectCategory);
            ThaumaturgeJei.LOGGER.info("JEI 要素参考页类别已注册：{}", ASPECT_TYPE.getUid());
        }
        IRecipeCategory<WandPartsCatalog.WandPage> wandCapCategory =
                ResearchAccess.createWandCapCategory(helpers.getGuiHelper());
        IRecipeCategory<WandPartsCatalog.WandPage> wandRodCategory =
                ResearchAccess.createWandRodCategory(helpers.getGuiHelper());
        if (wandCapCategory == null || wandRodCategory == null) {
            ThaumaturgeJei.LOGGER.warn("JEI 法杖参考页类别未注册：客户端桥接尚未接入");
        } else {
            registration.addRecipeCategories(wandCapCategory, wandRodCategory);
            ThaumaturgeJei.LOGGER.info(
                    "JEI 法杖参考页类别已注册：{} / {}",
                    WAND_CAP_TYPE.getUid(),
                    WAND_ROD_TYPE.getUid());
        }
        IRecipeCategory<GolemMaterialCatalog.GolemPage> golemCategory =
                ResearchAccess.createGolemMaterialCategory(helpers.getGuiHelper());
        if (golemCategory == null) {
            ThaumaturgeJei.LOGGER.warn("JEI 傀儡材料参考页类别未注册：客户端桥接尚未接入");
        } else {
            registration.addRecipeCategories(golemCategory);
            ThaumaturgeJei.LOGGER.info(
                    "JEI 傀儡材料参考页类别已注册：{}", GOLEM_MATERIAL_TYPE.getUid());
        }
        ThaumaturgeJei.LOGGER.info("JEI 研究类别已注册：{}", TYPE.getUid());
        ThaumaturgeJei.LOGGER.info("JEI 注魔稳定物类别已注册：{}", STABILITY_TYPE.getUid());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(STABILITY_TYPE, TTItems.INFUSION_MATRIX.get());
        registration.addRecipeCatalysts(WAND_CAP_TYPE, TTItems.ARCANE_WORKBENCH.get());
        registration.addRecipeCatalysts(WAND_ROD_TYPE, TTItems.ARCANE_WORKBENCH.get());
        registration.addRecipeCatalysts(GOLEM_MATERIAL_TYPE, TTItems.GOLEM_BUILDER.get());
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        ResearchAccess.registerAdvanced(registration);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        // JEI 在配方同步之后启动，此刻重建索引才能拿到阶段配方的产出物品。
        ResearchAccess.rebuildIndex();
        List<ResearchPage> pages = ResearchAccess.lookup().pages();
        if (pages.isEmpty()) {
            ThaumaturgeJei.LOGGER.info("JEI 研究页为空：注册表内没有可用研究条目");
        } else {
            registration.addRecipes(TYPE, pages);
            synchronized (REGISTERED) {
                REGISTERED.clear();
                for (ResearchPage page : pages) {
                    REGISTERED.put(keyOf(page), page);
                }
            }
            ThaumaturgeJei.LOGGER.info("JEI 研究页已注册：{} 页", pages.size());
        }

        List<AspectFromItemRecipe> aspectRecipes = AspectFromItemCatalog.rebuild(registration);
        if (aspectRecipes.isEmpty()) {
            ThaumaturgeJei.LOGGER.info("JEI 要素参考页为空：当前没有带要素的物品");
        } else {
            registration.addRecipes(ASPECT_TYPE, aspectRecipes);
            ThaumaturgeJei.LOGGER.info("JEI 要素参考页已注册：{} 页", aspectRecipes.size());
        }

        ResearchAccess.rebuildStabilityCatalog();
        List<StabilityGroup> groups = ResearchAccess.stabilityCatalog().groups();
        synchronized (REGISTERED_STABILITY) {
            REGISTERED_STABILITY.clear();
            for (StabilityGroup group : groups) {
                REGISTERED_STABILITY.put(group.id(), group);
            }
        }
        if (groups.isEmpty()) {
            ThaumaturgeJei.LOGGER.info("JEI 注魔稳定物概览为空：当前未发现可用稳定物");
        } else {
            registration.addRecipes(STABILITY_TYPE, groups);
            ThaumaturgeJei.LOGGER.info(
                    "JEI 注魔稳定物概览已注册：{} 组，覆盖 {} 种稳定物",
                    groups.size(),
                    ResearchAccess.stabilityCatalog().itemCount());
        }

        ResearchAccess.rebuildWandCatalog();
        WandPartsCatalog.Snapshot wands = ResearchAccess.wandCatalog().snapshot();
        if (wands.caps().isEmpty() && wands.rods().isEmpty()) {
            ThaumaturgeJei.LOGGER.info("JEI 法杖参考页为空：未发现杖端、杖柄或杖芯");
        } else {
            if (!wands.caps().isEmpty()) {
                registration.addRecipes(WAND_CAP_TYPE, wands.caps());
            }
            if (!wands.rods().isEmpty()) {
                registration.addRecipes(WAND_ROD_TYPE, wands.rods());
            }
            ThaumaturgeJei.LOGGER.info(
                    "JEI 法杖参考页已注册：{} 种杖端，{} 种杖柄与杖芯",
                    wands.capCount(), wands.rodCount());
        }

        ResearchAccess.rebuildGolemCatalog();
        List<GolemMaterialCatalog.GolemPage> golems = ResearchAccess.golemCatalog().pages();
        if (golems.isEmpty()) {
            ThaumaturgeJei.LOGGER.info("JEI 傀儡材料参考页为空：未发现可用傀儡材料");
        } else {
            registration.addRecipes(GOLEM_MATERIAL_TYPE, golems);
            ThaumaturgeJei.LOGGER.info("JEI 傀儡材料参考页已注册：{} 种材料", golems.size());
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        ResearchAccess.setRuntime(jeiRuntime);
        ThaumaturgeJei.LOGGER.info("JEI 研究插件已接入运行时");
        // 世界切换后解锁状态或数据包标签可能变化，补一次增量刷新。
        refreshRecipes();
        refreshStabilityRecipes();
        verifyFocusLookup(jeiRuntime);
        // 布局自检必须延后：此刻 JEI 还没给 Internal.jeiRuntime 赋值，
        // 直接建布局会在 RecipeLayoutBuilder.buildRecipeLayout 里抛 "JeiRuntime is not available"。
        layoutCheckPending = true;
    }

    @Override
    public void onRuntimeUnavailable() {
        ResearchAccess.setRuntime(null);
        layoutCheckPending = false;
    }

    /**
     * 在 JEI 中直接打开指定研究条目（及可选阶段）的研究页，即使玩家尚未解锁该研究也能跳转，
     * 披露状态仍严格由 {@link DisclosureGate} 遮蔽控制。
     */
    public static boolean openResearchPages(ResourceLocation entryId, Optional<Integer> stage) {
        IJeiRuntime runtime = ResearchAccess.runtime();
        ResearchCategory category = researchCategory;
        if (runtime == null || category == null || entryId == null) {
            return false;
        }
        List<ResearchPage> targets = ResearchAccess.lookup().pagesFor(entryId, stage);
        if (targets.isEmpty()) {
            return false;
        }
        runtime.getRecipesGui().showRecipes(category, targets, List.of());
        return true;
    }

    /**
     * 按给定顺序在 JEI 中打开一组研究页引用（用于前置槽单跳或末槽轮换多项跳转），
     * 按引用去重保序，跳转后每页仍由 {@link DisclosureGate} 独立门控。
     */
    public static boolean openResearchPages(List<ResearchLookup.Reference> references) {
        IJeiRuntime runtime = ResearchAccess.runtime();
        ResearchCategory category = researchCategory;
        if (runtime == null || category == null || references == null || references.isEmpty()) {
            return false;
        }
        ResearchLookup lookup = ResearchAccess.lookup();
        Set<ResearchLookup.Reference> seen = new LinkedHashSet<>();
        List<ResearchPage> targets = new ArrayList<>(references.size());
        for (ResearchLookup.Reference ref : references) {
            if (ref == null || !seen.add(ref)) {
                continue;
            }
            lookup.pageFor(ref).ifPresent(targets::add);
        }
        if (targets.isEmpty()) {
            return false;
        }
        runtime.getRecipesGui().showRecipes(category, targets, List.of());
        return true;
    }

    /** 客户端每 tick 调用一次；运行时可用后跑一次布局自检，跑完即清除待办。 */
    public static void tickPendingLayoutCheck() {
        if (!layoutCheckPending) {
            return;
        }
        IJeiRuntime runtime = ResearchAccess.runtime();
        if (runtime == null) {
            return;
        }
        layoutCheckPending = false;
        try {
            verifyLayouts(runtime);
        } catch (RuntimeException exception) {
            ThaumaturgeJei.LOGGER.error("研究页布局自检异常", exception);
        }
        try {
            verifyStabilityLayouts(runtime);
        } catch (RuntimeException exception) {
            ThaumaturgeJei.LOGGER.error("注魔稳定物布局自检异常", exception);
        }
        try {
            verifyAspectLayouts(runtime);
        } catch (RuntimeException exception) {
            ThaumaturgeJei.LOGGER.error("要素参考页布局自检异常", exception);
        }
        try {
            verifyWandLayouts(runtime);
        } catch (RuntimeException exception) {
            ThaumaturgeJei.LOGGER.error("法杖参考页布局自检异常", exception);
        }
        try {
            verifyGolemLayouts(runtime);
        } catch (RuntimeException exception) {
            ThaumaturgeJei.LOGGER.error("傀儡材料参考页布局自检异常", exception);
        }
    }

    /** 世界切换或数据包重载后由 client 侧调用：新增未注册页面，并替换内容发生变化的旧页面。 */
    public static void refreshRecipes() {
        IJeiRuntime runtime = ResearchAccess.runtime();
        if (runtime == null) {
            return;
        }
        List<ResearchPage> pages = ResearchAccess.lookup().pages();
        if (pages.isEmpty()) {
            return;
        }
        List<ResearchPage> fresh = new ArrayList<>();
        List<ResearchPage> obsolete = new ArrayList<>();
        synchronized (REGISTERED) {
            for (ResearchPage page : pages) {
                String key = keyOf(page);
                ResearchPage existing = REGISTERED.get(key);
                if (existing == null) {
                    REGISTERED.put(key, page);
                    fresh.add(page);
                } else if (!sameItems(existing, page)) {
                    REGISTERED.put(key, page);
                    obsolete.add(existing);
                    fresh.add(page);
                }
            }
        }
        if (fresh.isEmpty() && obsolete.isEmpty()) {
            return;
        }
        IRecipeManager manager = runtime.getRecipeManager();
        if (!obsolete.isEmpty()) {
            manager.hideRecipes(TYPE, obsolete);
        }
        if (!fresh.isEmpty()) {
            manager.addRecipes(TYPE, fresh);
        }
        ThaumaturgeJei.LOGGER.info("JEI 研究页增量刷新：新增/更新 {} 页，隐藏旧页 {} 页", fresh.size(), obsolete.size());
    }

    /** 数据包或标签重载后由 client 侧调用：增量同步注魔稳定物概览分组。 */
    public static void refreshStabilityRecipes() {
        IJeiRuntime runtime = ResearchAccess.runtime();
        if (runtime == null) {
            return;
        }
        List<StabilityGroup> groups = ResearchAccess.stabilityCatalog().groups();
        List<StabilityGroup> fresh = new ArrayList<>();
        List<StabilityGroup> obsolete = new ArrayList<>();
        synchronized (REGISTERED_STABILITY) {
            Map<String, StabilityGroup> next = new HashMap<>(groups.size());
            for (StabilityGroup group : groups) {
                next.put(group.id(), group);
                StabilityGroup existing = REGISTERED_STABILITY.get(group.id());
                if (existing == null) {
                    fresh.add(group);
                } else if (!sameStabilityGroup(existing, group)) {
                    obsolete.add(existing);
                    fresh.add(group);
                }
            }
            for (Map.Entry<String, StabilityGroup> entry : REGISTERED_STABILITY.entrySet()) {
                if (!next.containsKey(entry.getKey())) {
                    obsolete.add(entry.getValue());
                }
            }
            if (!fresh.isEmpty() || !obsolete.isEmpty()) {
                REGISTERED_STABILITY.clear();
                REGISTERED_STABILITY.putAll(next);
            }
        }
        if (fresh.isEmpty() && obsolete.isEmpty()) {
            return;
        }
        IRecipeManager manager = runtime.getRecipeManager();
        if (!obsolete.isEmpty()) {
            manager.hideRecipes(STABILITY_TYPE, obsolete);
        }
        if (!fresh.isEmpty()) {
            manager.addRecipes(STABILITY_TYPE, fresh);
        }
        ThaumaturgeJei.LOGGER.info(
                "JEI 注魔稳定物概览增量刷新：新增/更新 {} 组，隐藏旧组 {} 组", fresh.size(), obsolete.size());
    }

    private static boolean sameStabilityGroup(StabilityGroup a, StabilityGroup b) {
        return Float.compare(a.baseAmount(), b.baseAmount()) == 0
                && a.sharingRule() == b.sharingRule()
                && sameItemList(a.items(), b.items());
    }

    private static boolean sameItems(ResearchPage a, ResearchPage b) {
        return sameItemList(a.beforeItems(), b.beforeItems()) && sameItemList(a.afterItems(), b.afterItems());
    }

    private static boolean sameItemList(List<ItemStack> left, List<ItemStack> right) {
        if (left.size() != right.size()) {
            return false;
        }
        for (int index = 0; index < left.size(); index++) {
            if (left.get(index).getItem() != right.get(index).getItem()) {
                return false;
            }
        }
        return true;
    }

    private static String keyOf(ResearchPage page) {
        return page.entryId() + "#" + page.stageIndex();
    }

    /**
     * 运行期自检：取索引里的第一个关联物品，分别按 INPUT（U 键）与 OUTPUT（R 键）聚焦查询，
     * 确认研究页真的能被物品查询命中，而不是只存在于注册表里。
     */
    private static void verifyFocusLookup(IJeiRuntime runtime) {
        IRecipeManager manager = runtime.getRecipeManager();
        long total = manager.createRecipeLookup(TYPE).includeHidden().get().count();
        ItemStack sample = ResearchAccess.lookup().sampleItem();
        if (sample.isEmpty()) {
            ThaumaturgeJei.LOGGER.info("JEI 研究页可查询：{} 页；索引内无关联物品，跳过查询键自检", total);
            return;
        }
        IFocusFactory focusFactory = runtime.getJeiHelpers().getFocusFactory();
        long uses = countFocused(manager, focusFactory, sample, RecipeIngredientRole.INPUT);
        long recipes = countFocused(manager, focusFactory, sample, RecipeIngredientRole.OUTPUT);
        ThaumaturgeJei.LOGGER.info(
                "JEI 研究页查询自检：共 {} 页，样例物品 {} 命中 U={} / R={}",
                total, BuiltInRegistries.ITEM.getKey(sample.getItem()), uses, recipes);
    }

    private static long countFocused(
            IRecipeManager manager, IFocusFactory focusFactory, ItemStack stack, RecipeIngredientRole role) {
        IFocus<ItemStack> focus = focusFactory.createFocus(role, VanillaTypes.ITEM_STACK, stack);
        return manager.createRecipeLookup(TYPE).limitFocus(List.of(focus)).includeHidden().get().count();
    }

    /**
     * 布局自检：抽几页真正构建一次 recipe 布局，并触发 {@code createRecipeExtras}。
     *
     * <p>只看注册数量发现不了绘制期异常（例如控件实参顺序传反会抛
     * {@code IllegalArgumentException: width must be >= 0}，玩家看到的是"该配方已崩溃"）。
     * {@code getSlotUnderMouse} 是公开 API 里唯一无参且会调用 ensureRecipeExtrasAreCreated 的入口。
     */
    private static void verifyLayouts(IJeiRuntime runtime) {
        List<ResearchPage> pages = ResearchAccess.lookup().pages();
        IRecipeCategory<ResearchPage> category = runtime.getRecipeManager().getRecipeCategory(TYPE);
        if (category == null || pages.isEmpty()) {
            ThaumaturgeJei.LOGGER.warn("研究页布局自检跳过：类别或页面缺失");
            return;
        }
        IFocusGroup emptyFocus = runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();
        Player player = ResearchAccess.player();

        // 抽样优先覆盖双槽页、已完成页与仅解锁未完成页，确保各类槽位与占位符渲染分支都被真实执行。
        Set<Integer> picked = new LinkedHashSet<>();
        for (int index = 0; index < pages.size() && picked.size() < LAYOUT_SAMPLE / 4; index++) {
            ResearchPage page = pages.get(index);
            if (page.hasBeforeItems() && page.hasAfterItems()) {
                picked.add(index);
            }
        }
        for (int index = 0; index < pages.size() && picked.size() < LAYOUT_SAMPLE / 2; index++) {
            ResearchPage page = pages.get(index);
            IResearchEntry entry = ResearchAccess.lookup().entry(page.entryId());
            IResearchStage stage = resolveStage(entry, page.stageIndex());
            if (DisclosureGate.stateOf(player, page.entryId(), page.stageIndex(), entry, stage)
                    == DisclosureGate.DisclosureState.UNLOCKED_INCOMPLETE) {
                picked.add(index);
            }
        }
        for (int index = 0; index < pages.size() && picked.size() < LAYOUT_SAMPLE - 2; index++) {
            ResearchPage page = pages.get(index);
            IResearchEntry entry = ResearchAccess.lookup().entry(page.entryId());
            IResearchStage stage = resolveStage(entry, page.stageIndex());
            if (DisclosureGate.isTextReadable(player, page.entryId(), page.stageIndex(), entry, stage)) {
                picked.add(index);
            }
        }
        int step = Math.max(1, pages.size() / LAYOUT_SAMPLE);
        for (int index = 0; index < pages.size() && picked.size() < LAYOUT_SAMPLE; index += step) {
            picked.add(index);
        }

        int checked = 0;
        int failed = 0;
        int readable = 0;
        int afterVisible = 0;
        int unlockedIncomplete = 0;
        for (int index : picked) {
            ResearchPage page = pages.get(index);
            checked++;
            IResearchEntry entry = ResearchAccess.lookup().entry(page.entryId());
            IResearchStage stage = resolveStage(entry, page.stageIndex());
            DisclosureGate.DisclosureState state =
                    DisclosureGate.stateOf(player, page.entryId(), page.stageIndex(), entry, stage);
            if (DisclosureGate.isTextReadable(player, page.entryId(), page.stageIndex(), entry, stage)) {
                readable++;
            }
            if (state == DisclosureGate.DisclosureState.COMPLETED) {
                afterVisible++;
            } else if (state == DisclosureGate.DisclosureState.UNLOCKED_INCOMPLETE) {
                unlockedIncomplete++;
            }
            try {
                Optional<IRecipeLayoutDrawable<ResearchPage>> layout =
                        runtime.getRecipeManager().createRecipeLayoutDrawable(category, page, emptyFocus);
                if (layout.isEmpty()) {
                    failed++;
                    continue;
                }
                layout.get().getSlotUnderMouse(0, 0);
            } catch (RuntimeException exception) {
                failed++;
                if (failed == 1) {
                    ThaumaturgeJei.LOGGER.error(
                            "研究页布局自检失败：{}#{}", page.entryId(), page.stageIndex(), exception);
                }
            }
        }
        ThaumaturgeJei.LOGGER.info(
                "研究页布局自检：抽查 {} 页，失败 {} 页，其中可读 {} 页，研究后可见 {} 页，仅解锁未完成 {} 页（当前动态高度 {}px）",
                checked, failed, readable, afterVisible, unlockedIncomplete, category.getHeight());
        ThaumaturgeJei.LOGGER.info(
                "研究页披露自检：玩家已解锁条目 {} 个（-1 表示研究数据未绑定）",
                DisclosureGate.knownCount(player));
    }

    /** 布局自检：全量校验当前所有注魔稳定物概览页可正常构建并触发 extras，杜绝页面崩溃。 */
    private static void verifyStabilityLayouts(IJeiRuntime runtime) {
        List<StabilityGroup> groups = ResearchAccess.stabilityCatalog().groups();
        IRecipeCategory<StabilityGroup> category = runtime.getRecipeManager().getRecipeCategory(STABILITY_TYPE);
        if (category == null || groups.isEmpty()) {
            ThaumaturgeJei.LOGGER.warn("注魔稳定物布局自检跳过：类别或分组为空");
            return;
        }
        IFocusGroup emptyFocus = runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();
        int checked = 0;
        int failed = 0;
        for (StabilityGroup group : groups) {
            checked++;
            try {
                Optional<IRecipeLayoutDrawable<StabilityGroup>> layout =
                        runtime.getRecipeManager().createRecipeLayoutDrawable(category, group, emptyFocus);
                if (layout.isEmpty()) {
                    failed++;
                    continue;
                }
                layout.get().getSlotUnderMouse(0, 0);
            } catch (RuntimeException exception) {
                failed++;
                if (failed == 1) {
                    ThaumaturgeJei.LOGGER.error("注魔稳定物布局自检失败：{}", group.id(), exception);
                }
            }
        }
        ThaumaturgeJei.LOGGER.info(
                "注魔稳定物布局自检：抽查 {} 页，失败 {} 页（覆盖 {} 种稳定物，当前动态高度 {}px）",
                checked,
                failed,
                ResearchAccess.stabilityCatalog().itemCount(),
                category.getHeight());
    }

    /** 要素参考页布局自检：抽样构建布局，确保上游要素槽与自定义渲染器不会在真实页面崩溃。 */
    private static void verifyAspectLayouts(IJeiRuntime runtime) {
        List<AspectFromItemRecipe> recipes = AspectFromItemCatalog.recipes();
        IRecipeCategory<AspectFromItemRecipe> category = runtime.getRecipeManager().getRecipeCategory(ASPECT_TYPE);
        if (category == null || recipes.isEmpty()) {
            ThaumaturgeJei.LOGGER.warn("要素参考页布局自检跳过：类别或配方为空");
            return;
        }
        IFocusGroup emptyFocus = runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();
        int step = Math.max(1, recipes.size() / LAYOUT_SAMPLE);
        int checked = 0;
        int failed = 0;
        for (int index = 0; index < recipes.size() && checked < LAYOUT_SAMPLE; index += step) {
            AspectFromItemRecipe recipe = recipes.get(index);
            checked++;
            try {
                var layout = runtime.getRecipeManager().createRecipeLayoutDrawable(category, recipe, emptyFocus);
                if (layout.isEmpty()) {
                    failed++;
                    continue;
                }
                layout.get().getSlotUnderMouse(0, 0);
            } catch (RuntimeException exception) {
                failed++;
                if (failed == 1) {
                    ThaumaturgeJei.LOGGER.error("要素参考页布局自检失败：{}", recipe.source(), exception);
                }
            }
        }
        ThaumaturgeJei.LOGGER.info(
                "JEI 要素参考页布局自检：抽查 {} 页，失败 {} 页（共 {} 页）", checked, failed, recipes.size());
    }

    /** 法杖参考页布局自检：逐页构建杖端 / 杖柄与杖芯页面，确认槽位与自定义绘制不崩溃。 */
    private static void verifyWandLayouts(IJeiRuntime runtime) {
        WandPartsCatalog.Snapshot wands = ResearchAccess.wandCatalog().snapshot();
        IFocusGroup emptyFocus = runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();
        verifyWandCategoryLayouts(runtime, WAND_CAP_TYPE, wands.caps(), "杖端", emptyFocus);
        verifyWandCategoryLayouts(runtime, WAND_ROD_TYPE, wands.rods(), "杖柄与杖芯", emptyFocus);
    }

    private static void verifyWandCategoryLayouts(
            IJeiRuntime runtime,
            RecipeType<WandPartsCatalog.WandPage> type,
            List<WandPartsCatalog.WandPage> pages,
            String label,
            IFocusGroup emptyFocus) {
        IRecipeCategory<WandPartsCatalog.WandPage> category = runtime.getRecipeManager().getRecipeCategory(type);
        if (category == null || pages.isEmpty()) {
            ThaumaturgeJei.LOGGER.warn("JEI {}布局自检跳过：类别或页面为空", label);
            return;
        }
        int failed = 0;
        for (WandPartsCatalog.WandPage page : pages) {
            try {
                var layout = runtime.getRecipeManager().createRecipeLayoutDrawable(category, page, emptyFocus);
                if (layout.isEmpty()) {
                    failed++;
                    continue;
                }
                layout.get().getSlotUnderMouse(0, 0);
            } catch (RuntimeException exception) {
                failed++;
                if (failed == 1) {
                    ThaumaturgeJei.LOGGER.error("JEI {}布局自检失败：{}", label, page.id(), exception);
                }
            }
        }
        ThaumaturgeJei.LOGGER.info(
                "JEI {}布局自检：抽查 {} 页，失败 {} 页（当前高度 {}px）",
                label, pages.size(), failed, category.getHeight());
    }

    /** 傀儡材料参考页布局自检：逐页构建页面，确认槽位与自定义绘制不崩溃。 */
    private static void verifyGolemLayouts(IJeiRuntime runtime) {
        List<GolemMaterialCatalog.GolemPage> pages = ResearchAccess.golemCatalog().pages();
        IRecipeCategory<GolemMaterialCatalog.GolemPage> category =
                runtime.getRecipeManager().getRecipeCategory(GOLEM_MATERIAL_TYPE);
        if (category == null || pages.isEmpty()) {
            ThaumaturgeJei.LOGGER.warn("JEI 傀儡材料布局自检跳过：类别或页面为空");
            return;
        }
        IFocusGroup emptyFocus = runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();
        int failed = 0;
        for (GolemMaterialCatalog.GolemPage page : pages) {
            try {
                var layout = runtime.getRecipeManager().createRecipeLayoutDrawable(category, page, emptyFocus);
                if (layout.isEmpty()) {
                    failed++;
                    continue;
                }
                layout.get().getSlotUnderMouse(0, 0);
            } catch (RuntimeException exception) {
                failed++;
                if (failed == 1) {
                    ThaumaturgeJei.LOGGER.error("JEI 傀儡材料布局自检失败：{}", page.id(), exception);
                }
            }
        }
        ThaumaturgeJei.LOGGER.info(
                "JEI 傀儡材料布局自检：抽查 {} 页，失败 {} 页（当前高度 {}px）",
                pages.size(), failed, category.getHeight());
    }

    private static IResearchStage resolveStage(IResearchEntry entry, int stageIndex) {
        if (entry == null || stageIndex < 0 || stageIndex >= entry.stages().size()) {
            return null;
        }
        return entry.stages().get(stageIndex);
    }
}
