package com.hengx.enigmaticenhance;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 「血战沙场之证」({@code enigmaticlegacy:berserk_charm})的额外锁血效果。
 *
 * <h2>行为</h2>
 * <ul>
 *   <li>佩戴且启用时，把玩家的<strong>实际生命值</strong>限制在配置的上限；</li>
 *   <li>伤害走原版/其它模组的正常结算链，不再转移到 NBT 假血池；</li>
 *   <li>治疗仍然有效，但不会把生命值恢复到压制上限以上；</li>
 *   <li>生命值降到零时按原版死亡流程处理，不再由本模组伪造死亡或重置假血。</li>
 * </ul>
 *
 * <p>FIXED 模式使用 {@code bloodbathLockValue}；PERCENT 模式使用玩家当前最大生命的
 * {@code bloodbathLockPercent}%。服务端 tick 与治疗、直接写血共用的 setHealth 入口
 * 都按 {@link #lockValue(Player)} 读取实时上限，不改最大生命属性和吸收值。</p>
 *
 * <h2>Ctrl+左键 开关</h2>
 * 逐件、状态在物品 NBT {@value #NBT_LOCK_DISABLED} 上（键不存在 = 开 = 默认行为），
 * 走通用 {@link ItemToggleHandler}。
 */
@Mod.EventBusSubscriber(modid = EnigmaticEnhance.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BloodbathHandler {

    /** 物品 NBT 键:true = 玩家用 Ctrl+左键 关掉了这个锁血；键不存在 = 开。 */
    public static final String NBT_LOCK_DISABLED = "enigmaticenhance:BloodbathLockDisabled";

    /** 旧版本假血条留下的持久数据键；升级时清理，不再读取或写入。 */
    private static final String LEGACY_TAG_FAKE = "bloodbath_fake";
    private static final String LEGACY_TAG_PENDING_DEATH = "bloodbath_pending_death";

    /** 锁血允许的最小值（绝不把配置解释成 0 或负数）。 */
    public static final float MIN_LOCK_VALUE = 0.5F;

    /** 自检/诊断用：真正执行过上限夹取的次数。 */
    private static int healthWrites;

    /** Ctrl+左键 开关目标。 */
    public static final ItemToggleHandler.Target TOGGLE_TARGET = new ItemToggleHandler.Target() {
        @Override
        public boolean matches(ItemStack stack) {
            return isTargetCharm(stack);
        }

        @Override
        public String nbtKey() {
            return NBT_LOCK_DISABLED;
        }

        @Override
        public String displayName() {
            return "血战沙场之证·锁血";
        }

        @Override
        public boolean toggleAllowed() {
            return RingConfig.bloodbathAllowToggle();
        }
    };

    private BloodbathHandler() {}

    // ------------------------------------------------------------------ 目标判定 / NBT

    public static boolean isTargetCharm(ItemStack stack) {
        return stack != null && !stack.isEmpty() && RingConfig.isBerserkCharm(stack.getItem());
    }

    /** 该勋章是否被玩家关掉了锁血（键不存在 = 开）。 */
    public static boolean isLockDisabled(ItemStack stack) {
        return ItemToggleHandler.isDisabled(stack, NBT_LOCK_DISABLED);
    }

    public static void setLockDisabled(ItemStack stack, boolean disabled) {
        ItemToggleHandler.setDisabled(stack, NBT_LOCK_DISABLED, disabled);
    }

    public static int healthWrites() {
        return healthWrites;
    }

    // ------------------------------------------------------------------ 压血上限

    /** 固定值模式的生命上限。 */
    public static float fixedLockValue() {
        return Math.max(MIN_LOCK_VALUE, (float) RingConfig.bloodbathLockValue());
    }

    /**
     * 当前玩家的实际生命上限。
     *
     * <ul>
     *   <li>{@code FIXED}: {@code bloodbathLockValue}；</li>
     *   <li>{@code PERCENT}: {@code 玩家最大生命 × bloodbathLockPercent / 100}。</li>
     * </ul>
     */
    public static float lockValue(Player player) {
        return lockValueForTest(player,
            RingConfig.bloodbathLockMode() == RingConfig.BloodbathLockMode.PERCENT,
            RingConfig.bloodbathLockValue(), RingConfig.bloodbathLockPercent());
    }

    /** 纯计算入口（自检用，不读配置，保证固定值/百分比都可重复验证）。 */
    public static float lockValueForTest(Player player, boolean percentMode,
                                         double fixed, double percent) {
        if (player != null) {
            float max = player.getMaxHealth();
            float requested = percentMode
                ? (float) (max * percent / 100.0D)
                : (float) fixed;
            // setHealth()本身也会夹到最大生命；这里提前统一上限，避免治疗事件、tick
            // 和 Mixin 对“固定值高于最大生命”的解释不同。
            return Math.min(max, Math.max(MIN_LOCK_VALUE, requested));
        }
        return Math.max(MIN_LOCK_VALUE, (float) fixed);
    }

    /** 无玩家上下文时的固定值兜底（旧 tooltip/外部调用兼容）。 */
    public static float lockValue() {
        return fixedLockValue();
    }

    /** 完整生效条件：总开关 + 佩戴该勋章 + 该件的锁血没被关掉。 */
    public static boolean lockActive(Player player) {
        if (player == null || !RingConfig.bloodbathLockEnabled()) {
            return false;
        }
        // getCurioStack 本身已查找佩戴槽；找不到实际物品时不应压血。
        ItemStack worn = Superposition.getCurioStack(player, RingConfig.berserkCharmItem());
        return !worn.isEmpty() && !isLockDisabled(worn);
    }

    /**
     * 服务端 tick 兜底：把任何绕过事件/Mixin 的上调写入夹回实际生命上限。
     * 这里不再同步假血，也不负责扣伤害或触发死亡。
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        clearLegacyState(player);
        clampHealth(player);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearLegacyState(player);
        }
    }

    /** 旧版本升级清理：不再使用或维护假血条/待死亡标记。 */
    private static void clearLegacyState(ServerPlayer player) {
        CompoundTag tag = player.getPersistentData();
        tag.remove(LEGACY_TAG_FAKE);
        tag.remove(LEGACY_TAG_PENDING_DEATH);
    }

    /** 把实际生命值夹到当前配置上限；返回是否发生写入。 */
    public static boolean clampHealth(ServerPlayer player) {
        if (player == null || !player.isAlive() || !lockActive(player)) {
            return false;
        }
        float cap = lockValue(player);
        if (cap > 0.0F && player.getHealth() > cap) {
            player.setHealth(cap);
            healthWrites++;
            return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearLegacyState(player);
            // 重生生命值通常由原版设定；下一 tick 仍会按当前模式夹取。
            clampHealth(player);
        }
    }
}
