package com.hengx.enigmaticenhance;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.aizistral.enigmaticlegacy.items.EyeOfNebula;
import com.mojang.authlib.GameProfile;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

/**
 * 4.19.0 开发自检：独立暴食配置 + 星云之眼闪避开关。
 *
 * <p>不进入发布 JAR；用 {@code -Denigmaticenhance.selftest=gluttony} 启动服务端时运行：
 * 检查配置模板/注释、暴食锁定能否按新配置改值、Ctrl+左键 物品开关、以及神秘遗物受击事件里
 * 闪避是否确实被本模组的 Mixin 拦住。</p>
 */
public final class GluttonyEyeSelfTest {

    private static final String TAG = "[GluttonyEyeSelfTest]";
    private static boolean passed = true;

    private GluttonyEyeSelfTest() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.register(GluttonyEyeSelfTest.class);
        DebugLog.info(TAG + " registered");
    }

    private static void check(String name, boolean ok) {
        if (!ok) {
            passed = false;
        }
        System.out.println(TAG + " " + (ok ? "PASS " : "FAIL ") + name);
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        int savedFood = 0;
        double savedSat = 0.0D;
        boolean savedGluttony = false;
        boolean oldEnabled = false;
        boolean oldToggle = false;
        boolean captured = false;
        int oldChance = -1;
        try {
            savedFood = GluttonyConfig.GLUTTONY_LOCKED_FOOD_LEVEL.get();
            savedSat = GluttonyConfig.GLUTTONY_LOCKED_SATURATION.get();
            savedGluttony = GluttonyConfig.GLUTTONY_ENABLED.get();
            oldEnabled = RingConfig.EYE_OF_NEBULA_DODGE_CONTROL_ENABLED.get();
            oldToggle = RingConfig.EYE_OF_NEBULA_ALLOW_TOGGLE.get();
            captured = true;

            boolean configOk = ConfigCommentSelfTest.run();
            check("配置模板/注释 + 键值", configOk);

            Path gluttonyFile = FMLPaths.CONFIGDIR.get().resolve("enigmaticenhance-gluttony.toml");
            check("独立暴食配置文件存在", Files.isRegularFile(gluttonyFile));
            int configuredFood = GluttonyConfig.gluttonyLockedFoodLevel();
            float configuredSat = GluttonyConfig.gluttonyLockedSaturation();
            check("暴食配置值在有效范围内", configuredFood >= 0 && configuredFood <= 20
                && configuredSat >= 0.0F && configuredSat <= 20.0F);

            FakePlayer player = FakePlayerFactory.get(event.getServer().overworld(),
                new GameProfile(UUID.randomUUID(), "gluttony_eye_test"));
            player.setGameMode(GameType.SURVIVAL);
            player.moveTo(8.5D, 110.0D, 8.5D, 0.0F, 0.0F);

            // 1) 暴食锁定改为自定义值后立即生效
            GluttonyConfig.GLUTTONY_LOCKED_FOOD_LEVEL.set(7);
            GluttonyConfig.GLUTTONY_LOCKED_SATURATION.set(13.5D);
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(2.0F);
            GluttonyHandler.enforceLock(player);
            check("暴食锁定使用独立配置值",
                player.getFoodData().getFoodLevel() == 7
                    && Math.abs(player.getFoodData().getSaturationLevel() - 13.5F) < 1.0E-4F);

            // 2) 星云之眼逐件开关
            Item eye = RingConfig.eyeOfNebulaItem();
            check("星云之眼物品存在", eye != null);
            if (eye != null) {
                ItemStack stack = new ItemStack(eye);
                check("星云之眼支持 Ctrl+左键 开关",
                    ItemToggleHandler.targetFor(stack) == EyeOfNebulaDodgeHandler.TOGGLE_TARGET);
                EyeOfNebulaDodgeHandler.setDodgeDisabled(stack, true);
                check("关闭标记写入后可读取", EyeOfNebulaDodgeHandler.isDodgeDisabled(stack));
                EyeOfNebulaDodgeHandler.setDodgeDisabled(stack, false);
                check("清除关闭标记后恢复闪避", !EyeOfNebulaDodgeHandler.isDodgeDisabled(stack));

                boolean allowSaved = RingConfig.EYE_OF_NEBULA_ALLOW_TOGGLE.get();
                RingConfig.EYE_OF_NEBULA_ALLOW_TOGGLE.set(false);
                check("配置禁止切换时不能切换", !ItemToggleHandler.canToggle(stack));
                RingConfig.EYE_OF_NEBULA_ALLOW_TOGGLE.set(allowSaved);
                RingConfig.EYE_OF_NEBULA_DODGE_CONTROL_ENABLED.set(true);
                RingConfig.EYE_OF_NEBULA_ALLOW_TOGGLE.set(true);

                List<Component> tipOn = new ArrayList<>();
                ItemTooltips.onItemTooltip(new ItemTooltipEvent(new ItemStack(eye), player, tipOn,
                    TooltipFlag.Default.NORMAL));
                ItemStack offStack = new ItemStack(eye);
                EyeOfNebulaDodgeHandler.setDodgeDisabled(offStack, true);
                List<Component> tipOff = new ArrayList<>();
                ItemTooltips.onItemTooltip(new ItemTooltipEvent(offStack, player, tipOff,
                    TooltipFlag.Default.NORMAL));
                check("星云之眼 tooltip 状态随开关变化",
                    tipOn.size() == 1 && tipOff.size() == 1
                        && !tipOn.get(0).getString().equals(tipOff.get(0).getString()));

                // 3) 实际受击事件：强制 100% 闪避，验证关闭标记/总开关
                ICuriosItemHandler curio = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
                if (curio == null) {
                    check("Curios 可访问", false);
                }
                else {
                    int spellstoneSlots = curio.getStacksHandler("spellstone")
                        .map(handler -> handler.getStacks().getSlots()).orElse(0);
                    if (spellstoneSlots < 1) {
                        curio.growSlotType("spellstone", 1);
                    }
                    curio.setEquippedCurio("spellstone", 0, new ItemStack(eye));
                    if (!Superposition.hasCurio(player, eye)) {
                        curio.getStacksHandler("spellstone").ifPresent(handler ->
                            handler.getStacks().setStackInSlot(0, new ItemStack(eye)));
                    }
                    boolean worn = Superposition.hasCurio(player, eye);
                    System.out.println(TAG + " curio slots=" + curio.getCurios().keySet()
                        + " equipped=" + curio.findFirstCurio(eye).isPresent());
                    check("星云之眼可装备到 spellstone 槽", worn);
                    if (worn) {
                        Zombie attacker = EntityType.ZOMBIE.create(player.level());
                        attacker.moveTo(player.getX() + 1.0D, player.getY(), player.getZ(), 0.0F, 0.0F);
                        oldChance = EyeOfNebula.dodgeProbability.getValue().asPercentage();
                        EyeOfNebula.dodgeProbability.setValue(100);

                        player.invulnerableTime = 0;
                        LivingAttackEvent enabledEvent = new LivingAttackEvent(player,
                            player.level().damageSources().mobAttack(attacker), 1.0F);
                        MinecraftForge.EVENT_BUS.post(enabledEvent);
                        check("闪避开启时确实闪避(100% 概率)", enabledEvent.isCanceled());

                        player.invulnerableTime = 0;
                        player.moveTo(8.5D, 110.0D, 8.5D, 0.0F, 0.0F);
                        ItemStack disabled = new ItemStack(eye);
                        EyeOfNebulaDodgeHandler.setDodgeDisabled(disabled, true);
                        curio.setEquippedCurio("spellstone", 0, disabled);
                        check("受击前读到关闭标记", EyeOfNebulaDodgeHandler.isDodgeDisabled(player, eye));
                        LivingAttackEvent disabledEvent = new LivingAttackEvent(player,
                            player.level().damageSources().mobAttack(attacker), 1.0F);
                        MinecraftForge.EVENT_BUS.post(disabledEvent);
                        check("闪避关闭后不再闪避", !disabledEvent.isCanceled());

                        // 总开关关闭时，即使物品上写着关闭标记，也恢复本体闪避
                        RingConfig.EYE_OF_NEBULA_DODGE_CONTROL_ENABLED.set(false);
                        player.invulnerableTime = 0;
                        player.moveTo(8.5D, 110.0D, 8.5D, 0.0F, 0.0F);
                        LivingAttackEvent featureOffEvent = new LivingAttackEvent(player,
                            player.level().damageSources().mobAttack(attacker), 1.0F);
                        MinecraftForge.EVENT_BUS.post(featureOffEvent);
                        check("总开关关闭时保留本体闪避", featureOffEvent.isCanceled());
                    }
                    curio.setEquippedCurio("spellstone", 0, ItemStack.EMPTY);
                }
            }

            player.discard();
        }
        catch (Throwable t) {
            passed = false;
            EnigmaticEnhance.LOGGER.error(TAG + " ABORTED", t);
        }
        finally {
            if (captured) {
                GluttonyConfig.GLUTTONY_LOCKED_FOOD_LEVEL.set(savedFood);
                GluttonyConfig.GLUTTONY_LOCKED_SATURATION.set(savedSat);
                GluttonyConfig.GLUTTONY_ENABLED.set(savedGluttony);
                RingConfig.EYE_OF_NEBULA_DODGE_CONTROL_ENABLED.set(oldEnabled);
                RingConfig.EYE_OF_NEBULA_ALLOW_TOGGLE.set(oldToggle);
            }
            if (oldChance >= 0) {
                EyeOfNebula.dodgeProbability.setValue(oldChance);
            }
            System.out.println(TAG + " ALL-RESULT " + (passed ? "PASS" : "FAIL"));
            event.getServer().execute(() -> event.getServer().getCommands()
                .performPrefixedCommand(event.getServer().createCommandSourceStack(), "stop"));
        }
    }
}
