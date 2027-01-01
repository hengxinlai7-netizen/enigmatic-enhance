package com.hengx.enigmaticenhance;

import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Development-only entry point for opt-in integration checks. Excluded from release JARs. */
@Mod.EventBusSubscriber(modid = EnigmaticEnhance.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SelfTestBootstrap {

    private SelfTestBootstrap() {}

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        String selftest = System.getProperty("enigmaticenhance.selftest");
        if (selftest == null) {
            return;
        }
        if (selftest.contains("optimization")) {
            OptimizationSelfTest.register();
        } else if (selftest.contains("amulet")) {
            EarthAmuletSelfTest.register();
        } else if (selftest.contains("smelt")) {
            SmeltSelfTest.register();
        } else if (selftest.contains("ring")) {
            RingSelfTest.register();
        } else if (selftest.contains("hellblade")) {
            HellBladeThunderSelfTest.register();
        } else if (selftest.contains("gluttony")) {
            GluttonyEyeSelfTest.register();
        } else if (selftest.contains("newcontent")) {
            com.hengx.enigmaticenhance.test.BloodbathUnsealSelfTest.register();
        } else if (selftest.contains("execution")) {
            ExecutionSelfTest.register();
        } else if (selftest.contains("scroll")) {
            ThunderScrollSelfTest.register();
        } else if (selftest.contains("omni")) {
            com.hengx.enigmaticenhance.test.OmniSelfTest.register();
        } else if (selftest.contains("mercury")) {
            com.hengx.enigmaticenhance.test.MercurySelfTest.register();
        } else if (selftest.contains("addonhud")) {
            com.hengx.enigmaticenhance.test.CompatPatchSelfTest.register();
        } else {
            FlowerSelfTest.register();
        }
    }
}
