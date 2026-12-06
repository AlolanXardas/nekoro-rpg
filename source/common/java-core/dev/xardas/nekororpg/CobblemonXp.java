package dev.xardas.nekororpg;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FishingHook;

/**
 * Taming XP from Cobblemon's own events (catching, experience won in battles), subscribed through reflection:
 * no Cobblemon jar is needed to build, and without Cobblemon this does nothing. Cobblemon's names are the same on
 * every loader.
 */
public final class CobblemonXp {
    private static boolean done;

    private CobblemonXp() { }

    public static synchronized void init() {
        if (done || !Platform.INSTANCE.isModLoaded("cobblemon")) return;
        done = true;
        try {
            ClassLoader loader = CobblemonXp.class.getClassLoader();
            Class<?> events = Class.forName("com.cobblemon.mod.common.api.events.CobblemonEvents", true, loader);
            Class<?> priority = Class.forName("com.cobblemon.mod.common.api.Priority", true, loader);
            Object normal = priority.getField("NORMAL").get(null);
            Class<?> pokemon = Class.forName("com.cobblemon.mod.common.pokemon.Pokemon", true, loader);
            Method level = pokemon.getMethod("getLevel");
            Method owner = pokemon.getMethod("getOwnerPlayer");
            Method shiny = pokemon.getMethod("getShiny");
            Method hasLabels = pokemon.getMethod("hasLabels", String[].class);

            Class<?> captured = Class.forName("com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent", true, loader);
            Method capturedPokemon = captured.getMethod("getPokemon");
            Method capturedPlayer = captured.getMethod("getPlayer");
            subscribe(events, "POKEMON_CAPTURED", normal, event -> {
                Object p = call(capturedPokemon, event);
                if (call(capturedPlayer, event) instanceof ServerPlayer player && p != null) {
                    double multiplier = 1;
                    for (Map.Entry<String, Double> e : SkillsConfig.get().numbers(Skill.TAMING, "capture_multipliers").entrySet()) {
                        boolean has = e.getKey().equals("shiny") ? Boolean.TRUE.equals(call(shiny, p))
                                : Boolean.TRUE.equals(call(hasLabels, p, (Object) new String[] {e.getKey()}));
                        if (has) multiplier *= e.getValue();
                    }
                    XpEvents.captured(player, (Integer) call(level, p), multiplier);
                }
            });

            // Fishing: a Pokemon fished up with a Poke Rod (items caught with it count through FishingRodHookedTrigger)
            Class<?> fished = Class.forName("com.cobblemon.mod.common.api.events.fishing.BobberSpawnPokemonEvent$Post", true, loader);
            Method bobber = fished.getMethod("getBobber");
            subscribe(events, "BOBBER_SPAWN_POKEMON_POST", normal, event -> {
                if (call(bobber, event) instanceof FishingHook hook && hook.getPlayerOwner() instanceof ServerPlayer player) {
                    XpEvents.fishedPokemon(player);
                }
            });

            // pokemon_exp talents: more battle experience before Cobblemon adds it
            Class<?> pre = Class.forName("com.cobblemon.mod.common.api.events.pokemon.ExperienceGainedEvent$Pre", true, loader);
            Method prePokemon = pre.getMethod("getPokemon");
            Method preSource = pre.getMethod("getSource");
            Method preExp = pre.getMethod("getExperience");
            Method preSet = pre.getMethod("setExperience", int.class);
            Method battleSource = Class.forName("com.cobblemon.mod.common.api.pokemon.experience.ExperienceSource", true, loader)
                    .getMethod("isBattle");
            subscribe(events, "EXPERIENCE_GAINED_EVENT_PRE", normal, event -> {
                Object source = call(preSource, event);
                if (source == null || !Boolean.TRUE.equals(call(battleSource, source))) return;
                Object p = call(prePokemon, event);
                if (p != null && call(owner, p) instanceof ServerPlayer player) {
                    int before = (Integer) call(preExp, event);
                    int after = dev.xardas.nekororpg.talent.TalentEffects.pokemonExp(player, before);
                    if (after != before) call(preSet, event, after);
                }
            });

            Class<?> gained = Class.forName("com.cobblemon.mod.common.api.events.pokemon.ExperienceGainedEvent$Post", true, loader);
            Method gainedPokemon = gained.getMethod("getPokemon");
            Method gainedSource = gained.getMethod("getSource");
            Method gainedExp = gained.getMethod("getExperience");
            Method isBattle = Class.forName("com.cobblemon.mod.common.api.pokemon.experience.ExperienceSource", true, loader)
                    .getMethod("isBattle");
            subscribe(events, "EXPERIENCE_GAINED_EVENT_POST", normal, event -> {
                Object source = call(gainedSource, event);
                if (source == null || !Boolean.TRUE.equals(call(isBattle, source))) return;
                Object p = call(gainedPokemon, event);
                if (p != null && call(owner, p) instanceof ServerPlayer player) {
                    XpEvents.battleExp(player, (Integer) call(gainedExp, event));
                }
            });
            NekoroRPG.LOGGER.info("Nekoro RPG: Cobblemon found, Taming is on");
        } catch (Throwable t) {
            NekoroRPG.LOGGER.warn("Nekoro RPG: Cobblemon found, but its events could not be used; Taming gets no XP", t);
        }
    }

    private static void subscribe(Class<?> events, String field, Object priority, Consumer<Object> handler) throws Exception {
        Object observable = events.getField(field).get(null);
        Method subscribe = observable.getClass().getMethod("subscribe", ((Enum<?>) priority).getDeclaringClass(), Consumer.class);
        Consumer<Object> safe = event -> {
            try {
                handler.accept(event);
            } catch (Throwable t) {
                NekoroRPG.LOGGER.warn("Nekoro RPG: could not handle the Cobblemon event {}", field, t);
            }
        };
        subscribe.invoke(observable, priority, safe);
    }

    private static Object call(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
