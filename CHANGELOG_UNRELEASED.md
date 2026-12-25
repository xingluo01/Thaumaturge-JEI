# 未发布改动

待发改动累计在这里。发版时整段并入 `CHANGELOG.md`，并把本文件清空回下面的骨架。格式见 `docs/CHANGELOG_STYLE.md`。

## 未发布

### 新增
- 新增 JEI「杖端」参考页：展示六种要素消耗倍率与不可拆卸提示。
- 新增 JEI「杖柄与杖芯」参考页：展示容量、权杖可用性与魔力自充能。
- 新增 JEI「傀儡材料」参考页：展示属性、特性与组装材料，按材料研究门控。

### 变更
- 迁移主线到 Minecraft 26.1.2 / NeoForge 26.1.2.122 / Java 25。 [breaking]
- 升级 Gradle wrapper 到 9.7.0、ModDevGradle 到 2.0.151、mise 到 Java 25。
- 上游基线换到 Thaumaturge 1.1.0（26.1.2 构件）与 JEI 29.47.0.111-neoforge。
- mods.toml 把 Thaumaturge 与 JEI 声明为 required 依赖。
- dev 环境 mod 整批换到 MC 26.1.2 兼容版本，Curios 与 Lithostitched 升到上游 required。
- 补装 Forsaken Magic 声明的 required 前置 Fundamentum 2.8.0.3（dev 运行期）。
- 客户端配方改由 OnDatapackSyncEvent 请求、RecipesReceivedEvent 缓存 RecipeMap。
- 绘制适配 GuiGraphicsExtractor 与 Matrix3x2fStack，JEI 注册改用 29 版 API。
- 前置装饰器适配上游 26.1.2，改为覆盖 7 个原版配方类别。
- CI 切到 JDK 25 与 26.1.2 产物名，CurseForge 版本 id 改读 CURSEFORGE_GAME_VERSIONS。

### 修复
- 修复 JEI 研究页乱序：按研究分类、条目行列、条目 ID 与阶段稳定排序。

### 移除
- 移除上游 26.1.2 已删除的 ResearchConstruct 前置装饰器与屏障命中区。 [breaking]
- 移除暂无 26.1.2 构件的 Mod Menu、Thaumic Bases Unofficial、Tinkerer Port。
- 移除误配的 `maven.modrinth:mezzconfig:0.7.6`（实为 1.19.2 Forge 构件）；mezz_config 0.6.6 由 JEI 依赖提供。

### 弃用
- （无）

### 安全
- （无）
