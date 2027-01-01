package net.cytonic.cytosis.commands.moderation;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import net.kyori.adventure.text.Component;
import net.minestom.server.command.builder.arguments.ArgumentStringArray;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.arguments.ArgumentWord;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;
import org.jetbrains.annotations.NotNull;

import net.cytonic.cytosis.CytonicNetwork;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.commands.utils.CommandUtils;
import net.cytonic.cytosis.commands.utils.CytosisCommand;
import net.cytonic.cytosis.config.Snoops;
import net.cytonic.cytosis.data.Database;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.managers.SnooperManager;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.cytosis.utils.Players;
import net.cytonic.cytosis.utils.SnoopUtils;

public class UnbanCommand extends CytosisCommand {

    public UnbanCommand() {
        super("unban");
        setCondition(CommandUtils.IS_MODERATOR);
        setDefaultExecutor(
            (sender, ignored) -> sender.sendMessage(Msg.mm("<red>Usage: /unban <player> <justification>")));
        ArgumentWord playerArg = getArgumentWord();
        ArgumentStringArray reasonArg = ArgumentType.StringArray("reason");
        addSyntax((sender, context) -> {
            if (!(sender instanceof CytosisPlayer actor)) return;

            final String player = context.get(playerArg);
            CytonicNetwork network = Cytosis.get(CytonicNetwork.class);
            UUID uuid = Players.resolveUuid(player);
            if (uuid == null || !network.getLifetimePlayers().containsKey(uuid)) {
                sender.sendMessage(Msg.whoops("The player %s doesn't exist!", player));
                return;
            }

            String reason = String.join(" ", context.get(reasonArg));

            Component snoop = actor.trueFormattedName().append(Msg.mm("<gray> unbanned "))
                .append(SnoopUtils.toTarget(uuid))
                .append(Msg.mm("<gray> with justification: %s.", reason));

            CompletableFuture.runAsync(() -> {
                // other servers issue punishments too, so the local cache can't be trusted here
                Database db = Cytosis.get(Database.class);
                if (!db.isBanned(uuid)) {
                    network.getBannedPlayers().remove(uuid);
                    actor.whoops("%s is not banned!", player);
                    return;
                }
                if (!db.unban(uuid, actor.getUuid(), reason)) {
                    actor.error("Failed to unban!");
                    return;
                }
                network.getBannedPlayers().remove(uuid);
                Cytosis.get(SnooperManager.class).sendSnoop(Snoops.PLAYER_UNBAN, Msg.snoop(snoop));
                actor.sendMessage(Msg.greenSplash("UNBANNED", "%s was successfully unbanned!", player));
            }).exceptionally(throwable -> {
                Logger.error("Failed to unban " + uuid, throwable);
                actor.error("An error occurred whilst unbanning %s!", player);
                return null;
            });
        }, playerArg, reasonArg);
    }

    private static @NotNull ArgumentWord getArgumentWord() {
        ArgumentWord playerArg = ArgumentType.Word("target");
        playerArg.setSuggestionCallback((sender, ignored, suggestion) -> {
            if (sender instanceof CytosisPlayer player) {
                player.sendActionBar(Msg.mm("<green>Fetching banned players..."));
                Cytosis.get(CytonicNetwork.class).getBannedPlayers()
                    .forEach((uuid, ignored1) -> suggestion.addEntry(
                        new SuggestionEntry(Cytosis.get(CytonicNetwork.class)
                            .getLifetimePlayers()
                            .getByKey(uuid))));
            }
        });
        return playerArg;
    }
}