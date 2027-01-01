package net.cytonic.cytosis.data.objects;

import java.util.Set;
import java.util.UUID;

import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import net.minestom.server.codec.Transcoder;

public record PlayerFriends(Set<UUID> friends) {

    public static final Codec<PlayerFriends> CODEC = StructCodec.struct(
        "friends", Codec.UUID_STRING.set(), PlayerFriends::friends,
        PlayerFriends::new
    );

    public String toJson() {
        return CODEC.encode(Transcoder.JSON, this).orElseThrow().toString();
    }
}
