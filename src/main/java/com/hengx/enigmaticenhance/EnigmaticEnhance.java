package com.hengx.enigmaticenhance;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/**
 * 神秘遗物增强 (Enigmatic Legacy Enhance)
 * <p>
 * 内容:
 * <ol>
 * <li>新属性【全属性】{@code enigmaticenhance:omni} —— 对所有属性生效的**独立乘区**
 *     ({@link OmniAttribute} + {@code AttributeMapMixin});</li>
 * <li>救赎之戒 +20% 全属性({@link CurioCompat},Curios 事件);</li>
 * <li>救赎之戒无法破坏({@code BlessRingHelperMixin});</li>
 * <li>救赎之戒与七咒之戒可同戴({@code BlessRingMixin}),且去掉同戴惩罚
 *     ({@code SuperAddonHandlerMixin} 让 {@code isPunishedOne} 恒为 false);</li>
 * <li>千咒卷轴与「造物主的恩赐」可同戴({@code CursedScrollMixin});</li>
 * </ol>
 * 全部开关与数值见 {@code config/enigmaticenhance-common.toml}。
 */
@Mod(EnigmaticEnhance.MODID)
public class EnigmaticEnhance {

    public static final String MODID = "enigmaticenhance";

    public static final Logger LOGGER = LogManager.getLogger(MODID);

    /** 模组事件总线(1.1.25a):构造期之后 {@code FMLJavaModLoadingContext.get()} 会变成 null,
     *  所以在这里存一份,给创造标签页自检重新投递事件用。 */
    public static IEventBus MOD_BUS;

