# 开发环境 mod 策略

本文件定义入库策略。本机绝对路径、私有坐标、启动器参数放 `docs/local/`（已 gitignore），模板见 `docs/DEV_ENV.local.example.md`。

## 上游坐标

| 依赖 | 坐标 | 来源 |
|---|---|---|
| Thaumaturge 1.1.0（MC 26.1.2） | `curse.maven:thaumaturge-1628024:9428045` | 2026-12-24 核对 CurseForge 26.1.2 构件（`thaumaturge-26.1.2-NeoForge-1.1.0.jar`） |
| JEI 29.47.0.111-neoforge（MC 26.1.2） | `mezz.jei:jei-26.1.2-neoforge:29.47.0.111`（Maven `https://maven.blamejared.com`） | 2026-12-24 Modrinth / BlameJared 构件核对 |

`mods.toml` 里两者都是 `required`：本模组离开 Thaumaturge 没有数据来源，离开 JEI 没有展示入口。版本号在 `gradle.properties`，坐标变更先改构建脚本再同步本表。JEI 构件按 MC 版本与 loader 分坐标（`jei-26.1.2-neoforge`），不能取裸版本号；本机 `maven.modrinth.com` TLS 不通时改用 `https://api.modrinth.com/maven`。

### 本项目适用清单

安装方式、必装基线与条件触发的通用规则见模板文档 `docs/DEV_MOD_MATRIX.md`（三源集合与对照表）。本项目按规则归类如下：

- **必装（项目自身 required）**：Thaumaturge、JEI。两者都走 compileOnly + localRuntime，不进成品 jar。
- **Thaumaturge 前置**：上游 26.1.2 的 `mods.toml` 把 `lithostitched >= 1.7.13`、`curios >= 15.0.0-beta` 列为 required，`jade >= 26.1`、`jei >= 29.47.0.109` 等为 optional。dev 客户端必须在 `localRuntime` 显式声明两个 required 坐标（上游 jar 不携带它们）：`maven.modrinth:lithostitched:1.8.1-neoforge-26.1`、`maven.modrinth:curios:15.0.1+26.1.2`，坐标版本取自上游 26.1.2 的 `gradle.properties`。再遇缺前置先读上游 `mods.toml`，不要凭印象加坐标。
- **标准基线（已装）**：Jade、GeckoLib、GuideME、Modern UI、Architectury、Spark、ModernFix、Cloth Config、ItemZoomer、Sodium、KubeJS + Rhino、JustEnoughCharacters 与 mezzconfig / mezzconfiggui 配套，全部走 `localRuntime`。Mod Menu NeoForge 暂无 26.1.2 构件，本线暂不装。坐标见下表；规则见 `docs/DEV_MOD_MATRIX.md`。
- **神秘系生态附属（已装，dev 运行期）**：Forsaken Magic 0.20.0.3（`curse.maven:forsaken-magic-1802941:10555752`，其 required 前置 Fundamentum 2.8.0.3 一并装 `curse.maven:fundamentum-1765941:10557590`）、Void Inspire 1.0.0（`curse.maven:void-inspire-1811959:9996294`）。2026-12-24 核对到 26.1.2 可用最新；Thaumic Bases Unofficial 与 Tinkerer: Port of Thaumic Tinkerer 尚无 26.1.2 版，本线暂不装。
- **条件安装（当前未触发）**：若后续增加 AE2 集成，装 AE2 + AE2WTLib + AE2-JEI Integration（GuideME 已在基线中）。触发条件与配套清单以模板文档的"条件安装"表为准。
- **互斥**：JEI 与 EMI 不同时启用；切到 EMI 时必须移除依赖 JEI 的桥接模组。渲染优化统一为 Sodium（自包含构件），不装 Embeddium。

### 已装通用标准基线坐标

全部走 `localRuntime`（少数仅客户端），不进成品 jar。2026-12-24 随主线切到 MC 26.1.2 后整表换到 Modrinth 26.1.2 兼容构件；事实源是 `build.gradle`。

