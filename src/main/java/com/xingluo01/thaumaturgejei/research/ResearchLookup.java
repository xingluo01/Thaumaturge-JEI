package com.xingluo01.thaumaturgejei.research;

import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGated;
import com.leclowndu93150.thaumaturge.api.research.IResearchCategory;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.IResearchStage;
import com.leclowndu93150.thaumaturge.api.research.ResearchAddendum;
import com.leclowndu93150.thaumaturge.api.research.ResearchIcon;
import com.leclowndu93150.thaumaturge.api.research.ResearchParent;
import com.leclowndu93150.thaumaturge.api.research.ResearchRequirement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

/**
 * 研究条目的只读索引。运行期从客户端注册表与同步到客户端的配方集构建，不复制研究表、不反射上游内部实现。
 *
 * <p>每个研究页的关联物品严格拆分为两类：
 * <ul>
 *   <li>研究前物品（{@code beforeItems}）：{@code stage.obtain()}、{@code stage.craft()}
 *       以及不属于本条目配方产出的展示图标；</li>
 *   <li>研究后物品（{@code afterItems}）：{@code stage.recipes()} 产出、末阶段附录
 *       {@code entry.addenda().recipes()} 产出、所有指向该研究阶段的 {@link ResearchGated} 配方产出，
 *       以及属于本条目研究成果的图标（绝不放入研究前列表，避免未完成时剧透）。</li>
 * </ul>
 *
 * @see docs/RESEARCH_DISCLOSURE.md
 */
public final class ResearchLookup {
    /** 一条研究页的引用。 */
    public record Reference(Identifier entryId, int stageIndex) {}

    /** 索引不可变快照，rebuild 构建完成后一次性替换，避免重建期间出现读写空窗。 */
    private record Snapshot(
            Map<Identifier, IResearchEntry> entries,
            Map<Identifier, Set<Reference>> byItem,
            Map<Identifier, Reference> byRecipe,
            Map<Reference, ResearchPage> byRef,
            Map<Identifier, List<Reference>> nearestParents,
            Set<String> namespaces,
            List<ResearchPage> pages,
            ItemStack sample) {
        static final Snapshot EMPTY =
                new Snapshot(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Set.of(), List.of(), ItemStack.EMPTY);
    }

    private volatile Snapshot snapshot = Snapshot.EMPTY;

