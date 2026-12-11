package com.hengx.enigmaticenhance;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 4.18.0：伤害锁 —— 执行之手打出去的那一脚，不许被"事后"救回来。
 *
 * <p>结算时已经用"差额直写血量"覆盖了护甲/抗性/限伤/取消；但伤害线程之外仍可能有：
 * 延迟任务（下一 tick 结算）、异步回血、血量托管还原、护盾重算 —— 它们会在事件结束后
 * 把血加回来。这里做三道压制：</p>
 *
 * <ol>
 *   <li>{@code LivingHealEvent} 一律取消（锁定期间）；</li>
 *   <li>每 tick 复查，血比"应到值"高就写回去（兜底，覆盖直接改字段/同步数据/调用 setHealth 的路径）。</li>
 * </ol>
 *
 * <p>血量写入不再使用 Mixin 即时拦截；外部直接回血最多会在下一次服务端 tick 被纠正。</p>
 */
public final class DamageLock {

    /** 锁定窗口（tick）。覆盖"下一 tick 结算"的延迟任务。 */
    private static final int TICKS = 40;

    private record Lock(float expected, long expireAt) {}

    private static final Map<UUID, Lock> LOCKS = new ConcurrentHashMap<>();

    private DamageLock() {
    }

    /** 记录"目标应该停在多少血"，并在接下来若干 tick 压住回血/回写。 */
    public static void lock(LivingEntity target, float expectedHealth) {
        if (target == null || target.level().isClientSide) {
            return;
        }
        LOCKS.put(target.getUUID(), new Lock(expectedHealth, target.level().getGameTime() + TICKS));
    }

    public static void unlock(LivingEntity target) {
        if (target != null) {
            LOCKS.remove(target.getUUID());
        }
    }

    public static boolean isLocked(LivingEntity target) {
        if (target == null) {
            return false;
        }
        Lock lock = LOCKS.get(target.getUUID());
        if (lock == null) {
            return false;
        }
        if (target.level().getGameTime() > lock.expireAt()) {
            LOCKS.remove(target.getUUID());
            return false;
        }
        return true;
    }

    /** 我们自己的写血入口。 */
    public static void write(LivingEntity entity, float health) {
        if (entity != null) {
            entity.setHealth(health);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onHeal(LivingHealEvent event) {
        if (isLocked(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || LOCKS.isEmpty()) {
            return;
        }
        for (var level : event.getServer().getAllLevels()) {
            long now = level.getGameTime();
            for (UUID id : LOCKS.keySet()) {
                Lock lock = LOCKS.get(id);
                if (lock == null) {
                    continue;
                }
                if (now > lock.expireAt()) {
                    LOCKS.remove(id);
                    continue;
                }
                var entity = level.getEntity(id);
                if (!(entity instanceof LivingEntity living)) {
                    continue;
                }
                if (!living.isAlive()) {
                    LOCKS.remove(id);
                    continue;
                }
                if (living.getHealth() > lock.expected() + 1.0E-3F) {
                    write(living, lock.expected());
                    DebugLog.warn("[伤害锁] 回血被驳回: {} -> {}", living.getHealth(), lock.expected());
                }
            }
        }
    }
}
