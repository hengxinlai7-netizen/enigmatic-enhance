package com.hengx.enigmaticenhance;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Internal effect mutations retain vanilla attribute, dirty-state and packet callbacks. */
public final class ModEffectGuard {
    public static final ThreadLocal<Boolean> ALLOW_REMOVE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private ModEffectGuard() {}

    /** Preserve the original immunity bypass while dispatching the normal add/update callback. */
    public static void forceApply(LivingEntity entity, MobEffectInstance instance) {
        if (entity == null || instance == null || entity.level().isClientSide) {
            return;
        }
        MobEffectInstance previous = entity.getActiveEffectsMap().put(instance.getEffect(), instance);
        if (previous == null) {
            invoke(Hooks.ADDED, entity, instance, null);
        }
        else {
            invoke(Hooks.UPDATED, entity, instance, true, null);
        }
    }

    public static void removeEffect(LivingEntity entity, MobEffect effect) {
        if (entity == null || effect == null) {
            return;
        }
        boolean previous = ALLOW_REMOVE.get();
        ALLOW_REMOVE.set(Boolean.TRUE);
        try {
            entity.removeEffect(effect);
            // Keep the existing forced-removal guarantee if another mod cancels the event.
            // Unlike a bare map.remove, this also runs attribute cleanup and sends removal packets.
            MobEffectInstance remaining = entity.getActiveEffectsMap().remove(effect);
            if (remaining != null) {
                invoke(Hooks.REMOVED, entity, remaining);
            }
        }
        finally {
            ALLOW_REMOVE.set(previous);
        }
    }

    /** Resolve once; both development names and 1.20.1 production SRG names are supported. */
    private static final class Hooks {
        static final Method ADDED = find("onEffectAdded", "m_142540_", MobEffectInstance.class, Entity.class);
        static final Method UPDATED = find("onEffectUpdated", "m_141973_", MobEffectInstance.class, boolean.class, Entity.class);
        static final Method REMOVED = find("onEffectRemoved", "m_7285_", MobEffectInstance.class);

        private static Method find(String development, String production, Class<?>... parameters) {
            for (String name : new String[] {development, production}) {
                try {
                    Method method = LivingEntity.class.getDeclaredMethod(name, parameters);
                    method.setAccessible(true);
                    return method;
                }
                catch (NoSuchMethodException ignored) {
                    // Try the alternate mapping name.
                }
            }
            throw new IllegalStateException("Missing effect lifecycle hook: " + development);
        }
    }

    private static void invoke(Method method, LivingEntity entity, Object... arguments) {
        try {
            method.invoke(entity, arguments);
        }
        catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot access effect lifecycle hook", e);
        }
        catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            if (e.getCause() instanceof Error error) throw error;
            throw new IllegalStateException("Effect lifecycle callback failed", e.getCause());
        }
    }
}
