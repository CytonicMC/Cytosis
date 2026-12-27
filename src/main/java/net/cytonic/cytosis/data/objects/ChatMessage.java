package net.cytonic.cytosis.data.objects;

import java.time.Instant;
import java.util.UUID;

import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import net.minestom.server.codec.Transcoder;

import net.cytonic.cytosis.data.enums.ChatChannel;
import net.cytonic.cytosis.utils.Utils;


public record ChatMessage(Instant sentAt, ChatChannel channel, String content, UUID sender, UUID recipient) {

    public static final Codec<ChatMessage> CODEC = StructCodec.struct(
        "sent_at", Utils.INSTANT_MILLIS, ChatMessage::sentAt,
        "channel", Codec.Enum(ChatChannel.class), ChatMessage::channel,
        "content", Codec.STRING, ChatMessage::content,
        "sender", Codec.UUID_STRING, ChatMessage::sender,
        "recipient", Codec.UUID_STRING.optional(), ChatMessage::recipient,
        ChatMessage::new
    );


    public String toJson() {
        return CODEC.encode(Transcoder.JSON, this).orElseThrow().toString();
    }
}
