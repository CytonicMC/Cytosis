package net.cytonic.cytosis.data.objects;

import java.time.Instant;
import java.util.UUID;

import com.google.gson.JsonParser;
import lombok.With;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import net.minestom.server.codec.Transcoder;
import net.minestom.server.entity.PlayerSkin;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.utils.Utils;

@With
public record PlayerData(UUID uuid, String username, PlayerRank rank, int amber, Instant firstJoin,
                         Instant lastSeen) implements
    dev.minestomunited.entrypoint.player.PlayerData {

    public static Codec<PlayerData> CODEC = StructCodec.struct(
        "uuid", Codec.UUID_STRING, PlayerData::uuid,
        "username", Codec.STRING, PlayerData::username,
        "rank", PlayerRank.CODEC, PlayerData::rank,
        "amber", Codec.INT, PlayerData::amber,
        "first_join", Utils.INSTANT_MILLIS, PlayerData::firstJoin,
        "last_seen", Utils.INSTANT_MILLIS, PlayerData::lastSeen,
        PlayerData::new
    );

    public PlayerData(UUID uuid, String username) {
        this(uuid, username, PlayerRank.DEFAULT, 0, Instant.now(), Instant.now());
    }

    public static PlayerData fromJson(String string) {
        return CODEC.decode(Transcoder.JSON, JsonParser.parseString(string)).orElseThrow();
    }

    @Override
    public @Nullable PlayerSkin playerSkin() {
        throw new UnsupportedOperationException("This is a player data object not a session object.");
    }

    @Override
    public @NonNull String ip() {
        throw new UnsupportedOperationException("This is a player data object not a session object.");
    }

    @Override
    public @Nullable String proxy() {
        throw new UnsupportedOperationException("This is a player data object not a session object.");
    }

    @Override
    public @NonNull String version() {
        throw new UnsupportedOperationException("This is a player data object not a session object.");
    }

    public String toJson() {
        return CODEC.encode(Transcoder.JSON, this).orElseThrow().toString();
    }
}
