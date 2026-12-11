# 4.18.4 全属性实现审查与属性黑名单

## 审查发现

1. **关闭全属性总开关会留下旧加成。** 玩家 tick 处理器在检测到总开关关闭后直接返回，之前挂到属性上的瞬时修饰符没有清理，直到玩家对象重建才消失。现在关闭总开关时会在下一次同步中移除全属性修饰符。
2. **`attachToPlayers` 原本没有接入效果逻辑。** 配置虽存在，实际加成代码没有读取它。现在关闭该选项也会移除玩家已有的全属性修饰符。
3. **缺少单属性排除配置。** 已在 `[enigmaticenhance.omni]` 新增 `attributeBlacklist`，以 Forge 属性注册名匹配，并在同步时移除被排除属性上的全属性修饰符。

## 配置方式

运行时配置文件：`config/enigmaticenhance-common.toml`。在 `[enigmaticenhance.omni]` 中填写，例如：

```toml
attributeBlacklist = ["minecraft:generic.max_health"]
```

列表为空时不排除属性。使用属性注册名；修改后在线玩家会在最多约 10 tick 内更新。JAR 内的默认配置已带有 `attributeBlacklist = []`。

## 构建与交付检查

- Gradle `build --offline` 成功；Java 编译和 Forge `reobfJar` 均完成。构建输出包含 Mixin 注解处理器的目标映射警告，但没有阻止构建。
- 修改后的 JAR 由原始 4.18.4 JAR 制作，仅替换全属性配置/应用类及默认配置条目；原始文件未覆盖。
- 完整 ZIP CRC 检查通过；manifest 版本仍为 4.18.4；JAR 内默认黑名单配置存在。
- 该次构建没有启动独立 Forge 游戏服执行新的运行时回归。工作区的 4.18.4 发布说明记录了此前版本的服务器自检结果；那些结果不等于本次修改后的服务器验证。

## 已知限制

配置源码仍注明“执行之手”启用后可能影响部分 Boss 的死亡流程，因此该功能默认关闭。本次修改未覆盖它的 Boss 专项回归。
