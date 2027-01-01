package net.cytonic.cytosis.commands.moderation;

import java.util.UUID;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.command.builder.arguments.ArgumentStringArray;
import net.minestom.server.command.builder.arguments.ArgumentType;

import net.cytonic.cytosis.CytonicNetwork;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.commands.utils.CommandUtils;
import net.cytonic.cytosis.commands.utils.CytosisCommand;
import net.cytonic.cytosis.config.Snoops;
import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.managers.SnooperManager;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.cytosis.utils.Players;
import net.cytonic.cytosis.utils.SnoopUtils;
import net.cytonic.protocol.data.enums.KickReason;
import net.cytonic.protocol.impl.notify.PlayerKickNotifyPacket;

public class KickCommand extends CytosisCommand {

    public KickCommand() {
        super("kick");
        setCondition(CommandUtils.IS_MODERATOR);
        setDefaultExecutor((sender, ignored) -> sender.sendMessage(Msg.red("Usage: /kick <player> [reason]")));
        ArgumentStringArray reasonArg = ArgumentType.StringArray("reason");
        reasonArg.setDefaultValue(new String[]{"No", "reason", "specified."});

        addSyntax((sender, context) -> {
            if (!(sender instanceof CytosisPlayer actor)) return;

            if (!actor.isModerator()) {
                actor.sendMessage(Msg.red("You don't have permission to use this command!"));
                return;
            }
            final String player = context.get(CommandUtils.NETWORK_PLAYERS);
            final String reason = String.join(" ", context.get(reasonArg));

            UUID uuid = Players.resolveUuid(player);
            if (uuid == null || !Cytosis.get(CytonicNetwork.class).isOnline(uuid)) {
                actor.whoops("The player '%s' either doesn't exist or is not online!", player);
                return;
            }

            PlayerRank rank = Cytosis.get(CytonicNetwork.class).getCachedPlayerRanks().get(uuid);
            if (rank == null) {
                actor.whoops("Failed to fine %s's rank!", player);
                return;
            }

            if (rank.isStaffNotHelper()) {
                actor.whoops("%s cannot be kicked!", player);
                return;
            }

            Component snoop = actor.trueFormattedName().append(Msg.grey(" kicked "))
                .append(SnoopUtils.toTarget(uuid))
                .append(Msg.grey(" for "))
                .append(Component.text(reason, NamedTextColor.YELLOW))
                .append(Msg.grey("."));
            Cytosis.get(SnooperManager.class)
                .sendSnoop(Snoops.PLAYER_KICK, Msg.snoop(snoop));
            new PlayerKickNotifyPacket.Packet(uuid, KickReason.COMMAND,
                Msg.red("\nYou have been kicked. \n<aqua>Reason: ")
                    .append(Component.text(reason, NamedTextColor.AQUA))).publish();
            actor.success("Kicked %s.", Players.trueMiniName(uuid));

        }, CommandUtils.NETWORK_PLAYERS, reasonArg);
    }
}
