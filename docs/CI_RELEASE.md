# CI 自动发布策略

> 规则权威源：`MC-1.21.1-Mod-Template/docs/CI_RELEASE.md`。本文件是本项目副本；workflow 骨架从模板复制，按项目去污清单配置后使用。

本文件定义标准发布链：触发、版本、顺序、凭据与验证。模板自带 `.github/workflows/build.yml`（构建检查）与 `release.yml`（tag 触发发布骨架）；具体项目复制后按"去污清单"改产物名与项目 id。

## 采集源

| 代号 | 工程 | 发布方式 |
|---|---|---|
| T | TE4 1.21.1 | Release published 触发，可复用 `publish.yml`，双平台 + Maven + 发版后 PR 提版本 |
| A | AE2-Pattern-Disk | tag `v*` 触发，构建 → Modrinth → CurseForge → GitHub Release，单 job 顺序执行 |
| E | Thaumic-Energistics-CE | build.yml 只构建；curseforge-release.yml 由 Release published 触发，带 dry_run 与并发组 |

标准策略采用 **A 的 tag 触发 + 顺序发布**，吸收 T 的版本覆盖与 E 的预演/保护做法。

## 首次 Modrinth 审核

Modrinth 新项目在草稿态下没有版本时不会进入审核。用 `.github/workflows/modrinth-bootstrap.yml` 做一次性引导：手动触发 → 构建指定版本 → 只上传首个版本到 Modrinth → `PATCH /v2/project/{id}` 提交 `requested_status: approved`。该流程不碰 CurseForge 与 GitHub Release；审核通过后，后续版本回到 `release.yml` 的 tag 链。

- token 需要 `VERSION_CREATE` 上传文件；若要自动提交审核，还需要 `PROJECT_WRITE`。
- 上传版本必须带文件，不能用空版本；首个版本建议就是 `0.1.0`。
- 项目 slug 可用，workflow 会先经带 token 的项目 API 解析成 id，草稿态也能解析。
- 外链校验发生在提交审核前：先单独 PATCH 分类与源码/Issues 链接，再 PATCH `requested_status`，避免同一次请求里保存和提交互相干扰。
- 若只想在网页手动点提交审核，把 `submit_for_review` 设为 `false`。
- 引导上传过的版本号会被 `release.yml` 识别：同号版本不再向 Modrinth 重传。若 CF 已通过 `curseforge-release.yml` 单独发过该版本，把 `SKIP_CURSEFORGE_VERSION` 设为该版本号，tag 链会跳过 CurseForge 上传，继续 GitHub Release，避免同号重发导致后续平台中断。

## 一、触发与顺序

1. 主触发：`push.tags: ['v*']`。tag 名即版本源，`version = ${TAG#v}`。
2. 辅助触发：`workflow_dispatch`，输入 `tag` 与 `dry_run`。`dry_run=true` 时只构建并生成发布说明，不上传任何平台。
3. 并发：`concurrency.group` 按 tag 分组，`cancel-in-progress: false`，防止同 tag 并发发版。
4. 顺序：构建 → 收集发布说明 → Modrinth → CurseForge → GitHub Release。任一步失败即中止，后续平台不执行。
5. 构建检查独立：普通 push / PR 只跑 `build.yml`，不发布；上传产物前断言集合里没有上游 mod 的 jar。

## 二、版本与发布说明

- tag `v<version>` 与 `gradle.properties` 的 `mod_version` 一致；CI 用 `-Pmod_version=<version>` 覆盖，不手改文件。
- 平台版本号唯一：同号重发必失败，且一个平台失败会导致后续平台与 Release 都不执行。发布中断后**改版本号重发**，不要重跑同一 tag（CurseForge 不去重，会多出一份文件）。
- 发布说明优先取 `CHANGELOG.md` 中 `## [<version>]` 到下一个 `## [` 的段落（用 `index()` 判头，`###` 不误终止，`mawk` 下不要写 `\[`）。取不到时回退 `git describe --tags --match 'v[0-9]*' --abbrev=0 <tag>^` + `git log`；无匹配 tag 时取全量 log，不中断。
- 回退来源必须打印到 CI 日志，便于事后判断说明出处。
- GitHub Release 用同一份 `body`；关闭 `generate_release_notes`，避免自动 notes 以托管 tag 为基线并前置到自定义说明之上。

## 三、凭据与变量

