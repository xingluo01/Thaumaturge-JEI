# 傀儡材料参考页

本文是「傀儡材料」JEI 参考页的权威说明。改页面版式、数据取值、门控或文案前先读这里。

## 类别与 UID

| 类别 | recipe UID | 内容 | Catalyst |
|---|---|---|---|
| 傀儡材料 | `thaumaturge_jei:golem_material` | 每种上游 `GolemMaterial` 一页（当前内置 6 种） | 傀儡工坊 |

## 数据来源与门控

- 目录扫描 `TTGolemParts.materials()` 注册表，记录注册 id、`healthMod()`、`armor()`、`damage()`、`base()`、`mechanism()`、`traits()` 与 `research()`；不复制材料表、不反射上游。
- 生命显示值 = 上游基础生命 `10` + `healthMod()`；护甲直接取 `armor()`；伤害取 `damage()`，仅在傀儡具备战斗能力时生效。
- 基础材料槽数量 = `base()` 堆叠数 × `2`（对应上游私有常量 `GolemProperties.BASE_SHARE`，镜像处已注明来源）；机构槽直接取 `mechanism()`。
- 特性名称与描述使用上游 `GolemTrait.nameKey(id)` / `descriptionKey(id)`；未注册 id 的特性不猜测、不显示。
- 示例成品为 `TTItems.GOLEM_PLACER` 装配默认部件与当前材料的傀儡放置物品，只放在 JEI 的 `RENDER_ONLY` 槽中预览，不代表配方产出。
- 门控复用 `DisclosureGate.isMaterialUnlocked`：要求 `research()` 中所有研究均 `hasCompleted`（`PlayerResearch`），与上游傀儡工坊筛选材料口径一致。未完成时标题与正文使用上游原生 `tooltip.thaumaturge.aspect.unknown.short` / `.desc` 覆写，不显示真实槽位；基础材料与机构仅以隐形成分保留 U 查询索引，不泄露名称、数值与输入数量。

目录位于 `src/main/java/com/xingluo01/thaumaturgejei/golem/GolemMaterialCatalog.java`，在 JEI `registerRecipes` 时重建；不缓存跨世界状态。

## 页面内容

`GolemMaterialCategory` 固定宽 180px、高 88px：

- 顶部左侧：基础材料槽（输入，显示数量倍率）与机构槽（输入）；右侧：示例成品槽（仅预览）。
- 标题：材料显示名（`GolemMaterial.nameKey(id)`），居中、金色带下划线。
- 正文固定四行（无特性材料省略第四行）：
  1. `生命：N`；tooltip：`基础生命 10 + 材料 X`。
  2. `装甲：N`；不挂 tooltip。
  3. `伤害：N`；tooltip：`仅具备战斗能力时生效`。
  4. `特性：A、B`；tooltip 逐项列出 `特性名：上游描述`。

不展示研究标题、材料描述文本或最终傀儡总属性；部件与等级对属性的进一步修正留给傀儡工坊界面。

## 槽位提示

- 左侧基础材料槽与机构槽只保留物品默认 tooltip，不追加额外行。
- 右侧示例成品槽覆写默认提示为两行：材料显示名、灰色 `示例成品`（避免上游中文缺少材料名称格式键时混入英文 `Golem`）。

## 版式与致谢

版式延续本模组杖端 / 杖柄与杖芯参考页，其思路参考 [TinkersJEI](https://github.com/PssbleTrngle/TinkersJEI)（MIT，Copyright 2025 Niklas Widmann）与 [TConJEI](https://github.com/paypur/TConJEI)（MIT，Copyright 2024 paypur）的非配方信息页布局。**未复制其代码、纹理或调色板**，绘制全部在本项目自写。

实现细节：`GolemMaterialCategory` 位于 `src/client/java`，经 `ResearchAccess.ClientBridge` 创建；正文按 172px 自动折行，`getTooltip` 按排版后的行位置映射提示。

## 验证

```bash
./gradlew compileJava compileClientJava --console=plain
./gradlew build --console=plain
```

运行期日志应出现：

- `JEI 傀儡材料参考页类别已注册：thaumaturge_jei:golem_material`
- `傀儡材料参考目录重建完成：6 种材料`
- `JEI 傀儡材料参考页已注册：6 种材料`
- `JEI 傀儡材料布局自检：抽查 6 页，失败 0 页（当前高度 88px）`

在已解锁对应材料研究时，按 `U` 查询基础材料或机构可落到对应材料页；未解锁时页面只显示上游原生遮蔽文本，不显示真实槽位与数值。