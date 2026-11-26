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

- `research/` 只调用 Thaumaturge 的 `api.*` 与 `IPlayerKnowledge`，不写玩家状态。
- `stability/` 从 `TTBlockTags.INFUSION_STABILISERS` 与 `IInfusionStabiliser` 实现动态收集，公式与推荐数以 `docs/INFUSION_STABILITY.md` 为准。
- `jei/` 负责 JEI 注册和页面组装，门控结果由 `research/` 提供；不在 JEI 层直接判断解锁条件。

## 门控数据流

```text
物品 (JEI ingredient)
  → research/ 反向索引 → (entryId, stageIndex)
  → IPlayerKnowledge.isResearchKnown(id, minStage)
  → 已解锁：translatable(nameKey / textKey)
    未解锁：translatable(tooltip.thaumaturge.aspect.unknown*.short / .desc)
  → JEI 页面组件
```

详见 `docs/RESEARCH_DISCLOSURE.md`。门控逻辑必须有单一实现，禁止在 category、tooltip 与子类分别复制。

## 用户可见文本

本模组自己的 UI 文案放 `assets/thaumaturge_jei/lang/en_us.json`。遮蔽文本引用 Thaumaturge 原生 key，不在本模组复制译文。面向玩家的文本不内联在逻辑里。

## 生命周期

JEI reload / 世界切换时重建索引与门控缓存；研究状态变化后只刷新受影响条目。缓存不跨世界持久化。
