# 待办

只放未完成事项。已完成项移到 `CHANGELOG_UNRELEASED.md` 或 `memory/`，不在这里留历史。

## 阶段一：研究披露骨架

- [ ] 为 `DisclosureGate` 补自动化测试，覆盖未解锁 / 已解锁 / 阶段未达三种分支 — 0.1.0

已落地并并入 `CHANGELOG_UNRELEASED.md`：坐标与 required 声明、注册表读取与正文取词、物品反向索引、单点门控、JEI 研究页类别、配方同步后重建与增量刷新。验收方式见 `docs/RESEARCH_DISCLOSURE.md` 的"自动化验证"一节。

## 阶段二：注魔稳定参考

已落地并并入 `CHANGELOG_UNRELEASED.md`：基于 `TTBlockTags.INFUSION_STABILISERS` 与 `IInfusionStabiliser` 的动态稳定物目录、JEI 注魔稳定物概览类别（左侧首槽轮换同公式物品 + 右侧衰减公式/速查/镜像与归属说明 + 注魔矩阵 Catalyst + 标签重载增量刷新）。

## 阶段三：验证与文档

- [ ] 按 `docs/RESEARCH_DISCLOSURE.md` 的验收项做一次完整 manual test — 四条验收全过并记录到 `memory/YYYY-MM-DD.md` — 0.2.0
- [ ] 专用服务端加载验证 — 服务端启动不因 JEI 客户端类崩溃 — 0.2.0

新增条目的写法：`- [ ] <动作> — <完成判据> — <责任人/版本>`。完成判据要能验证，不写"完善""优化"。
