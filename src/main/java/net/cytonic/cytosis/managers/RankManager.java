package net.cytonic.cytosis.managers;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import lombok.NoArgsConstructor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.color.TeamColor;
import net.minestom.server.component.DataComponents;
import net.minestom.server.network.packet.server.play.TeamsPacket;
import net.minestom.server.scoreboard.Team;
import net.minestom.server.scoreboard.TeamBuilder;
import org.jetbrains.annotations.Blocking;

import net.cytonic.cytosis.Bootstrappable;
import net.cytonic.cytosis.CytonicNetwork;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.bootstrap.annotations.CytosisComponent;
import net.cytonic.cytosis.commands.utils.CommandHandler;

import net.cytonic.cytosis.data.Database;
import net.cytonic.cytosis.data.RedisDatabase;
import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.data.objects.ExpiringMap;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.player.CytosisPlayer;

/**
 * A class that manages player ranks
 */
@NoArgsConstructor
@CytosisComponent(dependsOn = {RedisDatabase.class, Database.class})
public class RankManager implements Bootstrappable {

    private final ConcurrentHashMap<UUID, PlayerRank> rankMap = new ExpiringMap<>();
    private final ConcurrentHashMap<PlayerRank, Team> teamMap = new ConcurrentHashMap<>();
    private RedisDatabase redis;
    private Database db;

    /**
     * Creates the teams for cosmetic ranks
     */
    @Override
    public void init() {
        this.redis = Cytosis.get(RedisDatabase.class);
        this.db = Cytosis.get(Database.class);
        for (PlayerRank value : PlayerRank.values()) {
            Team team = new TeamBuilder(value.ordinal() + value.name(), MinecraftServer.getTeamManager()).collisionRule(
                    TeamsPacket.CollisionRule.NEVER)
                .teamColor(TeamColor.valueOf(value.getTeamColor().name()))
                .prefix(value.getPrefix())
                .build();
            teamMap.put(value, team);
        }
    }

    @Blocking
    public void loadPlayerNow(UUID uuid) {
        PlayerRank rank = PlayerRank.DEFAULT;
        String cachedRank = redis.getFromGlobalHash("player_ranks", uuid.toString());
        if (cachedRank != null) {
            rank = PlayerRank.valueOf(cachedRank);
        } else {
            // we need to load it for next time!
            CompletableFuture.supplyAsync(() -> db.getRank(uuid))
                .thenAccept(playerRank -> {
                rankMap.put(uuid, playerRank);
                Cytosis.get(CytonicNetwork.class).updateCachedPlayerRank(uuid, playerRank);
                    redis.addToGlobalHash("player_ranks", uuid.toString(), playerRank.name());
            });
        }
        rankMap.put(uuid, rank);
    }

    public void addPlayer(CytosisPlayer player) {
        // cache the rank
        CompletableFuture.supplyAsync(() -> db.getRank(player.getUuid()))
            .whenComplete((playerRank, throwable) -> {
            if (throwable != null) {
                Logger.error("An error occured whilst fetching " + player.getUsername() + "'s rank!", throwable);
                return;
            }
            player.setRankUnsafe(playerRank);
            rankMap.put(player.getUuid(), playerRank);
            Cytosis.get(CytonicNetwork.class).updateCachedPlayerRank(player.getUuid(), playerRank);
            Thread.ofVirtual().start(() -> redis
                .addToGlobalHash("player_ranks", player.getUuid()
                    .toString(), playerRank.name()));
            if (player.isNicked()) {
                return; // don't setup cosmetics for nicked players
            }
            setupCosmetics(player, playerRank);
        });
    }

    public void changeRank(CytosisPlayer player, PlayerRank rank) {
        if (!rankMap.containsKey(player.getUuid())) {
            throw new IllegalStateException(
                "The player " + player.getUsername() + " is not yet initialized! Call addPlayer(Player) first!");
        }

        rankMap.put(player.getUuid(), rank);
        player.setRankUnsafe(rank);
        if (player.isNicked()) {
            // the cosmetics would reveal their real rank
            Cytosis.get(CommandHandler.class).recalculateCommands(player);
        } else {
            setupCosmetics(player, rank);
        }
        Cytosis.get(CytonicNetwork.class).updateCachedPlayerRank(player.getUuid(), rank);
        player.refreshCommands();
        Thread.startVirtualThread(() -> {
            redis.addToGlobalHash("player_ranks", player.getUuid().toString(), rank.name());
            db.setRank(player.getUuid(), rank);
        });
    }


    public void changeRankSilently(UUID player, PlayerRank rank) {
        rankMap.put(player, rank);
    }

    public void setupCosmetics(CytosisPlayer player, PlayerRank rank) {
        String username = player.getUsername();
        teamMap.forEach((other, team) -> {
            if (other != rank && team.getMembers().contains(username)) team.removeMember(username);
        });
        teamMap.get(rank).addMember(username);
        player.set(DataComponents.CUSTOM_NAME, rank.getPrefix().append(player.getName()));
        Cytosis.get(CommandHandler.class).recalculateCommands(player);
        if (player.isVanished()) {
            player.setVanished(true); // ranks can mess up the visuals sometimes
        }
    }


    public void loadPlayer(UUID player) {
        Thread.startVirtualThread(() -> loadPlayerNow(player));
    }


    public Optional<PlayerRank> getPlayerRank(UUID uuid) {
        return Optional.ofNullable(rankMap.get(uuid));
    }
}