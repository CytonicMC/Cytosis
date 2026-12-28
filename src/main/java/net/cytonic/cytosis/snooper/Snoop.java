package net.cytonic.cytosis.snooper;

import java.time.Instant;

import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import net.minestom.server.codec.Transcoder;

import net.cytonic.cytosis.utils.Utils;

public record Snoop(String channel, byte target, String content, Instant created) {


    public static final Codec<Snoop> CODEC = StructCodec.struct(
        "channel", Codec.STRING, Snoop::channel,
        "target", Codec.BYTE, Snoop::target,
        "content", Codec.STRING, Snoop::content,
        "created_at", Utils.INSTANT, Snoop::created,
        Snoop::new
    );

    public Snoop(String channel, byte target, String content) {
        this(channel, target, content, Instant.now());
    }

    public String toJson() {
        return CODEC.encode(Transcoder.JSON, this).orElseThrow().toString();
    }
}
