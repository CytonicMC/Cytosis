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

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.utils.Utils;

@With
public record PlayerSession(UUID uuid, String username, @Nullable String skinSignature, @Nullable String skinTextures,
                            Instant createdAt, String clientIp, @Nullable String proxy, @Nullable String serverId,
                            String version) implements dev.minestomunited.entrypoint.session.PlayerSession {

    public static final Codec<PlayerSession> CODEC = StructCodec.struct(
        "uuid", Codec.UUID_STRING, PlayerSession::uuid,
        "username", Codec.STRING, PlayerSession::username,
        "skin_signature", Codec.STRING.optional(), PlayerSession::skinSignature,
        "skin_textures", Codec.STRING.optional(), PlayerSession::skinTextures,
        "created_at", Utils.INSTANT, PlayerSession::createdAt,
        "client_ip", Codec.STRING, PlayerSession::clientIp,
        "proxy_id", Codec.STRING.optional(), PlayerSession::proxy,
        "server_id", Codec.STRING.optional(), PlayerSession::serverId,
        "version", Codec.STRING, PlayerSession::version,
        PlayerSession::new
    );

    public PlayerSession(UUID uuid, String username, @Nullable PlayerSkin skin, Instant createdAt,
        String clientIp, @Nullable String proxy, @Nullable String serverId, String version) {
        this(uuid, username, skin == null ? null : skin.signature(), skin == null ? null : skin.textures(), createdAt,
            clientIp, proxy, serverId, version);
    }

    public static PlayerSession create(dev.minestomunited.entrypoint.session.PlayerSession data) {
        if (data instanceof PlayerSession sesh) return sesh;
        return new PlayerSession(data.uuid(), data.username(), data.playerSkin(), Instant.now(), data.clientIp(),
            data.proxy(),
            Cytosis.CONTEXT.SERVER_ID, data.version());
    }

    public static PlayerSession fromJson(String string) {
        return CODEC.decode(Transcoder.JSON, JsonParser.parseString(string)).orElseThrow();
    }

    @Nullable
    public PlayerSkin playerSkin() {
        if (skinSignature == null || skinTextures == null) {
            return null;
        }
        return new PlayerSkin(skinTextures, skinSignature);
    }

    public String toJson() {
        return CODEC.encode(Transcoder.JSON, this).orElseThrow().toString();
    }

}
