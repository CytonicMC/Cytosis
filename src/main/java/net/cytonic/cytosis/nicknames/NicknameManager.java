package net.cytonic.cytosis.nicknames;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import dev.minestomunited.common.codecUtils.CodecUtils;
import lombok.With;
import net.kyori.adventure.text.Component;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.MetadataDef;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.PlayerSkin;
import net.minestom.server.network.packet.server.play.DestroyEntitiesPacket;
import net.minestom.server.network.packet.server.play.PlayerInfoRemovePacket;
import net.minestom.server.network.packet.server.play.PlayerInfoUpdatePacket;
import net.minestom.server.network.packet.server.play.SpawnEntityPacket;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.Bootstrappable;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.bootstrap.annotations.CytosisComponent;
import net.cytonic.cytosis.config.Snoops;
import net.cytonic.cytosis.data.RedisDatabase;
import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.managers.PlayerListManager;
import net.cytonic.cytosis.managers.RankManager;
import net.cytonic.cytosis.managers.SnooperManager;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.Events;
import net.cytonic.cytosis.utils.MetadataPacketBuilder;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.cytosis.utils.Preferences;

@CytosisComponent(dependsOn = {PlayerListManager.class})
public class NicknameManager implements Bootstrappable {

    //todo: Look into masking UUIDs in outgoing packets
    private final Map<UUID, NicknameData> nicknames = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> maskedUuids = new ConcurrentHashMap<>();
    private RankManager rankManager;
    private RedisDatabase redis;

    public NicknameManager() {
        // remove them from this memory cache
        Events.onPlayerLeaveNetwork(event -> {
            nicknames.remove(event.player());
            maskedUuids.remove(event.player());
        });
    }

    public static String translateSkin(CytosisPlayer player, @Nullable String skin) {
        if (skin == null) {
            return "<#BE9025>Steve/Alex skin</#BE9025>";
        }
        PlayerSkin trueSkin = player.getTrueSkin();
        if (trueSkin != null && skin.equals(trueSkin.textures())) {
            return "<#BE9025>My normal skin</#BE9025>";
        }
        return "<#BE9025>Random Skin</#BE9025>";
    }

    @Override
    public void init() {
        this.rankManager = Cytosis.get(RankManager.class);
        this.redis = Cytosis.get(RedisDatabase.class);
    }

    public boolean isNicked(UUID player) {
        return nicknames.containsKey(player);
    }

    public void nicknamePlayer(UUID playerUuid, NicknameData data) {
        if (Cytosis.getPlayer(playerUuid).isEmpty()) return;
        if (nicknames.containsKey(playerUuid)) return;

        CytosisPlayer player = Cytosis.getPlayer(playerUuid).get();
        UUID masked = maskedUuids.computeIfAbsent(playerUuid, uuid -> UUID.randomUUID());

        data = data.withUuid(masked); // viewers added later are sent this one
        nicknames.put(playerUuid, data);
        addToTrackedNicknames(playerUuid, data.nickname());
        sendNicknamePacketsToAll(player, masked, false);
        player.updatePreference(Preferences.NICKNAME_DATA, data);

        PlayerSkin skin = data.skin();
        Component msg = player.trueFormattedName().append(Msg.aqua(" has been nicked to "))
            .append(player.formattedName())
            .append(
                Msg.aqua(" (Skin: %s)!",
                    Msg.stripTags(
                        translateSkin(player, skin == null ? null : skin.textures()).replace("My", "Their"))));

        Cytosis.get(SnooperManager.class).sendSnoop(Snoops.PLAYER_NICKNAME, Msg.snoop(msg));
    }

    /**
     * Sends the packets to the player to display their nickname.
     *
     * @param player      the player to "nickname"
     * @param freshViewer if the player has no existing viewer
     */
    public void sendNicknamePacketsToAll(CytosisPlayer player, UUID masked, boolean freshViewer) {
        for (Player viewer : player.getViewers()) {
            sendNicknamePacketsToPlayer(player, (CytosisPlayer) viewer, masked, freshViewer);
        }
    }

    public void sendNicknamePacketsToPlayer(CytosisPlayer player, CytosisPlayer target, UUID masked,
        boolean freshViewer) {
        ArrayList<PlayerInfoUpdatePacket.Property> properties = new ArrayList<>();
        NicknameData data = getData(player.getUuid());
        if (data == null) return;
        if (data.skin() != null) {
            properties.add(
                new PlayerInfoUpdatePacket.Property("textures", data.skin().textures(), data.skin().signature()));
        }
        PlayerInfoUpdatePacket.Entry entry = new PlayerInfoUpdatePacket.Entry(masked, data.nickname(), properties,
            false, 0, GameMode.SURVIVAL, null, null, 1, true);

        if (!freshViewer) {
            // remove the old player info and entity -- avoids nickname detection
            target.sendPackets(new PlayerInfoRemovePacket(player.getUuid()), // look into this
                new DestroyEntitiesPacket(player.getEntityId()));
        }
        target.sendPackets(new PlayerInfoUpdatePacket(PlayerInfoUpdatePacket.Action.ADD_PLAYER, entry),
            new SpawnEntityPacket(player.getEntityId(), masked, EntityType.PLAYER, player.getPosition(),
                player.getPosition().yaw(), 0, Vec.ZERO),
            MetadataPacketBuilder.builder(player.getMetadataPacket())
                .setByte(MetadataDef.Avatar.DISPLAYED_MODEL_PARTS_FLAGS.index(), (byte) 127)
                .build());
        rankManager.setupCosmetics(player, data.rank());
    }

