package net.cytonic.cytosis.managers;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import lombok.NoArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.Bootstrappable;
import net.cytonic.cytosis.CytonicNetwork;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.bootstrap.annotations.CytosisComponent;
import net.cytonic.cytosis.data.Database;
import net.cytonic.cytosis.data.enums.ChatChannel;
import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.data.objects.ChatMessage;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.metrics.Metrics;
import net.cytonic.cytosis.metrics.MetricsManager;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.cytosis.utils.Players;
import net.cytonic.cytosis.utils.Preferences;
import net.cytonic.protocol.impl.notify.ChatMessageNotifyPacket;

/**
 * This class handles chat messages and channels
 */
@SuppressWarnings("unused")
@NoArgsConstructor
@CytosisComponent(dependsOn = {PreferenceManager.class})
public class ChatManager implements Bootstrappable {

    public static final Map<String, String> EMOJIS = Map.ofEntries(
        Map.entry(":3", "<#f2a7f5>•⩊•</#f2a7f5>"),
        Map.entry(":skull:", "<red>☠</red>"),
        Map.entry("^_^", "<#ecce75>(˶ˆᗜˆ˵)</#ecce75>"),
        Map.entry(">:(", "<red>︵ヽ(`▭´)ﾉ︵</red>"),
        Map.entry("<3", "<#c361eb>⸜(｡˃ ᵕ ˂ )⸝♡</#c361eb>"),
        Map.entry("</3", "<red>\uD83D\uDC94</red>"),
        Map.entry("._.", "⊙﹏⊙"),
        Map.entry(";-;", "<#4354f4>(ￗ﹏ￗ)</#4354f4>"),
        Map.entry(":yoo:", "(╭☞⚆ᗜ⚆)╭☞"),
        Map.entry(":shrug:", "¯\\(ツ)/¯"),
        Map.entry(":yay:", "⸜( ˙˘˙)⸝"),
        Map.entry(":+1:", "(ദി˙ᗜ˙)"),
        Map.entry(":rip:", "<red>\uD83E\uDEA6</red>"),
        Map.entry(":cat:", "ᓚᘏᗢ"),
        Map.entry(":)", "❀◕ ‿ ◕❀")
    );
    private final Cache<UUID, UUID> openPrivateChannels = CacheBuilder.newBuilder()
        .expireAfterWrite(Duration.ofMinutes(5))
        .expireAfterAccess(Duration.ofMinutes(5))
        .build();
    private PreferenceManager preferenceManager;

    @Override
    public void init() {
        this.preferenceManager = Cytosis.get(PreferenceManager.class);
    }

    /**
     * Sets a specified players chat channel
     *
     * @param uuid    The player to set
     * @param channel The channel to set
     */
    public void setChannel(UUID uuid, ChatChannel channel) {
        preferenceManager.updatePlayerPreference(uuid, Preferences.CHAT_CHANNEL, channel);
    }

    /**
     * Gets the player's chat channel
     *
     * @param uuid The player's uuid
     * @return the player's currently selected chat channel
     */
    public ChatChannel getChannel(UUID uuid) {
        return preferenceManager.getPlayerPreference(uuid, Preferences.CHAT_CHANNEL);
    }

    /**
     * Sends a message out to redis.
     *
     * @param originalMessage The original content of the message
     * @param channel         The channel to send the message to
     * @param player          The player who sent the message
     */
    public void sendMessage(String originalMessage, ChatChannel channel, CytosisPlayer player) {
        Cytosis.get(MetricsManager.class).addToLongCounter(Metrics.MESSAGES_SENT, 1, Attributes.of(
            AttributeKey.stringKey("channel"), channel.name(),
            AttributeKey.stringKey("uuid"), player.getUuid().toString()
        ));

        originalMessage = Msg.stripTags(originalMessage);
        if (channel == ChatChannel.ALL) {
            Cytosis.getServer().chatService().handleAllChat(player, originalMessage);
            logMessage(null, player.getUuid(), originalMessage, ChatChannel.ALL);
            return;
        }

        if (channel == ChatChannel.PRIVATE_MESSAGE) {
            handlePrivateMessage(originalMessage, player, null);
            return;
        }
        if (!player.canSendToChannel(channel)) {
            player.whoops("You cannot currently send messages on the <gold>%s</gold> channel.", channel.name());
            return;
        }
        Component content = renderMessage(originalMessage, player.getTrueRank());

        logMessage(null, player.getUuid(), originalMessage, channel);

        Component message = Component.text("");

        Component chan = channel.getPrefix();
        if (channel.isShouldDeanonymize()) {
            message = message.append(chan).append(player.trueFormattedName()).append(content);
        } else {
            message = message.append(chan).append(player.formattedName()).append(content);
        }

        Set<UUID> recipients = null;
        if (channel.isSupportsSelectiveRecipients()) {
            assert channel.getRecipientFunction() != null;
            recipients = channel.getRecipientFunction().apply(player);
        }

        new ChatMessageNotifyPacket.Packet(recipients, channel, message, player.getUuid()).publish();
    }

