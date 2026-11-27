# 开发环境 mod 策略

本文件定义入库策略。本机绝对路径、私有坐标、启动器参数放 `docs/local/`（已 gitignore），模板见 `docs/DEV_ENV.local.example.md`。

## 上游坐标

| 依赖 | 坐标 | 来源 |
|---|---|---|
| Thaumaturge 1.1.0 | `curse.maven:thaumaturge-1628024:9452543` | Thaumaturge-Aspect-Tooltip `build.gradle` 已验证 |
| JEI 19.70.0.469-neoforge | `mezz.jei:jei-1.21.1-neoforge:19.70.0.469`（Maven `https://maven.blamejared.com`） | Thaumic-Energistics-CE 升级记录 |

`mods.toml` 里两者都是 `required`：本模组离开 Thaumaturge 没有数据来源，离开 JEI 没有展示入口。版本号在 `gradle.properties`，坐标变更先改构建脚本再同步本表。JEI 的 Modrinth 坐标必须带 `-neoforge` 后缀，裸版本号会解析到 Forge 构件；本机 `maven.modrinth.com` TLS 不通时改用 `https://api.modrinth.com/maven`。

### 本项目适用清单

安装方式、必装基线与条件触发的通用规则见模板文档 `docs/DEV_MOD_MATRIX.md`（三源集合与对照表）。本项目按规则归类如下：

- **必装（项目自身 required）**：Thaumaturge、JEI。两者都走 compileOnly + localRuntime，不进成品 jar。
- **Thaumaturge 前置**：上游 1.1.0 的 `mods.toml` 把 `lithostitched >= 1.8.0`、`curios >= 9.0.0` 列为 required，`jade >= 15.0.0` 等为 optional。dev 客户端必须在 `localRuntime` 显式声明两个 required 坐标（上游 jar 不携带它们）：`maven.modrinth:lithostitched:1.8.1-neoforge-21.1`、`maven.modrinth:curios:9.5.1+1.21.1`，取自 TAT / TEC 已验证的 dev 环境。再遇缺前置先读上游 `mods.toml`，不要凭印象加坐标。
- **标准基线（已装）**：Jade、GeckoLib、GuideME、Modern UI、Architectury、Spark、ModernFix、Mod Menu + Cloth Config、ItemZoomer、Sodium、KubeJS + Rhino、JustEnoughCharacters 与 mezzconfig / mezzconfiggui 配套，全部走 `localRuntime`。坐标见下表；规则见 `docs/DEV_MOD_MATRIX.md`。
- **神秘系生态附属（已装，dev 运行期）**：Forsaken Magic 0.13.0（`curse.maven:forsaken-magic-1802941:9721973`）、Void Inspire 1.0.3（`curse.maven:void-inspire-1811959:9808031`）、Thaumic Bases Unofficial 3.6.024.5（`curse.maven:thaumic-bases-unofficial-293406:9586082`）、Tinkerer: Port of Thaumic Tinkerer 2.7（`curse.maven:thaumaturge-tinkerer-port-of-thaumic-tinkerer-1774168:9722509`）。2026-11-26 按 CurseForge 文件页核对到 1.21.1 分支最新；TEC 原引用的 Void Inspire 1.0.1 与 Bases 3.6.024.0 已落后，改取新文件 ID。
- **条件安装（当前未触发）**：若后续增加 AE2 集成，装 AE2 + AE2WTLib + AE2-JEI Integration（GuideME 已在基线中）。触发条件与配套清单以模板文档的"条件安装"表为准。
- **互斥**：JEI 与 EMI 不同时启用；切到 EMI 时必须移除依赖 JEI 的桥接模组。渲染优化统一为 Sodium（自包含构件），不装 Embeddium。

### 已装通用标准基线坐标

全部来自 Thaumaturge-Aspect-Tooltip 已验证的 dev 环境；2026-11-26 按模板规则补齐，均为 `localRuntime`，不进成品 jar。

| mod | 坐标 |
|---|---|
| Jade | `curse.maven:jade-324717:8591319` |
| GeckoLib | `curse.maven:geckolib-388172:8893490` |
| GuideME | `curse.maven:guideme-1173950:9366366` |
| Modern UI | `curse.maven:modern-ui-352491:8206075` |
| Architectury | `curse.maven:architectury-api-419699:8492726` |
| Spark | `curse.maven:spark-361579:6225208` |
| Cloth Config | `maven.modrinth:cloth-config:15.0.140+neoforge` |
| ModernFix | `maven.modrinth:modernfix:5.27.27+mc1.21.1` |
| Mod Menu | `maven.modrinth:mod-menu-neoforge-edition:1.0.2` |
| ItemZoomer | `maven.modrinth:itemzoomer:2.0.1-1.21.1` |
| Sodium | `maven.modrinth:sodium:mc1.21.1-0.6.13-neoforge` |
| KubeJS / Rhino | `dev.latvian.mods:kubejs-neoforge:2101.7.2-build.381` / `dev.latvian.mods:rhino:2101.2.7-build.85` |
| JustEnoughCharacters | `maven.modrinth:justenoughcharacters:iNnJuUnx` |
| mezzconfig / GUI | `maven.modrinth:mezzconfig:V6oWFnxW` / `maven.modrinth:mezzconfiggui:mc1.21.1-0.5.5` |