| 名称 | 类型 | 用途 |
|---|---|---|
| `MODRINTH_TOKEN` | Secret | Modrinth PAT，发版至少 `VERSION_CREATE`；改版本元数据另需 `VERSION_WRITE` / `PROJECT_WRITE` |
| `CURSEFORGE_TOKEN` | Secret | CurseForge 账户 token（UUID 形），用于上传；不是 console API key |
| `MODRINTH_PROJECT_ID` | Variable | Modrinth 项目 id 或 slug；发布前由 workflow 经 API 解析成 id |
| `CURSEFORGE_PROJECT_ID` | Variable | CurseForge **数字**项目 id，不能用 slug |
| `MODRINTH_DEPENDENCIES` | Variable | mc-publish 依赖串；当前 `jei@29.47.0.111(required)`，Thaumaturge 上 Modrinth 后补 |
| `CURSEFORGE_RELATIONS` | Variable | relations 串，格式 `slug:relationType`，逗号后不加空格；当前 `jei:requiredDependency,thaumaturge:requiredDependency` |
| `CURSEFORGE_GAME_VERSIONS` | Variable | CurseForge gameVersions 数字 id 串（含环境组），逗号分隔；26.1.2 的 id 用带 token 的 `/api/game/versions` 查，勿沿用 1.21.1 的 `11779,10150,9638,9639` |
| `GITHUB_TOKEN` | 内建 | `permissions: contents: write`，创建 Release 与附件 |

规约：CI 启动时逐个检查变量非空，缺失即 `exit 1` 并给出可操作提示，不带空值继续。凭据不写进 workflow 文件、不进日志。

### CurseForge 两套 API

- 上传走 `https://minecraft.curseforge.com/api/projects/{数字id}/upload-file`，header `X-Api-Token`，凭据是账户页生成的 UUID 形 token；只认数字 project id，slug 会 302 到错误页。
- 读元数据走 `https://api.curseforge.com/v1/...`，header `x-api-key`，凭据是 console 的 bcrypt 串（`$2a$10$…`）。两者不通用。
- `gameVersions` 必须是**数字 id 数组且含环境组**：每个 MC 版本与 loader、环境（Client/Server）各有一个数字 id，且不同 API 编号不同（Eternal API 是另一套）；混用报 `Invalid game version ID`。1.21.1 时代的数字是 `11779,10150,9638,9639`，26.1.2 的数字 id 尚未复核，已改为从仓库 Variable `CURSEFORGE_GAME_VERSIONS` 读取，发版前用带 token 的 `/api/game/versions` 查得正确值后填入。
- 上传 Action（如 `itsmeow/curseforge-upload`）不会自动补环境组，匹配不到的名称静默丢弃；直接写数字 id。`relations` 用 slug，逗号后**不加空格**（Action 不 trim）。
- 上传后回读项目，确认 `gameVersions` 名称是 `Client / 26.1.2 / NeoForge / Server`。

### Modrinth

- 项目环境字段无法通过 API 落库（`client_side` / `server_side` 已弃用被忽略，替代字段不在 schema 中）；到网页设置，不要在脚本里反复试。
- 版本级依赖必须显式声明（minotaur 的 `dependencies { required.project '...' }`），不会从 mod 元数据推断。
- 新项目首个文件强制人工审核：Modrinth 的 `status=draft` 需 `PATCH {"requested_status":"approved"}`；CurseForge 上传成功但 `isAvailable=false` 属正常，看上传步骤是否成功或用 fileId 直查，不要看文件列表。

## 四、构建可移植性

- 逐个编译期依赖做公共仓库可达性核对；`mavenLocal()`、复合构建替换、项目外 `files('../sibling/...')` 在本机能过、CI 必挂。
- `files()` 对缺失文件静默跳过：运行时或注解处理依赖缺失时 CI 全绿但产物缺件。私有 jar 走独立 release 托管，CI 用 `curl -fL` 下载 + `sha256sum -c` 校验。
- `chmod +x gradlew`；Windows 本机专属 JVM 参数（`org.gradle.java.home`、Windows-ROOT trustStore）不进 CI，用命令行属性覆盖。
- 产物上传前断言不含上游 mod jar；附件路径不匹配时硬失败（`fail_on_unmatched_files: true` / `if-no-files-found: error`）。
- 定期复核 pin 的 action 运行时：Node 20 已被 runner 弃用（如 `softprops/action-gh-release@v2` → v3）。

## 五、去污清单

复制 workflow 到新项目后：

1. 确认 tag 格式、产物名模板（`<mod_id>-26.1.2-neoforge-<version>.jar`），以及 CI 使用 JDK 25。
2. 配置仓库 Secrets / Variables；用 dry_run 跑一次，检查构建、changelog 来源、附件路径断言。
3. 按项目依赖补充 Modrinth / CurseForge 的 `relations`（required / optional），不要从别的模组抄。
4. 在 `.github/workflows/build.yml` 的"禁止上游 jar"步骤中列出本项目的上游 mod 名。
5. 首次真实发布前确认各平台版本号未被占用。

## 六、验证证据

发版前：`./gradlew build` 本地通过、dry_run 工作流全绿、changelog 来源符合预期、附件 sha256 与本地产物一致。
发版后：Modrinth 版本页依赖声明存在；CurseForge 回读 `gameVersions` 名称正确；GitHub Release body 与附件完整；`memory/YYYY-MM-DD.md` 记录 tag、提交 sha、CI 结果和遗留问题。
