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
            talents(loader, events, normal, owner);
            NekoroRPG.LOGGER.info("Nekoro RPG: Cobblemon found, Taming is on");
        } catch (Throwable t) {
            NekoroRPG.LOGGER.warn("Nekoro RPG: Cobblemon found, but its events could not be used; Taming gets no XP", t);
        }
    }

    /** Taming talents: shiny_chance, friendship, capture_chance. Each part is skipped alone if Cobblemon changed it. */
    private static void talents(ClassLoader loader, Class<?> events, Object normal, Method owner) {
        try {
            Class<?> shinyEvent = Class.forName("com.cobblemon.mod.common.api.events.pokemon.ShinyChanceCalculationEvent", true, loader);
            Class<?> function3 = Class.forName("kotlin.jvm.functions.Function3", true, loader);
            Method add = shinyEvent.getMethod("addModificationFunction", function3);
            Object rate = java.lang.reflect.Proxy.newProxyInstance(function3.getClassLoader(), new Class<?>[] {function3}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "invoke":
                        float chance = ((Number) args[0]).floatValue();
                        return args[1] instanceof ServerPlayer player
                                ? dev.xardas.nekororpg.talent.TalentEffects.shinyRate(player, chance) : chance;
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "equals":
                        return proxy == args[0];
                    default:
                        return "NekoroRPG shiny_chance";
                }
            });
            subscribe(events, "SHINY_CHANCE_CALCULATION", normal, event -> call(add, event, rate));
        } catch (Throwable t) {
            NekoroRPG.LOGGER.warn("Nekoro RPG: the shiny chance talents do nothing with this Cobblemon", t);
        }
        try {
            Class<?> friendship = Class.forName("com.cobblemon.mod.common.api.events.pokemon.FriendshipUpdatedEvent", true, loader);
            Method pokemon = friendship.getMethod("getPokemon");
            Method next = friendship.getMethod("getNewFriendship");
            Method set = friendship.getMethod("setNewFriendship", int.class);
            Method current = Class.forName("com.cobblemon.mod.common.pokemon.Pokemon", true, loader).getMethod("getFriendship");
            subscribe(events, "FRIENDSHIP_UPDATED", normal, event -> {
                Object p = call(pokemon, event);
                if (p == null || !(call(owner, p) instanceof ServerPlayer player)) return;
                int before = (Integer) call(current, p), after = (Integer) call(next, event);
                int changed = dev.xardas.nekororpg.talent.TalentEffects.friendship(player, before, after);
                if (changed != after) call(set, event, changed);
            });
        } catch (Throwable t) {
            NekoroRPG.LOGGER.warn("Nekoro RPG: the friendship talents do nothing with this Cobblemon", t);
        }
        try {
            Class<?> capture = Class.forName("com.cobblemon.mod.common.api.events.pokeball.PokeBallCaptureCalculatedEvent", true, loader);
            Method thrower = capture.getMethod("getThrower");
            Method result = capture.getMethod("getCaptureResult");
            Class<?> context = Class.forName("com.cobblemon.mod.common.api.pokeball.catching.CaptureContext", true, loader);
            Method setResult = capture.getMethod("setCaptureResult", context);
            Method success = context.getMethod("isSuccessfulCapture");
            Object companion = context.getField("Companion").get(null);
            Method successful = companion.getClass().getMethod("successful", boolean.class);
            subscribe(events, "POKE_BALL_CAPTURE_CALCULATED", normal, event -> {
                if (!(call(thrower, event) instanceof ServerPlayer player)) return;
                Object r = call(result, event);
                if (r == null || Boolean.TRUE.equals(call(success, r))) return;
                if (dev.xardas.nekororpg.talent.TalentEffects.rescueCapture(player)) {
                    call(setResult, event, call(successful, companion, false));
                }
            });
        } catch (Throwable t) {
            NekoroRPG.LOGGER.warn("Nekoro RPG: the capture talents do nothing with this Cobblemon", t);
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
