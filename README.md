# 神秘遗物增强 (Enigmatic Enhance)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-green.svg)](https://www.minecraft.net/)
[![Forge](https://img.shields.io/badge/Forge-47.2.20%2B-orange.svg)](https://files.minecraftforge.net/)
[![Version](https://img.shields.io/badge/Version-4.18.8-blue.svg)](#)
[![CurseForge](https://img.shields.io/badge/CurseForge-Enigmatic%20Enhance-f16436.svg)](https://www.curseforge.com/minecraft/mc-mods/enigmatic-enhance)

对 **神秘遗物（Enigmatic Legacy）** 与 **神秘遗物扩展（Enigmatic Addons）** 的改动与扩展，
并新增一批饰品与工具。

> 适用于 Minecraft **1.20.1** + Forge **47.2.20+**

---

## 目录

- [对神秘遗物的改动](#对神秘遗物的改动)
- [新增的内容](#新增的内容)
- [配套机制](#配套机制)
- [依赖](#依赖)
- [安装](#安装)
- [分扩展](#分扩展)
- [配置](#配置)
- [从源码构建](#从源码构建)
- [已知问题](#已知问题)
- [开源协议](#开源协议)

---

## 对神秘遗物的改动

### 饰品效果

| 内容 | 改动 |
|---|---|
| **万钧之护卷轴** | 横扫改为雷霆一击；伤害改为直接增伤（全伤害类型）；雷击可逐件开关 |
| **复苏之叶术石** | 修正飞行开关的生效范围，不再影响其它飞行来源 |
| **血战沙场之证** | 实际生命值压制（伤害正常扣血、治疗可恢复到配置上限）；支持固定值和最大生命百分比模式 |
| **救赎之戒** | 去除惩罚条、不再破碎，可与七咒之戒同时佩戴 |
| **恩惠之典 · 第四诅咒** | 修正与倒转之启 / 无止之言 / 恩惠之典的组合逻辑 |
| **古旧书袋** | 新增 HUD 同步与工具提示，袋内效果直接可见 |
| **磁吸戒指** | 吸取距离可配置 |
| **术石** | 掉落权重可配置 |
| **无知诅咒卷轴** | 添加上限，防止经验溢出 |
| **无止暴食之证** | 饥饿值/饱和度锁定可配置（默认 0 / 20），独立配置文件 `config/enigmaticenhance-gluttony.toml`，自动回血也可调 |
| **星云之眼** | 可关闭闪避；物品栏里 Ctrl+左键 切换，主配置可开关此功能及是否允许游戏内切换 |

### 附魔与锻造

- **执行之手**：限 1 级，无附魔限制；造成伤害时转为真实伤害，绕过事件层限伤、免伤与无敌帧；被拦截时自动退回普通伤害。**无获取途径**，仅创造模式附魔书可取得
- **锻造者宝石**：支持多词条附魔书，可将同等级附魔升到上限
- **附魔师珍珠**：神化附魔台 Eterna ≥ 15 时可灌注

为下列 Boss 的「死亡保护 / 死亡动画免疫」做了破防：

| 模组 | Boss |
|---|---|
| 诡厄巫法 | 使徒 / 灾厄宰相 |
| 诡厄巫法：觉醒 | 无名者 / 蘑菇巨兽 |
| 传奇怪物 | 堕落圣骑 / 浮云傀儡 / 湮灭构筑体 |

### 战利品与获取

- **地狱刃片**：保底掉落 —— 战利品表含该物品且玩家没有时必得一份
- **术石类**：掉落权重可配置
- **大地之心**：掉落处理与重投逻辑调整，支持 Lootr 玩家专属库存
- **堡垒遗迹宝箱**：新增投递逻辑

### 界面与显示

- **饰品栏槽位**：自动注册所需栏位
- **物品提示**：多件饰品的提示文本与状态显示重做
- **信标增强**：把神秘遗物 / 扩展 / 本模组的效果接入信标可选列表

| 信标等级 | 可选效果 |
|---|---|
| 1 级 | 不止饥饿、不止血欲 |
| 2 级 | 炽烈之力、熔融之心、瞬时气息 |
| 3 级 | 灵液腐蚀、冻结之心、镜碎、血色之灾 |
| 4 级 | 根源之祸、**纯化抗性**（恒定 I 级） |

> 已排除：水银之蛇、永暗之寂（过强）

---

## 新增的内容

本模组另注册了一批饰品与工具，主要包括：

- **护符与胸饰**：大地护符（灌注药水 / 收纳元素 / 穿墙与飞行）、恶魔契约、恶魔血杯、恶魔的手骨、神射手护符、旅行家帽子
- **战斗饰品**：战争之旗、生命刻度
- **瓶子系列**：大地之瓶、渔获瓶、瓶装历史迷雾、瓶装灵界之光、瓶装冥河之水、瓶装战争迷雾、瓶装太阳、瓶装不定之雾、瓶装镜中之影、瓶装意识之海
- **实用组件**：数值编辑器、假账生成器、贪食之书、睡前读物、纯净符文

### 几个值得单独说明的

**大地护符**

- 支持灌注任意带效果的物品（原版药水 / 神秘遗物 AdvancedPotion / 铁魔法精灵药）
- **生命提升改为常驻属性加成**：不再反复重刷 buff，避免 `max_health` 反复重算导致的满血抖动与掉血
- 卸下护符时加成自动清零
- 灌注读取依次兼容：`PotionUtils`（原版）→ `PotionHelper`（本体）→ `PotionAddonHelper`（扩展）→ `SimpleElixir#getMobEffect`（铁魔法）

**渔获瓶**

- 按倍数放大多倍渔获；幸运加成是**真实属性**而非局部变量
- 可放入古旧书袋，堆叠上限 1

**瓶装意识之海**

- 手持时敌对生物不会注意你，也不会把你设为目标；已锁定的仇恨会被持续清除
- 只影响「注意 / 仇恨」，不影响伤害
- **获取**：手持「大地之瓶」睡觉，醒来后获得（消耗 1 个大地之瓶）

**瓶装冥河之水**

- **获取**：大地之瓶 + 不死图腾，无序合成
- 持有期间每天可免疫一次致死伤害，跨天自动恢复

**龙首穿墙**

- 佩戴「龙首」护符并创造飞行时可穿墙
- **默认关闭**，需在「控制 → 按键绑定」里绑定 `key.enigmaticenhance.noclip_toggle`
- 只有「创造模式飞行」或「龙首授予的飞行」生效，其它模组的飞行不会穿墙

**复苏之叶术石**

- Curios `charm` 槽常驻饰品
- `Ctrl + 左键` 切换「龙首是否授予创造飞行」
- tooltip 实时显示当前状态（绿色 = 开 / 红色 = 关）

**水银之蛇（回满血 + 次数盾）**

- 生命降到 **50%** 时回满血并获得次数盾，每层盾抵挡一次任意伤害并给 10 tick 无敌
- **次数与 buff 等级已解耦**：触发不再降低 buff 等级，次数记在 `mercury_triggers_left`
  （键不存在时按「buff 等级」初始化），次数用尽只移除效果、**已获得的层数仍然可用**
- **不依赖 buff 存在**：层数 > 0 就受保护；buff 被外部移除（例如石英花对同一效果的 `DENY`）时
  会自动补回并同步客户端 HUD
- 每次抵消都会打日志（「剩余 N 层」），不再只打第一次

**执行之手**

- 造成伤害时转为 `enigmaticenhance:execution` 真实伤害，绕过事件层的限伤、免伤与无敌帧；
  被拦截时自动退回普通伤害
- **不再针对任何特定生物**：强度完全来自 execution 的 bypass 标签 + 事件层「记账 → 还原被削减数值 →
  驳回取消」的通用链路，对所有目标一致生效（各 Boss 的死亡动画免疫不再单独打补丁）

**全属性（`enigmaticenhance:omni`）**

- 数值即全局加成（`0.2` = 所有属性 +20%），作为 `MULTIPLY_TOTAL` 独立乘区挂到每个属性上
- **兼容三种修饰符操作**：`ADDITION`（+0.2）、`MULTIPLY_BASE`（+12%）、`MULTIPLY_TOTAL`（+12%）
  都会正确折算成本次加成（内部以 1.0 为基数展平），因此**魔法石英花提供的百分比全属性终于生效**
- 神化 / L2 等第三方属性面板读到的也是折算后的值

---

## 配套机制

- **数据自检**：启动时检查物品标签与配方冲突，冲突会明确列在日志里，不再静默丢内容
- **配置项**：上述改动均提供单独开关与数值调整
- **日志**：正常游玩仅输出一条启动信息（`debugLog` 打开后才输出诊断细节）
- **战斗无敌帧**：受伤后短时间免疫，可配置时长与白名单
- **宿命的修正**：距离类属性（reach / range / distance / interaction）不参与削减

---

## 依赖

| 模组 | 版本 | 说明 |
|---|---|---|
| Minecraft | 1.20.1 | |
| Forge | 47.2.20+ | |
| 神秘遗物 (Enigmatic Legacy) | 2.30.1+ | **必需** |
| Curios | 5.14.1+ | **必需** |
| 神秘遗物扩展 (Enigmatic Addons) | 1.2.5+ | 可选，提供部分效果与联动 |
| 铁魔法 (Iron's Spellbooks) | 3.x | 可选，药水灌注兼容 |
| 神化 (Apotheosis) | 7.4.8+ | 可选，附魔师珍珠灌注 |
| Lootr | 0.7.x | 可选，战利品箱刷新兼容 |
| JEI | 15.x | 可选，信息页 |

> 所有可选模组缺失时，对应功能自动跳过，**不会影响启动**。

---

## 安装

1. 安装对应版本的 Forge；
2. 把 `[神秘遗物增强] enigmaticenhance-<版本>.jar` 放进 `mods/` 目录；
3. 确保**神秘遗物本体**与 **Curios** 也已安装；
4. 启动游戏。

**客户端与服务端都需安装。**

---

## 分扩展

Boss 增强与宿命的试炼已拆分为独立模组，均**强制依赖**本模组（`>= 2.0.0`）：

| 扩展 | 内容 |
|---|---|
| `enhanceboss` | 监守者 / 凋零 / 末影龙强化 |
| `enhancetrial` | 宿命的试炼（含「宿命选项」界面） |

主模组内**不再包含**这两个模块的代码与界面。

---

## 配置

配置文件：

- 主配置：`config/enigmaticenhance-common.toml`
- 暴食之证：`config/enigmaticenhance-gluttony.toml`

暴食之证示例（可单独调整锁定饱食度/饱和度）：

```toml
[enigmaticenhance.gluttony]
  enabled = true
  lockedFoodLevel = 0
  lockedSaturation = 20.0
  healIntervalTicks = 10
  healAmount = 1.0
```

星云之眼闪避开关（主配置）：

```toml
[enigmaticenhance.eyeOfNebula]
  enabled = true       # 是否允许本模组关闭闪避
  allowToggle = true   # 是否允许在游戏内 Ctrl+左键 切换
```

主配置示例：

```toml
[enigmaticenhance.combatInvuln]
  combatInvulnEnabled = true
  combatInvulnTicks = 12
  combatInvulnOutput = 1
  combatInvulnWhitelist = [ "tacz:bullet", "terra_entity:summon" ]

[enigmaticenhance.lootGuarantee]
  hellBladeGuaranteed = true
  pearlInfusionEnabled = true

[enigmaticenhance.bloodbath]
  bloodbathLockEnabled = true
  bloodbathAllowToggle = true
  bloodbathLockMode = "FIXED" # 也可以写 "PERCENT"
  bloodbathLockValue = 1.0
  bloodbathLockPercent = 1.0
```

---

## 从源码构建

```powershell
# 需要 JDK 21
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-21.0.8.9-hotspot"
./gradlew --offline build
```

产物：`build/libs/enigmaticenhance-<版本>.jar`

> ⚠️ **重要**：本仓库**不包含** `libs/` 目录（约 198 MB 的第三方依赖 jar，受各自版权保护）。
>
> 编译前请自备以下 jar 放入 `libs/`：
>
> ```
> Enigmaticlegacy-2.30.1-1.jar
> enigmaticaddons-1.2.6.jar
> curios-forge-5.14.1+1.20.1.jar
> Apotheosis-1.20.1-7.4.8.jar
> Placebo-1.20.1-8.6.3.jar
> jei-1.20.1-forge-15.20.0.129.jar
> tacz-1.20.1-1.1.8-hotfix.jar
> ancientreforging-1.3.jar
> caelus-forge-3.2.0+1.20.1.jar
>
> # 破防 Mixin 需要（可选，缺失时相关功能静默失效）
> goety.jar              # 诡厄巫法本体
> goetyawaken.jar        # 诡厄巫法：觉醒
> legendarymonsters.jar  # 传奇怪物
> ```

---

## 更新记录

完整逐版记录见 [CHANGELOG.md](CHANGELOG.md)，各版本产物与自检结论见 [Releases](https://github.com/hengxinlai7-netizen/enigmatic-enhance/releases)。

### 4.18.8

**血战：移除假血池，改为实际生命值压制**

* 移除 `bloodbath_fake` / `bloodbath_pending_death` 假血池、伤害转存和本模组伪造死亡流程。
* 伤害按原版与其它模组的正常结算链处理；生命值降到零时走原版死亡流程。
* 治疗仍然有效，但实际生命值不会超过固定值或最大生命百分比计算出的上限；直接 `setHealth` 写入也使用同一上限。
* 在登录和重生时清除旧假血标签，保留物品逐件开关。摘下、关闭或调高阈值都不会自动补血。
* `bloodbathLockMode = FIXED | PERCENT`、`bloodbathLockValue` 和 `bloodbathLockPercent` 在 tick、治疗和写血注入路径统一生效。

### 4.18.7

**血战：最终伤害扣假血 + 死亡可被取消 + 战斗无敌帧默认关闭**

* 假血扣减改到 `LivingDamageEvent` LOWEST，用护甲/免伤/盾牌/无敌帧处理后的最终伤害；已取消事件不扣假血。
* 假血 ≤ 0 时标记待死并由 tick 触发 `die()`（失败下一 tick 重试），不再立即重置假血；自身触发死亡通过线程内旁路绕过锁血 Mixin。
* 新增 `LivingDeathEvent` LOWEST 处理：死亡被取消时清待死标记、重置假血并按需恢复锁值；正常死亡则清待死标记并重置假血。
* 真生命 ≤ 0 时不再回写假血；治疗拦截与 `setHealth` Mixin 对已死亡玩家直接放行。
* `combatInvulnEnabled` 默认值 `true` → `false`；已有配置文件中的值保持不变。

### 4.18.6

**审计整改 + 启示之证注册目录**

* **日志隔离**：只创建/修改 `enigmaticenhance` 专属 Log4j logger，不再可能把根 logger 压到 `FATAL`。
* **必要事件注册失败显性化**：注册异常直接中止初始化并保留堆栈，不再吞错后静默缺功能。
* **书袋 HUD 降频**：每名玩家每 10 tick 扫描一次，签名变化才发包，显示延迟最多约半秒。
* **全属性注册表快照**：属性注册表只枚举一次，后续复用不可变快照。
* **自检与发布包隔离**：自检入口移入 `SelfTestBootstrap`，发布 JAR 排除 `*SelfTest*`、`test` 包与 `QuietProbe`。
* **「启示之证」注册目录**：新增双语 40 页目录，覆盖 23 件物品、7 种附魔、5 种效果、3 种药水与 `enigmaticenhance:omni`，每项含注册 ID 与功能说明。

### 4.18.5

**审计修复**

* 捕鱼复制：停用按鱼漂复制实体的通用监听，额外渔获只按 `ItemFishedEvent` 的真实掉落生成。
* 堡垒奖励事务化：先快照槽位，全部装得下才提交，否则恢复原状并失败。
* 地狱之刃：改为拾取前取消重复拾取，不再删除地面实体。
* Bloodbath 锁血注入：目标改为 `m_21153_(F)V` 并设 `require=1`，缺失时启动即失败。
* 元素法术按玩家 UUID 隔离，近战/箭矢不再因近期施法被缩放。
* 水银之蛇：外部重授效果按等级重置次数，内部补显示效果不误重置。
* 穿墙状态按本地玩家 UUID 隔离，关闭包/死亡/旁观/离开时清理。
* `ClearEntityPacket` 增加权限与目标一致性校验；Fate Correction 每 20 tick 复查规则。

### 4.18.4

**睡前读物修复 + 全属性清理 + 性能优化**

* 睡前读物不再出现 Patchouli 自动生成的无配方同名条目（`dont_generate_book` + `custom_book_item`）。
* 关闭全属性总开关或 `attachToPlayers` 时清理已挂修饰符；新增 `attributeBlacklist` 单属性排除。
* 多人全属性同步改按每玩家 `tickCount` 门控。
* 自动熔炼产物判定改查表；书袋 HUD 复用已枚举栈；黑名单配置复用不可变快照。
* 移除执行之手的 `setHealth` / 同步数据 / 事件跳过三个 Mixin，改为下一 tick 兜底纠正。

### 4.18.2

* 新增 `OmniStackGuardMixin`：取消其它模组名字含 `all attribute` / `omni attribute` 的修饰符；配置 `omniBlockForeign` 默认开启。
* 本模组日志默认静默到 `FATAL`（`-Dhengx.loglevel=INFO` 可临时打开）。

### 4.18.1

* 伤害锁三重防线：`setHealth` 上调拒绝、同步数据上调拒绝、40 tick 复查再压。
* 掉落物抢跑保护。

### 4.17.0

* 血战沙场之证锁血双模式：`bloodbathLockMode = FIXED | PERCENT`。
* 执行之手抗封印、金色名称；JEI 与「启示之证」获取途径。

### 4.14.2

* 执行之手重做，移出未完成名单；后期 9 格配方。

### 4.11.1

* 水银之蛇拦下绕过伤害事件的「直调 `setHealth(<=0)` + `die()`」，每次拦截消耗 1 层。

### 4.11.0

**水银之蛇：次数与 buff 等级解耦**

* 触发时不再降低 buff 等级、不再 `forceRemove` 后按等级写回 —— 旧写法在等级降到 -1 时会把效果摘掉，
  而石英花对同一效果设了 `MobEffectEvent.Applicable → DENY`，导致 buff 再也装不回来、保护整条失效。
* 次数改记在 `mercury_triggers_left`（首次按 `amplifier + 1` 初始化），用尽只移除效果、层数保留可用。
* 保护判定改为 `charges > 0`；buff 丢失时每 tick 自动补回并同步。

**执行之手：去掉 7 个逐 Boss 特判**

* 删除 Goety / Legendary 七个 mixin 及配置条目，强度统一由 bypass 标签 + 事件记账链路承担。

**全属性：兼容三种修饰符操作**

* `omni` 基础值为 0，`MULTIPLY_BASE` 系数结果恒为 0 —— 石英花的「+12% 全属性」从未生效。
* 新增 `OmniAttribute.effectiveBonus(...)` 展平 `ADDITION / MULTIPLY_BASE / MULTIPLY_TOTAL`，
  `OmniAttributeApplier` 与 `AttributeInstance#getValue` 都改用它，面板同步可见。

### 4.9.0

**书袋效果显示重构 / 无知诅咒卷轴吸满即停**

* 新增 `BookEffects` 注册表，遍历书袋全部槽位；未收录书显示「仅可存放，无加成」。
* 属性名本地化、乘法转百分比、排序去重、超 12 条折叠。
* `CursedXpScrollCapMixin`：每 tick 份额夹到「距上限还剩多少」，等级不再被清到 0；配套 35 条离线自检通过。

## 已知问题

- 信标「无视距离」尚未生效
- 信标里的「暴食」效果施加后没有实际作用
- Boss 击杀后的掉落偶有缺失

---

## 开源协议

本项目采用 **MIT License** 开源。

### 你可以

- ✅ 自由使用、复制、修改、合并、发布、再授权、销售
- ✅ 用于整合包分发
- ✅ 在此基础上开发闭源的附属模组

### 你需要

- 📄 在所有副本或重要部分中**保留原始版权声明与本许可声明**

### 你不需要

- ❌ 公开你的修改
- ❌ 标注作者（虽然欢迎）
- ❌ 承担任何担保责任

### 免责

本软件按「原样」提供，不附带任何明示或暗示的担保。作者不对使用本软件造成的任何损失负责。

完整条款见 [LICENSE](LICENSE)。

### 关于第三方内容

本仓库**不包含**任何第三方模组的 jar 文件。`libs/` 目录下的依赖均为各自作者的作品，
受其自身许可保护，请自行前往对应发布页获取。

Minecraft 是 Mojang Studios 的商标，本项目与 Mojang 无关，也未获其背书。

---

## 致谢

- [神秘遗物 Enigmatic Legacy](https://www.curseforge.com/minecraft/mc-mods/enigmatic-legacy) —— 本模组的基础
- 神秘遗物扩展、Curios、神化、铁魔法等模组的作者
- 所有反馈问题与参与测试的玩家

### 与「七咒之戒 + 救赎之戒」同戴相关的修复

原版扩展在这两枚戒指同时佩戴时会进入「惩罚态」，其中一条副作用是**每帧覆盖原版光照贴图(lightmap)**。
在装有现代化 UI（ModernUI）的环境里，这会让字体图集与实体/方块纹理无法正常采样，
表现为**界面文字全部消失、方块与实体纹理变黑**。

本模组在允许两戒同戴时，一并将 `SuperAddonHandler#isPunishedOne` 的判定抑制为 `false`，
使上述副作用整条链路不再触发（惩罚执行本身本来就是被本模组拦截的）。
可用配置 `compat.suppressAddonPunishedState = false` 关闭该行为，回到扩展原判定。

### 水银之蛇：拦截「直调致死」（4.11.1）

- **拦截直调致死**：有些模组（例如涟漪之篇的 `CovenantCombat`）会绕过伤害事件直接
  `setHealth(<=0)` + `die()`。层数 > 0 时这两条路径都会被拦下并回满血，每次拦截消耗 1 层。
  配置项 `ring.mercuryGuardDirectDeath`。

**水银之蛇：拦下「直调致死」**
* 新增 `MercuryDirectDeathGuardMixin` / `MercuryHealthWriteGuardMixin`：
  层数 > 0 时取消 `ServerPlayer#die`、并把 `setHealth(<=0)` 改写回满血（`ALLOW_WRITE` 旁路防递归）。
* 起因：涟漪之篇的 `CovenantCombat.around` 在 `LivingHurtEvent` 之外直接 `setHealth` + `die()`，
  导致水银之蛇 / 防洪之闸 / 灵魂方舟等所有事件层保护同时失效（死亡→复活每秒循环）。
* 每次拦截消耗 1 层；层数耗尽后照常放行。配置 `ring.mercuryGuardDirectDeath`（默认 true）。
