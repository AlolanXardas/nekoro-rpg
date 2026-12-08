package dev.xardas.nekororpg;

import java.util.regex.Pattern;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** One "match" of a config rule: an id, a #tag, or an id with * (any text). */
public final class Match {
    private final ResourceLocation id;
    private final TagKey<Block> blockTag;
    private final TagKey<Item> itemTag;
    private final TagKey<net.minecraft.world.entity.EntityType<?>> entityTag;
    private final TagKey<net.minecraft.world.damagesource.DamageType> damageTag;
    private final Pattern pattern;

    private Match(ResourceLocation id, ResourceLocation tag, Pattern pattern) {
        this.id = id;
        this.blockTag = tag == null ? null : TagKey.create(Registries.BLOCK, tag);
        this.itemTag = tag == null ? null : TagKey.create(Registries.ITEM, tag);
        this.entityTag = tag == null ? null : TagKey.create(Registries.ENTITY_TYPE, tag);
        this.damageTag = tag == null ? null : TagKey.create(Registries.DAMAGE_TYPE, tag);
        this.pattern = pattern;
    }

    /** null for an empty or broken text (logged). */
    public static Match parse(String text) {
        text = text.trim();
        if (text.isEmpty()) return null;
        try {
            if (text.startsWith("#")) return new Match(null, ResourceLocation.parse(text.substring(1)), null);
            if (text.contains("*")) {
                String regex = ("\\Q" + text.replace("*", "\\E.*\\Q") + "\\E").replace("\\Q\\E", "");
                if (!text.contains(":")) regex = "minecraft:" + regex;
                return new Match(null, null, Pattern.compile(regex));
            }
            return new Match(ResourceLocation.parse(text), null, null);
        } catch (Exception e) {
            NekoroRPG.LOGGER.warn("Nekoro RPG: \"{}\" is not a valid id, #tag or pattern", text);
            return null;
        }
    }

    public boolean test(Holder<Block> block) {
        if (blockTag != null) return block.is(blockTag);
        return test(block.unwrapKey().map(k -> k.location()).orElse(null));
    }

    public boolean testItem(Holder<Item> item) {
        if (itemTag != null) return item.is(itemTag);
        return test(item.unwrapKey().map(k -> k.location()).orElse(null));
    }

    public boolean testEntity(Holder<net.minecraft.world.entity.EntityType<?>> type) {
        if (entityTag != null) return type.is(entityTag);
        return test(type.unwrapKey().map(k -> k.location()).orElse(null));
    }

    public boolean testDamage(Holder<net.minecraft.world.damagesource.DamageType> type) {
        if (damageTag != null) return type.is(damageTag);
        return test(type.unwrapKey().map(k -> k.location()).orElse(null));
    }

    private boolean test(ResourceLocation key) {
        if (key == null) return false;
        if (id != null) return id.equals(key);
        return pattern != null && pattern.matcher(key.toString()).matches();
    }
}
