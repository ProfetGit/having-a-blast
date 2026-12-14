package io.github.profetgit.havingablast.repair;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.github.profetgit.havingablast.Config;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * /havingablast repair creeper|tnt|bed|anchor|crystal|fireball|wither|other [true|false], delay [seconds], speed [percent],
 * status, now. Operators only. There is no real game
 * rule: 26.x syncs game rule values to clients, and an unknown rule could break vanilla clients on a modded server.
 */
public final class RepairCommand {
    private RepairCommand() {
    }

    // 26.4 only syncs its own argument classes to clients: a plain Brigadier one stops the world from loading
    //? if <26.4 {
    private static com.mojang.brigadier.arguments.ArgumentType<Boolean> bool() {
        return BoolArgumentType.bool();
    }

    private static com.mojang.brigadier.arguments.ArgumentType<Integer> integer(int min, int max) {
        return IntegerArgumentType.integer(min, max);
    }

    private static com.mojang.brigadier.arguments.ArgumentType<String> greedy() {
        return com.mojang.brigadier.arguments.StringArgumentType.greedyString();
    }
    //?} else {
    /*private static com.mojang.brigadier.arguments.ArgumentType<Boolean> bool() {
        return net.minecraft.commands.arguments.BooleanArgument.bool();
    }

    private static com.mojang.brigadier.arguments.ArgumentType<Integer> integer(int min, int max) {
        return net.minecraft.commands.arguments.IntegerArgument.integer(min, max);
    }

    private static com.mojang.brigadier.arguments.ArgumentType<String> greedy() {
        return net.minecraft.commands.arguments.StringArgument.greedyString();
    }
    *///?}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        if (io.github.profetgit.havingablast.dev.RepairTest.ACTIVE) {
            d.register(Commands.literal("habtest").then(Commands.literal("run").then(Commands.argument("what", greedy()).executes(c -> {
                io.github.profetgit.havingablast.dev.RepairTest.start(c.getSource().getServer(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "what"));
                return 1;
            }))));
        }
        var repair = Commands.literal("repair");
        for (Kind k : Kind.values()) repair.then(toggle(k));
        //? if <26.4 {
        d.register(Commands.literal("havingablast").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
        //?} else {
        /*d.register(Commands.literal("havingablast").requires(Commands.hasPermission(net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS))
        *///?}
            .then(repair
                .then(Commands.literal("delay")
                    .executes(c -> say(c.getSource(), "Repair starts " + Config.get().repairDelaySeconds + " s after a blast"))
                    .then(Commands.argument("seconds", integer(0, 86400)).executes(c -> {
                        Config.get().repairDelaySeconds = IntegerArgumentType.getInteger(c, "seconds");
                        Config.save();
                        return say(c.getSource(), "Repair now starts " + Config.get().repairDelaySeconds + " s after a blast");
                    })))
                .then(Commands.literal("speed")
                    .executes(c -> say(c.getSource(), "Repair speed is " + Config.get().repairSpeed + "%"))
                    .then(Commands.argument("percent", integer(25, 400)).executes(c -> {
                        Config.get().repairSpeed = IntegerArgumentType.getInteger(c, "percent");
                        Config.save();
                        return say(c.getSource(), "Repair speed now " + Config.get().repairSpeed + "%");
                    })))
                .then(Commands.literal("status").executes(c -> {
                    int n = 0, g = 0;
                    for (ServerLevel level : c.getSource().getServer().getAllLevels()) {
                        Ledger l = Ledger.of(level);
                        n += l.pending();
                        g += l.groups.size();
                    }
                    StringBuilder on = new StringBuilder();
                    for (Kind k : Kind.values()) on.append(on.isEmpty() ? "" : ", ").append(k.label).append(' ').append(onOff(k.enabled()));
                    return say(c.getSource(), "Repair: " + on + "; delay " + Config.get().repairDelaySeconds + " s; speed " + Config.get().repairSpeed + "%; " + n + " blocks in " + g + " blasts waiting");
                }))
                .then(Commands.literal("now").executes(c -> {
                    int n = 0;
                    for (ServerLevel level : c.getSource().getServer().getAllLevels()) n += Repair.repairNow(level);
                    return say(c.getSource(), "Repairing " + n + " blocks now");
                }))));
    }

    static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> toggle(Kind k) {
        return Commands.literal(k.id)
            .executes(c -> say(c.getSource(), k.label + " repair is " + onOff(k.enabled())))
            .then(Commands.argument("on", bool()).executes(c -> {
                boolean on = BoolArgumentType.getBool(c, "on");
                k.set(on);
                Config.save();
                return say(c.getSource(), k.label + " repair " + onOff(on));
            }));
    }

    static String onOff(boolean on) {
        return on ? "on" : "off";
    }

    static int say(CommandSourceStack s, String msg) {
        s.sendSuccess(() -> Component.literal(msg), true);
        return 1;
    }
}