    public EnigmaticEnhance() {
        // 正式版: 本模组日志全关(log4j 层 OFF)
        try {
            org.apache.logging.log4j.core.LoggerContext quietCtx =
                    (org.apache.logging.log4j.core.LoggerContext) org.apache.logging.log4j.LogManager.getContext(false);
            // 日志级别: -Dhengx.loglevel=OFF|FATAL|ERROR|WARN|INFO|DEBUG (默认 FATAL)

            quietCtx.getConfiguration().getLoggerConfig("enigmaticenhance").setLevel(

                    org.apache.logging.log4j.Level.toLevel(System.getProperty("hengx.loglevel", "FATAL"),

                            org.apache.logging.log4j.Level.FATAL));
            quietCtx.updateLoggers();
        }
        catch (Throwable ignored) {
        }

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        MOD_BUS = modBus;

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, RingConfig.SPEC, "enigmaticenhance-common.toml");
        // 2.5.0:物品级开关(禁用表 + 大地护符记录上限)
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, ItemConfig.SPEC, "enigmaticenhance-items.toml");

        // 属性注册 + 挂到玩家身上
        OmniAttribute.ATTRIBUTES.register(modBus);
        modBus.register(OmniAttribute.class);

        // 1.1.20:附魔【自动熔炼】enigmaticenhance:auto_smelt + 战利品获取途径
        ModEnchantments.ENCHANTMENTS.register(modBus);
        // 1.1.24:饰品【大地护符】enigmaticenhance:earth_amulet + 3 个自定义配方序列化器
        ModItems.ITEMS.register(modBus);
        ModItems.RECIPE_SERIALIZERS.register(modBus);
        // 1.2.11a:状态效果(镜碎)
        ModEffects.EFFECTS.register(modBus);
        // 1.2.24:方块注册(战争之旗)
        ModBlocks.BLOCKS.register(modBus);
        ModMenus.MENUS.register(modBus);   // 1.3.1:数值编辑器菜单
        // 1.2.26:药水注册(让 JEI 效果页能查到我们的两个效果)
        ModPotions.POTIONS.register(modBus);
        // 1.1.25a:把本模组物品挂进创造模式物品栏(TOOLS_AND_UTILITIES);这是 mod 总线事件
        safeRegisterOn(modBus, CreativeTabContents.class);
        safeRegister(EarthAmuletHandler.class);
        // 1.1.25:恶魔契约 enigmaticenhance:demon_pact(伤害数值 = 当前生命值)
        safeRegister(DemonPactHandler.class);
        // 1.1.25c:旅行家帽子 enigmaticenhance:traveler_hat(速度/生命上限/攻击力 + 探索数据)
        safeRegister(TravelerHatHandler.class);
        // 1.1.28a:恶魔血杯 enigmaticenhance:demon_blood_chalice(效果保留但不生效 + 两条联动)
        safeRegister(DemonBloodChaliceHandler.class);
        // 1.1.28c:纯净符文的投掷物与落点白光实体 enigmaticenhance:pure_rune / pure_rune_flash
        ModEntities.ENTITY_TYPES.register(modBus);
        // 1.1.28e:恶魔的手骨(hands 槽)的伤害结算与三件套
        safeRegister(DemonBoneHandler.class);
        // 4.8.4:万钧之护卷轴 —— 雷击闸门 + 受击时直接增伤(不再挂属性修饰符)
        safeRegister(ScrollHandler.class);
        safeRegister(AutoSmeltLoot.class);
        // 1.1.22:启动时一条 ASCII 自检日志(附魔是否注册 / mixin 注入是否 PRESENT / 对方模组状态)
        safeRegister(AutoSmeltDiagnostics.class);
        // 1.1.22:兜底注入点 —— 掉落物实体真正出现的时刻(任何工具/任何模组算出来的掉落最终都要 spawn ItemEntity)
        safeRegister(AutoSmeltBreakTracker.class);
        safeRegister(AutoSmeltItemWatcher.class);
        // 1.2.2:深渊侵蚀的大地之心 —— 身上带着深渊之心(或它的产物)时,背包里的大地之心被侵蚀
        safeRegister(AbyssalEarthHeartHandler.class);

        // 1.2.5c:瓶装历史迷雾(大地之瓶计时转化 + 记录属性生效)
        safeRegister(HistoryMistHandler.class);
        // 救赎之戒的 +20% 全属性(需要 Curios)
        // 1.2.6a:瓶装灵界之光(副手移动转化 + 额外掉落 + 强制战利品大爆发)
        safeRegister(SpiritLightHandler.class);
        boolean curios = ModList.get().isLoaded("curios");
        // 1.2.6b:瓶装冥河之水(图腾转化 + 免死一次/每天刷新)
        safeRegister(StyxWaterHandler.class);
        if (curios) {
        // 1.2.6c:瓶装战争迷雾(击杀 50 只转化 + 无差别仇恨)
        safeRegister(WarFogHandler.class);
            safeRegister(new CurioCompat());
        // 4.7.0 修订:内置注册 head/hands 槽位 —— 模组总线发 IMC(InterModEnqueueEvent),
        //             Forge 总线做启动自检(ServerStartedEvent 检查玩家身上是否真有这两个槽)
        safeRegisterOn(modBus, CuriosSlots.IMC.class);
        safeRegister(CuriosSlots.class);
        // 1.2.6d:瓶装太阳(金块+正午转化 / 亡灵增伤 / 饱和与生命回复)
        safeRegister(SunBottleHandler.class);
        }
        // 1.2.9a:元素魔法(有铁魔法才生效;附魔本身也只在装了铁魔法时注册)
        safeRegister(ElementalMagicHandler.class);

        // 1.2.9e:无法破坏(附魔生效即写入 Unbreakable 并自清除)
        safeRegister(UnbreakableHandler.class);
        // 书籍 Ctrl+左键 开关:需要一条 C2S 通道(客户端拿不到 Ctrl 状态的反向需求)
        // 1.2.11a:镜碎(受伤 +100%)与镜中之影
        safeRegister(MirrorShatterHandler.class);
        // 1.2.15:元素魔法 —— 攻击时顺手释放武器注入/魔法书选中的法术
        safeRegister(ElementalSpellCastHandler.class);
        // 1.2.17:神射手护符 —— 弹射物 +20%(箭矢初速/暴击/偏移由 mixin 处理)
        safeRegister(SharpshooterHandler.class);
        // 1.2.19:冥河之水 × Goety 灵魂联动(每秒 +10 灵魂、可吸魂)
        safeRegister(StyxSoulHandler.class);
        // 1.2.23:血色之灾 —— 每层负面 +10% 受伤
        safeRegister(BloodCalamityHandler.class);
        safeRegister(ValueEditorHandler.class);   // 1.3.1:数值编辑器
        safeRegister(EvilEssenceBonusHandler.class);   // 1.3.2:邪恶精髓复制
        safeRegister(MercurySerpentHandler.class);   // 1.3.3:水银之蛇
        // 2.6.0:Boss 增强(凋零/监守者/末影龙)已拆分为独立模组,本模组不再注册。
        safeRegister(CalamityOriginHandler.class);   // 1.5.1:根源之祸
        safeRegister(EternalSilenceHandler.class);   // 1.5.2:永暗之寂
        ModGameRules.bootstrap();   // 1.6.4:宿命的修正 世界规则
        safeRegister(FateCorrectionHandler.class);   // 1.6.4:宿命的修正
        // 2.6.0:宿命的试炼已拆分为独立模组(enhancetrial),本模组不再注册。
        safeRegister(FateWorldApplier.class);   // 1.6.6:创建世界选项写入 gamerule
        safeRegister(ConsciousnessSeaHandler.class);   // 1.6.15:瓶装意识之海
        safeRegister(AddonRevivalLeafTooltip.class);   // 4.5.0:复苏之叶说明(从 enigmaticcurio 取回)
        safeRegister(UnfinishedContent.class);   // 4.5.0:四项未完成内容的 tooltip 标记
        safeRegister(EarthHeartLootHandler.class);
        safeRegister(PlayerCritHandler.class);
        safeRegister(GluttonyBookCleanup.class);   // 4.1.0:贪食之书复活清理
        safeRegister(MagnetRangeHandler.class);   // 4.5.0:磁吸戒指范围(从 enigmaticcurio 取回)
        MagnetRangeHandler.apply();
        modBus.addListener(MagnetRangeHandler::onCommonSetup);
        // 4.6.6:启动期数据自检(tag 悬空引用 + 配方形状冲突),默认开,只在启动跑一次
        safeRegisterOn(modBus, DataSelfCheck.class);
        safeRegister(HellBladeLootHandler.class);
        safeRegister(SpellstoneLootBoostHandler.class);   // 3.1.0:术石战利品加权   // 2.7.0:地狱刃片保底
        safeRegister(HandOfExecutionHandler.class);
        safeRegister(DeathLock.class);
        safeRegister(DamageLock.class);
        safeRegister(BeaconEnhanceHandler.class);
        safeRegister(BastionTreasureHandler.class);   // 3.0.0:扭曲之心堡垒遗迹抽取   // 2.11.15:信标增强   // 2.9.6:执行之手
        safeRegister(ItemUseGuard.class);   // 2.5.0:禁用物品统一拦截   // 2.3.0:大地之心记录战利品表
        safeRegister(ExperienceOverflowGuard.class);   // 1.6.17:经验溢出保护
        safeRegister(OmniContaminationGuard.class);   // 1.6.23:清除生物身上的全属性污染
        safeRegister(ForgerGemAnvilHandler.class);   // 1.6.33:锻造者宝石铁砧升级
        safeRegister(FishingHaulBottleHandler.class);   // 1.7.2:渔获瓶
        safeRegister(CombatInvulnHandler.class);   // 1.8.0:战斗无敌帧(正常游戏)
        // 1.2.27:TACZ 开枪连携施法(联动;装了才注册,没装彻底静默)
        if (net.minecraftforge.fml.ModList.get().isLoaded("tacz")) {
            TaczCompat.register(MinecraftForge.EVENT_BUS);
        }
        EnigmaticNetwork.register();

        // 4.8.4:万钧之护卷轴的增伤改成 LivingHurtEvent 里直接乘(见 ScrollHandler#onHurtDirectBoost),
        // 不再有"配置改动后给在线玩家重挂攻击伤害修饰符"这回事,原来的 ModConfigEvent.Reloading
        // → ScrollHandler.reapplyAll() 监听器已删除。

        // 1.1.17:静态校验我们自己造的 id/path(1.1.16 的 HUD overlay id 崩溃就是这类问题);正常时零输出
        java.util.List<String> idProblems = ModIds.problems();
        if (!idProblems.isEmpty()) {
            LOGGER.warn("神秘遗物增强:发现非法 id/path {}", idProblems);
        }
        // 临时自检(只在 -D 开关下注册;1.1.19 起 selftest=ring 跑旧的书袋 tooltip 自检,其它值跑石英花自检)
        String selftest = System.getProperty("enigmaticenhance.selftest");
        if (selftest != null) {
            if (selftest.contains("optimization")) {
                OptimizationSelfTest.register();
            }
            else if (selftest.contains("amulet")) {
                // 1.1.24:【大地护符】配方/NBT/效果的自检(见 EarthAmuletSelfTest)
                EarthAmuletSelfTest.register();
            }
            else if (selftest.contains("smelt")) {
                // 1.1.20:【自动熔炼】掉落管线自检(含与 wonderenchant:auto_smelt 同持的断言)
                SmeltSelfTest.register();
            }
            else if (selftest.contains("ring")) {
                RingSelfTest.register();
            }
            else if (selftest.contains("hellblade")) {
                // 4.8.2:【地狱刃片唯一性】+【万钧之护雷击开关】的模拟验证(见 HellBladeThunderSelfTest)
                HellBladeThunderSelfTest.register();
            }
            else if (selftest.contains("newcontent")) {
                // 4.17.0:【锁血双模式 + 执行之手抗封印】的模拟验证
                com.hengx.enigmaticenhance.test.BloodbathUnsealSelfTest.register();
            }
            else if (selftest.contains("execution")) {
                // 4.8.3:【执行之手全额伤害】+【渔获瓶掉落物】的模拟验证(见 ExecutionSelfTest)
                ExecutionSelfTest.register();
            }
            else if (selftest.contains("scroll")) {
                // 4.8.4:【万钧之护卷轴改成直接增伤】的模拟验证(见 ThunderScrollSelfTest)
                ThunderScrollSelfTest.register();
            }
            else if (selftest.contains("omni")) {
                // 4.11.0:【全属性】百分比展平的自检
                com.hengx.enigmaticenhance.test.OmniSelfTest.register();
            }
            else if (selftest.contains("mercury")) {
                // 4.11.0:水银之蛇「次数与等级解耦」的自检
                com.hengx.enigmaticenhance.test.MercurySelfTest.register();
            }
            else if (selftest.contains("addonhud")) {
                // 4.10.0-beta5:扩展 HUD 回调 GL 状态补丁的自检
                com.hengx.enigmaticenhance.test.CompatPatchSelfTest.register();
            }
            else {
                FlowerSelfTest.register();
            }
        }

        DebugLog.startup("神秘遗物增强 已加载 (modId={}, 属性 {}:omni, Curios={}, 神秘遗物扩展={})",
            MODID, MODID, curios ? "存在" : "缺失",
            ModList.get().isLoaded("enigmaticaddons") ? "存在" : "缺失");
    }
    /** 注册 Forge 事件处理器;任何 Throwable(含 NoClassDefFoundError)都不会让模组加载失败。 */
    private static void safeRegister(Object handler) {
        safeRegisterOn(MinecraftForge.EVENT_BUS, handler);
    }

    /** 同上,但指定总线(模组总线的事件处理器也走同一层保护)。 */
    public static void safeRegisterOn(IEventBus bus, Object handler) {
        try {
            bus.register(handler);
        }
        catch (Throwable t) {
            LOGGER.warn("[神秘遗物增强] 跳过事件处理器 {}: {}", handlerName(handler), t.toString());
        }
    }

    private static String handlerName(Object handler) {
        if (handler instanceof Class<?> c) {
            return c.getSimpleName();
        }
        return handler == null ? "null" : handler.getClass().getSimpleName();
    }
}