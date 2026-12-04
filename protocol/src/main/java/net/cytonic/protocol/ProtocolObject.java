package net.cytonic.protocol;

import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.cytonic.protocol.serializer.ReturnSerializable;
import net.cytonic.protocol.serializer.Serializable;
import net.cytonic.protocol.utils.NatsAPI;

public abstract class ProtocolObject<T, R> implements Serializable<T>, ReturnSerializable<R>, Subject {

    public void request(T message, BiConsumer<R, Throwable> onResponse) {
        request(getSubject(), message, onResponse);
    }

    public void request(String subject, T message, BiConsumer<R, @Nullable Throwable> onResponse) {
        NatsAPI.INSTANCE.request(subject, serializeToString(message),
            (bytes, throwable) -> {
                if (throwable != null) {
                    onResponse.accept(null, throwable);
                    return;
                }
                if (bytes == null) {
                    onResponse.accept(null, new IllegalStateException("NATS request completed without a response"));
                    return;
                }
                final R response;
                try {
                    response = deserializeReturnFromString(new String(bytes));
                } catch (RuntimeException e) {
                    onResponse.accept(null, e);
                    return;
                }
                onResponse.accept(response, null);
            });
    }
}
