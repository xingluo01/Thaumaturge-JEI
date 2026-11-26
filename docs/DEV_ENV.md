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

- **必装（项目自身 required）**：Thaumaturge、JEI。当前 `build.gradle` 只声明这两个坐标，够跑通编译与 JEI 页面验证。
- **Thaumaturge 前置**：Curios、GeckoLib 等由上游模组自带，不重复声明；若 dev 客户端报缺前置，先查 Thaumaturge 的 `mods.toml`，不要凭印象加坐标。
- **标准基线（按需加入）**：Jade（信息提示）、Spark / ModernFix（诊断与启动优化）、Mod Menu + Cloth Config（配置界面实测）、JustEnoughCharacters（JEI 搜索）。加入时按模板规则走 `localRuntime` / `clientLocalRuntime`。
- **条件安装**：若后续增加 AE2 集成，装 AE2 + GuideME + AE2WTLib + AE2-JEI Integration；若增加 KubeJS 集成，装 KubeJS + Rhino。触发条件与配套清单以模板文档的"条件安装"表为准。
- **互斥**：JEI 与 EMI 不同时启用；切到 EMI 时必须移除依赖 JEI 的桥接模组。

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

## 本机目录

`docs/local/` 放：JDK 实际安装路径、兄弟仓库路径、私有 Maven 坐标、汉化资源包位置、启动参数。换机器按实际路径重建，不影响构建脚本。凭据与 token 不入库，也不写进示例文件。

## 验证

```bash
./gradlew compileJava   # 只编 main，快速查语法
./gradlew build         # 全量构建
./gradlew runClient     # dev 客户端实机验证
```

排查顺序：dev mod 没加载 → 检查两行 `extendsFrom`；同一 mod 双份 → 检查 `implementation` 与 `localRuntime` 重复；toolchain 解析失败 → 检查本机 JDK 路径或让 foojay 自动解析。
