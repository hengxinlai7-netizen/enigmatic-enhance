# 更新日志

神秘遗物增强（enigmaticenhance）版本变更记录。较新的版本在上方。

版本号规则：正式版为 `4.x.y`；测试版追加字母后缀（如 `4.18.3a`），不覆盖正式版。

---

## 4.19.0（正式版）

> 产物：`enigmaticenhance-4.19.0.jar`（980 763 B）
> SHA-256：`D634F4BAA6B50102A24AD643985E3EDA7057EE031CDDDD2F86E9D5440FDACAEF`

### 暴食之证独立配置

- 新增独立配置文件 `config/enigmaticenhance-gluttony.toml`（模板位于 `defaultconfigs/`）。
- 可配置佩戴时的锁定饱食度、锁定饱和度、回血间隔与每次回血量；默认仍为饱食度 0、饱和度 20。
- 原有的 `[enigmaticenhance.gluttony]` 键名保留，只需把旧值从主配置搬到新文件；主配置不再写入该段。
- 旧的 `RingConfig.gluttony*` 读取方法保留为委托，内部逻辑统一读取新配置文件。

### 星云之眼：可关闭闪避

- 主配置新增 `[enigmaticenhance.eyeOfNebula]`：
  - `enabled`（默认 `true`）：是否允许本模组关闭星云之眼的闪避。
  - `allowToggle`（默认 `true`）：是否允许游戏内切换。
- 游戏内在物品栏里对星云之眼按 **Ctrl+左键** 切换闪避开关；物品说明显示当前状态。
- 关闭只拦截“受击时概率闪避并传送”这一段，星云之眼的魔法加成/减免和主动传送仍由神秘遗物本体控制。
- 拦截点使用可选 Mixin（`EyeOfNebulaDodgeMixin`），神秘遗物版本不匹配时自动退回本体行为，不额外崩服。

### 自检

- 新增 `-Denigmaticenhance.selftest=gluttony` 服务端自检，覆盖配置模板/注释、独立配置改值后的饥饿锁定、Ctrl+左键 开关、以及强制 100% 闪避后的受击事件拦截。
- 自检通过后输出 `[GluttonyEyeSelfTest] ALL-RESULT PASS`；完整日志见 `verification/gluttony-eye-selftest-4190.log.utf8.txt`。

---

## 4.18.8（正式版）

> 产物：`enigmaticenhance-4.18.8.jar`（974 920 B）
> SHA-256：`86860897F50C4F6EE6D1E795D308D06B69713E0A8BC934635F10D8586424CBC3`
> 详细报告：[enigmaticenhance-4.18.8-AUDIT.md](enigmaticenhance-4.18.8-AUDIT.md)

### 血战沙场之证：移除假血池，改为实际生命值压制

- 移除 `bloodbath_fake`、`bloodbath_pending_death`、最终伤害转存、待死重试和本模组主动 `die()` 的假血条机制。
- 伤害走正常结算链；治疗可恢复到当前压制上限；生命值归零交回原版/其它模组的死亡与复活流程。
- FIXED 与 PERCENT 统一走 `lockValue(player)`；修复原 `setHealth` 注入与 tooltip 只读取固定值、百分比模式实际不一致的问题。
- 固定值超过玩家最大生命时按实际最大生命封顶；极小百分比仍至少保留 0.5 点（最大生命本身更低时以最大生命为准）。
- 默认配置模板补齐 `bloodbathLockMode` 与 `bloodbathLockPercent`；中英文 tooltip 分别显示固定点数或最大生命百分比。
- 登录或重生时清理旧玩家假血标签，保留逐件开关标记；不再监听血战的伤害、治疗和死亡事件。
- 自检补充 Forge 配置 accessor 路径：FIXED、PERCENT、100% 与固定值超最大生命四项。

### 构建与验证

- Gradle `build` 成功（`compileJava` / `processResources` / `jar` / `reobfJar`）；JAR 503 条目、299 个 `.class`、Java 17 字节码、CRC 无错误、不含自检/测试类。
- 静态核验 FIXED/PERCENT 计算与默认配置模板；源码中 `BloodbathHandler` 不再订阅伤害/治疗/死亡事件。
- 工程的 `test` 任务为 `NO-SOURCE`；ForgeGradle 开发服 `newcontent` 自检在离线环境因缺少 `net.minecraftforge:srgutils:0.4.11` 未进入模组加载，**未计为游戏内通过**，需在目标整合包环境实机回归。

