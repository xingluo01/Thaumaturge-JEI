# 研究知识披露与门控

本文件是 JEI 研究页的权威规则。任何涉及标题、正文、前置条件显示的代码改动都先读本页。

## 目标

在 JEI 中按玩家的研究进度与前置封锁状态披露 Thaumonomicon（魔导手册）的条目知识。条目标题与阶段正文在手册达到对应研究阶段后可读，研究后解锁物品仅在本阶段完成后可见；未达到条件时使用 Thaumaturge 原生遮蔽文本与未知问号图标覆写，不泄露任何可剧透内容。

## 数据来源（只读）

| 数据 | 入口 | 用途 |
|---|---|---|
| 研究条目 | `IResearchEntry.REGISTRY_KEY` 注册表 | `nameKey()`、`stages()`、`category()`、`parents()`、`addenda()`、`icons()` |
| 研究阶段 | `IResearchStage` | `textKey()`、`recipes()`、`requiredResearch()`、`obtain()`、`craft()` |
| 配方封锁 | 客户端 `RecipeMap`（经 `RecipesReceivedEvent` 缓存到 `ClientRecipeCache`）+ `ResearchGated` | `researchGate()`（指向 `(entry, stage)` 的受封锁配方产出） |
| 玩家状态 | `KnowledgeAccess.of(player)` → `IPlayerKnowledge` | `isResearchKnown(id[, stage])`、`isResearchComplete(id)`、`researchStage(id)`、`researchList()` |
| 客户端注册表 | `ResearchAccess.registryAccess()` / `recipeMap()` | 把条目 id 解析成 `IResearchEntry`，解析阶段与封锁配方产出 |

26.1.2 上游已移除 `PlayerResearchAccess` / `PlayerResearch`，研究状态改由 `com.leclowndu93150.thaumaturge.api.capability.KnowledgeAccess` / `IPlayerKnowledge` 读取。它们在本模组只当只读视图使用，写入口（`learn` / `setStage` 等）不在本模组调用。

禁止用 `ResearchManager.complete/unlock/advanceStage` 读取状态（它们是写入口），禁止反射 Thaumaturge 内部实现，禁止复制研究表或要素表。客户端只信已同步到本地的 `IPlayerKnowledge`，不做服务端 RPC 查询。

## 物品到研究的映射

JEI 页面以物品为入口，建立反向索引 `item id → Set<(entryId, stageIndex)>` 与 `recipe id → (entryId, stageIndex)`，并把每页关联物品严格拆成**研究前**与**研究后**两类独立通道：

- **研究前物品（`beforeItems` → 独立 INPUT 槽，U 键命中）**：阶段需求物品（`stage.obtain()` / `stage.craft()`），以及不属于本条目配方产出的条目图标（`entry.icons()` 中 `Kind.ITEM`）。
- **研究后物品（`afterItems` → 独立 OUTPUT 槽，R 键命中）**：`stage.recipes()` 经客户端 `RecipeMap` 解析出的配方产出、末阶段附录 `entry.addenda().recipes()` 产出、所有非取反的 `ResearchGated` 配方产出（无 `stage` 时落到条目末阶段），以及末阶段兜底归入的成果型条目图标（严禁跨阶段前移或放入研究前槽，防止未完成阶段提前泄露成果）。
- 索引在 JEI 启动（此时配方已同步）、配方同步事件、世界切换时重建；重建后只把尚未注册的页面增量交给 JEI，避免同一页重复出现。
- 页面展示顺序由 `ResearchLookup` 统一排序后随 `addRecipes` 交给 JEI：先按研究分类的 `index()` 升序，再按条目在手册网格中的 `row()` / `column()` 升序，最后按条目 id 与阶段序号兜底（JEI 按注册顺序展示同类别配方，不能用 `HashMap` 的随机迭代顺序）。

## 门控规则

门控由 `DisclosureGate` 单点判定，结合前置封锁链与阶段进度输出三态（`DisclosureState`）：

