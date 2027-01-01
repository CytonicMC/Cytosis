package net.cytonic.cytosis.protocol.publishers;

import java.util.UUID;

import lombok.NoArgsConstructor;
import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.bootstrap.annotations.CytosisComponent;
import net.cytonic.cytosis.data.objects.CytonicServer;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.protocol.impl.objects.SendPlayerToServerProtocolObject;
import net.cytonic.protocol.impl.objects.SendPlayerToServerTypeProtocolObject;

@CytosisComponent
@NoArgsConstructor
public class SendPlayerToServerPacketPublisher {

    /**
     * Sends a message to the NATS server telling the proxies to move a player to a different server
     *
     * @param uuid   The player to move
     * @param server the destination server
     */
    public void sendPlayerToServer(UUID uuid, CytonicServer server) {
        new SendPlayerToServerProtocolObject.Packet(uuid, server.id()).request((response, throwable) -> {
            if (Cytosis.getPlayer(uuid).isEmpty()) {
                return;
            }
            CytosisPlayer player = Cytosis.getPlayer(uuid).get();
            if (throwable != null) {
                player.error("An error occurred whilst sending you to %s!", server.id());
                Logger.error("Failed to send player " + uuid + " to " + server.id(), throwable);
                return;
            }
            if (response == null) {
                player.error("An error occurred whilst sending you to %s!", server.id());
                return;
            }

            if (!response.success()) {
                player.error("An error occurred whilst sending you to %s! <red>(%s)</red>",
                    server.id(), response.message());
            } else {
                player.network("Sending you to %s!", server.id());
            }
        });
    }

    public void sendPlayerToGenericServer(UUID player, Key type, @Nullable String displayName) {
        new SendPlayerToServerTypeProtocolObject.Packet(player, type).request((response, throwable) -> {
            if (Cytosis.getPlayer(player).isEmpty()) {
                return;
            }
            CytosisPlayer p = Cytosis.getPlayer(player).get();
            if (throwable != null) {
                p.error("An error occurred whilst sending you to %s!",
                    displayName == null ? "a server" : displayName);
                Logger.error("An error occurred whilst sending " + player + " to a generic " + type.asString()
                    + "! <red>(%s)</red>", throwable);
                return;
            }
            if (response == null) {
                p.error("An error occurred whilst sending you to %s!",
                    displayName == null ? "a server" : displayName);
                return;
            }

            if (!response.success()) {
                p.error("An error occurred whilst sending you to %s! <red>(%s)</red>",
                    displayName == null ? "a server" : displayName, response.message());
            } else {
                p.sendMessage(Msg.network("Sending you to %s!", displayName == null ? "a server" : displayName));
            }
        });
    }
}