---

## 4.18.7（正式版）

> 产物：`enigmaticenhance-4.18.7.jar`（976 135 B）
> SHA-256：`8DE1FFDA2A0D277087616B7A77741ACEDE2C52487C51D991FFCC64EF53F3C15B`

### 血战沙场之证：最终伤害扣假血 + 死亡流程可被取消

- 假血扣减改在 `LivingDamageEvent` LOWEST（`receiveCanceled = true`）阶段，使用经过护甲、免伤、盾牌和无敌帧处理后的最终伤害；已取消的事件不扣假血。
- 假血 ≤ 0 时不再立即 `setHealth(0)` + `die()` 并立刻重置假血，改为在玩家 NBT 标记 `bloodbath_pending_death`，由服务端 tick 尝试触发死亡，失败则下一 tick 重试。
- 自身触发死亡时通过线程内 `DEATH_BYPASS` 绕过 `setHealth` 锁血 Mixin，避免被自身逻辑拦截。
- 新增 `LivingDeathEvent` LOWEST（`receiveCanceled = true`）处理：
  - 死亡事件被取消（复活类模组/保命效果）时清除待死标记、重置假血；若玩家仍存活且生命 ≤ 0，恢复为锁值；
  - 死亡事件正常完成时清除待死标记并重置假血，供重生后使用。
- tick 同步：真生命 ≤ 0 时跳过回写假血；检测到待死标记时继续尝试死亡。
- 治疗拦截与 `setHealth` Mixin 对已死亡（生命 ≤ 0）玩家直接放行；`setHealth` Mixin 仅在写入值高于当前生命且高于锁值时介入。

### 战斗无敌帧默认关闭

- `combatInvulnEnabled` 默认值由 `true` 改为 `false`，新配置默认不启用战斗无敌帧。
- 已有配置文件中已写入的值保持不变（配置文件优先）。

### 说明

- 本版在上一份 4.18.7（`768EB502…`）基础上更新了 `BloodbathHandler`；`BloodbathHealthLockMixin` 源码逻辑未变。

---

## 4.18.6（正式版）

> 产物：[enigmaticenhance-4.18.6.jar](build/libs/enigmaticenhance-4.18.6.jar)
> SHA-256：`9B2A1CF9F1C4F2CA796FCD88E017DF5BA5DE8145093E1E5AC545C7BF7B0BC92A`
> 详细报告：[REMEDIATION_4.18.6.md](REMEDIATION_4.18.6.md)

### 修复与优化

- **模组日志隔离**：只创建/修改 `enigmaticenhance` 自己的 Log4j logger，不再可能把根 logger 的级别改成 `FATAL`。
- **书袋目录扫描降频**：HUD 每名玩家每 10 tick 扫描一次，签名变化时仍只发一次同步包；内容变化显示延迟最多约半秒。
- **全属性注册表快照**：属性注册表只枚举一次，之后复用不可变快照。
- **必要事件注册失败显性化**：必要处理器注册异常直接中止初始化并保留堆栈，不再吞错后静默缺功能。
- **开发自检隔离**：自检启动器与自检类只留在开发编译输出，不进入发布 JAR。

### 启示之证目录

- 在神秘遗物的 Patchouli 指南书「启示之证」新增双语注册目录：23 件物品、7 种附魔、5 种状态效果、3 种药水和全属性；每项包含注册 ID 与功能说明。

### 构建与验证

- Gradle `build`、`compileJava`、`processResources`、`jar`、`reobfJar` 成功；Forge 1.20.1 / 47.2.20，产物使用 Java 17 字节码。
- 自检类未打入 JAR；归档 CRC、Patchouli JSON 与双语翻译键检查通过。
- 工程的 `test` 任务为 `NO-SOURCE`，本次未运行游戏内回归。
- Mixin 注解处理器仍输出项目既有的目标方法映射诊断；构建成功不等同于确认所有 Mixin 在实际客户端/服务端启动时注入成功。

---

## 4.18.5（正式版）