1. **前置封锁链判定**：检查分类前置（`category.requiredResearch()`）、条目父节点（`entry.parents()` 经 `ResearchParent.isSatisfiedBy(research)`）与阶段前置（`stage.requiredResearch()` 的 `hasCompleted`）；后续阶段（`stageIndex > 0`）必须先推进前序阶段。
2. **三态与展示边界**：
   - `LOCKED`（前置未通或前序阶段未达）：标题与正文走上游原生遮蔽文本（`tooltip.thaumaturge.aspect.unknown.short` + `.desc`）；研究后物品临时不可见，显示上游未知问号图标占位符。
   - `UNLOCKED_INCOMPLETE`（已解锁该阶段或第 0 阶段前置已通，但尚未完成本阶段）：**研究后物品临时不可见**，不在可见槽放置真实 `ItemStack`，改用上游未知问号纹理（`thaumaturge:textures/aspects/_unknown.png`）占位；尚未在手册解锁该阶段时标题与正文仍保持遮蔽（仅附一行不泄露任何条目名的通用提示）。
   - `COMPLETED`（`hasCompleted(id)` 或 `stageOf(id) > stageIndex`）：标题、正文与研究后独立物品槽全部可见。
3. **标题行与正文行共用同一可读条件**：尚未在手册中达到该阶段时整页遮蔽，不存在"标题可读但正文遮蔽"的中间态。
4. 未解锁时不得泄露：`nameKey()` 译文、`textKey()` 译文、前置条目名、配方 id、知识消耗与奖励数值、条目所属分类名、未完成阶段的研究后物品图标与名称。
5. 已解锁可读时标题取 `Component.translatable(entry.nameKey())`，正文取 `Component.translatable(stage.textKey())` 并按上游自己的 `<BR>` 切段，不另造排版标记。

### 页面结构

```text
┌────┬────────────────────────────────┐
│前槽│ 标题行（加粗、下划线、字号 +2）  │
├────┤ 所属研究篇章（灰色、字号 -1）    │
│后槽├────────────────────────────────┤
│(?) │ 正文段落 1                      │
├────┤ 正文段落 2 …（独立可滚动，      │
│手册│ 随窗口与 GUI 缩放动态扩展高度） │
├────┤                                │
│前置│                                │
│ …  │                                │
└────┴────────────────────────────────┘
```

左侧纵向独立 18×18 标准槽：
- 第 1 行（x=2, y=2）：研究前物品槽（`INPUT` / U 键）；无研究前物品时留空。
- 第 2 行（x=2, y=24，固定位于第二格，不因缺少研究前物品上移）：研究后物品槽（`OUTPUT` / R 键）；无研究后物品时留空。未完成时仅以隐形成分保留 JEI 输出索引，并在该坐标绘制标准槽背景 + 16×16 等比缩放的 `thaumaturge:textures/aspects/_unknown.png` 与上游原生未知 tooltip。
- 第 3 行（x=2, y=46）：魔导手册跳转槽（客户端 `ThaumonomiconSlotWidget` 绘制）。本页可读时书本图标全彩显示并支持悬停高亮，左键点击直接跳转至魔导手册 `EntryDetailScreen` 对应书页；不要求玩家携带魔导手册（上游快捷键可打开手册）。研究未解锁时叠加神秘使未知问号覆盖层，不可点击且悬停提示严格只显示上游原生遮蔽文本。
- 第 4 行起（x=2, y=68 起，每行步进 22px）：血缘最近前置研究快捷跳转槽（客户端 `PrerequisiteSlotWidget` 绘制）。由 `ResearchLookup.nearestPrerequisites` 计算最近前置（阶段 `N > 0` 仅指向本条目 `N-1` 阶段；阶段 0 取条目直接 `parents` 中优先显式非 `~` 连线并做传递规约后的极小集合，过滤掉无研究页的 `scanned/...` 触发键）。按当前动态页面高度垂直列出多个槽位，若最近前置数超过可用行数，则末槽承接剩余全部前置并定时轮换（悬停暂停）；图标复用 Thaumaturge 原生 `EntryIconRenderer` 绘制研究对应 icon，未解锁前置在 icon 上方叠加与魔导手册同款的压暗与未知问号覆盖层且悬停隐藏译名（不泄露 `nameKey`），点击跳转到对应前置的 JEI 研究页（未解锁前置同样允许点击回溯，进入后由目标页 `DisclosureGate` 独立门控）。