    /** 用客户端注册表与同步到的配方集重建索引；每次 JEI reload 或世界切换都会调用。 */
    public void rebuild(RegistryAccess access, RecipeMap recipes) {
        Map<Identifier, IResearchEntry> newEntries = new HashMap<>();
        Map<Identifier, Set<Reference>> newByItem = new HashMap<>();
        Map<Identifier, Reference> newByRecipe = new HashMap<>();
        Set<String> newNamespaces = new HashSet<>();

        Registry<IResearchEntry> registry = access.lookupOrThrow(IResearchEntry.REGISTRY_KEY);
        for (IResearchEntry entry : registry) {
            Identifier entryId = registry.getKey(entry);
            if (entryId != null) {
                newEntries.put(entryId, entry);
                newNamespaces.add(entryId.getNamespace());
            }
        }

        // 先扫描所有带 ResearchGate 的配方，把配方级封锁产出挂到目标 (条目, 阶段)。
        Map<Reference, Set<Item>> gatedOutputsByStage =
                collectGatedRecipes(access, recipes, newEntries, newByRecipe);

        List<ResearchPage> built = new ArrayList<>();
        Set<Item> allBeforeItems = new LinkedHashSet<>();
        Set<Item> allAfterItems = new LinkedHashSet<>();

        for (Map.Entry<Identifier, IResearchEntry> mapEntry : newEntries.entrySet()) {
            Identifier entryId = mapEntry.getKey();
            IResearchEntry entry = mapEntry.getValue();
            List<IResearchStage> stages = entry.stages();
            if (stages.isEmpty()) {
                continue;
            }

            // 第一遍收集本条目各阶段与附录的全部产出物品，用于区分图标是否属于研究成果。
            int lastStage = stages.size() - 1;
            List<Set<Item>> stageOutputs = new ArrayList<>(stages.size());
            Set<Item> entryOutcomes = new LinkedHashSet<>();
            for (int stageIndex = 0; stageIndex < stages.size(); stageIndex++) {
                Reference ref = new Reference(entryId, stageIndex);
                Set<Item> outputs = new LinkedHashSet<>();
                addRecipeOutputs(
                        outputs, stages.get(stageIndex).recipes(), ref, access, recipes, newByRecipe);
                Set<Item> gated = gatedOutputsByStage.get(ref);
                if (gated != null) {
                    outputs.addAll(gated);
                }
                if (stageIndex == lastStage) {
                    for (ResearchAddendum addendum : entry.addenda()) {
                        addRecipeOutputs(outputs, addendum.recipes(), ref, access, recipes, newByRecipe);
                    }
                }
                stageOutputs.add(outputs);
                entryOutcomes.addAll(outputs);
            }

            Set<Item> nonOutcomeIcons = new LinkedHashSet<>();
            Set<Item> outcomeIcons = new LinkedHashSet<>();
            for (ResearchIcon icon : entry.icons()) {
                if (icon.kind() != ResearchIcon.Kind.ITEM) {
                    continue;
                }
                Item item = BuiltInRegistries.ITEM.getValue(icon.id());
                if (item == null || item == Items.AIR) {
                    continue;
                }
                if (entryOutcomes.contains(item)) {
                    outcomeIcons.add(item);
                } else {
                    nonOutcomeIcons.add(item);
                }
            }

            for (int stageIndex = 0; stageIndex < stages.size(); stageIndex++) {
                IResearchStage stage = stages.get(stageIndex);
                Reference ref = new Reference(entryId, stageIndex);

                Set<Item> beforeSet = new LinkedHashSet<>();
                addRequirementItems(beforeSet, stage.obtain());
                addRequirementItems(beforeSet, stage.craft());
                beforeSet.addAll(nonOutcomeIcons);

                Set<Item> afterSet = new LinkedHashSet<>(stageOutputs.get(stageIndex));
                // 仅在末阶段补入属于研究成果的条目图标，严禁跨阶段前移到前序阶段以免提前剧透。
                if (stageIndex == lastStage && !outcomeIcons.isEmpty()) {
                    afterSet.addAll(outcomeIcons);
                }

                List<ItemStack> beforeStacks = toStacks(beforeSet);
                List<ItemStack> afterStacks = toStacks(afterSet);
                allBeforeItems.addAll(beforeSet);
                allAfterItems.addAll(afterSet);

                indexItems(newByItem, beforeSet, ref);
                indexItems(newByItem, afterSet, ref);
                built.add(new ResearchPage(entryId, stageIndex, beforeStacks, afterStacks));
            }
        }
        sortPages(built, newEntries);

        Map<Identifier, Set<Reference>> immutableByItem = new HashMap<>(newByItem.size());
        for (Map.Entry<Identifier, Set<Reference>> itemEntry : newByItem.entrySet()) {
            immutableByItem.put(itemEntry.getKey(), Set.copyOf(itemEntry.getValue()));
        }

        Map<Reference, ResearchPage> newByRef = new HashMap<>(built.size());
        for (ResearchPage page : built) {
            newByRef.put(new Reference(page.entryId(), page.stageIndex()), page);
        }
        Map<Identifier, List<Reference>> newNearestParents = buildNearestParents(newEntries);

        snapshot = new Snapshot(
                Map.copyOf(newEntries),
                Map.copyOf(immutableByItem),
                Map.copyOf(newByRecipe),
                Map.copyOf(newByRef),
                Map.copyOf(newNearestParents),
                Set.copyOf(newNamespaces),
                List.copyOf(built),
                pickSampleItem(allBeforeItems, allAfterItems));
    }

    /**
     * 给 JEI 展示页一个稳定顺序：先按 Thaumonomicon 分类的 {@code index()}，再按条目在手册网格中的
     * {@code row()} / {@code column()}，最后按条目 id 与阶段序号兜底。JEI 按注册顺序展示同一类别下的配方。
     */
    private static void sortPages(List<ResearchPage> pages, Map<Identifier, IResearchEntry> entries) {
        pages.sort(Comparator
                .comparingInt((ResearchPage page) -> categoryIndex(entries.get(page.entryId())))
                .thenComparingInt(page -> entries.get(page.entryId()).row())
                .thenComparingInt(page -> entries.get(page.entryId()).column())
                .thenComparing(page -> page.entryId().toString())
                .thenComparingInt(ResearchPage::stageIndex));
    }

