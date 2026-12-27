package net.cytonic.cytosis.report;

import java.time.Instant;
import java.util.UUID;

import com.google.gson.JsonParser;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.Transcoder;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.Cytosis;

public record Report<T extends ReportType<T>>(UUID uuid, ReportContext<T> context, T type,
                                              UUID reporter, UUID player,
                                              Instant submittedAt, boolean resolved,
                                              @Nullable ReportResolution<T> resolution, boolean notified) {

    /**
     * A codec that dispatches to the report type specific codecs registered with the {@link ReportManager} owned
     * {@link ReportCodec}.
     */
    public static final Codec<Report<?>> CODEC = Codec.ForwardRef(
        () -> Cytosis.get(ReportManager.class).getCodec()
    );

    public Report(UUID uuid, ReportContext<T> context, T type, UUID reporter, UUID player,
        Instant submittedAt, boolean resolved) {
        this(uuid, context, type, reporter, player, submittedAt, resolved, null, false);
    }

    @SuppressWarnings("unchecked")
    static <T extends ReportType<T>> Report<T> from(ReportEntity entity) {
        return (Report<T>) Cytosis.get(ReportManager.class).getCodec().fromEntity(entity);
    }

    public static <T extends ReportType<T>> Report<T> create(T type, ReportContext<T> ctx, UUID reporter, UUID player) {
        return new Report<>(UUID.randomUUID(), ctx, type, reporter, player, Instant.now(), false);
    }

    public static Report<?> fromJson(String json) {
        return CODEC.decode(Transcoder.JSON, JsonParser.parseString(json))
            .orElseThrow("Failed to decode report from JSON");
    }

    public String toJson() {
        return CODEC.encode(Transcoder.JSON, this)
            .orElseThrow("Failed to encode report to JSON").toString();
    }
}