| mod | 坐标 |
|---|---|
| Jade | `maven.modrinth:jade:26.1.12+neoforge` |
| GeckoLib | `maven.modrinth:geckolib:5.5.3` |
| GuideME | `maven.modrinth:guideme:26.1.17-beta` |
| Modern UI | `maven.modrinth:modern-ui:3.13.0.5` |
| Architectury | `maven.modrinth:architectury-api:20.2.20+neoforge` |
| Spark | `maven.modrinth:spark:1.10.199-neoforge` |
| Cloth Config | `maven.modrinth:cloth-config:26.1.170+neoforge` |
| ModernFix | `maven.modrinth:modernfix:5.29.1+mc26.1.2` |
| ItemZoomer | `maven.modrinth:itemzoomer:2.4.0-26.1.2` |
| Sodium | `maven.modrinth:sodium:mc26.1.2-0.9.4-neoforge` |
| KubeJS / Rhino | `maven.modrinth:kubejs:26.1.2-8.0.9+neoforge` / `maven.modrinth:rhino:2101.2.8-build.91+Rhino-1.21` |
| Better Advanced Tooltips | `maven.modrinth:better-advanced-tooltips:2601.1.0-build.11`（KubeJS 26.1.2 声明的必需依赖） |
| JustEnoughCharacters | `maven.modrinth:justenoughcharacters:5.1.0` |
| mezzconfiggui | `maven.modrinth:mezzconfiggui:mc26.1.2-0.8.1`（配套 `mezz_config` 0.6.6 由 JEI 依赖自动带入，不单独声明；Modrinth 的 `mezzconfig` 项目最新只到 1.19.2 Forge，勿用） |

KubeJS / Rhino 需要 `https://maven.latvian.dev/releases`，已加入 repositories 的 group 过滤。

## 基线

- JDK 25 作 Java toolchain（Gradle wrapper 同时升到 9.7.0，MDG 2.0.151）；Gradle wrapper 版本锁在 `gradle/wrapper/gradle-wrapper.properties`，升级前先核对 NeoForge 与插件兼容矩阵。`mise.toml` 的 `java = "25"` 与 toolchain 一致。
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
- JEI 的 26.1.2 构件是 `jei-26.1.2-neoforge`；裸版本号解析到错误 loader 构件。
- JarJar 壳构件作为 classpath mod 传入时真 jar 不会解包，等于没装。
- 远程附属的版本核对：在 CurseForge 文件页取 26.1.2 / NeoForge 分支的 Main File，用详情链接末尾数字作文件 ID；再确认 Maven 的 POM 与 JAR 均返回 200，并读 jar 内 `META-INF/neoforge.mods.toml` 核对 required 版本地板。Curse Maven 不提供 `maven-metadata.xml`（404），不能靠元数据判断最新版本。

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

JEI 的 `StartEventObserver` 要等到 `ClientPlayerNetworkEvent.LoggingIn` 与 `RecipesReceivedEvent`（客户端收到服务端下发的 `RecipeMap`）都到齐才加载插件。停在标题界面的启动验证既不会触发插件发现，也不会输出研究类别日志——看不到日志不等于插件没注册。

`--join-world <存档名>` 会带 `-PquickPlayWorld=<存档名>` 直接进 `run/saves/<存档名>`；`--require-research` 追加三条硬判据：研究类别已注册、研究插件接入运行时、研究索引重建完成，并解析 `JEI 研究页查询自检` 一行，要求样例物品的 `U` 与 `R` 命中数都大于 0。

`-PquickPlayWorld` 只影响 `runClient`，不改默认运行配置；不传该属性时行为与原来一致。

排查顺序：dev mod 没加载 → 检查两行 `extendsFrom`；同一 mod 双份 → 检查 `implementation` 与 `localRuntime` 重复；toolchain 解析失败 → 检查本机 JDK 路径或让 foojay 自动解析；JEI 类别没出现 → 确认验证时是否真的进了世界。
