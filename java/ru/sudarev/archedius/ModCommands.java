package ru.sudarev.archedius;

import java.util.List;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * /shard                    состояние
 * /shard choose <осколок>   выбор осколка (один раз, только свободные)
 * /shard extract <имя>      достать осколок из себя предметом (то же есть в меню G)
 * Для операторов: /shard status, /shard give <имя>, /shard free <имя>, /shard reset
 */
public final class ModCommands {
    private ModCommands() {}

    private static final List<String> FIVE = List.of("light", "color", "knowledge", "blood", "shadow");
    private static final List<String> ALL = List.of("light", "color", "knowledge", "blood", "shadow", "archedius");

    private static final SuggestionProvider<CommandSourceStack> S_FIVE =
            (ctx, b) -> SharedSuggestionProvider.suggest(FIVE, b);
    private static final SuggestionProvider<CommandSourceStack> S_ALL =
            (ctx, b) -> SharedSuggestionProvider.suggest(ALL, b);

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("shard")
                        .executes(ctx -> info(ctx.getSource()))
                        .then(Commands.literal("choose")
                                .then(Commands.argument("shard", StringArgumentType.word()).suggests(S_FIVE)
                                        .executes(ctx -> choose(ctx.getSource(), StringArgumentType.getString(ctx, "shard")))))
                        .then(Commands.literal("extract")
                                .then(Commands.argument("name", StringArgumentType.word()).suggests(S_ALL)
                                        .executes(ctx -> {
                                            Actions.extract(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name"));
                                            return 1;
                                        })))
                        .then(Commands.literal("status")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(ctx -> status(ctx.getSource())))
                        .then(Commands.literal("give")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.argument("name", StringArgumentType.word()).suggests(S_ALL)
                                        .executes(ctx -> give(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                        .then(Commands.literal("free")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.argument("name", StringArgumentType.word()).suggests(S_ALL)
                                        .executes(ctx -> free(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                        .then(Commands.literal("reset")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(ctx -> reset(ctx.getSource())))));
    }

    private static int info(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        ShardData d = ModData.get(p);
        p.sendSystemMessage(Component.literal("Осколки Архедиуса (меню способностей: клавиша G):").withStyle(ChatFormatting.GOLD));
        if (d.powers() == 0) p.sendSystemMessage(Component.literal("  У вас нет сил."));
        for (Shard s : Shard.values()) {
            if (d.has(s)) p.sendSystemMessage(Component.literal("  " + s.title + (d.shardOn(s) ? "" : " (выключен)")));
        }
        return 1;
    }

    private static int choose(CommandSourceStack src, String name) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        ShardData d = ModData.get(p);
        if (d.chosen() || d.powers() != 0) {
            src.sendFailure(Component.literal("Вы уже выбирали осколок."));
            return 0;
        }
        Shard s = Shard.byName(name);
        if (s == null || s == Shard.ARCHEDIUS) {
            src.sendFailure(Component.literal("Неизвестный осколок: " + name));
            return 0;
        }
        MinecraftServer server = src.getServer();
        if (!ShardRegistry.claim(server, s)) {
            src.sendFailure(Component.literal("Осколок «" + s.title + "» уже занят другим игроком."));
            return 0;
        }
        PowerManager.grant(p, s);
        ModData.set(p, ModData.get(p).withChosen(true));
        p.sendSystemMessage(Component.literal("Вы стали осколком: " + s.title + ".").withStyle(ChatFormatting.GOLD));
        return 1;
    }

    private static int status(CommandSourceStack src) {
        StringBuilder sb = new StringBuilder("Занятые осколки: ");
        boolean any = false;
        for (Shard s : Shard.values()) {
            if (ShardRegistry.isTaken(src.getServer(), s)) {
                sb.append(s.title).append(' ');
                any = true;
            }
        }
        if (!any) sb.append("нет");
        String text = sb.toString();
        src.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int give(CommandSourceStack src, String name) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Shard s = Shard.byName(name);
        if (s == null) {
            src.sendFailure(Component.literal("Неизвестный осколок: " + name));
            return 0;
        }
        if (!ShardRegistry.claim(src.getServer(), s)) {
            src.sendFailure(Component.literal("Осколок уже занят. Сначала /shard free " + s.command));
            return 0;
        }
        if (s == Shard.ARCHEDIUS) PowerManager.grantArchedius(p);
        else PowerManager.grant(p, s);
        ModData.set(p, ModData.get(p).withChosen(true));
        return 1;
    }

    private static int free(CommandSourceStack src, String name) {
        Shard s = Shard.byName(name);
        if (s == null) {
            src.sendFailure(Component.literal("Неизвестный осколок: " + name));
            return 0;
        }
        ShardRegistry.free(src.getServer(), s);
        src.sendSuccess(() -> Component.literal("Осколок «" + s.title + "» освобождён."), true);
        return 1;
    }

    private static int reset(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        ModData.set(p, ShardData.EMPTY);
        p.sendSystemMessage(Component.literal("Силы сброшены (осколки в реестре не освобождены: /shard free)."));
        return 1;
    }
}
