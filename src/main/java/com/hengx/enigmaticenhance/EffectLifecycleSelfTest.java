package com.hengx.enigmaticenhance;

import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;

/** Explicitly invoked lifecycle checks; no event registration or server shutdown. */
final class EffectLifecycleSelfTest {
    private static final UUID BLOOD_ARMOR = UUID.fromString("5f1c8f7e-9a41-4b1c-9d5e-7b0c3a5e2d41");

    private EffectLifecycleSelfTest() {}

    static void run(ServerLevel level) {
        boolean mercuryEnabled = RingConfig.MERCURY_SERPENT_ENABLED.get();
        boolean bloodEnabled = RingConfig.BLOOD_CALAMITY_ENABLED.get();
        boolean previousGuard = ModEffectGuard.ALLOW_REMOVE.get();
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ea_effect_life"));
        try {
            ModEffectGuard.ALLOW_REMOVE.set(false);
            RingConfig.BLOOD_CALAMITY_ENABLED.set(true);
            RingConfig.MERCURY_SERPENT_ENABLED.set(true);
            testBlood(player);
            testCalamity(player);
            testMercury(player);
            testForcedCallbacks(level);
            testCalamityDeath(level);
            System.out.println("[ItemEffectSelfTest] PASS effect lifecycle");
        }
        catch (RuntimeException | AssertionError failure) {
            System.out.println("[ItemEffectSelfTest] FAIL effect lifecycle: " + failure);
            throw failure;
        }
        finally {
            RingConfig.MERCURY_SERPENT_ENABLED.set(mercuryEnabled);
            RingConfig.BLOOD_CALAMITY_ENABLED.set(bloodEnabled);
            ModEffectGuard.ALLOW_REMOVE.set(previousGuard);
            player.discard();
        }
    }

