package dev.xardas.nekororpg.placed;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;

/**
 * Blocks of one chunk that a player placed: packed position to the game time it was placed. Saved with the chunk
 * (NeoForge data attachment / Fabric attachment) as a flat list of position, time pairs.
 */
public final class PlacedData {
    public static final Codec<PlacedData> CODEC = Codec.LONG.listOf().xmap(PlacedData::fromList, PlacedData::toList);

    final Long2LongOpenHashMap marks = new Long2LongOpenHashMap();

    public PlacedData() {
        marks.defaultReturnValue(Long.MIN_VALUE);
    }

    public boolean isEmpty() {
        return marks.isEmpty();
    }

    private static PlacedData fromList(List<Long> list) {
        PlacedData data = new PlacedData();
        for (int i = 0; i + 1 < list.size(); i += 2) data.marks.put((long) list.get(i), (long) list.get(i + 1));
        return data;
    }

    private List<Long> toList() {
        List<Long> out = new ArrayList<>(marks.size() * 2);
        for (Long2LongMap.Entry e : marks.long2LongEntrySet()) {
            out.add(e.getLongKey());
            out.add(e.getLongValue());
        }
        return out;
    }

    /** Remembers a block; over the limit the oldest marks (and those older than forgetTicks) go first. */
    void put(long pos, long time, int limit, long forgetTicks) {
        marks.put(pos, time);
        if (marks.size() <= limit) return;
        marks.long2LongEntrySet().removeIf(e -> time - e.getLongValue() > forgetTicks);
        while (marks.size() > limit) {
            long oldestPos = 0, oldest = Long.MAX_VALUE;
            for (Long2LongMap.Entry e : marks.long2LongEntrySet()) {
                if (e.getLongValue() < oldest) {
                    oldest = e.getLongValue();
                    oldestPos = e.getLongKey();
                }
            }
            marks.remove(oldestPos);
        }
    }

    /** Whether the block was placed (and not forgotten yet), without removing the mark. */
    boolean has(long pos, long time, long forgetTicks) {
        long placed = marks.get(pos);
        return placed != Long.MIN_VALUE && time - placed <= forgetTicks;
    }

    /** Whether the block was placed (and not forgotten yet); the mark is removed either way. */
    boolean take(long pos, long time, long forgetTicks) {
        long placed = marks.remove(pos);
        return placed != Long.MIN_VALUE && time - placed <= forgetTicks;
    }
}
