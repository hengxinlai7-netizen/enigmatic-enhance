from pathlib import Path
p=Path(__file__).resolve().parents[1]/'src/main/java/com/hengx/enigmaticenhance/ExecutionDamage.java'
s=p.read_text(encoding='utf-8')
start=s.index('/**')
end=s.index('public final class ExecutionDamage')
s=s[:start]+'''/**
 * 执行之手伤害结算：保留原始伤害源、差额结算与斩杀。
 * 所有 hurt 调用均正常派发 Forge 事件，不再通过 Mixin 跳过事件。
 */
'''+s[end:]
start=s.index('    /**\n     * "这一脚跳过事件派发"')
end=s.index('    /** 正在执行',start)
s=s[:start]+s[end:]
s=s.replace('    /** 当前线程是否处在"补发"阶段(给 {@code ExecutionBypassMixin} 读)。 */','    /** 当前线程是否正在结算执行之手伤害。 */')
start=s.index('    /**\n     * 补发:置位')
end=s.index('    private static volatile',start)
s=s[:start]+'    /** 斩杀失败时通过正常 hurt 流程补击，保留其他模组事件。 */\n'+s[end:]
s=s.replace('        FORCED.set(Boolean.TRUE);\n','')
s=s.replace('        finally {\n            FORCED.set(Boolean.FALSE);\n        }\n','')
p.write_text(s,encoding='utf-8')
