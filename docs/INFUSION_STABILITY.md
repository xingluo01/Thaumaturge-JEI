# 注魔稳定参考数据

本文件是稳定物清单、镜像计分与头颅类衰减的权威推导。JEI 展示内容必须与此一致；上游改动以 `memory/YYYY-MM-DD.md` 记录差异。

## 计分区域

`InfusionStabilitySurvey.survey` 以注魔矩阵列为中心：

- `dx, dz ∈ [-8, 8]`，排除中轴 `(0,0)`；`dy ∈ [-7, 3]`。
- 逐列扫描，镜像位置是 `(-dx, -z)` 且同高度；每对只计一次（`settled` 去重）。
- 结果 `Result.stabilityReplenish` 进入矩阵实体的 `StabilityState.adoptGain(...)`，是每个补充周期的稳定性补充量，不等于稳定性等级本身。

## 稳定物清单（运行期动态收集）

原生标签 `thaumaturge:infusion_stabilisers` 含 14 项：

| 类别 | 方块 |
|---|---|
| 骷髅 | `skeleton_skull`、`skeleton_wall_skull`、`wither_skeleton_skull`、`wither_skeleton_wall_skull` |
| 生物头 | `zombie_head`、`zombie_wall_head`、`player_head`、`player_wall_head`、`creeper_head`、`creeper_wall_head` |
| 龙与猪灵 | `dragon_head`、`dragon_wall_head`、`piglin_head`、`piglin_wall_head` |

接口实现（`IInfusionStabiliser`，`getStabilizationAmount` 返回正值才计入；26.1.2 上游已移除旧的 `AltarStabiliser` 层级，统一走该接口，基础值缺省取 `DEFAULT_STABILIZATION = 0.1`）：

- `BlockCandle`（16 色牛脂蜡烛）：`amount = 0.1`（`STANDARD_PAIR_VALUE`），按颜色各自独立衰减，镜像须同色。
- `BlockCandleHolder`：`amount = CandleHolderMaterial.stabilization()`（黄铜 `0.1`、神秘锭 `0.15`、虚空 `0.2`），`identity` 为所插蜡烛方块；需插蜡烛生效，镜像必须是同类 holder 且同蜡烛，否则对称惩罚为 `-stabilization`。
- `BlockInlay`：`amount = 0.025`（`STABILIZATION`），无额外对称惩罚。

第三方 `IInfusionStabiliser` 实现或数据包扩展的 tag 条目也计入。JEI 列表从 tag 与注册表动态生成，不硬编码原生物件。

## 配对规则

- 两侧 `identity` 相同且 `amount` 逐位相同才成对；不匹配扣 `-max(amountA, amountB)` 并标记问题方块。
- 镜像缺失时，缺失侧按默认 `0.1` 计入，单侧头颅净扣 `0.1`。
- 所有 `AbstractSkullBlock` 归一化为 `SKELETON_SKULL`，因此 14 种头颅共享同一 identity 与同一衰减序列。
- 同类别按"已配对且未惩罚"的次数递减；不同 identity 各算一组，互不共享衰减。

## 头颅类衰减公式

基础 `amount a = IInfusionStabiliser.DEFAULT_STABILIZATION = 0.1`，衰减因子 `DIMINISHING_FACTOR = 0.75`。第 `k` 对（`k` 从 1 起）的边际贡献与累计量：

```text
a(k) = 0.1 × 0.75^(k-1)
S(n) = Σ(k=1..n) a(k) = 0.4 × (1 - 0.75^n)
上限 S(∞) = 0.4
```

| 对数 k | 边际 a(k) | 累计 S(k) |
|---|---|---|
| 1 | 0.1000 | 0.1000 |
| 5 | 0.0316 | 0.3051 |
| 8 | 0.0134 | 0.3600 |
| 10 | 0.0075 | 0.3775 |
| 18 | 0.0013 | 0.3982 |

## 最优放置数

- 以边际 `≥ 0.01` 为界，第 10 对起降为 `0.0075`，即累计 10 对（20 个头颅）已达上限的 94.4%。
- 工程推荐 **8–10 对（16–20 个头颅）**：再增加头颅，每对收益低于 0.01，几乎不可感知。
- 若以 `0.001` 为阈值，上限约 18 对（36 个头颅）。
- 必须镜像成对且同高度。一个单侧头颅扣 `0.1`，足以抵消一对完整头颅的收益。
- 摆放位置限制在 17×17 范围、矩阵上下 `+3 / -7` 层内；超出范围的头颅不计分。

## 展示口径

JEI 注魔稳定物概览类别（`thaumaturge_jei:infusion_stability`，以注魔矩阵为 Catalyst）沿用研究页的左侧栏与动态高度策略：
- 左侧首槽（x=2, y=2）：按「基础稳定值 `a` + 衰减归属规则」分组，自动轮换共享同一公式与规则的稳定物（对任一稳定物或注魔矩阵按 U 键均可命中）。
- 右侧滚动区（x=24, y=2，内容区实宽 136px）：不显示研究页标题与副标题，全部采用短行分段防折行破坏排版，按「单对基础值/上限 + 推荐放置 16–20 个（90%–94% 上限）→ 第 1/5/8/10 对单对与累计速查 → 摆放范围/镜像不对称惩罚与分组衰减规则 → 简洁衰减公式（`a(k)` 与 `S(n)` 独立成行）」顺序展示。
- 数值在运行期从 `IInfusionStabiliser` 与 `TTBlockTags.INFUSION_STABILISERS` 动态收集；清单随世界切换与标签/数据包重载自动增量刷新。
