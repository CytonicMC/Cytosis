package net.cytonic.cytosis.commands.moderation;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import net.kyori.adventure.text.Component;
import net.minestom.server.command.CommandSender;
import net.minestom.server.command.builder.arguments.ArgumentEnum;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.arguments.ArgumentWord;
import org.jetbrains.annotations.NotNull;

import net.cytonic.cytosis.CytonicNetwork;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.commands.utils.CommandUtils;
import net.cytonic.cytosis.commands.utils.CytosisCommand;
import net.cytonic.cytosis.config.Snoops;
import net.cytonic.cytosis.data.Database;
import net.cytonic.cytosis.data.enums.BanReason;
import net.cytonic.cytosis.data.objects.PunishmentData;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.managers.SnooperManager;
import net.cytonic.cytosis.metrics.Metrics;
import net.cytonic.cytosis.metrics.MetricsManager;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.DurationParser;
import net.cytonic.cytosis.utils.ModerationIds;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.cytosis.utils.Players;
import net.cytonic.cytosis.utils.SnoopUtils;
import net.cytonic.protocol.data.enums.KickReason;
import net.cytonic.protocol.impl.notify.PlayerKickNotifyPacket;

/**
 * A command that allows authorized players to ban players.
 */
public class BanCommand extends CytosisCommand {


    public BanCommand() {
        super("ban");
        setCondition(CommandUtils.IS_MODERATOR);

        ArgumentWord durationArg = ArgumentType.Word("duration");
        ArgumentEnum<@NotNull BanReason> reasonArg = ArgumentType.Enum("reason", BanReason.class)
            .setFormat(ArgumentEnum.Format.LOWER_CASED);

        addSyntax((sender, context) -> {
            if (sender instanceof CytosisPlayer actor) {
                if (!actor.isModerator()) {
                    actor.sendMessage(Msg.mm("<red>You don't have permission to use this command!"));
                    return;
                }

                final String player = context.get(CommandUtils.LIFETIME_PLAYERS);
                final String reason = context.get(reasonArg).getReason();
                final String rawDur = context.get(durationArg);
                final Instant dur;
                try {
                    dur = DurationParser.parseInstant(rawDur);
                } catch (IllegalArgumentException | ArithmeticException e) {
                    actor.whoops("Invalid duration '%s'. Use a value such as 1h, 7d, or -1.", rawDur);
                    return;
                }

                UUID uuid = Players.resolveUuid(player);
                if (uuid == null) {
                    sender.sendMessage(Msg.red("The player %s doesn't exist!", player));
                    return;
                }

                banPlayer(sender, actor, uuid, reason, dur);

            }
        }, CommandUtils.LIFETIME_PLAYERS, durationArg, reasonArg);
    }

    private void banPlayer(CommandSender sender, CytosisPlayer actor, UUID uuid, String reason,
        Instant dur) {
        Database db = Cytosis.get(Database.class);
        PunishmentData data = new PunishmentData(ModerationIds.newBanId(), reason, actor.getUuid(), dur);
        CompletableFuture.supplyAsync(() -> {
            if (db.getRank(uuid).isStaff()) {
                sender.sendMessage(
                    Msg.mm("%s<gray> is a staff member and cannot be <red>banned</red>!", Players.trueMiniName(uuid)));
                return false;
            }
            return db.ban(uuid, data);
        }).thenAcceptAsync(aBoolean -> {
            if (aBoolean) {
                Cytosis.get(CytonicNetwork.class).getBannedPlayers().put(uuid, data);
                new PlayerKickNotifyPacket.Packet(uuid, KickReason.BANNED, Msg.formatBanMessage(data)).publish();
                sendBanSnoop(actor, uuid, reason, dur);
                Cytosis.get(MetricsManager.class).addToLongCounter(Metrics.PLAYER_BANS, 1, Attributes.of(
                    AttributeKey.stringKey("uuid"), uuid.toString(),
                    AttributeKey.stringKey("actor"), actor.getUuid().toString()
                ));

                //todo: notify lobby?
                String durationText = DurationParser.describePunishment(dur);
                actor.sendMessage(Msg.mm("<gray>%s was successfully banned <red>%s</red>. \n<aqua>Reason: %s",
                    Players.trueMiniName(uuid), durationText, reason));
            } else {
                actor.error("Failed to ban %s.", Players.trueMiniName(uuid));
            }
        }).exceptionally(throwable -> {
            Logger.error("Failed to ban " + uuid, throwable);
            actor.error("An error occurred whilst banning %s!", Players.trueMiniName(uuid));
            return null;
        });
    }

    private void sendBanSnoop(CytosisPlayer actor, UUID uuid, String reason, Instant dur) {
        String durationText = DurationParser.describePunishment(dur);
        Component snoop = actor.trueFormattedName().append(Msg.grey(" banned ")).append(SnoopUtils.toTarget(uuid))
            .append(Msg.grey(" %s with the reason %s", durationText, reason));

        Cytosis.get(SnooperManager.class).sendSnoop(Snoops.PLAYER_BAN, Msg.snoop(snoop));
    }
}