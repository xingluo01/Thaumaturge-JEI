# 待办

只放未完成事项。已完成项移到 `CHANGELOG_UNRELEASED.md` 或 `memory/`，不在这里留历史。

## 阶段一：研究披露骨架

- [ ] 接入 Thaumaturge / JEI 坐标并在 `mods.toml` 声明 required — `./gradlew build` 通过且 dev 客户端能加载本模组 — 0.1.0
- [ ] 实现 `IResearchEntry` 注册表读取与阶段正文取词 — 能按 id 列出条目名与 `textKey()` 译文 — 0.1.0
- [ ] 建立物品到 `(entryId, stageIndex)` 的反向索引 — 任取一个已有关联物品能查到对应条目 — 0.1.0
- [ ] 实现单一门控判定服务 — 未解锁返回遮蔽文本、已解锁返回原文，单测或 GameTest 覆盖两种分支 — 0.1.0
- [ ] 接入 JEI 页面展示 — dev client 中未研究时只见 `???` 与上游描述文本 — 0.1.0
- [ ] 实现研究状态变更后的增量刷新 — 解锁条目后无需重启即可读到正文，JEI reload 后状态保持 — 0.1.0

## 阶段二：注魔稳定参考

- [ ] 动态收集稳定物清单 — `tag` 与 `IInfusionStabiliser` 实现均能出现在 JEI 列表，数据包新增条目可生效 — 0.2.0
- [ ] 展示镜像配对与惩罚提示 — 单侧摆放显示负分，成对同 identity 显示正分 — 0.2.0
- [ ] 展示头颅衰减公式与推荐 8–10 对 — 文案与 `docs/INFUSION_STABILITY.md` 数值一致 — 0.2.0

## 阶段三：验证与文档

- [ ] 按 `docs/RESEARCH_DISCLOSURE.md` 的验收项做一次完整 manual test — 四条验收全过并记录到 `memory/YYYY-MM-DD.md` — 0.2.0
- [ ] 专用服务端加载验证 — 服务端启动不因 JEI 客户端类崩溃 — 0.2.0

新增条目的写法：`- [ ] <动作> — <完成判据> — <责任人/版本>`。完成判据要能验证，不写"完善""优化"。
