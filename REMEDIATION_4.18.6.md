# 4.18.6 项目审计与整改报告

## 结论

针对用户提供的原始 JAR 对应工程完成本轮代码审查和整改，并重新构建为 4.18.6。发现的日志配置影响范围、启动期事件注册错误处理、自检代码进入生产初始化路径、重复扫描开销和属性注册表重复枚举问题均已处理；同时在神秘遗物的 Patchouli 指南书「启示之证」增加了双语注册目录。

原始输入 JAR 未覆盖。新产物位于 [enigmaticenhance-4.18.6.jar](build/libs/enigmaticenhance-4.18.6.jar)。

## 整改内容

### 1. 日志级别限制到本模组

之前通过 `getLoggerConfig("enigmaticenhance")` 取得并修改配置；当 Log4j 没有该名称的专属配置时，可能返回根 logger 配置，从而把 Minecraft、Forge 和其它模组的日志一并压到 `FATAL`。现在只创建或更新名称为 `enigmaticenhance` 的专属 `LoggerConfig`，不会修改根 logger。实现见 [EnigmaticEnhance.java](src/main/java/com/hengx/enigmaticenhance/EnigmaticEnhance.java#L40)。

### 2. 必要事件注册错误不再静默吞掉

必要处理器统一经 `registerRequired` / `registerRequiredOn` 注册。注册异常直接向外传播，保留错误堆栈并让初始化显式失败，避免模组看似启动成功、功能却因处理器漏注册而缺失。实现见 [EnigmaticEnhance.java](src/main/java/com/hengx/enigmaticenhance/EnigmaticEnhance.java#L197)。

### 3. 降低古旧书袋 HUD 的重复扫描

服务端此前每名玩家每 tick 都重新收集书袋加成并计算签名。现在每 10 tick 扫描一次；内容签名变化时仍只同步一次，未变化时不发包。扫描间隔约为半秒，因此书袋内容变更显示可能延迟最多 10 tick。实现见 [BagHudSync.java](src/main/java/com/hengx/enigmaticenhance/BagHudSync.java#L22)。

### 4. 缓存全属性使用的属性注册表

全属性同步不再反复遍历 Forge 属性注册表。首次需要时建立不可变快照，后续复用；每名玩家仍会检查自身实际拥有的属性实例并按现有逻辑更新修饰符。实现见 [OmniAttributeApplier.java](src/main/java/com/hengx/enigmaticenhance/OmniAttributeApplier.java#L28)。

### 5. 将自检入口与发布包隔离

自检启动入口移到独立的 `SelfTestBootstrap`，使用服务器启动事件按开发系统属性选择相应自检；Gradle 发布 JAR 排除 `*SelfTest*.class`、自检入口、`test` 包和 `QuietProbe`。最终产物检查确认没有这些类。实现见 [SelfTestBootstrap.java](src/main/java/com/hengx/enigmaticenhance/SelfTestBootstrap.java) 和 [build.gradle](build.gradle#L135)。

### 6. 在「启示之证」增加注册目录

在 Patchouli 书籍 `the_acknowledgment` 的 `misc` 分类加入 `registry_catalog` 条目，中英文各 40 页。目录覆盖本项目注册的 23 件物品（含战争之旗方块物品）、7 种附魔、5 种状态效果、3 种药水以及 `enigmaticenhance:omni` 全属性；条目说明注册 ID 和主要功能，并标注受未完成内容配置限制的内容。具体页面见 [中文目录](src/main/resources/assets/enigmaticlegacy/patchouli_books/the_acknowledgment/zh_cn/entries/misc/registry_catalog.json) 和 [英文目录](src/main/resources/assets/enigmaticlegacy/patchouli_books/the_acknowledgment/en_us/entries/misc/registry_catalog.json)，翻译见 [zh_cn.json](src/main/resources/assets/enigmaticenhance/lang/zh_cn.json) 与 [en_us.json](src/main/resources/assets/enigmaticenhance/lang/en_us.json)。

## 构建和产物核验

- Minecraft 1.20.1、Forge 47.2.20、Java 17 字节码。
- Gradle `build` 成功，包含 `compileJava`、`processResources`、`jar` 和 `reobfJar`。
- [enigmaticenhance-4.18.6.jar](build/libs/enigmaticenhance-4.18.6.jar)：975,158 字节；ZIP CRC 检查通过；共 503 个归档条目、299 个 `.class` 文件。
- JAR 内中英文目录均存在且可解析，各 40 页；两种语言中 64 个被页面引用的翻译键均已找到。
- 发布 JAR 内未发现自检入口、自检类、`test` 包或 `QuietProbe`。
- SHA-256：`9B2A1CF9F1C4F2CA796FCD88E017DF5BA5DE8145093E1E5AC545C7BF7B0BC92A`。

## 验证边界

工程的 Gradle `test` 任务为 `NO-SOURCE`，本轮未运行游戏内回归、多人端到端测试或性能基准。因此扫描次数和注册表枚举次数的代码路径已减少，但没有宣称实测 TPS/FPS 提升。构建仍输出项目已有的 Mixin 注解处理器目标映射诊断；构建成功本身不能证明每个 Mixin 在客户端和专用服务端均成功注入，需实际启动相应环境确认。