    @Nullable
    public NicknameData getData(UUID playerUuid) {
        return nicknames.get(playerUuid);
    }

    public void disableNickname(UUID playerUuid) {
        if (Cytosis.getPlayer(playerUuid).isEmpty()) return;
        if (!nicknames.containsKey(playerUuid)) return;

        CytosisPlayer player = Cytosis.getPlayer(playerUuid).get();

        NicknameData data = nicknames.remove(playerUuid);
        if (data == null) return;
        redis.removeFromHash("cytosis:nicknames", playerUuid.toString());
        redis.removeFromHash("cytosis:nicknames_reverse", data.nickname());
        sendRemovePackets(player);
        rankManager.setupCosmetics(player, player.getTrueRank());
        player.updatePreference(Preferences.NICKNAME_DATA, null);
    }

    public void sendRemovePackets(CytosisPlayer player) {
        final UUID masked = maskedUuids.get(player.getUuid());
        for (Player viewer : player.getViewers()) {
            ArrayList<PlayerInfoUpdatePacket.Property> properties = new ArrayList<>();

            if (player.getTrueSkin() == null) return;
            properties.add(new PlayerInfoUpdatePacket.Property("textures", player.getTrueSkin()
                .textures(), player.getTrueSkin()
                .signature()));
            PlayerInfoUpdatePacket.Entry entry = new PlayerInfoUpdatePacket.Entry(player.getUuid(),
                player.getTrueUsername(), properties, false, 0, GameMode.SURVIVAL, null, null, 1, true);
            // remove the old player info and entity
            viewer.sendPackets(new PlayerInfoRemovePacket(masked), new DestroyEntitiesPacket(player.getEntityId()));
            viewer.sendPackets(new PlayerInfoUpdatePacket(PlayerInfoUpdatePacket.Action.ADD_PLAYER, entry),
                new SpawnEntityPacket(player.getEntityId(), player.getUuid(), EntityType.PLAYER,
                    player.getPosition(), player.getPosition()
                    .yaw(), 0, Vec.ZERO),
                MetadataPacketBuilder.builder(player.getMetadataPacket())
                    .setByte(MetadataDef.Avatar.DISPLAYED_MODEL_PARTS_FLAGS.index(), (byte) 127)
                    .build());
        }
    }

    public void loadNickedPlayer(CytosisPlayer player) {
        NicknameData data = player.getPreference(Preferences.NICKNAME_DATA);
        if (data == null) return;
        UUID maskedUuid = data.uuid();
        if (maskedUuid == null || data.isEmpty()) {
            maskedUuid = UUID.randomUUID();
            data = data.withUuid(maskedUuid);
            player.updatePreference(Preferences.NICKNAME_DATA, data);
        }
        this.maskedUuids.put(player.getUuid(), maskedUuid);
        this.nicknames.put(player.getUuid(), data);
        addToTrackedNicknames(player.getUuid(), data.nickname());
        sendNicknamePacketsToAll(player, maskedUuid, false);
    }

    @Nullable
    public CytosisPlayer getPlayerByNickname(String name) {
        for (Map.Entry<UUID, NicknameData> entry : nicknames.entrySet()) {
            if (entry.getValue().nickname().equalsIgnoreCase(name)) {
                return Cytosis.getPlayer(entry.getKey()).orElse(null);
            }
        }
        return null;
    }

    public List<String> getActiveNicknames() {
        List<String> names = new ArrayList<>();
        for (Map.Entry<UUID, NicknameData> entry : nicknames.entrySet()) {
            names.add(entry.getValue().nickname());
        }
        return names;
    }

    public Set<String> getNetworkNicknames() {
        return new HashSet<>(redis.getHash("cytosis:nicknames").values());
    }

    private void addToTrackedNicknames(UUID playerUuid, String nickname) {
        redis.addToHash("cytosis:nicknames", playerUuid.toString(), nickname);
        redis.addToHash("cytosis:nicknames_reverse", nickname, playerUuid.toString());
    }

    public @Nullable UUID deanonymizePlayer(String nickname) {
        // on this server
        for (Map.Entry<UUID, NicknameData> entry : nicknames.entrySet()) {
            if (entry.getValue().nickname().equalsIgnoreCase(nickname)) {
                return entry.getKey();
            }
        }

        String raw = redis.getFromHash("cytosis:nicknames_reverse", nickname);
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @With
    public record NicknameData(UUID uuid, String nickname, PlayerRank rank, @Nullable PlayerSkin skin) {

        private static final UUID DEFAULT_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");

        public static final Codec<NicknameData> CODEC = StructCodec.struct(
            "uuid", Codec.UUID_STRING.optional(DEFAULT_UUID), NicknameData::uuid,
            "nickname", Codec.STRING, NicknameData::nickname,
            "rank", PlayerRank.CODEC, NicknameData::rank,
            "skin", CodecUtils.PLAYER_SKIN.optional(), NicknameData::skin,
            NicknameData::new
        );
        public static final NicknameData EMPTY = new NicknameData(DEFAULT_UUID, "", PlayerRank.DEFAULT, null);

        public boolean isEmpty() {
            return uuid.equals(DEFAULT_UUID);
        }
    }
}