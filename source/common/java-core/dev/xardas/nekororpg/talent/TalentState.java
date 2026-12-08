package dev.xardas.nekororpg.talent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import dev.xardas.nekororpg.Skill;

/**
 * One player's learned talents: rank of each, and the ones he switched off. Used by the server (RpgPlayer) and,
 * with what the server sent, by the player's own game (faster breaking is worked out on both sides).
 */
public final class TalentState {
    /** A learned, switched-on talent that exists in the current talents.json. */
    public record Active(TalentDef def, int rank) {
        public double value() {
            return def.value * rank;
        }
    }

    private final Map<String, Integer> ranks = new HashMap<>();
    private final Set<String> off = new HashSet<>();
    private Talents builtFor;
    private Map<String, List<Active>> byEffect = Map.of();

    public int rank(String id) {
        return ranks.getOrDefault(id, 0);
    }

    public boolean isOn(String id) {
        return !off.contains(id);
    }

    public void setRank(String id, int rank) {
        if (rank <= 0) ranks.remove(id);
        else ranks.put(id, rank);
        builtFor = null;
    }

    public void setOn(String id, boolean on) {
        if (on) off.remove(id);
        else off.add(id);
        builtFor = null;
    }

    /** Takes back every talent of a skill. */
    public void clear(Talents talents, Skill skill) {
        for (TalentDef def : talents.of(skill)) {
            ranks.remove(def.id);
            off.remove(def.id);
        }
        builtFor = null;
    }

    /** Points spent in a skill, by the current costs (removed talents give their points back). */
    public int spent(Talents talents, Skill skill) {
        int sum = 0;
        for (TalentDef def : talents.of(skill)) sum += def.spent(rank(def.id));
        return sum;
    }

    public List<Active> active(Talents talents, String effect) {
        if (builtFor != talents) {
            Map<String, List<Active>> map = new HashMap<>();
            for (TalentDef def : talents.all()) {
                int rank = Math.min(rank(def.id), def.ranks);
                if (rank > 0 && isOn(def.id) && def.blocked.isEmpty()) map.computeIfAbsent(def.effect, e -> new ArrayList<>()).add(new Active(def, rank));
            }
            byEffect = map;
            builtFor = talents;
        }
        return byEffect.getOrDefault(effect, List.of());
    }

    /** The summed strength of an effect over the talents that pass the filter. */
    public double total(Talents talents, String effect, Predicate<TalentDef> filter) {
        double sum = 0;
        for (Active a : active(talents, effect)) if (filter.test(a.def())) sum += a.value();
        return sum;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        CompoundTag r = new CompoundTag();
        ranks.forEach(r::putInt);
        ListTag o = new ListTag();
        off.forEach(id -> o.add(StringTag.valueOf(id)));
        tag.put("ranks", r);
        tag.put("off", o);
        return tag;
    }

    public void load(CompoundTag tag) {
        ranks.clear();
        off.clear();
        CompoundTag r = tag.getCompound("ranks");
        for (String id : r.getAllKeys()) if (r.getInt(id) > 0) ranks.put(id, r.getInt(id));
        ListTag o = tag.getList("off", Tag.TAG_STRING);
        for (int i = 0; i < o.size(); i++) off.add(o.getString(i));
        builtFor = null;
    }

    public void copyFrom(TalentState other) {
        load(other.save());
    }
}
