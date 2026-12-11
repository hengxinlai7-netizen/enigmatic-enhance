package com.hengx.enigmaticenhance;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;

/**
 * 执行之手伤害结算：保留原始伤害源、差额结算与斩杀。
 * 所有 hurt 调用均正常派发 Forge 事件，不再通过 Mixin 跳过事件。
 */
public final class ExecutionDamage {

    /** 执行之手专属伤害类型 id。 */
    public static final ResourceKey<DamageType> EXECUTION =
        ResourceKey.create(Registries.DAMAGE_TYPE,
            new ResourceLocation(EnigmaticEnhance.MODID, "execution"));

    /** 正在执行"执行之手结算"的线程标记: 防止同一脚在事件里被自己再次接管。 */
    private static final ThreadLocal<Boolean> APPLYING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private ExecutionDamage() {
    }

    /** 这个伤害源是不是执行之手。 */
    public static boolean isExecution(DamageSource source) {
        if (source == null) {
            return false;
        }
        try {
            return source.is(EXECUTION);
        }
        catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    /** 当前线程是否正在结算执行之手伤害。 */
    public static boolean applying() {
        return Boolean.TRUE.equals(APPLYING.get());
    }

    /**
     * 造一个执行之手伤害源。
     *
     * @return {@code null} 表示服务器上根本没有 {@code enigmaticenhance:execution} 这个类型
     *         (数据包被删/写坏),调用方必须退回普通伤害,绝不能吞掉这一击
     */
    public static DamageSource source(LivingEntity attacker) {
        if (attacker == null || attacker.level() == null) {
            return null;
        }
        try {
            return new DamageSource(attacker.level().registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(EXECUTION), attacker);
        }
        catch (RuntimeException | LinkageError e) {
            if (DebugLog.oncePending()) {
                DebugLog.once("exec:nodatapack",
                    "[执行之手] 缺少 damage_type {}:{},本次退回普通伤害", EXECUTION.location(), e);
            }
            return null;
        }
    }

    /**
     * 打出一脚执行之手伤害。
     *
     * @return 记账(含最终掉血量与削减/取消次数);<b>null = 没能接管</b>,调用方必须让普通伤害照常生效
     */
    public static ExecutionGuard.Hit apply(LivingEntity target, LivingEntity attacker, float amount,
                                           DamageSource fallback) {
        if (target == null || amount <= 0.0F || !target.isAlive() || target.level().isClientSide) {
            return null;
        }
        // 4.12.0: 不再更换伤害类型 —— 保留原始 DamageSource,
        // 只把被削减的差额补回来, 表现为"真实伤害"的效果。
        DamageSource src = fallback;
        if (src == null) {
            return null;
        }
        ExecutionGuard.Hit hit = ExecutionGuard.remember(target, amount);
        hit.absorptionBefore(target.getAbsorptionAmount());
        float healthBefore = target.getHealth();

        APPLYING.set(Boolean.TRUE);
        // 4.12.0 隐藏机制: 这一脚足以致死 -> 直接斩杀, 不进入普通结算
        if (RingConfig.handOfExecutionExecute() && amount >= healthBefore + target.getAbsorptionAmount()) {
            boolean killed = executeKill(target, src);
            hit.noteDealt(healthBefore - target.getHealth());
            ExecutionGuard.forget(target);
            if (DebugLog.debugEnabled()) {
                DebugLog.info("[执行之手] 斩杀: 目标={} 伤害={} 血量={} 成功={}",
                    target.getName().getString(), amount, healthBefore, killed);
            }
            APPLYING.set(Boolean.FALSE);
            return hit;
        }
        try {
            target.invulnerableTime = 0;
            float absorbBefore = target.getAbsorptionAmount();
            target.hurt(src, amount);

            // ---- 全 bypass: 用"实际减少的 血+吸收"对比意图值, 差额直接写血 ----
            // 不换伤害类型, 但护甲/抗性/保护附魔/限伤/取消 全都不影响最终结果。
            float want = settle(target, amount, healthBefore, absorbBefore, src);

            // 4.13.0: 伤害锁 —— 接下来 10 tick 内禁止回血, 被加回来就再写回去
            if (want > 0.0F) {
                DamageLock.lock(target, want);
            }
            hit.noteDealt(healthBefore - target.getHealth());
        }
        catch (RuntimeException | LinkageError e) {
            DebugLog.warn("[执行之手] 结算异常,改为纯写血兜底: {}", e.toString());
            try {
                float want = Math.max(0.0F, healthBefore - amount);
                DamageLock.write(target, want);
                if (target.getHealth() > want + 1.0E-4F) {
                    writeHealthDirect(target, want);
                }
                if (target.getHealth() <= 0.0F && target.isAlive()) {
                    target.die(src);
                }
                DamageLock.lock(target, Math.max(0.0F, target.getHealth()));
            }
            catch (RuntimeException | LinkageError ignored) {
            }
        }
        finally {
            APPLYING.set(Boolean.FALSE);
            hit.noteDealt(healthBefore - target.getHealth());
            ExecutionGuard.forget(target);
        }
        return hit;
    }

    /**
     * 4.13.0: 把"应该掉的血"彻底扣到位 —— 可重复尝试, 直到掉够或目标死亡。
     *
     * @return 目标最终应停留的血量（用于伤害锁）
     */
    private static float settle(LivingEntity target, float amount, float healthBefore,
                                float absorbBefore, DamageSource src) {
        for (int attempt = 0; attempt < 3 && target.isAlive(); attempt++) {
            float dealt = (healthBefore + absorbBefore)
                        - (target.getHealth() + target.getAbsorptionAmount());
            float missing = amount - dealt;
            if (missing <= 1.0E-4F) {
                break;
            }
            // 4.14.1: 先吃黄心(吸收), 剩下的才扣血 —— 与"总伤害"语义一致
            float absorb = target.getAbsorptionAmount();
            if (absorb > 0.0F) {
                float use = Math.min(absorb, missing);
                target.setAbsorptionAmount(absorb - use);
                missing -= use;
            }
            if (missing <= 1.0E-4F) {
                break;
            }
            float want = Math.max(0.0F, target.getHealth() - missing);
            if (attempt > 0) {
                DebugLog.debug("[执行之手] 第 {} 次补写血量: {} -> {}", attempt + 1, target.getHealth(), want);
            }
            DamageLock.write(target, want);
            if (target.getHealth() > want + 1.0E-4F) {
                writeHealthDirect(target, want);
            }
            if (target.getHealth() <= 0.0F) {
                if (target.isAlive()) {
                    target.die(src);
                }
                break;
            }
        }
        return Math.max(0.0F, target.getHealth());
    }

    /** 斩杀失败时通过正常 hurt 流程补击，保留其他模组事件。 */
    private static volatile net.minecraft.network.syncher.EntityDataAccessor<Float> HEALTH_ACCESSOR;

    /** 直写同步血量(绕过 setHealth 重写/血量托管)。 */
    private static boolean writeHealthDirect(LivingEntity target, float value) {
        try {
            var accessor = healthAccessor();
            if (accessor == null) {
                return false;
            }
            target.getEntityData().set(accessor, value);
            return Math.abs(target.getHealth() - value) < 1.0E-3F;
        }
        catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private static net.minecraft.network.syncher.EntityDataAccessor<Float> healthAccessor() {
        if (HEALTH_ACCESSOR == null) {
            for (String name : new String[]{"f_20961_", "DATA_HEALTH_ID"}) {
                try {
                    var field = LivingEntity.class.getDeclaredField(name);
                    field.setAccessible(true);
                    HEALTH_ACCESSOR = (net.minecraft.network.syncher.EntityDataAccessor<Float>) field.get(null);
                    break;
                }
                catch (Throwable ignored) {
                }
            }
        }
        return HEALTH_ACCESSOR;
    }

    private static boolean executeKill(LivingEntity target, DamageSource src) {
        try {
            target.invulnerableTime = 0;
            target.setHealth(0.0F);
            if (target.getHealth() > 0.0F) {
                forceHurt(target, src, Math.max(target.getMaxHealth() * 4.0F, 1000.0F));
            }
            if (!target.isDeadOrDying() && target.isAlive()) {
                target.die(src);
            }
            // 4.17.1: 死亡被外部拦下时补一次掉落, 避免"死了但没掉东西"
            if (!target.isDeadOrDying() && target.isAlive()) {
                DeathDrops.force(target, src);
            }
            // 4.12.2: 死亡锁 —— 之后任何"取消死亡/复活/回血"都会被驳回
            DeathLock.doom(target, src);
            return target.isDeadOrDying() || !target.isAlive();
        }
        catch (RuntimeException | LinkageError e) {
            DebugLog.warn("[执行之手] 斩杀失败: {}", e.toString());
            return false;
        }
    }

    private static boolean forceHurt(LivingEntity target, DamageSource src, float amount) {
        try {
            target.invulnerableTime = 0;
            return target.hurt(src, amount);
        }
        catch (RuntimeException | LinkageError e) {
            DebugLog.warn("[执行之手] 补发失败: {}", e.toString());
            return false;
        }
    }
}

