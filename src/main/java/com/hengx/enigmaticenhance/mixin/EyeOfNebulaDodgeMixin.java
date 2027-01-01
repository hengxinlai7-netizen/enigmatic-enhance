package com.hengx.enigmaticenhance.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.hengx.enigmaticenhance.EyeOfNebulaDodgeHandler;
import com.hengx.enigmaticenhance.Superposition;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

/**
 * 4.19.0:拦住星云之眼的闪避分支。
 *
 * <p>反编译依据（Enigmatic Legacy 2.30.1）：
 * {@code EnigmaticEventHandler#onEntityAttacked(LivingAttackEvent)} 里，
 * 闪避条件是方法内第 0 次 {@code SuperpositionHandler.hasCurio(player, EYE_OF_NEBULA)} 调用。
 * 这里只把这一个调用改成“戴着且没有被本模组关闭”。因此其它饰品判定、星云之眼的
 * 魔法加成/减免和主动技能都不受影响。</p>
 *
 * <p>本 Mixin 登记在可选配置中（{@code require = 0, expect = 0}），
 * 神秘遗物版本变化导致注入点不匹配时不会让游戏崩溃，只会退回本体原本的闪避行为。</p>
 */
@Mixin(targets = "com.aizistral.enigmaticlegacy.handlers.EnigmaticEventHandler")
public abstract class EyeOfNebulaDodgeMixin {

    @Redirect(
        method = "onEntityAttacked(Lnet/minecraftforge/event/entity/living/LivingAttackEvent;)V",
        at = @At(
            value = "INVOKE",
            target = "Lcom/aizistral/enigmaticlegacy/handlers/SuperpositionHandler;"
                + "hasCurio(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/Item;)Z",
            ordinal = 0),
        remap = false, require = 0, expect = 0)
    private boolean enigmaticenhance$eyeOfNebulaDodgeGate(LivingEntity entity, Item item) {
        boolean worn = Superposition.hasCurio(entity, item);
        if (!worn) {
            return false;
        }
        return !EyeOfNebulaDodgeHandler.isDodgeDisabled(entity, item);
    }
}
