package com.hengx.enigmaticenhance;

import com.mojang.authlib.GameProfile;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import top.theillusivec4.curios.api.SlotContext;

/** Invoked only by the opt-in optimization integration suite. */
public final class ItemRegistrationSelfTest {
    private ItemRegistrationSelfTest() {}

    static void run(ServerLevel level) {
        checkPotions();
        checkConfigurationSnapshots();
        checkAmulet(level);
    }

    private static void checkPotions() {
        var potions = CreativeTabContents.potionStacks();
        check("nine distinct custom potion variants", potions.size() == 9);
        Set<String> variants = new HashSet<>();
        for (ItemStack stack : potions) {
            var potion = PotionUtils.getPotion(stack);
            check("custom potion has effect", !potion.getEffects().isEmpty());
            variants.add(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem())
                + "/" + net.minecraftforge.registries.ForgeRegistries.POTIONS.getKey(potion));
        }
        check("potion variants unique", variants.size() == 9);
        var items = CreativeTabContents.items();
        check("base creative list has no duplicate items", new HashSet<>(items).size() == items.size());
        check("base creative list has no empty potion placeholders", !items.contains(Items.POTION));
    }

    private static void checkConfigurationSnapshots() {
        var oldDisabled = ItemConfig.DISABLED_ITEM_IDS.get();
        var oldBlacklist = ItemConfig.EARTH_AMULET_EFFECT_BLACKLIST.get();
        try {
            ItemConfig.DISABLED_ITEM_IDS.set(List.of(" ENIGMATICENHANCE:PURE_RUNE "));
            var first = ItemConfig.disabledItemIds();
            check("disabled item ID normalization", first.contains("enigmaticenhance:pure_rune"));
            check("disabled IDs reuse unchanged snapshot", first == ItemConfig.disabledItemIds());
            boolean readOnly = false;
            try { first.clear(); } catch (UnsupportedOperationException expected) { readOnly = true; }
            check("disabled IDs snapshot immutable", readOnly);
            ItemConfig.DISABLED_ITEM_IDS.set(List.of("enigmaticenhance:earth_bottle"));
            check("config update visible immediately", ItemConfig.isItemDisabled("enigmaticenhance:earth_bottle")
                && !ItemConfig.isItemDisabled("enigmaticenhance:pure_rune"));
            check("old config snapshot remains stable", first.contains("enigmaticenhance:pure_rune")
                && !first.contains("enigmaticenhance:earth_bottle"));
            ItemConfig.EARTH_AMULET_EFFECT_BLACKLIST.set(List.of(" MINECRAFT:SPEED "));
            var blacklist = ItemConfig.earthAmuletBlacklistedEffects();
            check("effect blacklist includes configured IDs", blacklist.contains("minecraft:speed"));
            check("effect blacklist retains builtins", blacklist.contains("minecraft:resistance"));
            check("effect blacklist reuses unchanged snapshot", blacklist == ItemConfig.earthAmuletBlacklistedEffects());
            ItemConfig.EARTH_AMULET_EFFECT_BLACKLIST.set(List.of());
            check("effect blacklist update retains builtins only", !ItemConfig.isEffectBlacklisted("minecraft:speed")
                && ItemConfig.isEffectBlacklisted("minecraft:resistance"));
        }
        finally {
            ItemConfig.DISABLED_ITEM_IDS.set(oldDisabled);
            ItemConfig.EARTH_AMULET_EFFECT_BLACKLIST.set(oldBlacklist);
        }
    }

    private static void checkAmulet(ServerLevel level) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "ea_item_test");
        FakePlayer player = new FakePlayer(level, profile);
        FakePlayer respawn = new FakePlayer(level, profile);
        UUID modifierId = UUID.nameUUIDFromBytes("enigmaticenhance:amulet_health_boost"
            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try {
            ItemStack amulet = new ItemStack(ModItems.EARTH_AMULET.get());
            amulet = EarthAmuletData.withHead(amulet, EarthAmuletData.HEAD_DRAGON);
            check("head predicate accepts stored head", EarthAmuletData.hasHead(amulet, EarthAmuletData.HEAD_DRAGON));
            check("head predicate rejects missing head", !EarthAmuletData.hasHead(amulet, EarthAmuletData.HEAD_ZOMBIE));
            check("head predicate handles empty item", !EarthAmuletData.hasHead(ItemStack.EMPTY, EarthAmuletData.HEAD_DRAGON));
            double baseMax = player.getMaxHealth();
            EarthAmuletHandler.applyPermanentHealthBonus(player, 4);
            var attribute = player.getAttribute(Attributes.MAX_HEALTH);
            var first = attribute.getModifier(modifierId);
            check("amulet health bonus applied", first != null && player.getMaxHealth() == baseMax + 4);
            EarthAmuletHandler.applyPermanentHealthBonus(player, 4);
            check("amulet unchanged modifier preserved", first == attribute.getModifier(modifierId));
            check("amulet health modifier is transient", !attribute.save().toString().contains("enigmaticenhance:amulet_health_boost"));
            attribute.removeModifier(modifierId);
            EarthAmuletHandler.applyPermanentHealthBonus(player, 4);
            check("amulet repairs externally removed modifier", attribute.getModifier(modifierId) != null);
            EarthAmuletHandler.applyPermanentHealthBonus(respawn, 4);
            check("same UUID replacement receives bonus", respawn.getAttribute(Attributes.MAX_HEALTH).getModifier(modifierId) != null);
            ((EarthAmuletItem) amulet.getItem()).onUnequip(new SlotContext("charm", player, 0, false, true), ItemStack.EMPTY, amulet);
            check("amulet unequip removes health bonus", attribute.getModifier(modifierId) == null && player.getMaxHealth() == baseMax);
            attribute.addPermanentModifier(new AttributeModifier(modifierId, "enigmaticenhance:amulet_health_boost", 4,
                AttributeModifier.Operation.ADDITION));
            EarthAmuletHandler.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            check("amulet tick removes legacy bonus when absent", attribute.getModifier(modifierId) == null);
        }
        finally { player.discard(); respawn.discard(); }
    }

    private static void check(String name, boolean condition) {
        System.out.println("[ItemEffectSelfTest] " + (condition ? "PASS " : "FAIL ") + name);
        if (!condition) throw new AssertionError(name);
    }
}
