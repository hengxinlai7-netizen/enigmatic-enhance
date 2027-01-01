package com.hengx.enigmaticenhance;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 4.19.0:星云之眼的闪避开关。
 *
 * <p>只关闭“受击时概率闪避并传送”这一段，星云之眼的其它效果（魔法伤害加成/减免、主动传送）
 * 仍由神秘遗物本体控制。开关状态写在星云之眼物品自身的数据上，默认未写入 = 闪避开启。</p>
 *
 * <p>游戏内用 Ctrl+左键 切换；总开关和是否允许切换见
 * {@code config/enigmaticenhance-common.toml} 的 {@code [enigmaticenhance.eyeOfNebula]}。
 * 实际拦截点在神秘遗物本体的受击处理中，见 {@code EyeOfNebulaDodgeMixin}。</p>
 */
public final class EyeOfNebulaDodgeHandler {

    /** 物品数据里表示“关闭闪避”的键。 */
    public static final String NBT_DODGE_DISABLED = "enigmaticenhance:eye_of_nebula_dodge_disabled";

    /** 供通用 Ctrl+左键 物品开关使用。 */
    public static final ItemToggleHandler.Target TOGGLE_TARGET = new ItemToggleHandler.Target() {
        @Override
        public boolean matches(ItemStack stack) {
            if (stack == null || stack.isEmpty()) {
                return false;
            }
            return RingConfig.EYE_OF_NEBULA_ID.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
        }

        @Override
        public String nbtKey() {
            return NBT_DODGE_DISABLED;
        }

        @Override
        public String displayName() {
            return "星云之眼闪避";
        }

        @Override
        public boolean toggleAllowed() {
            return isFeatureEnabled() && RingConfig.eyeOfNebulaAllowToggle();
        }
    };

    private EyeOfNebulaDodgeHandler() {}

    public static boolean isFeatureEnabled() {
        return RingConfig.eyeOfNebulaDodgeControlEnabled();
    }

    /** 是否把这一件星云之眼的闪避关掉；缺模组/缺饰品/未写标记时返回 false。 */
    public static boolean isDodgeDisabled(ItemStack stack) {
        return stack != null && !stack.isEmpty() && ItemToggleHandler.isDisabled(stack, NBT_DODGE_DISABLED);
    }

    /** 是否应对该实体佩戴的星云之眼屏蔽闪避（供 Mixin 调用）。 */
    public static boolean isDodgeDisabled(LivingEntity entity, Item item) {
        if (!isFeatureEnabled() || entity == null || item == null) {
            return false;
        }
        if (!RingConfig.EYE_OF_NEBULA_ID.equals(ForgeRegistries.ITEMS.getKey(item))) {
            return false;
        }
        ItemStack stack = Superposition.getCurioStack(entity, item);
        return isDodgeDisabled(stack);
    }

    /** 测试/调试用：写入或清除关闭闪避标记。 */
    public static void setDodgeDisabled(ItemStack stack, boolean disabled) {
        ItemToggleHandler.setDisabled(stack, NBT_DODGE_DISABLED, disabled);
    }
}
