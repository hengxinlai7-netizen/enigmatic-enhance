from pathlib import Path
from zipfile import ZipFile
from hashlib import sha256
from collections import Counter
import sys

original = Path(sys.argv[1])
final = Path(sys.argv[2])
out = Path(sys.argv[3])


def inspect(path: Path):
    data = path.read_bytes()
    result = {
        'path': str(path.resolve()),
        'size': len(data),
        'sha256': sha256(data).hexdigest().upper(),
    }
    with ZipFile(path) as z:
        names = z.namelist()
        result['entries'] = len(names)
        result['files'] = sum(not i.is_dir() for i in z.infolist())
        result['duplicates'] = [n for n, c in Counter(names).items() if c > 1]
        result['traversal'] = [n for n in names if n.startswith('/') or '..' in Path(n).parts]
        result['bad_crc'] = z.testzip()
        result['class_count'] = 0
        majors = Counter()
        byte_hits = Counter()
        suspicious = Counter()
        forbidden = [
            b'java/net/', b'java.net.', b'ProcessBuilder', b'Runtime.exec', b'Runtime.getRuntime',
            b'System.load', b'URLClassLoader', b'javax/naming', b'java/lang/Process', b'java/nio/file/Files',
            b'FileOutputStream', b'FileWriter', b'Class.forName', b'setAccessible',
        ]
        for info in z.infolist():
            if info.is_dir():
                continue
            payload = z.read(info)
            if info.filename.endswith('.class'):
                result['class_count'] += 1
                if payload[:4] == b'\xca\xfe\xba\xbe':
                    majors[int.from_bytes(payload[6:8], 'big')] += 1
            for token in forbidden:
                if token in payload:
                    suspicious[token.decode('latin1')] += 1
            if info.filename in {
                'com/hengx/enigmaticenhance/BloodbathHandler.class',
                'com/hengx/enigmaticenhance/mixin/BloodbathHealthLockMixin.class',
                'com/hengx/enigmaticenhance/ItemTooltips.class',
                'defaultconfigs/enigmaticenhance-common.toml',
            }:
                for token in [b'LivingDamageEvent', b'LivingHealEvent', b'LivingDeathEvent',
                              b'bloodbath_fake', b'bloodbath_pending_death', b'bloodbathLockMode',
                              b'bloodbathLockPercent', b'm_21153_']:
                    if token in payload:
                        byte_hits[token.decode('latin1')] += 1
        result['class_majors'] = dict(sorted(majors.items()))
        result['suspicious_api_file_counts'] = dict(sorted(suspicious.items()))
        result['bloodbath_byte_hits'] = dict(sorted(byte_hits.items()))
        result['has_selftest_classes'] = any('SelfTest' in n or '/test/' in n for n in names)
        result['default_config'] = z.read('defaultconfigs/enigmaticenhance-common.toml').decode('utf-8', errors='replace')
        result['manifest'] = z.read('META-INF/MANIFEST.MF').decode('utf-8', errors='replace')
        result['mods_toml'] = z.read('META-INF/mods.toml').decode('utf-8', errors='replace')
        result['signed_entries'] = [n for n in names if n.upper().startswith('META-INF/') and (n.upper().endswith('.SF') or n.upper().endswith('.RSA') or n.upper().endswith('.DSA'))]
    return result

orig = inspect(original)
new = inspect(final)


def has(text, needle):
    return needle in text

new_cfg = new['default_config']
report = f'''# enigmaticenhance 4.18.8 模组审计与血战沙场补丁报告

## 审计范围

- 原始输入：`{orig['path']}`
- 原始 SHA-256：`{orig['sha256']}`
- 修改产物：`{new['path']}`
- 修改产物 SHA-256：`{new['sha256']}`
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
| 文件大小 | {orig['size']:,} bytes | {new['size']:,} bytes |
| ZIP 条目 | {orig['entries']} | {new['entries']} |
| 普通文件 | {orig['files']} | {new['files']} |
| `.class` 文件 | {orig['class_count']} | {new['class_count']} |
| CRC 错误 | {orig['bad_crc'] or '无'} | {new['bad_crc'] or '无'} |
| 重复路径 | {len(orig['duplicates'])} | {len(new['duplicates'])} |
| 路径穿越项 | {len(orig['traversal'])} | {len(new['traversal'])} |
| JAR 签名文件 | {len(orig['signed_entries'])} | {len(new['signed_entries'])} |
| 自检/测试类 | {'有' if orig['has_selftest_classes'] else '无'} | {'有' if new['has_selftest_classes'] else '无'} |

修改包构建命令 `gradlew.bat --offline build --no-daemon --console=plain` 已成功完成，包含 `compileJava`、`processResources`、`jar`、`reobfJar` 和 `build`。Gradle 工程的 `test` 任务为 `NO-SOURCE`。

最终 JAR 的类文件版本统计：`{new['class_majors']}`；61 对应 Java 17。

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
'''
out.write_text(report, encoding='utf-8')
print(out)
print('ORIGINAL', orig['sha256'], orig['size'])
print('FINAL', new['sha256'], new['size'])
print('FINAL_BLOODBATH_HITS', new['bloodbath_byte_hits'])
print('FINAL_SIGNED', new['signed_entries'])
print('FINAL_SELFTEST_CLASSES', new['has_selftest_classes'])
print('FINAL_CLASS_MAJORS', new['class_majors'])
