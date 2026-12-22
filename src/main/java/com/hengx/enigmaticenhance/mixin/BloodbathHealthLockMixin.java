package com.hengx.enigmaticenhance.mixin;

import com.hengx.enigmaticenhance.BloodbathHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 只限制向上写入的真实生命值。伤害仍由原版结算，治疗与直接写血共用动态上限；
 * 不再读取或同步任何假血池。
 */
@Mixin(LivingEntity.class)
public class BloodbathHealthLockMixin {

    private static final ThreadLocal<Boolean> ALLOW_WRITE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(method = "m_21153_(F)V", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void enigmaticenhance$capHealing(float requested, CallbackInfo ci) {
        try {
            if (ALLOW_WRITE.get().booleanValue() || !((Object) this instanceof ServerPlayer player)) {
                return;
            }
            float current = player.getHealth();
            // 初始化、致死、复活以及所有降血写入保留原值；tick 会处理已超上限的旧血量。
            if (!(current > 0.0F && requested > current) || !player.isAlive()
                || !BloodbathHandler.lockActive(player)) {
                return;
            }
            float cap = BloodbathHandler.lockValue(player);
            if (!(cap > 0.0F && requested > cap)) {
                return;
            }
            ALLOW_WRITE.set(Boolean.TRUE);
            try {
                player.setHealth(cap);
            }
            finally {
                ALLOW_WRITE.set(Boolean.FALSE);
            }
            ci.cancel();
        }
        catch (RuntimeException | LinkageError ignored) {
            // 保持原版写入链，避免可选兼容逻辑破坏实体生命系统。
        }
    }
}
