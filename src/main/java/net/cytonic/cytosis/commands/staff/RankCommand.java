package net.cytonic.cytosis.commands.staff;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import net.kyori.adventure.text.Component;
import net.minestom.server.command.builder.arguments.ArgumentEnum;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;

import net.cytonic.cytosis.CytonicNetwork;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.commands.utils.CommandUtils;
import net.cytonic.cytosis.commands.utils.CytosisCommand;
import net.cytonic.cytosis.config.Snoops;
import net.cytonic.cytosis.data.Database;
import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.managers.SnooperManager;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.cytosis.utils.Players;
import net.cytonic.protocol.impl.notify.PlayerRankUpdateNotifyPacket;

/**
 * A command that allows players to change another player's rank
 */
public class RankCommand extends CytosisCommand {

    /**
     * A command that allows authorized users to change player ranks
     */
    public RankCommand() {
        super("rank");
        setCondition(CommandUtils.withRank(PlayerRank.OWNER));

        var rankArg = ArgumentType.Enum("rank", PlayerRank.class).setFormat(ArgumentEnum.Format.LOWER_CASED);
        rankArg.setCallback(
            (sender, exception) -> sender.sendMessage("The rank " + exception.getInput() + " is invalid!"));
        rankArg.setSuggestionCallback((cmds, cmdc, suggestion) -> {
            for (PlayerRank rank : PlayerRank.values()) {
                suggestion.addEntry(new SuggestionEntry(rank.name().toLowerCase(Locale.ROOT), rank.getPrefix()));
            }
        });

        addSyntax((sender, context) -> {
            if (!(sender instanceof CytosisPlayer player)) return;
            String name = context.get(CommandUtils.LIFETIME_PLAYERS).toLowerCase(Locale.ROOT);
            PlayerRank newRank = context.get(rankArg);
            UUID target = Players.resolveUuid(name);
            if (target == null) {
                sender.sendMessage(
                    Msg.red("The player " + context.get(CommandUtils.LIFETIME_PLAYERS) + " doesn't exist!"));
                return;
            }

            if (player.getUuid().equals(target)) {
                sender.sendMessage(Msg.red("You cannot change your own rank!"));
                return;
            }

            Database db = Cytosis.get(Database.class);

            Component snoop = player.formattedName().append(
                Msg.grey(" updated %s's rank to %s.", Players.trueMiniName(target), Msg.toMini(newRank.getPrefix())));

            CompletableFuture.supplyAsync(() -> {
                Logger.debug("before");
                PlayerRank oldrank = db.getRank(target);
                Logger.debug("After");
                if (!PlayerRank.canChangeRank(player.getRank(), oldrank, newRank)) {
                    sender.sendMessage(Msg.whoops("You cannot change %s's rank!", Players.trueMiniName(target)));
                    return false;
                }
                Logger.debug("Set rank");
                return db.setRank(target, newRank);
            }).thenAccept(aBoolean -> {
                if (aBoolean) {
                    new PlayerRankUpdateNotifyPacket.Packet(target, newRank.name()).publish();
                    String usr = Cytosis.get(CytonicNetwork.class).getLifetimePlayers().getByKey(target);

                    Cytosis.get(SnooperManager.class).sendSnoop(Snoops.CHANGE_RANK, Msg.snoop(snoop));
                    player.success("%'s rank was successfully updated.", usr);
                } else {
                    player.error("Failed to update %s's rank.", Players.trueMiniName(target));
                }
            });

        }, CommandUtils.LIFETIME_PLAYERS, rankArg);
    }
}