    private static int categoryIndex(IResearchEntry entry) {
        if (entry == null) {
            return Integer.MAX_VALUE;
        }
        Holder<IResearchCategory> category = entry.category();
        if (category == null || !category.isBound()) {
            return Integer.MAX_VALUE;
        }
        return category.value().index();
    }

    /** 全部研究页，供 JEI 注册为 recipe。 */
    public List<ResearchPage> pages() {
        return snapshot.pages();
    }

    /**
     * 查找指向指定研究条目（及可选阶段）的 JEI 研究页列表，供原版配方页前置跳转兼容层使用。
     *
     * <p>若传入具体阶段优先返回该阶段页；若该条目无任何带物品索引页（纯文本研究），
     * 只要条目存在于注册表内仍会即时构造对应阶段页，避免跳转时无页可开。
     */
    public List<ResearchPage> pagesFor(Identifier entryId, Optional<Integer> targetStage) {
        if (entryId == null) {
            return List.of();
        }
        Snapshot current = snapshot;
        List<ResearchPage> matchingEntry = new ArrayList<>();
        ResearchPage exactStage = null;
        int requestedStage = targetStage == null ? -1 : targetStage.orElse(-1);
        for (ResearchPage page : current.pages()) {
            if (!entryId.equals(page.entryId())) {
                continue;
            }
            matchingEntry.add(page);
            if (requestedStage >= 0 && page.stageIndex() == requestedStage) {
                exactStage = page;
            }
        }
        if (exactStage != null) {
            return List.of(exactStage);
        }
        if (!matchingEntry.isEmpty()) {
            return List.copyOf(matchingEntry);
        }
        IResearchEntry entry = current.entries().get(entryId);
        if (entry == null || entry.stages().isEmpty()) {
            return List.of();
        }
        int lastStage = entry.stages().size() - 1;
        int clamped = requestedStage < 0 ? 0 : Math.min(requestedStage, lastStage);
        return List.of(new ResearchPage(entryId, clamped, List.of(), List.of()));
    }

    /**
     * 解析指定研究页的「血缘最近」前置研究列表（已排除冗余祖先与无页触发 key）。
     *
     * <ul>
     *   <li>多阶段研究的后续阶段（{@code stageIndex > 0}）：唯一返回本条目上一阶段；</li>
     *   <li>第 0 阶段：优先取条目显式连线 {@code parents}（无则取全部 {@code parents}，再无则回退
     *       阶段/大章中的真实研究条目），并对父节点执行传递规约，仅保留血缘最近的直接前置。</li>
     * </ul>
     */
    public List<Reference> nearestPrerequisites(Identifier entryId, int stageIndex) {
        if (entryId == null || stageIndex < 0) {
            return List.of();
        }
        Snapshot current = snapshot;
        IResearchEntry entry = current.entries().get(entryId);
        if (entry == null || stageIndex >= entry.stages().size()) {
            return List.of();
        }
        if (stageIndex > 0) {
            return List.of(new Reference(entryId, stageIndex - 1));
        }
        return current.nearestParents().getOrDefault(entryId, List.of());
    }

    /** 按精确引用查找研究页；纯文本研究无索引页时即时构造兜底页，保证跳转不落空。 */
    public Optional<ResearchPage> pageFor(Reference ref) {
        if (ref == null || ref.entryId() == null || ref.stageIndex() < 0) {
            return Optional.empty();
        }
        Snapshot current = snapshot;
        ResearchPage indexed = current.byRef().get(ref);
        if (indexed != null) {
            return Optional.of(indexed);
        }
        IResearchEntry entry = current.entries().get(ref.entryId());
        if (entry == null || entry.stages().isEmpty()) {
            return Optional.empty();
        }
        int clamped = Math.min(ref.stageIndex(), entry.stages().size() - 1);
        return Optional.of(new ResearchPage(ref.entryId(), clamped, List.of(), List.of()));
    }

