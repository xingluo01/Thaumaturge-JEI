# 杖端与杖柄、杖芯参考页

本文是「杖端」「杖柄与杖芯」两个 JEI 参考页的权威说明。改页面版式、数据取值或文案前先读这里。

法杖体系分法杖、手杖、权杖三类：法杖与权杖使用杖柄，手杖使用杖芯，两类部件共用杖端。`pech_wand` 不属于法杖体系，不建页面、不纳入目录。

## 类别与 UID

| 类别 | recipe UID | 内容 | Catalyst |
|---|---|---|---|
| 杖端 | `thaumaturge_jei:wand_cap` | 每个 `ItemWandCap` 一页 | 奥术工作台 |
| 杖柄与杖芯 | `thaumaturge_jei:wand_rod` | 每个 `ItemWandRod` 一页，外加无物品的木杖柄 | 奥术工作台 |

## 数据来源与边界

- **杖端**：扫描 `BuiltInRegistries.ITEM` 中的 `ItemWandCap`，用 `capItem.cap()` 回查 `TTWandParts.caps()` 的注册 id。`TTItems.WAND_CAP_*_INERT` 是普通 `Item`，不实现 `ItemWandCap`，自然排除。倍率只读 `WandCap.costModifier(aspect)`。
- **杖柄与杖芯**：扫描 `ItemWandRod` 并回查 `TTWandParts.rods()`；木杖柄在上游没有对应物品，装配配方用原版木棍，因此额外以 `minecraft:stick` 补一页并排在最前。容量、`staff()` 读 `WandRod` 公开方法。
- **示例成品**：`WandPage.preview` 由 `ItemWand.create(...)` 构造（杖端页用木杖柄，杖柄页用铁杖端），只放在 JEI 的 `RENDER_ONLY` 槽里作为预览，不参与配方查询结果。
- **不反射上游**：`WandRodPrimalOnUpdate` 的 `aspect` 为私有且无 getter，按项目硬约定不反射。内置部件按注册 id 映射到对应原初要素，周期读 `WandEconomy.ROD_SELF_CHARGE_INTERVAL_TICKS`（60）与 `PRIMAL_SELF_CHARGE_INTERVAL_TICKS`（20）；未知但声明了 `onUpdate()` 的第三方部件只显示通用“是”，不猜要素与周期。

目录位于 `src/main/java/com/xingluo01/thaumaturgejei/wand/WandPartsCatalog.java`，在 JEI `registerRecipes` 时重建；不缓存跨世界状态。

## 页面内容

**杖端**（`WandPartsCategory`，高 120px）：

1. 第一行：`消耗倍率（100% 为基准）`。
2. 六行：六种原初要素的 `costModifier × 100%`，低于 100% 标绿色折扣，高于 100% 标红色加价。
3. 末行红色修饰符：`法杖一经组装无法拆卸`。

不展示合成系数、装配消耗 Vis、可搭配数量或权杖信息；各数值行不挂 tooltip。

**杖柄与杖芯**（高 96px），严格四行：

1. `容量：N Vis`；tooltip：`杖柄与杖芯的基础容量`。
2. `可制作权杖：是` / `否`；为“是”时 tooltip 两行：`容量乘数：1.5`、`魔力消耗：-10%`；为“否”时不挂 tooltip。判定取 `!rod.staff()`（杖芯不能制作权杖）。
3. `魔力自充能：<要素> N Vis/Mtick` / `魔力自充能：随机原初要素 N Vis/Mtick` / `魔力自充能：否`；有自充时 tooltip：`自充能最多回复至法杖的容量10%。`，无自充不挂 tooltip。当前上游每次补 1 Vis，固定要素周期 60 tick，元始杖芯随机原初要素周期 20 tick。
4. 红色修饰符：`法杖一经组装无法拆卸`。

不展示类型、装配研究、可搭配数量或装配 Vis；不带 tooltip 的行悬停无额外信息。

## 槽位提示

- 左侧部件槽只保留物品默认 tooltip，不追加额外行（原“装配时选择，成品不可拆换”提示已删除）。
- 右侧示例成品槽在物品默认 tooltip 之后追加一行 `示例成品`。

## 版式与致谢

版式参考 [TinkersJEI](https://github.com/PssbleTrngle/TinkersJEI)（MIT，Copyright 2025 Niklas Widmann）与 [TConJEI](https://github.com/paypur/TConJEI)（MIT，Copyright 2024 paypur）的非配方信息页思路：空白画布 + 左侧部件槽、右侧示例成品槽 + 居中带下划线标题 + 逐行文本 + 行悬停提示。**未复制其代码、纹理或调色板**，绘制全部在本项目自写；两者许可均为 MIT，与本项目 AGPL-3.0-only 兼容。

实现细节：`WandPartsCategory` 位于 `src/client/java`，经 `ResearchAccess.ClientBridge` 创建；正文按 172px 自动折行，`getTooltip` 按排版后的行位置映射提示；页面高度为固定的紧凑值（杖端 120、杖柄与杖芯 96）。

## 验证

```bash
./gradlew compileJava compileClientJava --console=plain
./gradlew build --console=plain
```

运行期日志应出现：

- `JEI 法杖参考页类别已注册：thaumaturge_jei:wand_cap / thaumaturge_jei:wand_rod`
- `法杖参考目录重建完成：6 种杖端，18 种杖柄与杖芯`
- `JEI 杖端布局自检：抽查 6 页，失败 0 页（当前高度 120px）`、`JEI 杖柄与杖芯布局自检：抽查 18 页，失败 0 页（当前高度 96px）`

在 JEI 中按 `U` 查询任意杖端 / 杖柄 / 杖芯可分别落到对应类别，查询 `pech_wand` 不再出现本模组的法杖参考页。