右侧顶部（x=24, y=2）为固定标题头（客户端 `ResearchHeaderDrawable` 绘制：标题加粗下划线并放大至 11/9 倍，下方所属研究篇章取 `CategoryComponents.name` 经灰色缩小至 8/9 倍；未达可读阶段时两者均走上游 `???`，绝不泄露分类名），标题头下方紧接可滚动正文区 `IScrollBoxWidget`。

**动态页面高度**：`ResearchCategory` 直接实现 `IRecipeCategory`（不继承 `getHeight()` 为 `final` 的 `AbstractRecipeCategory`），通过客户端 `ResearchClientBridge.preferredPageHeight` 读取当前 `IRecipesGui` 面板高度（或按当前 GUI 缩放后的窗口高度推算），扣除 JEI 顶部导航与边框开销后动态返回 `[120, 480]` 像素高度，避免非 4x 缩放下浪费行高。

### 原版配方页未达成前置跳转兼容层

客户端 `ThaumaturgePrerequisiteCompat` 通过 JEI 官方 `IAdvancedRegistration.addRecipeCategoryDecorator` 挂接到 Thaumaturge 原版 7 个带研究门控的配方类别（奥术工作台、坩埚、盐魔粉触发、注魔 ×3、多方块结构；上游 26.1.2 已移除研究构建类别）：当鼠标悬停于未达成前置屏障区域时，在悬停提示中追加快捷键提示并记录本帧门控；按下 JEI 查配方（Show Recipe，默认 R）或查用途（Show Uses，默认 U）快捷键，即调用 `IRecipesGui.showRecipes` 直接跳转到本模组 JEI 研究页中的对应页（即使尚未解锁，页面内容仍由 `DisclosureGate` 严格遮蔽）。

**踩坑：`IRecipeExtrasBuilder.addScrollBoxWidget` 的实参顺序是 `(width, height, x, y)`**，不是 `(x, y, width, height)`。JEI 29 的 `ScrollBoxRecipeWidget` 内部按 `ImmutableRect2i(p3, p4, p1, p2)` 构造，传反会把宽高当成坐标，`contentsArea` 宽度变成 `width - 16` 后抛 `IllegalArgumentException: width must be >= 0`，玩家看到的是"该配方已崩溃。请查看客户端日志以了解详情。"

### 分类列表里会出现大量 `???`

研究页不按解锁状态增删，未解锁页只是把标题与正文替换成遮蔽文本。因此在 JEI 里直接翻研究分类会看到大量同名的 `???` 条目——这是刻意设计：页面的存在本身不泄露内容，而"某物品确实挂着一条我还没解锁的研究"是有用信息。按物品查（U/R）时只会命中该物品真正关联的那几页，噪音最小。

如果将来需要"完全隐藏未解锁页"，改成在 `registerRecipes` 里按 `hasReachedStage(...)` 过滤即可，但那样就违背验收项 1，需要先改本页的验收标准。

## 遮蔽文本来源

Thaumaturge 原生语言键（`TTEnglishProvider`）：

| key | 原文 | 用途 |
|---|---|---|
| `tooltip.thaumaturge.aspect.unknown` | `Unknown Aspect` | 完整未知标签 |
| `tooltip.thaumaturge.aspect.unknown.short` | `???` | 未解锁标题 |
| `tooltip.thaumaturge.aspect.unknown.desc` | `Its nature is not yet understood.` | 未解锁正文 |

只引用这些 key 作为未知遮蔽文本，不自造替代占位符。本模组自己的语言文件只放 UI 分类名、独立槽位角色标注、前置已满足的通用状态提示（不含任何条目名或数值）与设置项。

## 刷新时机

