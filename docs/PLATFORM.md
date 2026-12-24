# 多平台与多版本线策略

## 主线

当前主线固定为 Minecraft `26.1.2` / NeoForge `26.1.x` / Java `25`。基线写在 `README.md`，事实源在 `gradle.properties` 与版本目录。新功能先在主线落地并验证，再评估移植；旧线 `1.21.1`（NeoForge `21.1.x` / Java `21`）保留在 `1.21.1` 分支维护。

## 版本三元组

动工前确认三件事：Minecraft 版本、loader 名称、loader 版本。三者任一未定就不猜。26.1.2 的 API 信号是 Java 25、Minecraft 类改为 Mojang 命名（`net.minecraft.resources.Identifier`、`net.minecraft.util.Util`）、GUI 绘制改用 `GuiGraphicsExtractor` 与 `Matrix3x2fStack`、客户端配方只通过 `RecipesReceivedEvent` 的 `RecipeMap` 获取。

NeoForge `26.x.x` 是独立命名线，不是 `1.21.x` 的后续版本；本次从 `1.21.1` 迁到 `26.1.2` 是跨线移植，源码与构建脚本在 `26.1.2` 分支上重新适配，不用版本判断把两套 API 塞进同一份源码。

## 分支与仓库

- 不同 MC 版本或 loader 不混在同一分支。主目标之外的版本线用独立分支或独立仓库，按 `<mc-version>-<loader>` 命名。
- 共用逻辑通过 cherry-pick 或独立模块复用，不用版本判断把多套 API 塞进同一份源码。
- 发布坐标按平台解析：Modrinth 用 version ID，Curse Maven 用 file ID，混用会拉到错误构件。

## 记忆层接入

本地记忆库 `memory/` 跟随每个从本模板创建的项目，只留本机、不入库、不推送 GitHub。写条目时按 `docs/MEMORY_CONVENTIONS.md` 填平台标签：

- `平台=neoforge-1.21.1` / `平台=forge-1.20.1` / `平台=fabric-1.21.1`：该平台实测的结论。
- `平台=cross-platform`：至少在两个平台验证过，并在证据里列出平台。

同一踩坑在不同平台有不同根因时分开写条目，不合并成"通用结论"。

## 移植前检查

1. 确认目标平台的依赖坐标与版本地板，尤其必选库的最低 loader 版本。
2. 检查 `src/main/templates/META-INF/` 下的 mods.toml 模板是否对应目标 loader。
3. 跑通目标平台的 `build`、`runData` 与一次启动验证，再合入功能提交。
4. 把版本差异、坐标差异、失败分支写进 `memory/YYYY-MM-DD.md`。
