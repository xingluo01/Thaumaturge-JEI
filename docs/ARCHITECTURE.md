# 架构与源集约定

改代码前先读本页。本模组是 JEI 集成附属，没有自己的内容注册；分层围绕"JEI 页面 → 门控判定 → 上游只读数据"展开。

## 源集

| 源集 | 路径 | 用途 |
|---|---|---|
| `main` | `src/main/java` | `@Mod` 入口、JEI 插件、研究索引、门控服务、稳定物数据收集 |
| `client` | `src/client/java` | 只在客户端执行的绘制、屏幕扩展与运行时查询辅助 |
| `test` | `src/test/java` | GameTest / 纯逻辑测试 |
| generated | `src/generated/resources` | `runData` 产物，不手改 |

JEI 的 `@JeiPlugin` 类放 `main`（JEI 是 mod，插件类由 JEI 在客户端运行时加载）；其中不得直接引用 `net.minecraft.client` 类型。绘制和客户端运行时查询放 `src/client/java`，通过接口隔离。专用服务端加载本模组时不得因缺 JEI 客户端类崩溃。「从物品提取要素」类别因覆写 `draw(GuiGraphicsExtractor)` 放 client 源集，由 `ResearchAccess.ClientBridge` 在 `registerCategories` 阶段创建，main 侧只持有 JEI 的 `IRecipeCategory` 接口。

## 包职责

```text
com.xingluo01.thaumaturgejei/
├── ThaumaturgeJei.java        @Mod 入口
├── jei/                       @JeiPlugin 入口、category、ingredient、subtype
├── research/                  条目/阶段注册表读取、物品反向索引、门控判定
├── stability/                 稳定物清单收集、镜像计分说明数据
├── aspect/                    「从物品提取要素」只读目录与 recipe 记录
├── wand/                      「杖端 / 杖柄与杖芯」只读目录与页面记录
├── golem/                     「傀儡材料」只读目录与页面记录
└── client/                    客户端绘制与运行时查询实现（src/client/java）
```

模块边界：

- `research/` 只调用 Thaumaturge 的 `api.*` 与 `KnowledgeAccess` / `IPlayerKnowledge` 只读视图，不写玩家状态。
- `stability/` 从 `TTBlockTags.INFUSION_STABILISERS` 与 `IInfusionStabiliser` 实现动态收集，公式与推荐数以 `docs/INFUSION_STABILITY.md` 为准。
- `aspect/` 只从 `AspectIndexAccess` 读物品要素组成，不复制要素表、不判定研究进度；与注魔稳定物页同属参考页，不走 `DisclosureGate`（它不展示任何研究标题、正文或阶段物品）。
- `wand/` 扫描 `ItemWandCap` / `ItemWandRod` 并回查 `TTWandParts`，木杖柄映射到原版木棍；不反射上游、不硬编码部件表，也不把 `pech_wand` 等非法杖体系物品纳入页面。
- `golem/` 扫描 `TTGolemParts.materials()` 构造材料页面记录；只读公开 API，不复制材料表。材料带研究解锁条件，门控由 `research/DisclosureGate` 提供。
- `jei/` 负责 JEI 注册和页面组装，门控结果由 `research/` 提供；不在 JEI 层直接判断解锁条件。

## 门控数据流

```text
物品 / 封锁配方 (JEI ingredient / ResearchGated)
  → research/ 反向索引 → (entryId, stageIndex) + 研究前/研究后独立物品列表
  → DisclosureGate（前置链 parents/requiredResearch + 阶段进度 hasReachedStage/hasCompleted）
  → 三态输出：LOCKED / UNLOCKED_INCOMPLETE / COMPLETED
    - 研究后物品仅 COMPLETED 可见；其余状态由上游 _unknown.png 问号占位
    - 标题与正文仅达可读阶段披露，未解锁走 tooltip.thaumaturge.aspect.unknown.*
  → JEI 页面组件（左侧独立槽：前/后/魔导手册/最近前置垂直槽 + 动态高度标题头与滚动正文区）
```

详见 `docs/RESEARCH_DISCLOSURE.md`。门控逻辑必须有单一实现，禁止在 category、tooltip 与子类分别复制。
客户端另通过 `IRecipeCategoryDecorator`（`ThaumaturgePrerequisiteCompat`）为神秘使原版配方页未达成前置提供快捷键跳转兼容层，仍保持 `src/main` 零客户端引用。

## 用户可见文本

本模组自己的 UI 文案放 `assets/thaumaturge_jei/lang/en_us.json` 与 `zh_cn.json`。遮蔽文本引用 Thaumaturge 原生 key，不在本模组复制译文。面向玩家的文本不内联在逻辑里。