    public void handlePrivateMessage(String message, CytosisPlayer player, @Nullable UUID recipientId) {
        runIfNotMuted(player, () -> sendPrivateMessage(message, player, recipientId));
    }

    /**
     * Sends a message on behalf of a player, unless they are muted. The mute is looked up asynchronously.
     *
     * @param message The original content of the message
     * @param channel The channel to send the message to
     * @param player  The player who sent the message
     */
    public void sendMessageIfNotMuted(String message, ChatChannel channel, CytosisPlayer player) {
        runIfNotMuted(player, () -> sendMessage(message, channel, player));
    }

    private void runIfNotMuted(CytosisPlayer player, Runnable action) {
        CompletableFuture.runAsync(() -> {
            Database db = Cytosis.get(Database.class);
            if (db.isMuted(player.getUuid())) {
                player.sendMessage(Msg.formatMuteMessage(db.loadPlayer(player.getUuid()).muteData()));
                return;
            }
            action.run();
        }).exceptionally(throwable -> {
            Logger.error("Failed to send a message from " + player.getUuid(), throwable);
            player.error("An error occurred whilst sending your message!");
            return null;
        });
    }

    private void sendPrivateMessage(String message, CytosisPlayer player, @Nullable UUID recipientId) {
        if (recipientId == null) {
            recipientId = openPrivateChannels.getIfPresent(player.getUuid());
            if (recipientId == null) {
                player.setChatChannel(ChatChannel.ALL);
                player.sendMessage(
                    Msg.red("Your active conversation has expired, so you were put in the ALL channel."));
                return;
            }
        }

        CytonicNetwork cn = Cytosis.get(CytonicNetwork.class);

        logMessage(recipientId, player.getUuid(), message, ChatChannel.PRIVATE_MESSAGE);

        String recipient = Players.trueMiniName(recipientId);
        String sender = Players.trueMiniName(player.getUuid());

        Component body = renderPlainMessage(message, player.getTrueRank());
        Component component = Msg.darkAqua("From %s » </dark_aqua>", sender).append(body);
        new ChatMessageNotifyPacket.Packet(Set.of(recipientId), ChatChannel.PRIVATE_MESSAGE, component,
            player.getUuid()).publish();
        player.sendMessage(Msg.darkAqua("To %s » </dark_aqua>", recipient).append(body));
    }

    public void openPrivateMessage(CytosisPlayer player, UUID uuid) {
        openPrivateChannels.put(player.getUuid(), uuid);
    }

    public boolean hasOpenPrivateChannel(CytosisPlayer player, UUID uuid) {
        return openPrivateChannels.getIfPresent(player.getUuid()) == uuid;
    }

    public boolean hasOpenPrivateChannel(CytosisPlayer player) {
        return openPrivateChannels.getIfPresent(player.getUuid()) != null;
    }

    public void logMessage(@Nullable UUID recipient, UUID sender, String message, ChatChannel channel) {
        Thread.ofVirtual().start(() -> Cytosis.get(Database.class).logChatMessage(new ChatMessage(
            Instant.now(), channel, message, sender, recipient
        )));
    }

    /**
     * Renders a chat message in the color of the rank, including the colon separating it from the player's name.
     */
    public static Component renderMessage(String message, PlayerRank rank) {
        return Msg.mm("%s: ", rank.getChatColor()).append(renderPlainMessage(message, rank));
    }

    /**
     * Renders player input literally, only translating emojis. Player text is never parsed as MiniMessage.
     */
    public static Component renderPlainMessage(String message, PlayerRank rank) {
        if (!rank.isHigherOrEqualTo(PlayerRank.SYNAPSE)) return Component.text(message);

        TextComponent.Builder result = Component.text();
        int literalStart = 0;
        int i = 0;
        while (i < message.length()) {
            Map.Entry<String, String> matched = null;
            for (Map.Entry<String, String> entry : EMOJIS.entrySet()) {
                if (message.startsWith(entry.getKey(), i)) {
                    matched = entry;
                    break;
                }
            }
            if (matched == null) {
                i++;
                continue;
            }
            result.append(Component.text(message.substring(literalStart, i)));
            result.append(Msg.mm("%s", matched.getValue()));
            i += matched.getKey().length();
            literalStart = i;
        }
        return result.append(Component.text(message.substring(literalStart))).build();
    }

    public String translateEmojis(String message, PlayerRank rank) {
        if (!rank.isHigherOrEqualTo(PlayerRank.SYNAPSE)) return message;

        StringBuilder result = new StringBuilder();
        int i = 0;

        while (i < message.length()) {
            String matched = null;
            String replacement = null;

            for (Map.Entry<String, String> entry : EMOJIS.entrySet()) {
                String key = entry.getKey();
                if (message.startsWith(key, i)) {
                    matched = key;
                    replacement = entry.getValue();
                    break;
                }
            }

            if (matched != null) {
                result.append(replacement);
                i += matched.length();
            } else {
                result.append(message.charAt(i));
                i++;
            }
        }

        return result.toString();
    }
}