> 产物：`enigmaticenhance-4.18.5.jar`
> SHA-256：`7D5C8728071543E0EE3ECAB994A88B4CD80C193426F0E51ED035FEE47C5F893D`
> 详细报告：[REPAIR-REPORT-4.18.5.md](REPAIR-REPORT-4.18.5.md)

基于 4.18.4-optimized 的第三方审计结果修复，通过工程源码重新构建。

### 高优先级修复

- **捕鱼复制**：停用“按附近鱼漂复制鱼类实体”的通用生成监听。额外渔获只按 `ItemFishedEvent` 的真实掉落列表创建，不再复制玩家丢弃或其它来源的鱼。
- **堡垒奖励事务化**：普通容器与 Lootr 玩家专属容器都先保存槽位快照，所有奖励能完整装入才提交；任一奖励有剩余则恢复原槽位并返回失败，不再出现部分写入、余量丢失或失败仍改箱。
- **地狱之刃重复拾取**：改为在拾取前事件取消重复拾取，不再删除地面实体；首枚仍正常拾取并补写唯一性标记。
- **Bloodbath 锁血注入**：Mixin 目标改为 1.20.1 `LivingEntity#setHealth(float)` 的 SRG 名 `m_21153_(F)V`，并设 `require=1`，注入缺失会在启动时显性失败。
- **元素法术跨玩家/伤害串用**：按玩家 UUID 保存法术、等级与施法 tick；伤害处理使用对应玩家记录。普通近战、箭矢等非魔法伤害不再因近期施法被缩放；公共客户端施法入口统一检查配置开关。
- **水银之蛇次数复位**：外部重新授予效果时按效果等级重置剩余触发数；内部补显示效果走独立路径，不误重置次数。
- **穿墙状态隔离**：客户端预测状态保存本地玩家 UUID；逻辑客户端只作用于该 UUID，逻辑服务端只读服务端授权集合。关闭包、死亡、旁观及客户端玩家离开时清理，关闭包不再被旧飞行自恢复标志覆盖。

### 中优先级修复

- `ClearEntityPacket` 要求数值编辑器已启用、玩家仍有权限且当前编辑目标与请求目标一致。
- Fate Correction 每 20 tick 检查规则状态；规则关闭时清理本模组命名空间下安装的属性修饰符。

### 构建与验证

- `gradlew.bat build` 完成 `compileJava` / `processResources` / `jar` / `reobfJar`。
- 工程未配置自动化测试源码（`test NO-SOURCE`）；**未声称完成完整游戏内回归或多人端到端验证**。
- Mixin 注解处理器对多个 SRG 名 + `remap=false` 目标输出无法从官方映射解析的警告（含 `m_21153_(F)V`）；审计证据确认目标签名存在，打包成功，但仍需实机启动确认 required 注入成功。

### 未解决

- 可选 `CursedXpScrollCapMixin` 对可选 Addons 仍有类字面量硬链接；独立服只观察到目标类缺失警告，未复现启动失败，未纳入本次修复。
- 性能建议、低优先级资源维护、客户端画面、多人包时序、存档迁移与压力测试仍需单独验证。

---

## 4.18.4（正式版）

> 产物：`enigmaticenhance-4.18.4-optimized.jar`
> SHA-256：`12119F65032518B8C58BD9DC8F45201C5600125B22A2FD0C7AE9A834F0E65382`
> 详细报告：[RELEASE_4.18.4.md](RELEASE_4.18.4.md)、[FEATURE_OPTIMIZATION_4.18.4.md](FEATURE_OPTIMIZATION_4.18.4.md)、[OMNI_CONFIG_REVIEW_4.18.4.md](OMNI_CONFIG_REVIEW_4.18.4.md)

### 修复

- **睡前读物出现无配方的额外条目**：额外条目来自 Patchouli 的书籍自动生成，与本体同名但没有配方。书籍定义改为 `dont_generate_book = true` + `custom_book_item = "enigmaticenhance:bedtime_reading"`，并移除额外的创造栏声明。已有物品 ID、配方（普通书 + 纯净之心，无序合成 1 本）与右键打开书籍的逻辑保留。
- **关闭全属性总开关后旧加成残留**：玩家 tick 在检测到总开关关闭时直接返回，之前挂上的瞬时修饰符没有清理。现在关闭开关会在下一次同步中移除全属性修饰符。
- **`attachToPlayers` 未接入效果逻辑**：配置存在但实际加成代码没有读取它。现在关闭该选项也会移除玩家已有的全属性修饰符。
- **多人环境下部分玩家拿不到全属性同步**：全局计数器改为每个玩家自己的 `tickCount` 门控，避免固定多人 tick 顺序导致部分玩家一直不更新。

