package net.cytonic.cytosis;

import java.time.Instant;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import lombok.Getter;
import lombok.NoArgsConstructor;

import net.cytonic.cytosis.bootstrap.annotations.CytosisComponent;
import net.cytonic.cytosis.data.Database;
import net.cytonic.cytosis.data.DatabaseSpec.PlayerEntry;
import net.cytonic.cytosis.data.RedisDatabase;
import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.data.objects.BiMap;
import net.cytonic.cytosis.data.objects.CytonicServer;
import net.cytonic.cytosis.data.objects.PlayerData;
import net.cytonic.cytosis.data.objects.PunishmentData;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.managers.RankManager;
import net.cytonic.protocol.impl.notify.PlayerChangeServerNotifyPacket;
import net.cytonic.protocol.utils.NotifyHandler;


/**
 * A class that holds data about the status of the Cytonic network
 */
@Getter
@NoArgsConstructor
@CytosisComponent(dependsOn = {RankManager.class, RedisDatabase.class, Database.class})
public class CytonicNetwork implements Bootstrappable {

    private final BiMap<UUID, String> lifetimePlayers = new BiMap<>();
    private final BiMap<UUID, String> lifetimeFlattened = new BiMap<>(); // uuid, lowercased name
    //          ** This is for reference and should not be used to set data **
    private final Map<UUID, PlayerRank> cachedPlayerRanks = new ConcurrentHashMap<>(); // <player, rank>
    private final BiMap<UUID, String> onlinePlayers = new BiMap<>();
    private final BiMap<UUID, String> onlineFlattened = new BiMap<>(); // uuid, lowercased name
    private final Map<String, CytonicServer> servers = new ConcurrentHashMap<>(); // online servers
    private final Map<UUID, String> networkPlayersOnServers = new ConcurrentHashMap<>(); // uuid, server id
    private final Map<UUID, PunishmentData> bannedPlayers = new ConcurrentHashMap<>();
    private final Map<UUID, PunishmentData> mutedPlayers = new ConcurrentHashMap<>();

    private CytosisContext cytosisContext;
    private Database gdb;

    @Override
    public void init() {
        this.cytosisContext = Cytosis.CONTEXT;
        this.gdb = cytosisContext.getComponent(Database.class);
        importData();
        getServers().put(cytosisContext.SERVER_ID, cytosisContext.currentServer());
    }

    /**
     * Adds a player to the cache
     *
     * @param name The player's name
     * @param uuid The player's UUID
     */
    public void addPlayer(String name, UUID uuid) {
        onlinePlayers.put(uuid, name);
        onlineFlattened.put(uuid, name.toLowerCase());
        lifetimePlayers.put(uuid, name);
        lifetimeFlattened.put(uuid, name.toLowerCase());
        // the player has not played before
        cachedPlayerRanks.putIfAbsent(uuid, PlayerRank.DEFAULT);

        CompletableFuture.supplyAsync(() -> {
            try {
                return gdb.loadPlayer(uuid);
            } catch (NoSuchElementException e) {
                return new PlayerEntry(new PlayerData(uuid, name), null, null);
            }
        }).thenAcceptAsync(e -> {
            cachedPlayerRanks.put(uuid, e.data().rank());
            cytosisContext.getComponent(RedisDatabase.class)
                .addToGlobalHash("player_ranks", uuid.toString(), e.data().rank().name());
            if (e.banData() != null && e.banData().isInEffect()) {
                bannedPlayers.put(uuid, e.banData());
            } else {
                bannedPlayers.remove(uuid);
            }
            if (e.muteData() != null && e.muteData().isInEffect()) {
                mutedPlayers.put(uuid, e.muteData());
            } else {
                mutedPlayers.remove(uuid);
            }
        }).exceptionally(throwable -> {
            Logger.error("Failed to load the data of " + uuid, throwable);
            return null;
        });
    }

    /**
     * Updates the player's cached rank.
     *
     * @param uuid The player's UUID
     * @param rank The player's new rank
     */
    public void updateCachedPlayerRank(UUID uuid, PlayerRank rank) {
        cachedPlayerRanks.put(uuid, rank);
    }

    /**
     * Removes the player from the cache
     *
     * @param name The player's name
     * @param uuid The player's UUID
     */
    public void removePlayer(String name, UUID uuid) {
        onlinePlayers.remove(uuid, name);
        onlineFlattened.remove(uuid, name.toLowerCase());
        String playerServer = networkPlayersOnServers.get(uuid);
        networkPlayersOnServers.remove(uuid, playerServer);
    }


    public boolean hasPlayedBefore(UUID uuid) {
        return lifetimePlayers.containsKey(uuid);
    }

    @NotifyHandler
    public void processPlayerServerChange(PlayerChangeServerNotifyPacket.Packet packet) {
        networkPlayersOnServers.remove(packet.player());
        networkPlayersOnServers.put(packet.player(), packet.newServer());
    }


    public void importData() {
        RedisDatabase redis = cytosisContext.getComponent(RedisDatabase.class);
        onlinePlayers.clear();
        onlineFlattened.clear();
        servers.clear();
        networkPlayersOnServers.clear();

        redis.getHash("online_players").forEach((rawuuid, name) -> {
            UUID uuid = UUID.fromString(rawuuid);
            onlinePlayers.put(uuid, name);
            onlineFlattened.put(uuid, name.toLowerCase());
        });

        redis.getHash("player_servers")
            .forEach((id, server) -> networkPlayersOnServers.put(UUID.fromString(id), server));

        importPlayers();
    }

    private void importPlayers() {
        for (PlayerEntry p : gdb.loadPlayers()) {
            lifetimePlayers.put(p.data().uuid(), p.data().username());
            lifetimeFlattened.put(p.data().uuid(), p.data().username().toLowerCase());
            cachedPlayerRanks.put(p.data().uuid(), p.data().rank());

            if (p.banData() != null && p.banData().active()) {
                if (p.banData().expiry() != null && p.banData().expiry().isBefore(Instant.now())) {
                    this.gdb.unban(p.data().uuid(), null, "Natural expiry");
                    RedisDatabase redis = cytosisContext.getComponent(RedisDatabase.class);
                    redis.removeFromGlobalHash("banned_players", p.data().uuid().toString());
                } else {
                    bannedPlayers.put(p.data().uuid(), p.banData());
                }
            }

            if (p.muteData() != null && p.muteData().active()) {
                if (p.muteData().expiry() != null && p.muteData().expiry().isBefore(Instant.now())) {
                    this.gdb.unmute(p.data().uuid(), null, "Natural expiry");
                } else {
                    mutedPlayers.put(p.data().uuid(), p.muteData());
                }
            }
        }
    }

    /**
     * Gets if the specific player is connected to any server in the network
     *
     * @param player the player to check
     * @return if the player is on a server connected to the network.
     */
    public boolean isOnline(UUID player) {
        return onlinePlayers.containsKey(player);
    }
}
