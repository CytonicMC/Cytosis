package net.cytonic.cytosis.data.objects;

import java.net.SocketAddress;
import java.time.Instant;
import java.util.UUID;

import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import net.minestom.server.codec.Transcoder;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.utils.Utils;

public record PlayerJoin(UUID player, Instant timestamp, String clientIp, String serverId) {

    public static final Codec<PlayerJoin> CODEC = StructCodec.struct(
        "player", Codec.UUID_STRING, PlayerJoin::player,
        "timestamp", Utils.INSTANT, PlayerJoin::timestamp,
        "clientIp", Codec.STRING, PlayerJoin::clientIp,
        "serverId", Codec.STRING, PlayerJoin::serverId,
        PlayerJoin::new
    );

    public PlayerJoin(UUID player, SocketAddress ip) {
        this(player, Instant.now(), ip.toString(), Cytosis.CONTEXT.SERVER_ID);
    }

    public String toJson() {
        return CODEC.encode(Transcoder.JSON, this).orElseThrow().toString();
    }

}
