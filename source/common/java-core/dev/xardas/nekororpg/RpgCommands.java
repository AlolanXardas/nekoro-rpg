package dev.xardas.nekororpg;

import java.util.Collection;
import java.util.Locale;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/**
 * /skills (/n skills, /nekoro rpg skills) opens the skills screen, or lists the levels in chat for players without the
 * mod on their game. Operators: skills <player> lists someone's levels, skills xp add|set <players> <skill> <amount>.
 */
public final class RpgCommands {
    private static final DynamicCommandExceptionType UNKNOWN_SKILL =
            new DynamicCommandExceptionType(id -> Component.translatableWithFallback("nekororpg.command.unknown_skill", "Unknown skill: %s", id));

    private RpgCommands() { }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        NekoroCommands.register(dispatcher, "rpg", "skills", true, name -> Commands.literal(name)
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    RpgHolder.of(player).requestOpen();
                    if (!hasMod(player)) ctx.getSource().sendSuccess(() -> list(player), false);
                    return 1;
                })
                .then(Commands.argument("player", EntityArgument.player()).requires(s -> s.hasPermission(2))
                        .executes(ctx -> {
                            ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
                            ctx.getSource().sendSuccess(() -> list(player), false);
                            return 1;
                        }))
                .then(Commands.literal("xp").requires(s -> s.hasPermission(2))
                        .then(xp("add", true))
                        .then(xp("set", false))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> xp(String name, boolean add) {
        return Commands.literal(name).then(Commands.argument("players", EntityArgument.players())
                .then(Commands.argument("skill", StringArgumentType.word())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                java.util.Arrays.stream(Skill.ALL).map(s -> s.id), b))
                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0))
                                .executes(ctx -> changeXp(ctx, add)))));
    }

    private static int changeXp(CommandContext<CommandSourceStack> ctx, boolean add) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "skill").toLowerCase(Locale.ROOT);
        Skill skill = Skill.byId(id);
        if (skill == null) throw UNKNOWN_SKILL.create(id);
        double amount = DoubleArgumentType.getDouble(ctx, "amount");
        Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
        for (ServerPlayer player : players) {
            RpgPlayer rpg = RpgHolder.of(player);
            rpg.setXp(player, skill, add ? rpg.xp(skill) + amount : amount);
        }
        ctx.getSource().sendSuccess(() -> Component.translatableWithFallback("nekororpg.command.xp_changed", "Changed %s XP of %s players",
                Component.translatableWithFallback(skill.translationKey(), skill.englishName()), players.size()), true);
        return players.size();
    }

    private static boolean hasMod(ServerPlayer player) {
        return Platform.INSTANCE.hasMod(player);
    }

    /** "Mining 12 (340 / 520 XP)" for every shown skill. */
    private static Component list(ServerPlayer player) {
        RpgPlayer rpg = RpgHolder.of(player);
        SkillsConfig config = SkillsConfig.get();
        MutableComponent out = Component.translatableWithFallback("nekororpg.command.skills_of", "Skills of %s:", player.getDisplayName())
                .withStyle(ChatFormatting.GOLD);
        for (Skill skill : Skill.ALL) {
            if (!config.enabled(skill)) continue;
            int level = rpg.level(skill);
            long inLevel = (long) (rpg.xp(skill) - config.total(level));
            out.append(Component.literal("\n"))
                    .append(Component.translatableWithFallback("nekororpg.command.skill_line", "%s: level %s (%s / %s XP)",
                            Component.translatableWithFallback(skill.translationKey(), skill.englishName()),
                            level, inLevel, (long) config.toNext(level)).withStyle(ChatFormatting.GRAY));
        }
        return out;
    }
}