## 物品要素参考页

`thaumaturge_jei:aspect_from_item` 按物品列出 `AspectIndexAccess` 给出的蒸馏产物，数据源与 Thaumaturge 自带的要素页一致。版式借用上游 `AspectFromStacksCategory` 的内页底纹与要素渲染器，槽位对调：单件物品占输入格，最多 18 个要素铺两行九列输出格。目录在 JEI `registerRecipes` 时重建，不缓存跨世界状态。

这是参考页，与研究页、稳定物页一样不进 `DisclosureGate`：它不展示研究标题、阶段正文或研究后物品，只呈现上游公开给 JEI 的要素组成。两个模组同装时，Thaumic Energistics CE 的同名页会并存——本次只在本仓库新增，不删源侧页面。

## 法杖部件参考页

法杖体系含法杖、手杖、权杖三类，`thaumaturge_jei:wand_cap`、`thaumaturge_jei:wand_rod` 两个类别分别展示「杖端」与「杖柄与杖芯」。数据读 `TTWandParts` 注册表与物品实现（木杖柄对应原版木棍），不复制部件表、不反射上游；`pech_wand` 不属于法杖体系，不建页面。类别覆写客户端 `draw`，沿用 TinkersJEI / TConJEI 的空白画布 + 槽位 + 折行文本 + 行悬停提示版式，未复制其代码或素材。页面只展示部件数值与机制，不展示研究标题或门槛；详见 `docs/WAND_PARTS.md`。

## 傀儡材料参考页

`thaumaturge_jei:golem_material` 为每种 `GolemMaterial` 建一页，沿用同一套空白画布 + 左上基础材料 / 机构槽、右上示例傀儡槽 + 居中标题 + 四行正文 + 行悬停提示版式。数据读 `TTGolemParts.materials()`，示例成品由 `TTItems.GOLEM_PLACER` 搭配默认部件生成；不复制材料表、不反射上游。材料带研究解锁条件，页面经 `DisclosureGate` 判定：未完成对应研究时标题与正文走上游原生遮蔽文本，仅以隐形成分保留 U 查询索引，不显示真实槽位；解锁后按当前玩家状态实时显示。详见 `docs/GOLEM_MATERIALS.md`。

## 生命周期

| 时机 | 动作 |
|---|---|
| `FMLClientSetupEvent` | 注入 `ResearchAccess.ClientBridge`（玩家 + 注册表访问 + 经 `ClientRecipeCache` 的 `RecipeMap` 配方访问） |
| `OnDatapackSyncEvent`（服务端） | 显式请求原版 7 种与 Thaumaturge 6 种配方类型随数据包同步下发，供客户端 `RecipesReceivedEvent` 收到完整配方 |
| `RecipesReceivedEvent` | 更新 `ClientRecipeCache` 的 `RecipeMap`，重建研究索引与注魔稳定物目录，增量刷新 JEI |
| `TagsUpdatedEvent.ClientPacketReceived` | 客户端收到标签同步后重建注魔稳定物目录并增量刷新 |
| JEI `registerCategories` | 注册 `thaumaturge_jei:research_page`、`thaumaturge_jei:infusion_stability`（动态高度），以及经客户端桥接创建的 `aspect_from_item`、`wand_cap`、`wand_rod`、`golem_material` |
| JEI `registerRecipeCatalysts` | 注魔矩阵注册为 `infusion_stability` 催化剂；奥术工作台注册为 `wand_cap` / `wand_rod` 催化剂；傀儡工坊注册为 `golem_material` 催化剂 |
| JEI `registerAdvanced` | 委托客户端注册神秘使原版 7 个配方类别的未达成前置装饰器（上游 26.1.2 已移除研究构建类别） |
| JEI `registerRecipes` | 再重建一次索引、稳定物目录、法杖部件目录与傀儡材料目录，注册全部研究页、稳定物分组、要素参考页、杖端 / 杖柄与杖芯参考页与傀儡材料参考页 |
| JEI `onRuntimeAvailable` | 保存运行时，增量刷新，跑 U/R 查询自检，置布局自检待办 |
| `ClientTickEvent.Post` | 消费研究页、注魔稳定物、要素参考页、杖端 / 杖柄与杖芯与傀儡材料参考页布局自检待办（必须晚于 `onRuntimeAvailable` 一 tick） |

页面正文不缓存解锁结果，每次绘制都问 `DisclosureGate`；缓存不跨世界持久化。
