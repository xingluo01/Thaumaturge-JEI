# AGENTS.md

> 项目概述与快速启动见 [README.md](README.md)。本页是文档地图与动手前硬约定，给 agent 和接手人看。

## 项目身份

- 品类：`minecraft-mod` / JEI 集成附属；主线：Minecraft 26.1.2 / NeoForge 26.1.x / Java 25。
- 用途：在 JEI 中按玩家研究完成状态披露 Thaumonomicon 知识，并展示注魔稳定参考数据。
- 上游：Thaumaturge `1.1.0`（required）、JEI `29.47.0.111-neoforge`（required）。版本事实源是 `gradle.properties` 与 `gradle/`，改版本后同步 `src/main/templates/META-INF/neoforge.mods.toml`。

## 文档地图

| 文档 | 什么时候读 |
|---|---|
| `docs/RESEARCH_DISCLOSURE.md` | 改 JEI 研究页、门控判定、遮蔽文本前（权威） |
| `docs/INFUSION_STABILITY.md` | 改稳定物清单、衰减、最优数展示前（权威） |
| `docs/ARCHITECTURE.md` | 改任何代码前：源集、JEI 插件落点、客户端边界 |
| `docs/WAND_PARTS.md` | 改杖端 / 杖柄与杖芯参考页或文案前（权威） |
| `docs/GOLEM_MATERIALS.md` | 改傀儡材料参考页、门控或文案前（权威） |
| `docs/DEV_ENV.md` | 配置 dev 运行期 mod 或本机 JDK 前 |
| `docs/MEMORY_CONVENTIONS.md` | 写 `memory/` 下任何文件前 |
| `docs/CHANGELOG_STYLE.md` | 改任一份更新日志前 |
| `docs/RELEASE.md` | 建 Release 或发版前 |
| `docs/CI_RELEASE.md` | 改 `.github/workflows/` 或配置发布凭据前 |
| `docs/TODO.md` | 查未完成事项；只放未完成项 |
| `CHANGELOG_UNRELEASED.md` | 待发改动写这里，发版时整段并入 `CHANGELOG.md` |
| `memory/README.md` | 查本地记忆库索引与长期约定（不入库） |

## 硬约定

- **门控不可绕过**：任何 JEI 页面在玩家未完成对应研究页时，标题与正文必须被 Thaumaturge 原生遮蔽文本覆写；不得泄露 `nameKey()`、`textKey()` 译文、前置条目与配方细节。见 `docs/RESEARCH_DISCLOSURE.md`。
- **只读上游 API**：研究状态经 `KnowledgeAccess.of(player)` / `IPlayerKnowledge` 读取（`isResearchKnown` / `isResearchComplete` / `researchStage` / `researchList`）；条目与阶段经 `IResearchEntry` / `IResearchStage` 注册表读取。不反射 Thaumaturge 内部实现，不复制研究或要素表。
- **遮蔽文本用上游 key**：`tooltip.thaumaturge.aspect.unknown` / `.short` / `.desc`，不自造替代占位符。
- **客户端边界**：JEI 运行时代码只在客户端执行；`src/main` 中的类不得直接引用 `net.minecraft.client` 类型，绘制与运行时查询放 `src/client/java`。专用服务端加载本模组不得因缺 JEI 客户端类而崩溃。
- **稳定物清单不硬编码**：运行期从 `TTBlockTags.INFUSION_STABILISERS` 与 `IInfusionStabiliser` 实现动态收集，支持数据包扩展。见 `docs/INFUSION_STABILITY.md`。
- **语言**：注释、`docs/`、`memory/` 与两份更新日志一律中文；代码标识符与游戏内英文文案除外。
- **dev mod 坐标化**：Thaumaturge 与 JEI 走 Maven 坐标，本机 jar 与路径放 `docs/local/`，不入库。

## 常用命令

```bash
./gradlew compileJava        # 快速查语法
./gradlew build              # 全量构建
./gradlew runClient          # 实机验证门控与 JEI 页面
python verify_startup.py --join-world AutoTest --require-research  # 自动进世界验证 JEI 类别与 U/R 查询
```

Windows 下双击 `run_client.bat` 等效；脚本保持纯 ASCII 与 CRLF，本机参数放 `docs/local/`。

只跑到标题界面的验证看不到任何 JEI 类别：JEI 要等登录与配方同步之后才加载插件。要验证研究页，必须用 `--join-world`。

## 读上游源码之前

本机 Thaumaturge 源码在 `E:/GitHub/Thaumaturge`（`main` 对应 26.1.2），旧线在 `1.21.1` 分支；构建事实源是 `gradle.properties` 声明的坐标版本，两者版本不一致时以坐标版本为准，差异记入 `memory/YYYY-MM-DD.md`。
