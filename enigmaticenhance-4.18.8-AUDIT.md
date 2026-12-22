# enigmaticenhance 4.18.8 模组审计与血战沙场补丁报告

## 审计范围

- 原始输入：`C:\Users\hengx\Desktop\enigmaticenhance-4.18.7-bloodbath-final.jar`
- 原始 SHA-256：`8DE1FFDA2A0D277087616B7A77741ACEDE2C52487C51D991FFCC64EF53F3C15B`
- 修改产物：`C:\Users\hengx\Documents\deepseek-harness\default-workspace\enigmatic-enhance\build\libs\enigmaticenhance-4.18.8.jar`
- 修改产物 SHA-256：`86860897F50C4F6EE6D1E795D308D06B69713E0A8BC934635F10D8586424CBC3`
- 目标环境：Minecraft 1.20.1 / Forge 47.2.20 / Java 17 字节码
- 审计方法：ZIP 结构、CRC、类文件版本、配置、字符串/常量池、源码和编译输出交叉检查。没有执行原始 JAR。

## 已实施修改

1. `BloodbathHandler` 不再订阅 `LivingDamageEvent`、`LivingHealEvent` 或 `LivingDeathEvent`，删除伤害转存到 `bloodbath_fake`、治疗清零、待死亡标记和本模组主动 `die()` 路径。
2. 伤害回到 Minecraft/Forge 正常生命结算；`setHealth` Mixin 只处理已佩戴且启用时的向上写入，动态调用 `lockValue(player)`。
3. 服务端 tick 只把真实生命值向下夹到当前上限，不会把低于上限的血量抬高。登录、tick、重生会清理旧版本 `bloodbath_fake` 与 `bloodbath_pending_death` 标签。
4. FIXED 与 PERCENT 统一计算：固定值或最大生命 × 百分比 ÷ 100，最低 0.5 点，且不超过玩家最大生命。配置上限调高不会自动补血。
5. 默认配置模板补齐 `bloodbathLockMode` 和 `bloodbathLockPercent`；中英文 tooltip 区分固定值和百分比，并显示逐件开关状态。
6. 版本号更新为 4.18.8，新增配置自检与更新日志说明。

## 结构与构建核验

| 项目 | 原始 JAR | 修改 JAR |
|---|---:|---:|
| 文件大小 | 976,135 bytes | 974,920 bytes |
| ZIP 条目 | 503 | 503 |
| 普通文件 | 447 | 447 |
| `.class` 文件 | 299 | 299 |
| CRC 错误 | 无 | 无 |
| 重复路径 | 0 | 0 |
| 路径穿越项 | 0 | 0 |
| JAR 签名文件 | 0 | 0 |
| 自检/测试类 | 无 | 无 |

修改包构建命令 `gradlew.bat --offline build --no-daemon --console=plain` 已成功完成，包含 `compileJava`、`processResources`、`jar`、`reobfJar` 和 `build`。Gradle 工程的 `test` 任务为 `NO-SOURCE`。

最终 JAR 的类文件版本统计：`{61: 299}`；61 对应 Java 17。

## 百分比/固定值配置核验

发布包中的 `defaultconfigs/enigmaticenhance-common.toml` 已包含：

```toml
[enigmaticenhance.bloodbath]
bloodbathLockEnabled = true
bloodbathAllowToggle = true
bloodbathLockMode = "FIXED"
bloodbathLockValue = 1.0
bloodbathLockPercent = 1.0
```

源码和编译产物的调用链均使用 `BloodbathHandler.lockValue(player)`。原包的问题是 `BloodbathHandler.lockValue()` 无参重载始终读取固定值，而 Mixin 和 tooltip 曾调用这个无参版本；修改后 Mixin 使用玩家相关入口，tooltip 根据模式读取对应配置。

公式验证：

- 最大生命 20、FIXED=3 → 上限 3。
- 最大生命 20、PERCENT=25 → 上限 5。
- 最大生命 20、PERCENT=100 → 上限 20。
- 最大生命 20、PERCENT=0.1 → 最低值 0.5。
- 最大生命 20、FIXED=1024 → 封顶为 20。

## 原始模组静态安全审计

原始包为未签名 JAR：没有 `META-INF/*.SF`、`.RSA` 或 `.DSA` 签名文件。清单和 `mods.toml` 的作者/版本是自声明信息；SHA-256 只能标识当前副本，不能证明发布来源。

未发现高置信度恶意载荷：

- 没有 `ProcessBuilder`、`Runtime.exec`、JNDI、脚本引擎、native load 或嵌入式 JAR。
- 没有 HTTP、Socket 或其它直接外联/遥测代码；存在的是 Forge `SimpleChannel` 的正常客户端/服务端数据包。
- 没有 ZIP 重复路径、绝对路径或 `..` 路径。
- 类名和包名具有描述性，没有明显短名混淆模式。

需要信任和维护注意：

- 模组是服务端权威的深度玩法修改，包含伤害、生命、死亡、传送、穿墙、掉落、菜单、附魔和 tick 事件钩子。
- 多处兼容逻辑使用反射和 `setAccessible`，升级第三方模组或映射后可能静默失效。
- Mixins 使用硬编码 SRG 名、空 refmap 以及可选目标；应在实际整合包版本中启动验证。
- `mods.toml` 对 Forge、Enigmatic Legacy 和 Curios 使用开放的下界版本范围，后续版本内部实现变化可能带来兼容性问题。

## 运行验证边界

已尝试用 ForgeGradle 开发服运行 `newcontent` 自检。流程未进入 Forge 模组加载：离线环境缺少 `net.minecraftforge:srgutils:0.4.11`，因此没有把这次运行记为游戏内通过。源码自检已覆盖配置 accessor 路径；最终发布包没有包含自检类。需要在具备该依赖、且使用目标整合包的隔离服务器中做一次实机回归，重点观察佩戴/摘下饰品、伤害降到零、回血、固定值/百分比切换和复活。

## 结论

原始包的假血池机制已从血战沙场处理器移除，修改包改为真实生命值压制。固定值和百分比配置在计算、tick 夹取、直接写血限制和提示显示路径上已统一；原始包确认存在的“百分比模式被无参固定值调用点干扰”问题已修复。原始 JAR 未被覆盖。
