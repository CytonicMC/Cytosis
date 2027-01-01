package net.cytonic.cytosis.managers;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import lombok.NoArgsConstructor;
import net.kyori.adventure.text.Component;

import net.cytonic.cytosis.Bootstrappable;
import net.cytonic.cytosis.CytonicNetwork;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.bootstrap.annotations.CytosisComponent;
import net.cytonic.cytosis.data.Database;
import net.cytonic.cytosis.data.objects.ExpiringMap;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.messaging.NatsManager;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.protocol.publishers.FriendPacketsPublisher;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.cytosis.utils.Players;

/**
 * A class to manage friends
 */
@NoArgsConstructor
@CytosisComponent(dependsOn = {PreferenceManager.class, NatsManager.class, Database.class,
    CytonicNetwork.class}, priority = 10)
public class FriendManager implements Bootstrappable {

    private final Map<UUID, Set<UUID>> friends = new ExpiringMap<>();
    private CytonicNetwork network;
    private Database db;


    @Override
    public void init() {
        this.network = Cytosis.get(CytonicNetwork.class);
        this.db = Cytosis.get(Database.class);
    }


    public void loadFriends(UUID uuid) {
        CompletableFuture.supplyAsync(() -> db.loadFriends(uuid))
            .thenAccept(uuids -> friends.put(uuid, concurrentCopy(uuids)))
            .exceptionally(throwable -> {
                Logger.error("Failed to load friends!", throwable);
                return null;
            });
    }

    private static Set<UUID> concurrentCopy(Set<UUID> uuids) {
        Set<UUID> copy = ConcurrentHashMap.newKeySet();
        copy.addAll(uuids);
        return copy;
    }

    /**
     * Updates the cached friend lists of both players. Lists which aren't loaded on this server are left alone.
     */
    public void addCachedFriend(UUID uuid, UUID friend) {
        friends.computeIfPresent(uuid, (_, list) -> {
            list.add(friend);
            return list;
        });
        friends.computeIfPresent(friend, (_, list) -> {
            list.add(uuid);
            return list;
        });
    }

    /**
     * Updates the cached friend lists of both players. Lists which aren't loaded on this server are left alone.
     */
    public void removeCachedFriend(UUID uuid, UUID friend) {
        friends.computeIfPresent(uuid, (_, list) -> {
            list.remove(friend);
            return list;
        });
        friends.computeIfPresent(friend, (_, list) -> {
            list.remove(uuid);
            return list;
        });
    }

    public void addFriend(UUID uuid, UUID friend) {
        if (uuid.equals(friend)) {
            return; // you can't do that!
        }
        addCachedFriend(uuid, friend);
        Thread.startVirtualThread(() -> {
            db.addFriend(uuid, friend);
            db.addFriend(friend, uuid);
        });
    }

    public void removeFriend(UUID uuid, UUID friend) {
        if (uuid.equals(friend)) return;
        removeCachedFriend(uuid, friend);
        Thread.startVirtualThread(() -> {
            db.removeFriend(uuid, friend);
            db.removeFriend(friend, uuid);
        });
        Cytosis.get(FriendPacketsPublisher.class).sendFriendRemove(uuid, friend);
    }

    public void listFriends(CytosisPlayer player) {
        if (getFriends(player.getUuid()).isEmpty()) {
            player.whoops("You have no friends :(");
            player.sendMessage(Msg.tip("Perhaps you should make some with /friend add <player>"));
            return;
        }

        player.sendMessage(
            Msg.aquaSplash("Friends List", "(" + getFriends(player.getUuid()).size() + ") <dark_gray>»</dark_gray>"));

        for (UUID friend : getFriends(player.getUuid())) {
            boolean online = network.getOnlinePlayers().containsKey(friend);
            String name = Players.trueMiniName(friend);
            player.sendMessage(Msg.mm(" %s %s", online ? "<green>◆</green>" : "<red>◇</red>", name));
        }
    }


    public Set<UUID> getFriends(UUID uuid) {
        return friends.getOrDefault(uuid, ConcurrentHashMap.newKeySet());
    }

    public void sendLogoutMessage(UUID uuid) {
        Component msg = Msg.darkAqua("Friend » %s <gray>left.", Players.trueMiniName(uuid));
        Cytosis.getOnlinePlayers().forEach(player -> {
            if (getFriends(player.getUuid()).contains(uuid)) {
                player.sendMessage(msg);
            }
        });
    }

    public void sendLoginMessage(UUID uuid) {
        Component msg = Msg.darkAqua("Friend » %s <gray>joined.", Players.trueMiniName(uuid));
        Cytosis.getOnlinePlayers().forEach(player -> {
            if (getFriends(player.getUuid()).contains(uuid)) {
                player.sendMessage(msg);
            }
        });
    }
}