    private static void testBlood(FakePlayer player) {
        MobEffect blood = ModEffects.BLOOD_CALAMITY.get();
        check(player.addEffect(new MobEffectInstance(blood, 600)), "blood applied");
        check(player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600)), "control effect applied");
        check(!player.removeEffect(blood) && player.hasEffect(blood), "external blood removal blocked");
        player.setHealth(5.0F);
        player.heal(2.0F);
        check(player.getHealth() == 5.0F, "blood blocks healing while enabled");
        TickEvent.PlayerTickEvent tick = new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player);
        BloodCalamityHandler.onPlayerTick(tick);
        check(player.getAttribute(Attributes.ARMOR).getModifier(BLOOD_ARMOR) != null, "blood armor penalty installed");
        RingConfig.BLOOD_CALAMITY_ENABLED.set(false);
        BloodCalamityHandler.onPlayerTick(tick);
        check(player.getAttribute(Attributes.ARMOR).getModifier(BLOOD_ARMOR) == null, "disabled blood clears armor penalty");
        player.heal(2.0F);
        check(player.getHealth() > 5.0F, "disabled blood allows healing");
        RingConfig.BLOOD_CALAMITY_ENABLED.set(true);
        ModEffectGuard.ALLOW_REMOVE.set(true);
        BloodCalamityHandler.forceRemove(player);
        check(ModEffectGuard.ALLOW_REMOVE.get(), "blood nested common guard restored true");
        ModEffectGuard.ALLOW_REMOVE.set(false);
        check(!BloodCalamityHandler.removalAllowed(), "blood specific guard restored false");
        check(!player.hasEffect(blood), "internal blood removal succeeds");
        check(player.hasEffect(MobEffects.NIGHT_VISION), "blood removal preserves unrelated effect");
        check(player.addEffect(new MobEffectInstance(blood, 600)), "blood reapplied");
        BloodCalamityHandler.forceRemove(player);
        check(!player.hasEffect(blood) && !ModEffectGuard.ALLOW_REMOVE.get(), "blood normal guard restored false");
    }

    private static void testCalamity(FakePlayer player) {
        MobEffect calamity = ModEffects.CALAMITY_ORIGIN.get();
        check(player.addEffect(new MobEffectInstance(calamity, 600)), "calamity applied");
        check(!player.removeEffect(calamity) && player.hasEffect(calamity), "external calamity removal blocked");
        ModEffectGuard.ALLOW_REMOVE.set(true);
        ModEffectGuard.removeEffect(player, calamity);
        check(!player.hasEffect(calamity), "common internal calamity removal succeeds");
        check(ModEffectGuard.ALLOW_REMOVE.get(), "common nested guard restored true");
        ModEffectGuard.ALLOW_REMOVE.set(false);
        check(player.addEffect(new MobEffectInstance(calamity, 600)), "calamity reapplied");
        ModEffectGuard.removeEffect(player, calamity);
        check(!player.hasEffect(calamity) && !ModEffectGuard.ALLOW_REMOVE.get(), "common normal guard restored false");
        check(player.hasEffect(MobEffects.NIGHT_VISION), "calamity removal preserves unrelated effect");
    }

    private static void testMercury(FakePlayer player) {
        MobEffect mercury = ModEffects.MERCURY_SERPENT.get();
        player.setHealth(player.getMaxHealth() * 0.25F);
        check(player.addEffect(new MobEffectInstance(mercury, 600, 2)), "mercury applied");
        check(!player.removeEffect(mercury) && player.hasEffect(mercury), "external mercury removal blocked");
        RingConfig.MERCURY_SERPENT_ENABLED.set(false);
        float before = player.getHealth();
        MercurySerpentHandler.tryTrigger(player);
        MercurySerpentHandler.onTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
        check(player.getHealth() == before && MercurySerpentHandler.charges(player) == 0,
            "disabled mercury direct and tick entry neither heal nor grant shields");
        check(MercurySerpentHandler.triggersLeft(player) == -1, "disabled mercury leaves triggers uninitialized");
        RingConfig.MERCURY_SERPENT_ENABLED.set(true);
        MercurySerpentHandler.tryTrigger(player);
        check(player.getHealth() == player.getMaxHealth(), "enabled mercury heals");
        check(MercurySerpentHandler.charges(player) == 3 && MercurySerpentHandler.triggersLeft(player) == 2,
            "enabled mercury preserves amplifier trigger and shield semantics");
        ModEffectGuard.ALLOW_REMOVE.set(true);
        MercurySerpentHandler.forceRemove(player, mercury);
        check(ModEffectGuard.ALLOW_REMOVE.get(), "mercury nested common guard restored true");
        ModEffectGuard.ALLOW_REMOVE.set(false);
        check(!player.hasEffect(mercury) && !MercurySerpentHandler.removalAllowed(), "mercury removed and specific guard restored false");
        check(MercurySerpentHandler.charges(player) == 3 && MercurySerpentHandler.triggersLeft(player) == 2,
            "mercury effect removal preserves shield and trigger counters");
        check(player.addEffect(new MobEffectInstance(mercury, 600, 2)), "mercury reapplied");
        MercurySerpentHandler.forceRemove(player, mercury);
        check(!player.hasEffect(mercury) && !ModEffectGuard.ALLOW_REMOVE.get() && !MercurySerpentHandler.removalAllowed(),
            "mercury normal guards restored false");
    }

    private static void testForcedCallbacks(ServerLevel level) {
        CallbackPlayer player = new CallbackPlayer(level);
        try {
            check(!player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200)), "immune control rejects normal effect");
            ModEffectGuard.forceApply(player, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0));
            check(player.hasEffect(MobEffects.MOVEMENT_SPEED) && player.added == 1, "forced add bypasses immunity and invokes lifecycle");
            check(player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.1D, "forced add installs effect attributes");
            ModEffectGuard.forceApply(player, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 1));
            check(player.updated == 1 && player.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier() == 1,
                "forced update invokes lifecycle and replaces amplifier");
            ModEffectGuard.removeEffect(player, MobEffects.MOVEMENT_SPEED);
            check(player.removed == 1 && !player.hasEffect(MobEffects.MOVEMENT_SPEED), "forced removal invokes lifecycle once");
            check(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.1D) < 0.000001D,
                "forced removal cleans effect attributes");
            MercurySerpentHandler.forceApply(player, ModEffects.MERCURY_SERPENT.get(), 600, 0);
            check(player.hasEffect(ModEffects.MERCURY_SERPENT.get()) && player.added == 2,
                "mercury force path dispatches lifecycle");
            CalamityOriginHandler.onHurt(new net.minecraftforge.event.entity.living.LivingHurtEvent(
                player, player.damageSources().dragonBreath(), 1));
            check(player.hasEffect(ModEffects.CALAMITY_ORIGIN.get()) && player.added == 3,
                "dragon breath force path dispatches lifecycle");
        }
        finally { player.discard(); }
    }

    private static void testCalamityDeath(ServerLevel level) {
        boolean enabled = RingConfig.CALAMITY_ORIGIN_ENABLED.get();
        DeathProbe zombie = new DeathProbe(level);
        try {
            RingConfig.CALAMITY_ORIGIN_ENABLED.set(true);
            zombie.setPos(8, 100, 8);
            zombie.setHealth(1);
            ModEffectGuard.forceApply(zombie, new MobEffectInstance(ModEffects.CALAMITY_ORIGIN.get(), 600));
            CalamityOriginHandler.onDamage(new net.minecraftforge.event.entity.living.LivingDamageEvent(
                zombie, zombie.damageSources().magic(), 1));
            check(zombie.deathCalls == 1 && zombie.getHealth() <= 0, "calamity lethal write invokes death exactly once");
            check(!zombie.hasEffect(ModEffects.CALAMITY_ORIGIN.get()), "calamity trigger consumes effect");
        }
        finally {
            RingConfig.CALAMITY_ORIGIN_ENABLED.set(enabled);
            zombie.discard();
        }
    }

    private static final class CallbackPlayer extends FakePlayer {
        int added;
        int updated;
        int removed;
        CallbackPlayer(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "ea_effect_sync"));
        }
        @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
        @Override protected void onEffectAdded(MobEffectInstance effect, net.minecraft.world.entity.Entity source) {
            added++;
            super.onEffectAdded(effect, source);
        }
        @Override protected void onEffectUpdated(MobEffectInstance effect, boolean reapply, net.minecraft.world.entity.Entity source) {
            updated++;
            super.onEffectUpdated(effect, reapply, source);
        }
        @Override protected void onEffectRemoved(MobEffectInstance effect) {
            removed++;
            super.onEffectRemoved(effect);
        }
    }

    private static final class DeathProbe extends net.minecraft.world.entity.monster.Zombie {
        int deathCalls;
        DeathProbe(ServerLevel level) { super(net.minecraft.world.entity.EntityType.ZOMBIE, level); }
        @Override public void die(net.minecraft.world.damagesource.DamageSource source) {
            deathCalls++;
            super.die(source);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
        System.out.println("[ItemEffectSelfTest] PASS " + message);
    }
}
