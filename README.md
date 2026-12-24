# Thaumaturge JEI Research

> Minecraft 26.1.2 / NeoForge 附属模组。把 Thaumonomicon（魔导手册）的研究知识接入 JEI，按玩家的研究完成状态门控披露；另提供注魔稳定物清单与头颅类稳定物的衰减和最优放置数参考。

基线：Minecraft `26.1.2` · NeoForge `26.1.2.122` · Java `25` · Thaumaturge `1.1.0` · JEI `29.47.0.111-neoforge`。事实源是 `gradle.properties` 与 `gradle/`，本文只做速览。

## 功能边界

1. **研究知识披露**：JEI 中展示 Thaumonomicon 的研究条目、阶段正文与关联物品，标题和正文只在玩家完成对应研究页后可读。
2. **门控遮蔽**：未解锁时，标题与正文用 Thaumaturge 原生遮蔽文本（`tooltip.thaumaturge.aspect.unknown*`）覆写，不泄露条目名、正文、前置与配方信息。规则见 `docs/RESEARCH_DISCLOSURE.md`。
3. **注魔稳定参考**：JEI 中列出当前生效的稳定物（含数据包扩展），给出头颅类的 `0.75` 衰减公式与最优放置数。推导见 `docs/INFUSION_STABILITY.md`。
4. **从物品提取要素**：JEI 中按物品列出它蒸馏能给出的要素与数量，数据取自 Thaumaturge 的 `AspectIndexAccess`；版式与上游要素页同源。见 `docs/ARCHITECTURE.md`。

不改 Thaumaturge 本体行为，不绕过研究门控，不打包上游模组。

## 快速启动

```bash
git clone https://github.com/xingluo01/Thaumaturge-JEI.git
cd Thaumaturge-JEI
./gradlew build
./gradlew runClient
```

Windows 下可直接双击 `run_client.bat` 启动 dev 客户端（失败时保留窗口显示退出码），或手动运行 `.\gradlew.bat runClient`。dev 客户端的前置 mod 由 Maven 坐标自动拉取，坐标见 `docs/DEV_ENV.md`。

自动化验证启动流程：`python verify_startup.py`。脚本依次执行构建、启动客户端、检查崩溃报告与 ModLoader 日志，通过后自动关闭客户端；退出码 0 表示通过。详细判据见 `docs/DEV_ENV.md`。

验证 JEI 研究页接线要进世界——JEI 只在登录并收到配方同步后才加载插件，停在标题界面看不到任何研究类别。用 `python verify_startup.py --join-world AutoTest --require-research`，它会以 `-PquickPlayWorld=AutoTest` 直接进 `run/saves/AutoTest`，并额外要求研究类别、插件接入、索引重建三条日志与 U/R 查询命中自检。

## 文档索引

| 文档 | 用途 |
|---|---|
| `AGENTS.md` | 动手前必读与文档地图 |
| `docs/RESEARCH_DISCLOSURE.md` | 研究披露、门控判定与遮蔽文本规则 |
| `docs/INFUSION_STABILITY.md` | 稳定物清单、镜像计分、衰减公式与最优放置数 |
| `docs/ARCHITECTURE.md` | 源集、JEI 插件落点与客户端边界 |
| `docs/DEV_ENV.md` | dev mod 坐标策略与本机配置分层 |
| `docs/DEV_MOD_MATRIX.md` | 标准安装规则：必装集合、条件触发与三源对照 |
| `docs/CI_RELEASE.md` | CI 自动发布策略与 workflow 去污清单 |
| `docs/MEMORY_CONVENTIONS.md` | `memory/` 编写规范（权威） |
| `docs/TODO.md` | 仅未完成事项 |

## 本地记忆库

`memory/` 是人工维护的迭代与踩坑记录，只留本机，不入库、不推送 GitHub。写入前读 `docs/MEMORY_CONVENTIONS.md`。

## 许可证

AGPL-3.0-only。完整条款见 [LICENSE](LICENSE)。

## 变更历史

已发布内容见 `CHANGELOG.md`，未发布改动写 `CHANGELOG_UNRELEASED.md`。
