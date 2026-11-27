# 架构与源集约定

改代码前先读本页。本模组是 JEI 集成附属，没有自己的内容注册；分层围绕"JEI 页面 → 门控判定 → 上游只读数据"展开。

## 源集

| 源集 | 路径 | 用途 |
|---|---|---|
| `main` | `src/main/java` | `@Mod` 入口、JEI 插件、研究索引、门控服务、稳定物数据收集 |
| `client` | `src/client/java` | 只在客户端执行的绘制、屏幕扩展与运行时查询辅助 |
| `test` | `src/test/java` | GameTest / 纯逻辑测试 |
| generated | `src/generated/resources` | `runData` 产物，不手改 |

JEI 的 `@JeiPlugin` 类放 `main`（JEI 是 mod，插件类由 JEI 在客户端运行时加载）；其中不得直接引用 `net.minecraft.client` 类型。绘制和客户端运行时查询放 `src/client/java`，通过接口隔离。专用服务端加载本模组时不得因缺 JEI 客户端类崩溃。

## 包职责

```text
com.xingluo01.thaumaturgejei/
├── ThaumaturgeJei.java        @Mod 入口
├── jei/                       @JeiPlugin 入口、category、ingredient、subtype
├── research/                  条目/阶段注册表读取、物品反向索引、门控判定
├── stability/                 稳定物清单收集、镜像计分说明数据
└── client/                    客户端绘制与运行时查询实现（src/client/java）
```

模块边界：

- `research/` 只调用 Thaumaturge 的 `api.*` 与 `PlayerResearch`，不写玩家状态。
- `stability/` 从 `TTBlockTags.INFUSION_STABILISERS` 与 `IInfusionStabiliser` 实现动态收集，公式与推荐数以 `docs/INFUSION_STABILITY.md` 为准。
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

## 生命周期

| 时机 | 动作 |
|---|---|
| `FMLClientSetupEvent` | 注入 `ResearchAccess.ClientBridge`（玩家 + 注册表访问 + `RecipeManager`） |
| `RecipesUpdatedEvent` | 重建研究索引与注魔稳定物目录，增量刷新 JEI |
| `TagsUpdatedEvent` | 客户端标签/数据包重载后重建注魔稳定物目录并增量刷新 |
| JEI `registerCategories` | 注册 `thaumaturge_jei:research_page` 与 `thaumaturge_jei:infusion_stability` 类别（动态高度） |
| JEI `registerRecipeCatalysts` | 将注魔矩阵注册为 `thaumaturge_jei:infusion_stability` 催化剂 |
| JEI `registerAdvanced` | 委托客户端注册神秘使原版 8 个配方类别的未达成前置装饰器 |
| JEI `registerRecipes` | 再重建一次索引与稳定物目录，注册全部研究页与稳定物分组并记下已注册集合 |
| JEI `onRuntimeAvailable` | 保存运行时，增量刷新，跑 U/R 查询自检，置布局自检待办 |
| `ClientTickEvent.Post` | 消费研究页与注魔稳定物布局自检待办（必须晚于 `onRuntimeAvailable` 一 tick） |

页面正文不缓存解锁结果，每次绘制都问 `DisclosureGate`；缓存不跨世界持久化。
