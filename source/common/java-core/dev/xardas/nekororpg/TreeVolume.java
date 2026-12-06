package dev.xardas.nekororpg;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Dynamic Trees: Woodcutting XP by the wood that really fell (rule "times": "tree_volume", user 2026-12-04). The branch
 * radius alone paid the stump left after a cut higher up like a whole tree. Before a break the connected tree parts
 * (blocks matching a woodcutting rule with tree_volume) are recorded with their radius. Dynamic Trees does not fell
 * the tree during the break but a tick later (its FutureBreak), so the XP is given a few ticks after it: the recorded
 * parts that are gone count as Dynamic Trees counts wood, a branch of radius r is r * r / 64 of a log.
 */
public final class TreeVolume {
    public static final String TIMES = "tree_volume";
    /** At most this many tree blocks are looked at; the biggest Dynamic Trees trees stay well below it. */
    private static final int LIMIT = 8192;
    /** Ticks to wait for Dynamic Trees to fell the tree. */
    private static final int DELAY = 3;

    private record Snapshot(ServerLevel level, Map<BlockPos, Integer> radius) { }

    private static final class Pending {
        final ServerPlayer player;
        final Snapshot snapshot;
        final double xpPerLog;
        int ticks = DELAY;

        Pending(ServerPlayer player, Snapshot snapshot, double xpPerLog) {
            this.player = player;
            this.snapshot = snapshot;
            this.xpPerLog = xpPerLog;
        }
    }

    /** A record per destroyBlock call in progress (breaks inside breaks, from talents, get their own). */
    private static final Deque<Optional<Snapshot>> STACK = new ArrayDeque<>();
    private static final List<Pending> PENDING = new ArrayList<>();

    private TreeVolume() { }

    /** Before a player breaks a block (ServerPlayerGameModeMixin, destroyBlock HEAD). */
    public static void begin(ServerLevel level, BlockPos pos, BlockState state) {
        if (STACK.size() > 32) STACK.clear(); // a lost end() never piles up
        if (!part(state)) {
            STACK.push(Optional.empty());
            return;
        }
        Map<BlockPos, Integer> found = new HashMap<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        found.put(pos.immutable(), radius(state));
        open.add(pos.immutable());
        while (!open.isEmpty() && found.size() < LIMIT) {
            BlockPos at = open.poll();
            for (Direction d : Direction.values()) {
                BlockPos next = at.relative(d);
                if (found.containsKey(next) || !level.isLoaded(next)) continue;
                BlockState s = level.getBlockState(next);
                if (!part(s)) continue;
                found.put(next, radius(s));
                open.add(next);
            }
        }
        STACK.push(Optional.of(new Snapshot(level, found)));
    }

    /** After the break (destroyBlock RETURN). */
    public static void end() {
        if (!STACK.isEmpty()) STACK.pop();
    }

    /** The break in progress felled (or will fell) a tree: XP per log of the wood that is gone a few ticks later. */
    public static void later(ServerPlayer player, double xpPerLog) {
        Snapshot s = STACK.isEmpty() ? null : STACK.peek().orElse(null);
        if (s != null && PENDING.size() < 256) PENDING.add(new Pending(player, s, xpPerLog));
    }

    /** Every server tick of a player (ServerPlayerMixin): gives the XP of their trees that are due. */
    public static void tick(ServerPlayer player) {
        if (PENDING.isEmpty()) return;
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            if (p.player.isRemoved() && p.player != player) {
                it.remove(); // logged out or changed dimension; the new player object never matches
                continue;
            }
            if (p.player != player || --p.ticks > 0) continue;
            it.remove();
            Map<BlockPos, Integer> gone = new HashMap<>();
            for (Map.Entry<BlockPos, Integer> e : p.snapshot.radius().entrySet()) {
                if (!part(p.snapshot.level().getBlockState(e.getKey()))) gone.put(e.getKey(), e.getValue());
            }
            // a stump broken right after the cut above it: each block's wood counts once
            for (Pending other : PENDING) {
                if (other.snapshot.level() == p.snapshot.level()) other.snapshot.radius().keySet().removeAll(gone.keySet());
            }
            double logs = 0;
            for (int r : gone.values()) logs += r * r / 64.0;
            if (logs > 0) XpEvents.woodcutting(player, p.xpPerLog * logs);
        }
    }

    /** A block that a woodcutting rule with "times": "tree_volume" matches. */
    private static boolean part(BlockState state) {
        if (state.isAir()) return false;
        for (SkillsConfig.Rule rule : SkillsConfig.get().blocks(Skill.WOODCUTTING)) {
            if (TIMES.equals(rule.times()) && rule.match().test(state.getBlockHolder())) return true;
        }
        return false;
    }

    /** The "radius" of a branch; 0 for trunk shells, which only wrap the thick branch in their middle. */
    private static int radius(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty i && p.getName().equals("radius")) return state.getValue(i);
        }
        return 0;
    }
}
