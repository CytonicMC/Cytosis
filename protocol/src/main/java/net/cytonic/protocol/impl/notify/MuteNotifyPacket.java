package net.cytonic.protocol.impl.notify;

import java.util.UUID;

import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;

import net.cytonic.protocol.Message;
import net.cytonic.protocol.NoResponse;
import net.cytonic.protocol.impl.notify.MuteNotifyPacket.Packet;

public class MuteNotifyPacket extends NoResponse<Packet> {

    @Override
    public String getSubject() {
        return "players.mute.notify";
    }

    @Override
    public Codec<Packet> getCodec() {
        return Packet.CODEC;
    }

    public record Packet(UUID uuid) implements Message<MuteNotifyPacket.Packet, Void> {

        public static final Codec<Packet> CODEC = StructCodec.struct(
            "uuid", Codec.UUID_STRING, Packet::uuid,
            Packet::new
        );
    }
}