### 新增

- **全属性单属性排除**：`[enigmaticenhance.omni]` 新增 `attributeBlacklist`，按 Forge 属性注册名匹配，同步时移除被排除属性上的全属性修饰符。
  ```toml
  attributeBlacklist = ["minecraft:generic.max_health"]
  ```
  空列表 = 不排除；修改后在线玩家约 10 tick 内更新。

### 性能优化

- **自动熔炼产物判定**：原来每个候选掉落实体都遍历全部熔炉配方，改为缓存不可变产物物品集合后查表；配方重载、配方管理器切换、服务器停止时失效。原规则（熔炉产物不再二次熔炼）不变。
- **历史迷雾书袋 HUD**：复用已枚举的物品栈，不再为同一本书重复搜索背包、饰品栏和书袋。
- **全属性黑名单**：配置内容未变化时复用不可变规范化快照；空黑名单或全属性加成为零时跳过属性注册名查询与字符串构建。

### 移除

- **执行之手的血量写入 Mixin**：移除 `DamageLockSetHealthMixin`、`SynchedEntityDataHealthMixin`、`ExecutionBypassMixin`，并删除不再使用的 `HealthDataGuard` 与 `FORCED` 标记。
- 保留执行之手附魔本体、原始伤害源、差额伤害结算、斩杀、事件/tick 伤害锁、死亡锁，以及只针对该附魔的抗封印 Mixin。

**行为取舍**：外部直接 `setHealth` / 同步数据回血不再被即时拒绝，而是在下一个服务端 tick 由锁血兜底纠正；普通 `LivingHealEvent` 仍被取消。兜底 hurt 恢复正常派发 Forge 事件，不再跳过其他模组的受击处理。执行之手对部分 Boss 的兼容风险未宣称消除，总开关仍默认关闭。

### 自检

- `FeatureOptimizationSelfTest`：**20 项通过 / 0 项失败**。
- 覆盖：黑名单规范化、去重、不可变性与快照复用；两个玩家的全属性更新；黑名单移除已有修饰符、移出黑名单后恢复；总开关与玩家开关清理；熔炼产物缓存复用与失效；真实世界配方；历史迷雾 HUD 栈格式与空栈。
- 综合自检 **32 项通过**，含睡前读物 T27a–T27g 全通过；物品/效果专项 **74 条 PASS**；自动熔炼回归 **13 通过 / 1 跳过**（测试服未装 wonderenchant）。
- 未运行图形客户端自动点击书籍 GUI；未对第三方 Boss 做战斗回归；未测量 FPS/TPS 提升幅度。

---

## 4.18.3b（测试版）

> 产物：`enigmaticenhance-4.18.3b.jar`
> SHA-256：`D82CD3E1320580F88D5E556A0E722CC6119786AEA4DB14891405FC5BA2AD3658`
> 详细报告：[ITEM_EFFECT_REVIEW_4.18.3b.md](ITEM_EFFECT_REVIEW_4.18.3b.md)

- 创造栏药水为空瓶且重复 → 每种自定义药水各生成普通/喷溅/滞留三种带正确 `Potion` NBT 的 ItemStack，不再重复显示空瓶。
- 护符生命加成摘下后残留 → 改为 transient 修饰符，摘下与无护符 tick 时清理；以实际修饰符核对幂等，避免重生实体漏加或外部移除后不恢复。
- 护符头颅查询先建列表 → 直接遍历 NBT。
- 禁用物品/药水黑名单每次查询都建集合且共享可变 → 改为内容变化时重建的不可变快照；ID 输入统一去空白并小写化。
- 血色之灾内部清除被自身通用保护拦截 → 共用内部旁路，ThreadLocal 旁路保存并恢复原值，嵌套安全；配置关闭时恢复治疗并移除护甲修饰符。
- 水银之蛇玩家 tick 绕过配置开关 → 公开入口检查服务端/实体/配置/效果；LivingTick 每 tick 只取一次效果实例。
- 强制添加/移除效果绕过生命周期回调 → 保留绕过免疫能力的同时调用 1.20.1 原版生命周期回调，并补带回调的兜底清除。
- 根源之祸致死分支不可达 → 按写血前生命值判断，确实致死时派发死亡流程，且不重复调用。
- 自检：综合 31 项通过；物品/效果专项 74 条 PASS；自动熔炼 13 通过 / 1 跳过。模型顶点逐点比对一致，24 张贴图无损重压少 11,442 字节。