    /** 物品对应的研究页引用；无关联时返回空集合。 */
    public Set<Reference> referencesFor(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Set.of();
        }
        Set<Reference> refs = snapshot.byItem().get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        return refs == null ? Set.of() : refs;
    }

    /** 配方 id 对应的研究页引用；无关联时返回空。 */
    public Optional<Reference> referenceForRecipe(Identifier recipeId) {
        if (recipeId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.byRecipe().get(recipeId));
    }

    public IResearchEntry entry(Identifier entryId) {
        if (entryId == null) {
            return null;
        }
        return snapshot.entries().get(entryId);
    }

    /** 已建立反向索引的物品数量，用于运行期诊断。 */
    public int linkedItemCount() {
        return snapshot.byItem().size();
    }

    /** 已关联研究封锁的配方数量，用于运行期诊断。 */
    public int linkedRecipeCount() {
        return snapshot.byRecipe().size();
    }

    /** 索引中的样例物品（优先同时出现在研究前与研究后两类槽中），用于运行期双键自检。 */
    public ItemStack sampleItem() {
        return snapshot.sample();
    }

    /** 条目来源的命名空间数量，用于证明研究条目是自动收集而非硬编码。 */
    public int namespaceCount() {
        return snapshot.namespaces().size();
    }

    private static Map<Reference, Set<Item>> collectGatedRecipes(
            RegistryAccess access,
            RecipeMap recipes,
            Map<Identifier, IResearchEntry> entryMap,
            Map<Identifier, Reference> recipeIndex) {
        Map<Reference, Set<Item>> gatedOutputs = new HashMap<>();
        if (recipes == null) {
            return gatedOutputs;
        }
        for (RecipeHolder<?> holder : recipes.values()) {
            if (!(holder.value() instanceof ResearchGated gated)) {
                continue;
            }
            Optional<ResearchGate> gateOpt = gated.researchGate();
            if (gateOpt.isEmpty()) {
                continue;
            }
            ResearchGate gate = gateOpt.get();
            if (gate.negate()) {
                continue;
            }
            IResearchEntry entry = entryMap.get(gate.entry());
            if (entry == null || entry.stages().isEmpty()) {
                continue;
            }
            int lastStage = entry.stages().size() - 1;
            int targetStage = gate.stage().orElse(lastStage);
            if (targetStage < 0) {
                targetStage = 0;
            } else if (targetStage > lastStage) {
                targetStage = lastStage;
            }
            Reference ref = new Reference(gate.entry(), targetStage);
            recipeIndex.put(holder.id().identifier(), ref);

            ItemStack result = resultItem(holder.value(), access);
            if (result != null && !result.isEmpty() && result.getItem() != Items.AIR) {
                gatedOutputs.computeIfAbsent(ref, key -> new LinkedHashSet<>()).add(result.getItem());
            }
        }
        return gatedOutputs;
    }

    private static void addRecipeOutputs(
            Collection<Item> out,
            List<Identifier> recipeIds,
            Reference ref,
            RegistryAccess access,
            RecipeMap recipes,
            Map<Identifier, Reference> recipeIndex) {
        if (recipeIds.isEmpty()) {
            return;
        }
        for (Identifier recipeId : recipeIds) {
            recipeIndex.putIfAbsent(recipeId, ref);
            if (recipes == null) {
                continue;
            }
            RecipeHolder<?> holder = recipes.byKey(ResourceKey.create(Registries.RECIPE, recipeId));
            if (holder == null) {
                continue;
            }
            ItemStack result = resultItem(holder.value(), access);
            if (result != null && !result.isEmpty() && result.getItem() != Items.AIR) {
                out.add(result.getItem());
            }
        }
    }

    /**
     * 读取 26.1.2 配方展示（{@link Recipe#display()}）里的首个产出物品。
     *
     * <p>26.1.2 移除了 {@code Recipe#getResultItem}，产出改由 {@link RecipeDisplay#result()} 的
     * {@code SlotDisplay} 经注册表上下文解析；无展示或解析为空时返回 {@link ItemStack#EMPTY}。
     */
    private static ItemStack resultItem(Recipe<?> recipe, RegistryAccess access) {
        ContextMap context = new ContextMap.Builder()
                .withParameter(SlotDisplayContext.REGISTRIES, access)
                .create(SlotDisplayContext.CONTEXT);
        for (RecipeDisplay display : recipe.display()) {
            ItemStack stack = display.result().resolveForFirstStack(context);
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void indexItems(
            Map<Identifier, Set<Reference>> itemIndex, Collection<Item> items, Reference ref) {
        for (Item item : items) {
            itemIndex.computeIfAbsent(BuiltInRegistries.ITEM.getKey(item), key -> new LinkedHashSet<>())
                    .add(ref);
        }
    }

    private static List<ItemStack> toStacks(Collection<Item> items) {
        if (items.isEmpty()) {
            return List.of();
        }
        List<ItemStack> stacks = new ArrayList<>(items.size());
        for (Item item : items) {
            stacks.add(new ItemStack(item));
        }
        return List.copyOf(stacks);
    }

    private static Map<Identifier, List<Reference>> buildNearestParents(
            Map<Identifier, IResearchEntry> entryMap) {
        Map<Identifier, Set<Identifier>> parentGraph = new HashMap<>(entryMap.size());
        for (Map.Entry<Identifier, IResearchEntry> mapEntry : entryMap.entrySet()) {
            Identifier entryId = mapEntry.getKey();
            IResearchEntry entry = mapEntry.getValue();
            Set<Identifier> direct = new LinkedHashSet<>();
            for (ResearchParent parent : entry.parents()) {
                Identifier pid = parent.id();
                if (pid != null && !pid.equals(entryId) && hasStages(entryMap.get(pid))) {
                    direct.add(pid);
                }
            }
            parentGraph.put(entryId, direct);
        }

        Map<Identifier, Set<Identifier>> ancestorCache = new HashMap<>(entryMap.size());
        Map<Identifier, List<Reference>> result = new HashMap<>(entryMap.size());

        for (Map.Entry<Identifier, IResearchEntry> mapEntry : entryMap.entrySet()) {
            Identifier entryId = mapEntry.getKey();
            IResearchEntry entry = mapEntry.getValue();
            if (!hasStages(entry)) {
                continue;
            }
            List<Reference> candidates = collectRawEntryParents(entryId, entry, entryMap);
            if (candidates.isEmpty()) {
                continue;
            }
            List<Reference> nearest = reduceToNearest(candidates, parentGraph, ancestorCache);
            if (!nearest.isEmpty()) {
                result.put(entryId, List.copyOf(nearest));
            }
        }
        return result;
    }

    private static List<Reference> collectRawEntryParents(
            Identifier entryId, IResearchEntry entry, Map<Identifier, IResearchEntry> entryMap) {
        Map<Identifier, Reference> explicit = new LinkedHashMap<>();
        Map<Identifier, Reference> all = new LinkedHashMap<>();
        for (ResearchParent parent : entry.parents()) {
            Identifier pid = parent.id();
            if (pid == null || pid.equals(entryId)) {
                continue;
            }
            IResearchEntry target = entryMap.get(pid);
            if (!hasStages(target)) {
                continue;
            }
            int lastStage = target.stages().size() - 1;
            int targetStage = parent.stage() > 0
                    ? Math.clamp(parent.stage() - 1, 0, lastStage)
                    : lastStage;
            Reference ref = new Reference(pid, targetStage);
            all.putIfAbsent(pid, ref);
            if (!parent.inherit()) {
                explicit.putIfAbsent(pid, ref);
            }
        }

        Collection<Reference> chosen = !explicit.isEmpty() ? explicit.values() : all.values();
        if (!chosen.isEmpty()) {
            List<Reference> sorted = new ArrayList<>(chosen);
            sorted.sort(Comparator.comparing(ref -> ref.entryId().toString()));
            return sorted;
        }

        // 无条目 parents 时依次回退至第 0 阶段与所属大章中的真实研究条目（自动过滤 scanned/... 触发 key）。
        Map<Identifier, Reference> fallback = new LinkedHashMap<>();
        IResearchStage firstStage = entry.stages().get(0);
        collectRealResearchIds(fallback, firstStage.requiredResearch(), entryId, entryMap);
        if (fallback.isEmpty()) {
            Holder<IResearchCategory> categoryHolder = entry.category();
            if (categoryHolder != null && categoryHolder.isBound()) {
                categoryHolder
                        .value()
                        .requiredResearch()
                        .ifPresent(reqId -> collectRealResearchIds(fallback, List.of(reqId), entryId, entryMap));
            }
        }
        if (fallback.isEmpty()) {
            return List.of();
        }
        List<Reference> sorted = new ArrayList<>(fallback.values());
        sorted.sort(Comparator.comparing(ref -> ref.entryId().toString()));
        return sorted;
    }

    private static void collectRealResearchIds(
            Map<Identifier, Reference> out,
            Collection<Identifier> ids,
            Identifier selfId,
            Map<Identifier, IResearchEntry> entryMap) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        for (Identifier reqId : ids) {
            if (reqId == null || reqId.equals(selfId)) {
                continue;
            }
            IResearchEntry target = entryMap.get(reqId);
            if (!hasStages(target)) {
                continue;
            }
            out.putIfAbsent(reqId, new Reference(reqId, target.stages().size() - 1));
        }
    }

    /** 传递规约：若候选 p 已是另一候选 q 的祖先，则 p 非血缘最近前置，予以剔除。 */
    private static List<Reference> reduceToNearest(
            List<Reference> candidates,
            Map<Identifier, Set<Identifier>> parentGraph,
            Map<Identifier, Set<Identifier>> ancestorCache) {
        if (candidates.size() <= 1) {
            return candidates;
        }
        List<Reference> reduced = new ArrayList<>(candidates.size());
        for (Reference candidate : candidates) {
            Identifier cid = candidate.entryId();
            boolean isAncestorOfAnother = false;
            for (Reference other : candidates) {
                Identifier oid = other.entryId();
                if (oid.equals(cid)) {
                    continue;
                }
                if (ancestorsOf(oid, parentGraph, ancestorCache).contains(cid)) {
                    isAncestorOfAnother = true;
                    break;
                }
            }
            if (!isAncestorOfAnother) {
                reduced.add(candidate);
            }
        }
        return reduced.isEmpty() ? candidates : reduced;
    }

    private static Set<Identifier> ancestorsOf(
            Identifier node,
            Map<Identifier, Set<Identifier>> parentGraph,
            Map<Identifier, Set<Identifier>> cache) {
        Set<Identifier> cached = cache.get(node);
        if (cached != null) {
            return cached;
        }
        Set<Identifier> visited = new HashSet<>();
        Deque<Identifier> queue = new ArrayDeque<>(parentGraph.getOrDefault(node, Set.of()));
        while (!queue.isEmpty()) {
            Identifier current = queue.poll();
            if (current.equals(node) || !visited.add(current)) {
                continue;
            }
            Set<Identifier> parents = parentGraph.get(current);
            if (parents != null) {
                for (Identifier parent : parents) {
                    if (!visited.contains(parent)) {
                        queue.add(parent);
                    }
                }
            }
        }
        Set<Identifier> immutable = Set.copyOf(visited);
        cache.put(node, immutable);
        return immutable;
    }

    private static boolean hasStages(IResearchEntry entry) {
        return entry != null && !entry.stages().isEmpty();
    }

    private static ItemStack pickSampleItem(Set<Item> beforeItems, Set<Item> afterItems) {
        // 优先挑同时参与研究前（U 键）与研究后（R 键）的物品，一次自检即可验证两个独立通道。
        for (Item item : beforeItems) {
            if (afterItems.contains(item)) {
                return new ItemStack(item);
            }
        }
        if (!beforeItems.isEmpty()) {
            return new ItemStack(beforeItems.iterator().next());
        }
        if (!afterItems.isEmpty()) {
            return new ItemStack(afterItems.iterator().next());
        }
        return ItemStack.EMPTY;
    }

    private static void addRequirementItems(Collection<Item> out, List<ResearchRequirement> requirements) {
        for (ResearchRequirement requirement : requirements) {
            for (net.minecraft.core.Holder<Item> holder : requirement.items()) {
                if (!holder.isBound()) {
                    continue;
                }
                Item item = holder.value();
                if (item != Items.AIR) {
                    out.add(item);
                }
            }
        }
    }
}
