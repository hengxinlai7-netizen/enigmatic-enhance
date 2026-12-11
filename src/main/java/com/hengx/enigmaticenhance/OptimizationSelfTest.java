package com.hengx.enigmaticenhance;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Opt-in integration checks: -Denigmaticenhance.selftest=optimization. */
public final class OptimizationSelfTest {
    private static int passed;
    private static int failed;

    private OptimizationSelfTest() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.register(OptimizationSelfTest.class);
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        try {
            ServerLevel level = event.getServer().overworld();
            level.getChunk(0, 0);
            checkEditor(level);
            checkPackets();
            checkLedger(level, event.getServer().getLevel(net.minecraft.world.level.Level.END));
            checkReflection();
            ItemRegistrationSelfTest.run(level);
            EffectLifecycleSelfTest.run(level);
            FakePlayer bedtimePlayer = new FakePlayer(level,
                new GameProfile(UUID.randomUUID(), "ea_bedtime_test"));
            boolean bedtimeDebug = RingConfig.DEBUG_LOG.get();
            try {
                RingConfig.DEBUG_LOG.set(true);
                check("bedtime reading full regression", BedtimeReadingSelfTest.run(level, bedtimePlayer));
            }
            finally {
                RingConfig.DEBUG_LOG.set(bedtimeDebug);
                bedtimePlayer.discard();
            }
        }
        catch (Throwable error) {
            failed++;
            error.printStackTrace();
        }
        finally {
            AutoSmeltLedger.reset();
            System.out.println("[OptimizationSelfTest] RESULT passed=" + passed + " failed=" + failed);
            event.getServer().execute(() -> event.getServer().getCommands().performPrefixedCommand(
                event.getServer().createCommandSourceStack(), "stop"));
        }
    }

    private static void checkEditor(ServerLevel level) {
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ea_opt_test"));
        player.setPos(8, 100, 8);
        Zombie target = EntityType.ZOMBIE.create(level);
        if (target == null) throw new AssertionError("Cannot create target");
        target.setPos(10, 100, 8);
        level.addFreshEntity(target);
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.VALUE_EDITOR.get()));
            player.containerMenu = new ValueEditorMenu(1, target.getId());
            check("editor rejects survival player", ValueEditorPacket.authorizedTarget(player, target.getId(), 1) == null);
            player.setGameMode(GameType.CREATIVE);
            check("editor accepts authorized near target", ValueEditorPacket.authorizedTarget(player, target.getId(), 1) == target);
            check("editor rejects mismatched target", ValueEditorPacket.authorizedTarget(player, player.getId(), 1) == null);
            check("editor rejects NaN", ValueEditorPacket.authorizedTarget(player, target.getId(), Double.NaN) == null);
            check("editor rejects positive infinity", ValueEditorPacket.authorizedTarget(player, target.getId(), Double.POSITIVE_INFINITY) == null);
            check("editor rejects negative infinity", ValueEditorPacket.authorizedTarget(player, target.getId(), Double.NEGATIVE_INFINITY) == null);
            target.setPos(17, 100, 8);
            check("editor rejects distant AI target", ValueEditorPacket.authorizedTarget(player, target.getId(), 0) == null);
            target.setPos(16, 100, 8);
            check("editor accepts distance boundary", ValueEditorPacket.authorizedTarget(player, target.getId(), 0) == target);
            target.setPos(10, 100, 8);
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            check("editor rejects absent tool", ValueEditorPacket.authorizedTarget(player, target.getId(), 0) == null);
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.VALUE_EDITOR.get()));
            player.containerMenu = player.inventoryMenu;
            check("editor rejects closed menu", ValueEditorPacket.authorizedTarget(player, target.getId(), 0) == null);
        }
        finally {
            target.discard();
            player.containerMenu = player.inventoryMenu;
        }
    }

    private static void checkPackets() {
        for (int size : new int[] {-1, 513, Integer.MAX_VALUE}) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buf.writeVarInt(size);
                boolean rejected = false;
                try { EnigmaticNetwork.BagHudPacket.decode(buf); }
                catch (DecoderException expected) { rejected = true; }
                check("HUD rejects count " + size, rejected);
            }
            finally { buf.release(); }
        }
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        FriendlyByteBuf copy = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var packet = new EnigmaticNetwork.BagHudPacket(List.of(
                new BagHudEffects.Entry("enigmaticenhance:test", "baghud.effect.test", "1", true, "detail")));
            EnigmaticNetwork.BagHudPacket.encode(packet, buf);
            EnigmaticNetwork.BagHudPacket.encode(EnigmaticNetwork.BagHudPacket.decode(buf), copy);
            buf.readerIndex(0);
            check("HUD valid packet roundtrip", buf.equals(copy));
        }
        finally { buf.release(); copy.release(); }
    }

    private static void checkLedger(ServerLevel level, ServerLevel other) {
        AutoSmeltLedger.reset();
        BlockPos pos = new BlockPos(200, 100, 200);
        var first = AutoSmeltLedger.session(level, pos);
        check("ledger shares same tick position", first == AutoSmeltLedger.session(level, pos));
        check("ledger separates positions", first != AutoSmeltLedger.session(level, pos.east()));
        ItemStack input = new ItemStack(Items.IRON_ORE);
        check("ledger first input accepted", !first.alreadySeen(input));
        check("ledger repeated input rejected", first.alreadySeen(input));
        ItemStack output = new ItemStack(Items.STONE, 2);
        first.recordProduced(output);
        check("ledger product identity", first.isOurProduct(output));
        check("ledger product value", first.isOurProduct(output.copy()));
        check("ledger different count accepted", !first.isOurProduct(new ItemStack(Items.STONE, 3)));
        long time = level.getGameTime();
        var worldData = level.getServer().getWorldData().overworldData();
        worldData.setGameTime(time + 1);
        try { check("ledger expires on tick change", first != AutoSmeltLedger.session(level, pos)); }
        finally { worldData.setGameTime(time); }
        check("ledger rollback starts new session", first != AutoSmeltLedger.session(level, pos));
        if (other != null) {
            check("ledger dimension clocks synchronized", other.getGameTime() == time);
            var current = AutoSmeltLedger.session(level, pos);
            check("ledger separates dimensions", current != AutoSmeltLedger.session(other, pos));
            check("ledger retains same-tick first dimension", current == AutoSmeltLedger.session(level, pos));
        }
    }

    private static void checkReflection() throws Exception {
        Method invoke = BookEffects.class.getDeclaredMethod("invokePublicNoArg", Object.class, String.class);
        invoke.setAccessible(true);
        MutableParameter parameter = new MutableParameter();
        check("reflection first read", Integer.valueOf(1).equals(invoke.invoke(null, parameter, "getValue")));
        parameter.value = 42;
        check("reflection reads updated value", Integer.valueOf(42).equals(invoke.invoke(null, parameter, "getValue")));
        check("reflection missing method fallback", invoke.invoke(null, parameter, "missing") == null);
        check("reflection missing method cached fallback", invoke.invoke(null, parameter, "missing") == null);
        check("reflection null target fallback", invoke.invoke(null, null, "getValue") == null);
    }

    public static final class MutableParameter {
        public int value = 1;
        public int getValue() { return value; }
    }

    private static void check(String name, boolean condition) {
        if (condition) passed++; else failed++;
        System.out.println("[OptimizationSelfTest] " + (condition ? "PASS " : "FAIL ") + name);
    }
}
