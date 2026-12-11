package com.hengx.enigmaticenhance;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 「本次挖掘」的一次性标记 + 产物去重双保险。
 * <p>
 * 作用域是 <b>(维度, 方块坐标, gameTick)</b> —— 也就是"同一个方块在同一 tick 里的这一次破坏"。
 * 只保留最近一次调用的 gameTick;tick 变化时清空,不会影响别处的正常掉落。
 * <ul>
 * <li><b>一次性标记</b>({@code seenInputs}):同一个 {@link ItemStack} <b>实例</b>只会被替换一次。
 *     若同一段代码/另一个模组把同一个堆再喂进管线一次,第二次原样返回 ⇒ 不会出现"熔炼两次"。</li>
 * <li><b>产物去重</b>({@code producedInstances} + {@code producedCounts}):本模组这次挖掘已经产出的东西,
 *     又被当成输入喂回来时不再熔炼(键 = 物品 id + 数量,按实例和按值各记一份)。
 *     防止 A→B→C 的连锁(例如砂砾/圆石这种"产物本身还能再熔炼"的配方被连熔两次)。</li>
 * </ul>
 */
public final class AutoSmeltLedger {

    private static final ResourceLocation DEFAULT_DIMENSION = new ResourceLocation("minecraft", "overworld");
    private static final Map<ResourceLocation, Long2ObjectOpenHashMap<Session>> SESSIONS = new HashMap<>();
    private static boolean hasSessionTick;
    private static long sessionTick;

    private AutoSmeltLedger() {}

    /** 取(或建立)当前 tick、当前方块的会话;仅在 tick 变化时清空旧会话。 */
    public static Session session(Level level, BlockPos pos) {
        long tick = level == null ? 0L : level.getGameTime();
        ResourceLocation dimension = dimensionOf(level);
        // 旧实现每次都移除 tick 不同的会话,因此这里也保持全局 tick 切换语义:
        // 即使跨维度调用的时钟不同或时间回退,也不能复用之前的账本。
        if (!hasSessionTick || sessionTick != tick) {
            SESSIONS.clear();
            sessionTick = tick;
            hasSessionTick = true;
        }
        Long2ObjectOpenHashMap<Session> positions = SESSIONS.get(dimension);
        if (positions == null) {
            positions = new Long2ObjectOpenHashMap<>();
            SESSIONS.put(dimension, positions);
        }
        long position = pos.asLong();
        Session session = positions.get(position);
        if (session == null) {
            session = new Session();
            positions.put(position, session);
        }
        return session;
    }

    /** 自检用:清空(测完不留下状态)。 */
    public static void reset() {
        SESSIONS.clear();
        hasSessionTick = false;
    }

    private static ResourceLocation dimensionOf(Level level) {
        if (level == null) {
            return DEFAULT_DIMENSION;
        }
        try {
            return level.dimension().location();
        }
        catch (Throwable t) {
            // 极端早期:退回对象身份,保证不同维度的会话不会互相串
            return new ResourceLocation("enigmaticenhance", "unknown_" + System.identityHashCode(level));
        }
    }

    /** 一个方块一次破坏的账本。 */
    public static final class Session {

        private final Set<ItemStack> seenInputs = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Set<ItemStack> producedInstances = Collections.newSetFromMap(new IdentityHashMap<>());
        // 注册表 id + 数量仍是按值去重的全部条件(NBT 不参与),数量用原始 int 避免装箱。
        // HashMap 的 null 键对应旧实现的 "unknown",保留未注册物品之间的原有匹配行为。
        private final Map<ResourceLocation, IntSet> producedCounts = new HashMap<>();

        Session() {}

        /** 这个输入实例是不是已经处理过了(第一次调用返回 false 并登记)。 */
        public boolean alreadySeen(ItemStack input) {
            return !this.seenInputs.add(input);
        }

        /** 这个输入是不是本模组这次挖掘刚产出的东西(是 ⇒ 不许再熔一次)。 */
        public boolean isOurProduct(ItemStack input) {
            if (input == null || input.isEmpty()) {
                return false;
            }
            if (this.producedInstances.contains(input)) {
                return true;
            }
            ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(input.getItem());
            IntSet counts = this.producedCounts.get(id);
            return counts != null && counts.contains(input.getCount());
        }

        /** 登记产出的堆。 */
        public void recordProduced(ItemStack produced) {
            if (produced == null || produced.isEmpty()) {
                return;
            }
            this.producedInstances.add(produced);
            ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(produced.getItem());
            IntSet counts = this.producedCounts.get(id);
            if (counts == null) {
                counts = new IntOpenHashSet();
                this.producedCounts.put(id, counts);
            }
            counts.add(produced.getCount());
        }
    }
}
