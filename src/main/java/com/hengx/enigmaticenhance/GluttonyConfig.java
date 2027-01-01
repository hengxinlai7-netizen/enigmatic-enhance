package com.hengx.enigmaticenhance;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 无止暴食之证独立配置文件(config/enigmaticenhance-gluttony.toml)。
 *
 * <p>把暴食之证的开关、锁定饱食度/饱和度和回血参数从主配置拆出来，方便单独调饥饿锁定量。
 * 键名仍沿用 {@code [enigmaticenhance.gluttony]}，升级后不会改变已有配置项的写法。</p>
 */
public final class GluttonyConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue GLUTTONY_ENABLED;
    public static final ForgeConfigSpec.IntValue GLUTTONY_LOCKED_FOOD_LEVEL;
    public static final ForgeConfigSpec.DoubleValue GLUTTONY_LOCKED_SATURATION;
    public static final ForgeConfigSpec.IntValue GLUTTONY_HEAL_INTERVAL_TICKS;
    public static final ForgeConfigSpec.DoubleValue GLUTTONY_HEAL_AMOUNT;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("无止暴食之证(神秘佳肴):饱食度锁定与自动回血。").push("enigmaticenhance");
        builder.push("gluttony");
        GLUTTONY_ENABLED = builder.comment("是否启用佩戴效果。默认开启。")
            .define("enabled", true);
        GLUTTONY_LOCKED_FOOD_LEVEL = builder
            .comment("佩戴时强制保持的饱食度。默认 0(饥饿条常空)。")
            .defineInRange("lockedFoodLevel", 0, 0, 20);
        GLUTTONY_LOCKED_SATURATION = builder
            .comment("佩戴时强制保持的饱和度。默认 20(消耗只扣饱和度)。")
            .defineInRange("lockedSaturation", 20.0D, 0.0D, 20.0D);
        GLUTTONY_HEAL_INTERVAL_TICKS = builder
            .comment("每多少游戏刻回一次血。默认 10 刻(约 0.5 秒)。")
            .defineInRange("healIntervalTicks", 10, 1, 200);
        GLUTTONY_HEAL_AMOUNT = builder
            .comment("每次回血恢复多少生命。默认 1 点。")
            .defineInRange("healAmount", 1.0D, 0.0D, 20.0D);
        builder.pop();
        builder.pop();

        SPEC = builder.build();
    }

    private GluttonyConfig() {}

    public static boolean gluttonyEnabled() {
        return GLUTTONY_ENABLED.get();
    }

    /** 佩戴时被钉住的饱食度(默认 0)。 */
    public static int gluttonyLockedFoodLevel() {
        return GLUTTONY_LOCKED_FOOD_LEVEL.get();
    }

    /** 佩戴时被钉住的饱和度(默认 20)。 */
    public static float gluttonyLockedSaturation() {
        return GLUTTONY_LOCKED_SATURATION.get().floatValue();
    }

    /** 回血间隔(tick,默认 10)。 */
    public static int gluttonyHealIntervalTicks() {
        return GLUTTONY_HEAL_INTERVAL_TICKS.get();
    }

    /** 每次治疗的生命值(默认 1.0)。 */
    public static float gluttonyHealAmount() {
        return GLUTTONY_HEAL_AMOUNT.get().floatValue();
    }
}
