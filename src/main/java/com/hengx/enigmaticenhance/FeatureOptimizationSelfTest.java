package com.hengx.enigmaticenhance;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only runs with -Denigmaticenhance.selftest=featureopt. */
@Mod.EventBusSubscriber(modid = EnigmaticEnhance.MODID)
public final class FeatureOptimizationSelfTest {
    private static int passed, failed;
    private static void check(String name, boolean valid) {
        if (valid) passed++; else failed++;
        System.out.println("[FeatureOpt] " + (valid ? "PASS " : "FAIL ") + name);
    }
    @SubscribeEvent
    public static void run(ServerStartedEvent event) {
        if (!"featureopt".equals(System.getProperty("enigmaticenhance.selftest"))) return;
        var level = event.getServer().overworld();
        var oldList = RingConfig.OMNI_ATTRIBUTE_BLACKLIST.get();
        boolean oldEnabled = RingConfig.OMNI_ENABLED.get();
        boolean oldAttach = RingConfig.OMNI_ATTACH_TO_PLAYERS.get();
        try {
            var mutable = new ArrayList<String>(List.of(" MINECRAFT:GENERIC.MAX_HEALTH ", "minecraft:generic.max_health", "bad id", ""));
            RingConfig.OMNI_ATTRIBUTE_BLACKLIST.set(mutable);
            var first = RingConfig.omniAttributeBlacklist();
            check("blacklist normalization and invalid IDs", first.equals(Set.of("minecraft:generic.max_health")));
            check("unchanged blacklist reuses snapshot", first == RingConfig.omniAttributeBlacklist());
            boolean immutable = false;
            try { first.clear(); } catch (UnsupportedOperationException expected) { immutable = true; }
            check("blacklist is immutable", immutable);
            mutable.add("minecraft:generic.attack_damage");
            check("in-place config edit detected", RingConfig.omniAttributeBlacklist().contains("minecraft:generic.attack_damage"));
            RingConfig.OMNI_ATTRIBUTE_BLACKLIST.set(List.of());
            check("replacement config clears blacklist", RingConfig.omniAttributeBlacklist().isEmpty());
            RingConfig.OMNI_ENABLED.set(true);
            RingConfig.OMNI_ATTACH_TO_PLAYERS.set(true);
            var players = List.of(new FakePlayer(level, new GameProfile(UUID.randomUUID(), "feature_opt_a")),
                new FakePlayer(level, new GameProfile(UUID.randomUUID(), "feature_opt_b")));
            var omni = OmniAttribute.getOrNull();
            check("omni attribute registered", omni != null);
            for (var player : players) {
                player.getAttribute(omni).addTransientModifier(new AttributeModifier(UUID.randomUUID(), "feature test", 0.2, AttributeModifier.Operation.ADDITION));
            }
            for (int tick=1; tick<=10; tick++) {
                for (var player : players) {
                    player.tickCount=tick;
                    OmniAttributeApplier.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
                }
            }
            for (var player : players) {
                check("multiplayer omni update " + player.getGameProfile().getName(), Math.abs(player.getMaxHealth()-24.0)<1e-5);
            }
            RingConfig.OMNI_ATTRIBUTE_BLACKLIST.set(List.of("minecraft:generic.max_health"));
            for (var player : players) {
                player.tickCount=20;
                OmniAttributeApplier.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
                check("blacklist removes existing modifier " + player.getGameProfile().getName(), player.getMaxHealth()==20.0F);
            }
            RingConfig.OMNI_ATTRIBUTE_BLACKLIST.set(List.of());
            var player = players.get(0);
            player.tickCount=30;
            OmniAttributeApplier.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            check("removing blacklist restores modifier", Math.abs(player.getMaxHealth()-24.0)<1e-5);
            RingConfig.OMNI_ENABLED.set(false);
            player.tickCount=40;
            OmniAttributeApplier.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            check("disable cleans old modifier", player.getMaxHealth()==20.0F);
            RingConfig.OMNI_ENABLED.set(true);
            player.tickCount=50;
            OmniAttributeApplier.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            RingConfig.OMNI_ATTACH_TO_PLAYERS.set(false);
            player.tickCount=60;
            OmniAttributeApplier.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            check("attach off cleans old modifier", player.getMaxHealth()==20.0F);
            var manager = new RecipeManager();
            var recipe = new SmeltingRecipe(new ResourceLocation("featuretest", "iron"), "", CookingBookCategory.MISC,
                Ingredient.of(Items.IRON_ORE), new ItemStack(Items.IRON_INGOT), 0, 20);
            manager.replaceRecipes(List.of(recipe));
            Method products = AutoSmeltHandler.class.getDeclaredMethod("smeltingProducts", RecipeManager.class, net.minecraft.core.RegistryAccess.class);
            products.setAccessible(true);
            var iron = (Set<?>)products.invoke(null, manager, level.registryAccess());
            check("smelting product membership", iron.contains(Items.IRON_INGOT) && !iron.contains(Items.IRON_ORE));
            check("smelting snapshot reused", iron == products.invoke(null, manager, level.registryAccess()));
            manager.replaceRecipes(List.of());
            AutoSmeltHandler.onRecipeReload(null);
            check("recipe reload invalidates same manager", ((Set<?>)products.invoke(null, manager, level.registryAccess())).isEmpty());
            var otherManager = new RecipeManager();
            otherManager.replaceRecipes(List.of(recipe));
            check("new recipe manager invalidates cache", ((Set<?>)products.invoke(null, otherManager, level.registryAccess())).contains(Items.IRON_INGOT));
            AutoSmeltHandler.onServerStopped(null);
            check("actual world smelting outputs still classified", AutoSmeltHandler.isSmeltingProduct(level, new ItemStack(Items.IRON_INGOT)));
            var mist = new ItemStack(ModItems.historyMistOrNull());
            var records = new ListTag();
            var record = new CompoundTag();
            record.putString("Attribute", "minecraft:generic.max_health"); record.putDouble("Amount", 5);
            records.add(record); mist.getOrCreateTag().put(HistoryMistHandler.RECORDS_KEY, records);
            Method fromStack = BagHudEffects.class.getDeclaredMethod("historyMist", ItemStack.class);
            fromStack.setAccessible(true);
            check("HUD stack path matches record formatting", fromStack.invoke(null, mist).equals(BagHudEffects.mistEntries(HistoryMistHandler.readRecords(mist))));
            check("HUD empty stack handled", fromStack.invoke(null, ItemStack.EMPTY) instanceof List<?> result && result.size()==1);
            for (var p : players) p.discard();
        } catch (Throwable t) {
            failed++; t.printStackTrace();
        } finally {
            RingConfig.OMNI_ATTRIBUTE_BLACKLIST.set(oldList);
            RingConfig.OMNI_ENABLED.set(oldEnabled);
            RingConfig.OMNI_ATTACH_TO_PLAYERS.set(oldAttach);
            AutoSmeltHandler.onServerStopped(null);
            System.out.println("[FeatureOpt] RESULT passed="+passed+" failed="+failed);
            event.getServer().execute(() -> event.getServer().getCommands().performPrefixedCommand(event.getServer().createCommandSourceStack(), "stop"));
        }
    }
}