KubeJS / Rhino 需要 `https://maven.latvian.dev/releases`，已加入 repositories 的 group 过滤。

## 基线

- JDK 21 作 Java toolchain；Gradle wrapper 版本锁在 `gradle/wrapper/gradle-wrapper.properties`，升级前先核对 NeoForge 与插件兼容矩阵。
- 版本事实源：`gradle.properties` 与 `gradle/libs.versions.toml`。`org.gradle.java.installations.paths` 这类本机路径不写入模板。
- 首次构建需联网；Gradle 缓存版本与项目声明版本不一致时，以项目声明为准。

## dev runtime mod

开发客户端要加载的 mod 用 `localRuntime` 配置声明，**不进成品 jar，不进 git**。

```groovy
configurations {
    runtimeClasspath.extendsFrom localRuntime
    clientRuntimeClasspath.extendsFrom localRuntime
}
```

第二行不能省：MDG 的 `runClient` 走 `clientRuntimeClasspath`，它不自动继承 `localRuntime`；省掉时 build 成功但 dev 客户端不加载任何 dev mod。

### 坐标优先

1. 有 Maven 坐标的一律走坐标，禁止从整合包拷 jar 到 `libs/`。
2. 无公开坐标的本地件单独登记 mod id、版本、来源仓库、退出计划，放 `docs/local/`；需要在构建中引用时，用 `-P<name>Jar=<绝对路径>` 之类的属性覆盖，不把路径写死。
3. 与本模组 `implementation` 重复的 mod 跳过；自身发布版跳过，避免同一 mod 双份。

### 版本门限

- `mods.toml` 的依赖区间与 `gradle.properties` 的版本变量同步；地板来自邻居 mod 的 `mods.toml` 声明，升级前逐个核对。
- 可选依赖的区间要写明理由。硬地板会拦下整个 dev 客户端，`*` 只在降级行为确实安全时使用。
- 升级 dev mod 后跑一次 `./gradlew compileJava` 与 `runClient`，确认启动阶段没有 `NoClassDefFoundError` 或版本拒绝。

### 坐标陷阱

- Modrinth Maven 的版本段用官方 version ID，不用 `version_number`；同号多 loader 会解析错构件。
- `maven.modrinth.com` 本机 TLS 不通时，用 `https://api.modrinth.com/maven` 提供同一 group。
- JEI 的 1.21.1 构件带 `-neoforge` 后缀；裸版本号解析到 Forge 构件。
- JarJar 壳构件作为 classpath mod 传入时真 jar 不会解包，等于没装。
- 远程附属的版本核对：在 CurseForge 文件页取 1.21.1 / NeoForge 分支的 Main File，用详情链接末尾数字作文件 ID；再确认 Maven 的 POM 与 JAR 均返回 200，并读 jar 内 `META-INF/neoforge.mods.toml` 核对 required 版本地板。Curse Maven 不提供 `maven-metadata.xml`（404），不能靠元数据判断最新版本。

## 本机目录

`docs/local/` 放：JDK 实际安装路径、兄弟仓库路径、私有 Maven 坐标、汉化资源包位置、启动参数。换机器按实际路径重建，不影响构建脚本。凭据与 token 不入库，也不写进示例文件。

## 验证

```bash
./gradlew compileJava   # 只编 main，快速查语法
./gradlew build         # 全量构建
./gradlew runClient     # dev 客户端实机验证
python verify_startup.py  # 自动化验证：build → runClient → 判定 → 自动关闭客户端
python verify_startup.py --join-world AutoTest --require-research  # 进世界验证 JEI 研究页接线
```

`verify_startup.py` 用新增崩溃报告、ModLoader 失败日志判失败；以音频引擎启动且 Mod List 含本模组判成功，避免 broken mod state 下误报。结果写入 `build/verify-startup/`，退出码 0 为通过。可用 `--skip-build` 只验证启动，`--client-timeout` 调整等待秒数。

### 为什么默认启动验证看不到 JEI 类别

JEI 的 `StartEventObserver` 要等到 `ClientPlayerNetworkEvent.LoggingIn` 与 `RecipesUpdatedEvent` 都到齐才加载插件。停在标题界面的启动验证既不会触发插件发现，也不会输出研究类别日志——看不到日志不等于插件没注册。

`--join-world <存档名>` 会带 `-PquickPlayWorld=<存档名>` 直接进 `run/saves/<存档名>`；`--require-research` 追加三条硬判据：研究类别已注册、研究插件接入运行时、研究索引重建完成，并解析 `JEI 研究页查询自检` 一行，要求样例物品的 `U` 与 `R` 命中数都大于 0。

`-PquickPlayWorld` 只影响 `runClient`，不改默认运行配置；不传该属性时行为与原来一致。

排查顺序：dev mod 没加载 → 检查两行 `extendsFrom`；同一 mod 双份 → 检查 `implementation` 与 `localRuntime` 重复；toolchain 解析失败 → 检查本机 JDK 路径或让 foojay 自动解析；JEI 类别没出现 → 确认验证时是否真的进了世界。
