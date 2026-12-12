# 修复报告：Enigmatic Enhance 4.18.5

## 交付

- 发布 JAR：`build/libs/enigmaticenhance-4.18.5.jar`（1,298,434 bytes；SHA-256：`7D5C8728071543E0EE3ECAB994A88B4CD80C193426F0E51ED035FEE47C5F893D`）
- 项目版本：`gradle.properties` 中 `mod_version=4.18.5`；Forge 的 `mods.toml` 由该值构建时展开。
- 依据：工作区 `enigmaticenhance-audit/FINAL-REVIEW.md`、`audit-evidence.zip` 和用户指定的 `enigmaticenhance-4.18.4-optimized.jar`。

## 修复内容

### 高优先级审计项

1. **捕鱼复制**：停用根据附近鱼漂复制鱼类实体的通用生成监听。额外渔获仅根据 `ItemFishedEvent` 的真实掉落列表创建，避免把玩家丢弃或其他来源的鱼复制出来。
2. **堡垒奖励事务**：普通容器和 Lootr 玩家专属容器都先保存槽位快照；所有奖励都能完整装入才提交。任何奖励有剩余时恢复原槽位并返回失败，避免部分写入、奖励余量丢失或失败时仍改变箱子。
3. **地狱之刃重复拾取**：改在拾取前事件取消重复拾取，不再删除地面实体；首枚仍可正常拾取并补写唯一性标记。
4. **Bloodbath 锁血注入**：Mixin 目标改为审计确认的 Minecraft 1.20.1 `LivingEntity#setHealth(float)` SRG 名 `m_21153_(F)V`，并设置 `require=1`，注入缺失会在启动时显性失败。
5. **元素法术跨玩家及伤害串用**：按玩家 UUID 保存法术、等级和施法 tick；伤害处理使用对应玩家记录。普通近战、箭矢等非魔法伤害不再因近期施法而缩放；公共客户端施法入口也会统一检查配置开关。
6. **水银之蛇次数复位**：外部重新授予效果时按效果等级重置剩余触发数；内部为现有层数补回显示效果时使用独立路径，不会误重置次数。
7. **穿墙状态隔离**：客户端预测状态保存本地玩家 UUID；逻辑客户端仅作用于该 UUID，逻辑服务端只读取服务端授权集合。关闭包、死亡、旁观模式及客户端玩家离开时清理状态，关闭包不再被旧的飞行自恢复标志重新覆盖。

### 中优先级审计项

- `ClearEntityPacket` 现在要求数值编辑器已启用、玩家仍有编辑器使用权限且当前编辑菜单目标与请求目标一致。
- Fate Correction 每 20 tick 检查规则状态；规则关闭时清理本模组名称空间下安装的属性修饰符。

## 构建与验证

- 使用项目 Gradle Wrapper 执行 `gradlew.bat build`，Forge 1.20.1 / 47.2.20 构建任务完成，包含 `compileJava`、`processResources`、`jar` 和 `reobfJar`。
- 工程未配置自动化测试源码（Gradle 显示 `test NO-SOURCE`）；本次未声称完成完整游戏内回归或多人端到端验证。
- Mixin 注解处理器对该工程中多个以 SRG 名书写、`remap=false` 的目标均输出无法从官方映射解析的方法警告，其中包括修正后的 `m_21153_(F)V`。审计证据文件 `enigmaticenhance-audit/LivingEntity-signatures.txt` 确认目标 SRG 签名存在；打包成功，但仍需在实际 Forge 客户端/服务端启动时确认 required 注入成功。

## 未解决与范围

- 可选的 `CursedXpScrollCapMixin` 对可选 Addons 仍有类字面量硬链接。原审计在缺少 Addons 的独立 Forge 服务端验证中只观察到目标类缺失警告，没有复现启动失败，因此此兼容性隐患未纳入已修复项。
- 性能建议、低优先级资源维护项及未覆盖的客户端画面、多人包时序、存档迁移和压力测试仍需单独验证。
- 输入的 4.18.4 JAR 是审计基线；修复通过工程源码重新构建并以 4.18.5 版本号输出。未覆盖或未复现的问题不视为已修复。
