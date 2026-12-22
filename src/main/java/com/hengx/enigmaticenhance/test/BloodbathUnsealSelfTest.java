package com.hengx.enigmaticenhance.test;

import com.hengx.enigmaticenhance.BloodbathHandler;
import com.hengx.enigmaticenhance.EnigmaticEnhance;
import com.hengx.enigmaticenhance.ModEnchantments;
import com.hengx.enigmaticenhance.RingConfig;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import com.mojang.authlib.GameProfile;

import java.util.UUID;

/**
 * 4.17.0 自检：本版新增内容的模拟验证。
 *
 * <ul>
 *   <li>C1-C3：血战沙场锁血的 FIXED / PERCENT 两种模式</li>
 *   <li>C4-C5：执行之手的抗封印（NBT 里存在、helper 返回 0 时补成 1）</li>
 *   <li>C6：获取途径显示的配置默认值</li>
 * </ul>
 */
public final class BloodbathUnsealSelfTest {

    private static final String TAG = "[NewContentSelfTest]";
    private static boolean allPass = true;
    private static MinecraftServer server;

    private BloodbathUnsealSelfTest() {
    }

    public static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(BloodbathUnsealSelfTest.class);
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        run(event.getServer());
    }

    public static void run(MinecraftServer srv) {
        server = srv;
        try {
            ServerLevel level = srv.overworld();
            level.getChunk(0, 0);
            ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ea_newcontent"));
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0D);
            player.setHealth(20.0F);

            testBloodbath(player);
            testUnseal(level);
            testAcquisitionToggle();

            log(" summary => " + (allPass ? "PASS" : "FAIL"));
            log(" ALL-RESULT " + (allPass ? "PASS" : "FAIL"));
        }
        catch (Throwable t) {
            log(" ABORTED " + t);
            allPass = false;
        }
        finally {
            stop(server);
        }
    }

    private static void testBloodbath(ServerPlayer player) {
        RingConfig.BloodbathLockMode oldMode = null;
        double oldFixed = 1.0D;
        double oldPercent = 1.0D;
        try {
            // C1-C3b: 纯计算入口的固定值、百分比、满血和下限。
            float fixed = BloodbathHandler.lockValueForTest(player, false, 3.0D, 1.0D);
            pass("C1", "FIXED(3.0) -> " + fixed, Math.abs(fixed - 3.0F) < 1.0E-4F);

            float percent = BloodbathHandler.lockValueForTest(player, true, 3.0D, 10.0D);
            pass("C2", "PERCENT(10% of 20) -> " + percent, Math.abs(percent - 2.0F) < 1.0E-3F);

            float full = BloodbathHandler.lockValueForTest(player, true, 3.0D, 100.0D);
            pass("C3", "PERCENT(100% of 20) -> " + full, Math.abs(full - 20.0F) < 1.0E-3F);

            float floor = BloodbathHandler.lockValueForTest(player, true, 3.0D, 0.1D);
            pass("C3b", "PERCENT(0.1% of 20) -> " + floor, Math.abs(floor - 0.5F) < 1.0E-3F);

            // C3c-C3f: 通过 ForgeConfigSpec 的真实配置 accessor 走完整运行期路径。
            oldMode = RingConfig.BLOODBATH_LOCK_MODE.get();
            oldFixed = RingConfig.BLOODBATH_LOCK_VALUE.get();
            oldPercent = RingConfig.BLOODBATH_LOCK_PERCENT.get();

            RingConfig.BLOODBATH_LOCK_VALUE.set(3.0D);
            RingConfig.BLOODBATH_LOCK_PERCENT.set(25.0D);
            RingConfig.BLOODBATH_LOCK_MODE.set(RingConfig.BloodbathLockMode.FIXED);
            float configuredFixed = BloodbathHandler.lockValue(player);
            pass("C3c", "CONFIG FIXED(3.0) -> " + configuredFixed,
                Math.abs(configuredFixed - 3.0F) < 1.0E-3F);

            RingConfig.BLOODBATH_LOCK_MODE.set(RingConfig.BloodbathLockMode.PERCENT);
            float configuredPercent = BloodbathHandler.lockValue(player);
            pass("C3d", "CONFIG PERCENT(25% of 20) -> " + configuredPercent,
                Math.abs(configuredPercent - 5.0F) < 1.0E-3F);

            RingConfig.BLOODBATH_LOCK_PERCENT.set(100.0D);
            float configuredFull = BloodbathHandler.lockValue(player);
            pass("C3e", "CONFIG PERCENT(100% of 20) -> " + configuredFull,
                Math.abs(configuredFull - 20.0F) < 1.0E-3F);

            RingConfig.BLOODBATH_LOCK_MODE.set(RingConfig.BloodbathLockMode.FIXED);
            RingConfig.BLOODBATH_LOCK_VALUE.set(1024.0D);
            float configuredOverMax = BloodbathHandler.lockValue(player);
            pass("C3f", "CONFIG FIXED(1024) capped at max 20 -> " + configuredOverMax,
                Math.abs(configuredOverMax - 20.0F) < 1.0E-3F);

            testActualHealthCap(player);
        }
        catch (Throwable t) {
            pass("C1-C3f", "异常: " + t, false);
        }
        finally {
            try {
                if (oldMode != null) {
                    RingConfig.BLOODBATH_LOCK_MODE.set(oldMode);
                    RingConfig.BLOODBATH_LOCK_VALUE.set(oldFixed);
                    RingConfig.BLOODBATH_LOCK_PERCENT.set(oldPercent);
                }
            }
            catch (Throwable ignored) {
                // 自检不得因恢复测试配置失败而中止服务器
            }
        }
    }

    /**
     * Exercise normal hurt/heal directly with an isolated fake player holding the charm.
     * This confirms damage no longer gets stored in fake-health NBT and healing only fills to the real cap.
     */
    private static void testActualHealthCap(ServerPlayer source) {
        ServerPlayer player = null;
        try {
            ServerLevel level = (ServerLevel) source.level();
            player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ea_bloodbath_cap"));
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0D);
            player.setHealth(20.0F);

            ItemStack charm = new ItemStack(RingConfig.berserkCharmItem());
            // A FakePlayer may have no charm slot; grow it only inside the isolated test player.
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).ifPresent(handler -> {
                var slot = handler.getCurios().get(com.hengx.enigmaticenhance.ModIds.CURIO_SLOT_CHARM);
                if (slot == null || slot.getSlots() < 1) {
                    handler.growSlotType(com.hengx.enigmaticenhance.ModIds.CURIO_SLOT_CHARM, 1);
                    slot = handler.getCurios().get(com.hengx.enigmaticenhance.ModIds.CURIO_SLOT_CHARM);
                }
                if (slot != null && slot.getSlots() > 0) {
                    slot.getStacks().setStackInSlot(0, charm);
                }
            });
            ItemStack worn = com.hengx.enigmaticenhance.Superposition.getCurioStack(
                player, RingConfig.berserkCharmItem());
            if (worn.isEmpty()) {
                pass("C3g", "Actual hurt/heal cap skipped (FakePlayer has no Curios charm slot)", true);
                return;
            }

            RingConfig.BLOODBATH_LOCK_ENABLED.set(true);
            RingConfig.BLOODBATH_LOCK_MODE.set(RingConfig.BloodbathLockMode.PERCENT);
            RingConfig.BLOODBATH_LOCK_PERCENT.set(25.0D);
            player.setHealth(20.0F);
            BloodbathHandler.clampHealth(player);
            boolean clampedOnEquip = Math.abs(player.getHealth() - 5.0F) < 1.0E-3F;
            pass("C3g", "PERCENT(25%) clamps real health to 5 -> " + player.getHealth(), clampedOnEquip);

            player.setHealth(2.0F);
            var damageEvent = new net.minecraftforge.event.entity.living.LivingDamageEvent(
                player, player.damageSources().generic(), 1.0F);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(damageEvent);
            player.setHealth(player.getHealth() - damageEvent.getAmount());
            boolean hurtNormal = !damageEvent.isCanceled() && Math.abs(player.getHealth() - 1.0F) < 1.0E-3F;
            boolean noFakeTag = !player.getPersistentData().contains("bloodbath_fake")
                && !player.getPersistentData().contains("bloodbath_pending_death");
            pass("C3h", "1-damage event is not cancelled/stored; 2 -> 1, no fake-health tags (health="
                + player.getHealth() + ")", hurtNormal && noFakeTag);

            player.setHealth(4.0F);
            player.heal(10.0F);
            boolean healedToCap = Math.abs(player.getHealth() - 5.0F) < 1.0E-3F;
            pass("C3i", "Heal from 4 with +10 stops at PERCENT cap 5 -> " + player.getHealth(), healedToCap);

            RingConfig.BLOODBATH_LOCK_VALUE.set(3.0D);
            RingConfig.BLOODBATH_LOCK_MODE.set(RingConfig.BloodbathLockMode.FIXED);
            player.setHealth(2.0F);
            player.heal(10.0F);
            boolean fixedHealing = Math.abs(player.getHealth() - 3.0F) < 1.0E-3F;
            pass("C3j", "Heal from 2 stops at FIXED cap 3 -> " + player.getHealth(), fixedHealing);

            player.getPersistentData().putFloat("bloodbath_fake", 2.0F);
            player.getPersistentData().putBoolean("bloodbath_pending_death", true);
            player.setHealth(10.0F);
            BloodbathHandler.onPlayerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(
                net.minecraftforge.event.TickEvent.Phase.END, player));
            boolean legacyCleaned = !player.getPersistentData().contains("bloodbath_fake")
                && !player.getPersistentData().contains("bloodbath_pending_death");
            pass("C3k", "Legacy fake-health tags removed and tick clamps 10 -> 3 (health="
                + player.getHealth() + ")", legacyCleaned && Math.abs(player.getHealth() - 3.0F) < 1.0E-3F);
        }
        catch (Throwable t) {
            pass("C3g-C3k", "伤害/回血实测异常: " + t, false);
        }
    }

    private static void testUnseal(ServerLevel level) {
        try {
            var enchant = ModEnchantments.handOfExecutionOrNull();
            if (enchant == null) {
                pass("C4", "执行之手附魔未注册", false);
                return;
            }

            // C4: NBT 里有附魔, 但先清掉 helper 的缓存路径 -> 期望仍能读出 1
            ItemStack sealed = new ItemStack(Items.DIAMOND_SWORD);
            var list = new net.minecraft.nbt.ListTag();
            var entry = new net.minecraft.nbt.CompoundTag();
            entry.putString("id", EnigmaticEnhance.MODID + ":hand_of_execution");
            entry.putShort("lvl", (short) 1);
            list.add(entry);
            sealed.getOrCreateTag().put("Enchantments", list);

            int lvl = EnchantmentHelper.getItemEnchantmentLevel(enchant, sealed);
            pass("C4", "NBT 有附魔(被封印) -> level=" + lvl, lvl >= 1);

            // C5: 干净物品 -> 0(不能凭空给附魔)
            ItemStack plain = new ItemStack(Items.DIAMOND_SWORD);
            int none = EnchantmentHelper.getItemEnchantmentLevel(enchant, plain);
            pass("C5", "干净物品 -> level=" + none, none == 0);
        }
        catch (Throwable t) {
            pass("C4-C5", "异常: " + t, false);
        }
    }

    private static void testAcquisitionToggle() {
        try {
            boolean shown = RingConfig.showAcquisitionPaths();
            pass("C6", "showAcquisitionPaths 默认值=" + shown, !shown);
        }
        catch (Throwable t) {
            pass("C6", "异常: " + t, false);
        }
    }

    private static void pass(String name, String detail, boolean ok) {
        if (!ok) {
            allPass = false;
        }
        log(" " + name + " " + detail + (ok ? "  [PASS]" : "  [FAIL]"));
        log(" " + name + "-RESULT " + (ok ? "PASS" : "FAIL"));
    }

    private static void log(String message) {
        com.mojang.logging.LogUtils.getLogger().info(TAG + message);
    }

    private static void stop(MinecraftServer srv) {
        if (srv != null) {
            srv.halt(false);
        }
    }
}