- JEI 启动：JEI 的 `StartEventObserver` 要等到登录 + 配方同步之后才加载插件，因此停在标题界面的启动验证看不到任何研究类别。插件在 `registerRecipes` 里重建索引，此刻客户端已通过 `RecipesReceivedEvent` 缓存了最新的 `RecipeMap`。
- 配方同步（`RecipesReceivedEvent`）：更新 `ClientRecipeCache` 并重建索引与增量刷新，内容未变的页面不重复添加，内容发生变化的既有页面隐藏旧实例并注册新实例。配方类型由客户端在 `OnDatapackSyncEvent` 时显式请求（本模组请求原版 7 种 + Thaumaturge 6 种，见 `ThaumaturgeJei`）。
- JEI reload：`registerRecipes` 重新走一遍，注册集合重置。
- 研究解锁后：页面正文与研究后物品槽可见性均由 `DisclosureGate` 在构建布局时实时判定，不需要为解锁事件单独重建索引；下一次打开 JEI 即读到新状态。
- 退出世界：以客户端当前 `IPlayerKnowledge` 重新判定，不缓存跨世界的解锁状态。

## 自动化验证

`verify_startup.py --join-world AutoTest --require-research` 会带 `-PquickPlayWorld=AutoTest` 直接进世界，并要求日志出现下列记录：

| 日志 | 来源 | 判据 |
|---|---|---|
| `JEI 研究类别已注册` | `registerCategories` | 必须出现 |
| `JEI 研究页已注册：N 页` | `registerRecipes` | 必须出现 |
| `研究索引重建完成：N 个研究页，M 个关联物品，K 条封锁配方，覆盖 P 个命名空间` | `ResearchAccess.rebuildIndex` | 必须出现 |
| `JEI 研究插件已接入运行时` | `onRuntimeAvailable` | 必须出现 |
| `JEI 研究页查询自检：共 N 页，样例物品 X 命中 U=a / R=b` | `verifyFocusLookup` | `a > 0` 且 `b > 0` |
| `研究页布局自检：抽查 N 页，失败 M 页` | `verifyLayouts`（下一 tick） | `M == 0` |
| `研究页披露自检：玩家已解锁条目 K 个` | `verifyLayouts`（下一 tick） | `K >= 0`；`-1` 表示研究数据没绑定上 |
| `JEI 要素参考页布局自检：抽查 N 页，失败 M 页` | `verifyAspectLayouts`（下一 tick） | `N > 0` 且 `M == 0`；参考页不门控，只验证槽位与要素渲染器不崩 |

**布局自检为什么必要**：只统计注册数量发现不了绘制期异常。控件实参顺序传反时注册一切正常，但玩家点开页面只会看到"该配方已崩溃"。自检会抽 8 页真正构建一次 recipe 布局，并通过 `getSlotUnderMouse` 触发 `createRecipeExtras`——这是公开 API 里唯一无参且会走到 `ensureRecipeExtrasAreCreated` 的入口。

**布局自检必须延到 JEI 启动完成后的下一 tick**：`createRecipeLayoutDrawable` 内部经 `RecipeLayoutBuilder.buildRecipeLayout` 读 `Internal.getJeiRuntime()`，而 JEI 是在所有插件的 `onRuntimeAvailable` 全部返回之后才给该字段赋值。在 `onRuntimeAvailable` 里直接建布局会抛 `JeiRuntime is not available`，8/8 全部失败——这是自检自身的时机错误，不是页面错误。所以 `onRuntimeAvailable` 只置一个待办标记，由 `ClientTickEvent.Post` 消费。

## 验收

1. 新世界未研究时，任一关联物品的 JEI 研究页标题与正文只显示遮蔽文本；研究后独立槽只显示上游未知问号图标与原生未知提示，不泄露真实物品。
2. 仅解锁前置或处于未完成阶段时，研究前独立槽可见，研究后独立槽仍保持临时不可见并显示问号占位符；完成该阶段后，重新打开研究页立即可见真实研究后物品与完整正文。
3. 退出重进、JEI reload 后状态保持，不出现已解锁内容或研究后物品闪现。
4. 专用服务端加载本模组不因缺客户端或 JEI 类崩溃。
