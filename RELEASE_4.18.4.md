# 神秘遗物增强 4.18.4 正式版说明

本版在 4.18.3b 的代码、模型资源和物品/效果修复基础上，修复额外无配方“睡前读物”，并按用户授权升为正式版 **4.18.4**。

## 睡前读物修复

额外条目来自 Patchouli 的书籍自动生成功能，不是 Java 注册表多注册了一个 `BedtimeReadingItem`。旧书籍定义指定了 `creative_tab`，Patchouli 会生成 `patchouli:guide_book` 变种；它和本模组已有的可合成物品同名，但没有该变种的合成配方。

现书籍定义使用：

```json
"dont_generate_book": true,
"custom_book_item": "enigmaticenhance:bedtime_reading"
```

同时移除 Patchouli 的额外创造栏声明。已有物品 ID、配方和右键打开书籍的调用保留，未删除注册 ID。配方仍为 **普通书 + 神秘遗物扩展的纯净之心，无序合成 1 本睡前读物**；该配方原有的扩展依赖条件保留。

## 正式 JAR 自检

在独立 Forge 1.20.1 / 47.2.20 测试服务器中，加载最终 `4.18.4` JAR：

- 综合优化自检：**32 项通过，0 项失败**，含睡前读物完整回归。
- 物品/效果专项：**74 条 PASS**，覆盖之前的药水变种、护符生命加成、配置快照、效果生命周期和致死处理修复。
- 睡前读物 T27a–T27g：**全部通过，无跳过**。
  - 注册 ID、模型、贴图、双语 tooltip 与配方完整。
  - 真实合成匹配：书 + 纯净之心 → `enigmaticenhance:bedtime_reading ×1`。
  - 主手、副手和古旧书袋中的生效条件正确；关闭配置时回到原逻辑。
  - 七咒睡眠的实际 Mixin 注入验证通过：无书时 `95→90`，有书时保持 `95`，关闭配置恢复 `95→90`。
  - Patchouli 运行时：`noGeneratedBook=true`，`noExtraTab=true`，实际书本为 `enigmaticenhance:bedtime_reading`，Java 注册数量 **1**，本模组创造栏数量 **1**。
- 自动熔炼回归：**13 项通过、0 项失败、1 项跳过**；T3 因测试服未安装 wonderenchant 跳过。
- `JarInputStream` 全量读取通过；manifest、mods.toml、文件名与本说明版本均为 **4.18.4**。
- 默认 `debugLog=false`、`logStartupLine=false`。新增自检仅在显式 `-Denigmaticenhance.selftest=optimization` 时运行。

服务端自检验证了 Patchouli 运行时物品映射与书籍注册，未通过图形客户端自动点击书籍 GUI。测试环境未安装 wonderenchant 等部分可选联动。

## 产物

- 文件：`enigmaticenhance-4.18.4.jar`
- SHA-256：`30BCE3316FE20C1D05002789159616F45D6FCEE4304E9B5FF7B1FAEEC88C483D`

原始下载包、4.18.3a/4.18.3b 测试包和现有游戏实例均未替换。更新时客户端与服务端统一使用 4.18.4，并移出旧版本 JAR，避免同一模组多版本同时加载。
