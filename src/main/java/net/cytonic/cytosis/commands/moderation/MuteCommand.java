package net.cytonic.cytosis.commands.moderation;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import net.kyori.adventure.text.Component;
import net.minestom.server.command.builder.arguments.ArgumentStringArray;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.arguments.ArgumentWord;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;

import net.cytonic.cytosis.CytonicNetwork;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.commands.utils.CommandUtils;
import net.cytonic.cytosis.commands.utils.CytosisCommand;
import net.cytonic.cytosis.config.Snoops;
import net.cytonic.cytosis.data.Database;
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

public class MuteCommand extends CytosisCommand {

    public MuteCommand() {
        super("mute");
        setCondition(CommandUtils.IS_MODERATOR);
        setDefaultExecutor(
            (sender, ignored) -> sender.sendMessage(Msg.red("Usage: /mute <player> <duration> <reason>")));
        ArgumentWord playerArg = ArgumentType.Word("target");
        playerArg.setSuggestionCallback((sender, ignored, suggestion) -> {
            if (sender instanceof CytosisPlayer player) {
                player.sendActionBar(Msg.mm("<green>Fetching players..."));
            }
            Cytosis.get(CytonicNetwork.class).getLifetimePlayers()
                .forEach((uuid, name) -> suggestion.addEntry(new SuggestionEntry(name)));
        });
        ArgumentWord durationArg = ArgumentType.Word("duration");
        durationArg.setSuggestionCallback((_, _, suggestion) -> {
            suggestion.addEntry(new SuggestionEntry("1h"));
            suggestion.addEntry(new SuggestionEntry("12h"));
            suggestion.addEntry(new SuggestionEntry("1d"));
            suggestion.addEntry(new SuggestionEntry("7d"));
            suggestion.addEntry(new SuggestionEntry("30d"));
        });
        ArgumentStringArray reasonArg = ArgumentType.StringArray("reason");

        addSyntax((sender, context) -> {
            if (!(sender instanceof CytosisPlayer actor)) return;
            if (!actor.isModerator()) {
                actor.whoops("You don't have permission to use this command!");
                return;
            }

            final String target = context.get(playerArg);
            final String rawDur = context.get(durationArg);
            final Instant dur;
            try {
                dur = DurationParser.parseInstant(rawDur);
            } catch (IllegalArgumentException | ArithmeticException e) {
                actor.whoops("Invalid duration '%s'. Use a value such as 1h, 7d, or -1.", rawDur);
                return;
            }
            final String reason = String.join(" ", context.get(reasonArg));

            mutePlayer(actor, target, reason, dur);
        }, playerArg, durationArg, reasonArg);
    }

    private void mutePlayer(CytosisPlayer actor, String target, String reason, Instant duration) {
        CytonicNetwork network = Cytosis.get(CytonicNetwork.class);
        if (!network.getLifetimePlayers().containsValue(target)) {
            actor.whoops("The player %s doesn't exist!", target);
            return;
        }
        Database db = Cytosis.get(Database.class);
        UUID uuid = network.getLifetimeFlattened().getByValue(target.toLowerCase());

        PunishmentData data = new PunishmentData(ModerationIds.newMuteId(), reason, actor.getUuid(), duration);
        CompletableFuture.supplyAsync(() -> {
            if (db.getRank(uuid).isStaff()) {
                actor.sendMessage(
                    Msg.mm("%s<gray> is a staff member and cannot be <red>muted</red>!", Players.trueMiniName(uuid)));
                return false;
            }
            return db.mute(uuid, data);
        }).thenAcceptAsync(aBoolean -> {
            if (aBoolean) {
                Component snoop = actor.formattedName().append(Msg.grey(" muted "))
                    .append(SnoopUtils.toTarget(uuid))
                    .append(Msg.grey(" " + DurationParser.describePunishment(duration) + "."));

                Cytosis.get(SnooperManager.class).sendSnoop(Snoops.PLAYER_MUTE, Msg.snoop(snoop));
                Cytosis.get(MetricsManager.class).addToLongCounter(Metrics.PLAYER_MUTES, 1, Attributes.of(
                    AttributeKey.stringKey("uuid"), uuid.toString(),
                    AttributeKey.stringKey("actor"), actor.getUuid().toString()
                ));
                String durationText = DurationParser.describePunishment(duration);
                actor.sendMessage(Msg.mm("<gray>%s was successfully muted <red>%s</red>. \n<aqua>Reason: %s",
                    Players.trueMiniName(uuid), durationText, reason));
            } else {
                actor.error("Failed to mute %s.", Players.trueMiniName(uuid));
            }
        }).exceptionally(throwable -> {
            Logger.error("Failed to mute " + uuid, throwable);
            actor.error("An error occurred whilst muting %s!", Players.trueMiniName(uuid));
            return null;
        });
    }
}