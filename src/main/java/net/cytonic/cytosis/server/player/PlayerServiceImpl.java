package net.cytonic.cytosis.server.player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import dev.minestomunited.entrypoint.player.PlayerData;
import dev.minestomunited.entrypoint.player.PlayerService;
import org.jetbrains.annotations.Blocking;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.data.Database;

public class PlayerServiceImpl implements PlayerService {

    private final Map<UUID, PlayerData> playerDataMap = new ConcurrentHashMap<>();

    @Blocking
    @Override
    public @Nullable PlayerData loadPlayerData(UUID playerId) {
        return playerDataMap.computeIfAbsent(playerId, k -> Cytosis.get(Database.class).getPlayer(k));
    }

    @Blocking
    @Override
    public void updatePlayerData(PlayerData playerData) {
        playerDataMap.put(playerData.uuid(), playerData);
    }

    @Blocking
    @Override
    public void unloadPlayerData(UUID playerId) {
        PlayerData data = playerDataMap.get(playerId);
        if (data != null) {
            updatePlayerData(data);
        }
        playerDataMap.remove(playerId);
    }
}