---

## 4.18.3a（优化测试版）

> 详细报告：[OPTIMIZATION_4.18.3a_REPORT.md](OPTIMIZATION_4.18.3a_REPORT.md)

- 性能与内存优化批次；模型/贴图资源优化，几何与像素保持一致。
- 作为 4.18.3b / 4.18.4 的基线，不覆盖 4.18.2 正式版。

---

## 4.18.2（正式版）

- **阻止其它模组的「全属性」修饰符互叠**：新增 `OmniStackGuardMixin`，取消名字含 `all attribute` / `omni attribute` 的外来修饰符。
- 新增配置 `[enigmaticenhance.omni] omniBlockForeign`，默认 `true`。
- 本模组日志默认静默到 `FATAL`（`-Dhengx.loglevel=INFO` 可临时打开）。
- 自检 6/6 通过。

---

## 4.18.1（正式版）

- **伤害锁三重防线**：
  - `setHealth` 上调写入拒绝（线程外、延迟任务同样拦）；
  - 同步数据 `DATA_HEALTH_ID` 上调拒绝；
  - 40 tick 复查，血量被拉回就再次压下。
- 掉落物抢跑保护；执行之手描述简化。

---

## 4.17.0（正式版）

- **血战沙场之证锁血双模式**：`bloodbathLockMode = FIXED | PERCENT`（默认 `FIXED`），配合 `bloodbathLockPercent`。
- 执行之手：抗封印、金色名称。
- JEI 与「启示之证」获取途径；新增内容自检 7 项。

---

## 更早版本（摘要）

| 版本 | 要点 |
|---|---|
| 4.14.2 | 执行之手重做，移出未完成名单；后期 9 格配方 |
| 4.11.1 | 水银之蛇拦下绕过事件的「直调 setHealth + die」致死 |
| 4.11.0 | 水银之蛇次数与 buff 等级解耦，修复保护被魔法石英花 `DENY` 绕过 |
| 4.10.0 | 修复「七咒之戒 + 救赎之戒同戴」在现代化 UI 下的光照贴图渲染异常 |
| 4.9.0 | 书袋效果显示重构：新增 `BookEffects` 注册表（17 本书 / 30 条效果文本） |
| 4.8.4 | 万钧之护攻击伤害改为直接增伤，不再改攻击力面板 |
| 4.8.3 | 执行之手全额伤害重写；渔获瓶额外渔获改为正常掉落 |
| 4.8.2 | 地狱刃片唯一性改用扩展同一标记；修复关掉雷击仍会劈雷 |
| 4.8.1 | 渔获瓶可入古旧书袋；堆叠上限 16 → 1 |
| 4.7.0 | 修复启动崩溃、Curios 槽位被覆盖、护符 tag 整体失效；去硬依赖 |
| 4.6.3 | 客户端热路径审计与 Top3 优化，确认本模组不是掉帧主因 |
| 4.6.2 | 内存优化第二轮：常量 Component 缓存、Optional 去除、装箱改原始类型 |
| 4.6.1 | 修复客户端帧率下降：tooltip 注册表查找 22 次 → 1 次等 |
| 4.6.0 | 内存开支优化：修复两处无界集合泄漏，每 tick 分配优化 |
| 4.5.0 | 补回磁吸戒指范围与复苏之叶飞行开关（可配置） |
| 4.4.0 | 饰品增强拆分为独立模组 `enigmaticcurio` |

---

## 说明

- 每个正式版均在隔离 Forge 1.20.1 / 47.2.20 服务器上用最终交付 JAR 跑过自检，结果记录在对应版本的报告与 Release 说明中。
- 未在图形客户端做自动化回归，也未覆盖未安装的可选联动（Apotheosis、Ancient Reforging、wonderenchant 等）。
- 完整历史与产物下载见 GitHub Releases。
