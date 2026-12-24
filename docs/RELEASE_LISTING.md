# 平台注册项目文案

> 供 Modrinth / CurseForge 首次创建项目时直接复制。平台页面正文必须用英文；本文件其余部分为中文操作说明。
> 事实源：`gradle.properties`、`README.md`、`docs/DEV_ENV.md`。截至 2026-11-28，尚未在这两个平台创建项目。

## 一、基础字段

| 字段 | 值 |
|---|---|
| Name / Title | `Thaumaturge JEI Research` |
| Modrinth 项目 | `https://modrinth.com/project/thaumaturge-jei-research`（slug `thaumaturge-jei-research`） |
| CurseForge 项目 ID | `1837090` |
| CurseForge URL slug | 由 Name 自动生成；若可填，使用 `thaumaturge-jei-research` |
| Summary | `Shows Thaumonomicon research in JEI as you unlock it, plus infusion and essentia references.` |
| License | `AGPL-3.0-only`；CurseForge 若下拉无该项，选 Custom 并手填 `AGPL-3.0-only` |
| Source URL | `https://github.com/xingluo01/Thaumaturge-JEI` |
| Issues URL | `https://github.com/xingluo01/Thaumaturge-JEI/issues` |
| Modrinth categories | `utility`、`magic` |
| CurseForge categories | `Utility`、`Magic` |
| Modrinth environment | `client_only`（只提供 JEI 界面；专用服务端不需要） |
| Game version | `26.1.2` |
| Loader | `NeoForge` |
| NeoForge 版本范围 | `26` 起（mods.toml 区间 `[26,)`，目标基线 `26.1.2.122`） |
| Java | `25` |
| 必需依赖 | Thaumaturge `1.1.0`、JEI `29.47.0.111-neoforge` |
| 首个版本号 | `0.1.0` |
| 产物文件名 | `thaumaturge_jei-26.1.2-neoforge-0.1.0.jar` |

## 二、Description（英文，直接粘贴到两个平台）

```markdown
# Thaumaturge JEI Research

A NeoForge add-on that brings Thaumonomicon research into JEI without spoiling it.

## What it does

- **Research disclosure**: JEI generates one page per research entry and stage from Thaumaturge's registries. Titles, stage text and related items follow your actual research progress.
- **No spoilers**: before a stage is readable, the title and body use Thaumaturge's own masked text. Entry names, prerequisites, recipe IDs and unlock rewards are not revealed.
- **Infusion stability reference**: a JEI category lists stabilisers currently available from tags and `IInfusionStabiliser` implementations, including data-pack additions, with decay and recommended placement counts.
- **Essentia from items**: a JEI category shows which aspects an item distills into and how many, using Thaumaturge's own aspect data and page styling.
- **Research shortcuts**: press U / R on a related item to open its research page, and use the book slot to jump to the matching Thaumonomicon page.

## Requirements

- Minecraft 26.1.2
- NeoForge 26 or newer (targeted at 26.1.2.122)
- Java 25
- Thaumaturge 1.1.0 (required)
- Just Enough Items (JEI) 29.47.0.111 for NeoForge (required)

Install both required mods alongside this one. This add-on does not modify Thaumaturge and does not bundle upstream mods.

## Links

- Source: https://github.com/xingluo01/Thaumaturge-JEI
- Issues: https://github.com/xingluo01/Thaumaturge-JEI/issues

## License

AGPL-3.0-only. The full license text is in the repository root.
```

## 三、依赖填写

### Modrinth

- `Just Enough Items (JEI)`：Required，项目 ID `u6dRKJwZ`。
- `Thaumaturge`：Required。截至 2026-11-28，Modrinth 搜索未找到对应项目；项目侧依赖先只填 JEI，文字说明里保留 Thaumaturge。发布前复查一次。
- 本项目 slug `thaumaturge-jei-research` 当前 API 返回 404（可能仍在草稿/审核）；CI 会在发布前按 slug 解析项目 id，解析失败即中止。
- 版本级依赖必须显式填写，平台不会从 `neoforge.mods.toml` 推断。

### CurseForge

- `jei`：Required，relations 写 `jei:requiredDependency`，逗号后不加空格。
- `thaumaturge`：Required，relations 写 `thaumaturge:requiredDependency`；项目数字 ID 为 `1628024`，用于上传接口，不用于 relations。
- 上传后回读 `gameVersions`，确认名称为 `Client / 26.1.2 / NeoForge / Server`。

## 四、首个版本上传参数

| 字段 | 值 |
|---|---|
| Version number | `0.1.0` |
| Release channel | `Release` |
| Game version | `26.1.2` |
| Loader | `NeoForge` |
| Primary file | `build/libs/thaumaturge_jei-26.1.2-neoforge-0.1.0.jar` |
| Changelog | 取 `CHANGELOG_UNRELEASED.md` 搬运到 `CHANGELOG.md` 后的 `## [0.1.0]` 段落 |

## 五、注册前仍需人工确认

1. 两个平台的最终 slug 未被占用。
2. 平台分类 `utility` / `magic`、`Utility` / `Magic` 在下拉框里确实存在。
3. Modrinth 项目环境选择 `client_only` 后，页面显示符合预期。
4. 图标使用 `docs/branding/platform-icon.png` 原图，不裁剪、不重编码。
5. 协议选择 `AGPL-3.0-only`，并在页面显著位置保留源码链接（AGPLv3 要求）。
6. 版本号 `0.1.0` 在两个平台都未被占用；同号重发会导致后续平台与 GitHub Release 中断。

发版检查与顺序见 `docs/RELEASE.md` 和 `docs/CI_RELEASE.md`。
