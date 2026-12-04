package net.cytonic.cytosis.commands.staff;

import net.minestom.server.MinecraftServer;
import net.minestom.server.command.builder.arguments.Argument;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.arguments.number.ArgumentInteger;
import net.minestom.server.timer.TaskSchedule;

import net.cytonic.cytosis.commands.utils.CommandUtils;
import net.cytonic.cytosis.commands.utils.CytosisCommand;
import net.cytonic.cytosis.player.CytosisPlayer;

/**
 * A command that loops other commands
 */
public class LoopCommand extends CytosisCommand {

    private static final int MAX_ITERATIONS = 100;
    private static final int MAX_PERIOD_TICKS = 72_000;

    /**
     * A constructor for the loop command.
     */
    public LoopCommand() {
        super("loop");

        ArgumentInteger iterationsArg = ArgumentType.Integer("iterations");
        ArgumentInteger periodArg = ArgumentType.Integer("period");
        Argument<String[]> commandArg = ArgumentType.StringArray("command").setDefaultValue(new String[0]);

        setCondition(CommandUtils.IS_STAFF);

        setDefaultExecutor((commandSender, _) -> {
            if (!(commandSender instanceof CytosisPlayer player)) {
                commandSender.sendMessage("Only players can use this command.");
                return;
            }
            player.whoops("Invalid syntax! Usage: /loop <iterations> <period> [command....]");
        });

        addSyntax((commandSender, context) -> {
            if (!(commandSender instanceof CytosisPlayer player)) {
                commandSender.sendMessage("Only players can use this command.");
                return;
            }

            int iterations = context.get(iterationsArg);
            int period = context.get(periodArg);
            String[] command = context.get(commandArg);

            if (iterations < 1 || iterations > MAX_ITERATIONS) {
                player.whoops("Iterations must be between 1 and %s.", MAX_ITERATIONS);
                return;
            }
            if (period < 0 || period > MAX_PERIOD_TICKS) {
                player.whoops("Period must be between 0 and %s ticks.", MAX_PERIOD_TICKS);
                return;
            }

            if (command.length == 0) {
                player.whoops("You need to specify a command to loop!");
                return;
            }

            String commandStr = String.join(" ", command);

            // don't schedule
            if (period == 0) {
                for (int i = 1; i <= iterations; i++) {
                    player.dispatchCommand(commandStr.replace("%i%", String.valueOf(i)));
                }
            } else {
                for (int i = 1; i <= iterations; i++) {
                    int finalI = i;
                    int delayTicks = Math.multiplyExact(i, period);
                    MinecraftServer.getSchedulerManager()
                        .buildTask(() -> player.dispatchCommand(commandStr.replace("%i%", String.valueOf(finalI))))
                        .delay(TaskSchedule.tick(delayTicks)).schedule();
                }
            }

        }, iterationsArg, periodArg, commandArg);
    }
}
