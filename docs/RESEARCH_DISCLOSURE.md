# 研究知识披露与门控

本文件是 JEI 研究页的权威规则。任何涉及标题、正文、前置条件显示的代码改动都先读本页。

## 目标

在 JEI 中按玩家的研究完成状态披露 Thaumonomicon（魔导手册）的条目知识。条目标题与阶段正文只在对应研究页完成后可读；未完成时使用 Thaumaturge 原生遮蔽文本覆写，不泄露任何可剧透内容。

## 数据来源（只读）

| 数据 | 入口 | 用途 |
|---|---|---|
| 研究条目 | `IResearchEntry.REGISTRY_KEY` 注册表 | `nameKey()`、`stages()`、`category()`、`parents()` |
| 研究阶段 | `IResearchStage` | `textKey()`、`recipes()`、`requiredResearch()` |
| 玩家状态 | `KnowledgeAccess.of(player)` → `IPlayerKnowledge` | `isResearchKnown(id)`、`isResearchKnown(id, minStage)`、`isResearchComplete(id)`、`researchStage(id)` |
| 客户端注册表 | JEI 插件运行期的 `clientRegistryAccess()` | 把条目 id 解析成 `IResearchEntry` |

禁止用 `ResearchManager.complete/unlock/advanceStage` 读取状态（它们是写入口），禁止反射 Thaumaturge 内部实现，禁止复制研究表或要素表。客户端只信已同步到本地的 `KnowledgeAccess`，不做服务端 RPC 查询。

## 物品到研究的映射

JEI 页面以物品为入口，建立反向索引 `item id → Set<(entryId, stageIndex)>`：

- 来源：每条研究的 `stage.recipes()` 对应的配方产出，以及条目显式关联的展示物品。
- 一个物品可对应多个条目；任一候选通过门控即可显示对应文本，全部未通过时才整体遮蔽。
- 索引在 JEI runtime 可用后构建一次；研究状态变更触发增量刷新，JEI reload 时重建。刷新时机见 `docs/TODO.md`。

## 门控规则

1. 条目未 known：标题用 `tooltip.thaumaturge.aspect.unknown.short`（`???`），正文用 `tooltip.thaumaturge.aspect.unknown.desc`（`Its nature is not yet understood.`）。
2. 条目 known 但目标阶段未达到：该阶段正文仍遮蔽；已完成的早期阶段可显示。
3. 判定用 `isResearchKnown(id, minStage)`；整页完成态用 `isResearchComplete(id)`。阶段索引从 0 起，与 `IResearchEntry.stages()` 顺序一致。
4. 未解锁时不得泄露：`nameKey()` 译文、`textKey()` 译文、前置条目名、配方 id、知识消耗与奖励数值、条目所属分类名。
5. 已解锁时用 `Component.translatable(entry.nameKey())` 与 `Component.translatable(stage.textKey())`；保留上游文本中的 `<BR>` 等排版标记，不在本模组内另造格式。

## 遮蔽文本来源

Thaumaturge 原生语言键（`TTEnglishProvider`）：

| key | 原文 | 用途 |
|---|---|---|
| `tooltip.thaumaturge.aspect.unknown` | `Unknown Aspect` | 完整未知标签 |
| `tooltip.thaumaturge.aspect.unknown.short` | `???` | 未解锁标题 |
| `tooltip.thaumaturge.aspect.unknown.desc` | `Its nature is not yet understood.` | 未解锁正文 |

只引用这些 key，不自造占位符。本模组自己的语言文件只放 UI 分类名与设置项。

## 刷新时机

- JEI 启动与 reload：重建条目索引。
- 收到研究解锁/阶段推进的同步数据后：刷新受影响条目页。
- 世界切换与退出重进：以客户端当前 `KnowledgeAccess` 重新判定，不缓存跨世界的解锁状态。

## 验收

1. 新世界未研究时，任一关联物品的 JEI 研究页标题与正文只显示遮蔽文本。
2. 条目解锁后标题可读；完成某阶段后仅该阶段正文可读，后续阶段仍遮蔽。
3. 退出重进、JEI reload 后状态保持，不出现已解锁内容闪现。
4. 专用服务端加载本模组不因缺客户端或 JEI 类崩溃。
