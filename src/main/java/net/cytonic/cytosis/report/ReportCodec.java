package net.cytonic.cytosis.report;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import com.google.gson.JsonParser;
import lombok.NoArgsConstructor;
import net.kyori.adventure.key.Key;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.Result;
import net.minestom.server.codec.StructCodec;
import net.minestom.server.codec.Transcoder;
import net.minestom.server.codec.Transcoder.MapBuilder;
import net.minestom.server.codec.Transcoder.MapLike;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.utils.Utils;

@NoArgsConstructor
public final class ReportCodec implements Codec<Report<?>> {

    private static final String UUID_FIELD = "uuid";
    private static final String TYPE_FIELD = "type";
    private static final String REPORTER_FIELD = "reporter";
    private static final String PLAYER_FIELD = "player";
    private static final String SUBMITTED_AT_FIELD = "submitted_at";
    private static final String RESOLVED_FIELD = "resolved";
    private static final String NOTIFIED_FIELD = "notified";
    private static final String CONTEXT_FIELD = "context";
    private static final String RESOLUTION_FIELD = "resolution";

    private static final StructCodec<CommonFields> COMMON_CODEC = StructCodec.struct(
        UUID_FIELD, Codec.UUID_STRING, CommonFields::uuid,
        TYPE_FIELD, Codec.STRING, CommonFields::type,
        REPORTER_FIELD, Codec.UUID_STRING, CommonFields::reporter,
        PLAYER_FIELD, Codec.UUID_STRING, CommonFields::player,
        SUBMITTED_AT_FIELD, Utils.INSTANT_MILLIS, CommonFields::submittedAt,
        RESOLVED_FIELD, Codec.BOOLEAN, CommonFields::resolved,
        NOTIFIED_FIELD, Codec.BOOLEAN.optional(false), CommonFields::notified,
        CommonFields::new
    );

    private final Map<Key, RegisteredType<?>> types = new ConcurrentHashMap<>();


    public ReportCodec(@NotNull ReportType<?>... types) {
        for (ReportType<?> type : types) {
            register(type);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends ReportType<T>> Codec<ReportContext<T>> castContextCodec(
        Codec<? extends ReportContext<T>> codec) {
        return (Codec<ReportContext<T>>) codec;
    }

    @SuppressWarnings("unchecked")
    private static <T extends ReportType<T>> Codec<ReportResolution<T>> castResolutionCodec(
        Codec<? extends ReportResolution<T>> codec) {
        return (Codec<ReportResolution<T>>) codec;
    }

    public void register(@NotNull ReportType<?> type) {
        Objects.requireNonNull(type, "type");
        registerCaptured(type);
    }

    public <T extends ReportType<T>> void register(@NotNull ReportType<T> type,
        @NotNull Codec<? extends ReportContext<T>> contextCodec,
        @NotNull Codec<? extends ReportResolution<T>> resolutionCodec) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(contextCodec, "contextCodec");
        Objects.requireNonNull(resolutionCodec, "resolutionCodec");

        Codec<ReportContext<T>> typedContextCodec = castContextCodec(contextCodec);
        Codec<ReportResolution<T>> typedResolutionCodec = castResolutionCodec(resolutionCodec);
        RegisteredType<T> registered = new RegisteredType<>(type, typedContextCodec, typedResolutionCodec);
        Key key = type.getKey();
        RegisteredType<?> existing = types.putIfAbsent(key, registered);
        if (existing != null) {
            throw new IllegalArgumentException("A report type with key " + key.asString() + " is already registered");
        }
    }

    private <T extends ReportType<T>> void registerCaptured(@NotNull ReportType<T> type) {
        register(type, type.getContextCodec(), type.getResolutionCodec());
    }

    public boolean unregister(@NotNull Key key) {
        return types.remove(key) != null;
    }

    @Nullable
    public ReportType<?> getType(@Nullable String rawKey) {
        if (rawKey == null) return null;
        try {
            return getType(Key.key(rawKey));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @Nullable
    public ReportType<?> getType(@NotNull Key key) {
        RegisteredType<?> registered = types.get(Objects.requireNonNull(key, "key"));
        return registered == null ? null : registered.type();
    }

    public boolean isRegistered(@NotNull Key key) {
        return types.containsKey(Objects.requireNonNull(key, "key"));
    }

    public @NotNull Collection<ReportType<?>> types() {
        return types.values().stream().map(RegisteredType::type).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public <D> @NotNull Result<Report<?>> decode(@NotNull Transcoder<D> coder, @NotNull D input) {
        Result<MapLike<D>> mapResult = coder.getMap(input);
        if (mapResult instanceof Result.Error<?> error) {
            return error.mapError(message -> "report: " + message).cast();
        }
        MapLike<D> map = mapResult.orElseThrow();

        Result<CommonFields> commonResult = COMMON_CODEC.decodeFromMap(coder, map);
        if (commonResult instanceof Result.Error<?> error) {
            return error.cast();
        }
        CommonFields common = commonResult.orElseThrow();

        RegisteredType<?> registered;
        try {
            registered = types.get(Key.key(common.type()));
        } catch (IllegalArgumentException ignored) {
            return new Result.Error<>("Invalid report type key: " + common.type());
        }
        if (registered == null) {
            return new Result.Error<>("Unknown report type: " + common.type());
        }
        return decodeTyped(coder, map, common, registered);
    }

    @Override
    public <D> @NotNull Result<D> encode(@NotNull Transcoder<D> coder, @Nullable Report<?> value) {
        if (value == null) {
            return new Result.Error<>("Report cannot be null");
        }
        Key key = value.type().getKey();
        RegisteredType<?> registered = types.get(key);
        if (registered == null) {
            return new Result.Error<>("Unregistered report type: " + key.asString());
        }
        return encodeTyped(coder, value, registered);
    }

    @SuppressWarnings("unchecked")
    private <T extends ReportType<T>, D> Result<Report<?>> decodeTyped(Transcoder<D> coder, MapLike<D> map,
        CommonFields common, RegisteredType<T> registered) {
        Result<D> rawContext = map.getValue(CONTEXT_FIELD);
        if (rawContext instanceof Result.Error<?>(String message2)) {
            return new Result.Error<>(CONTEXT_FIELD + ": " + message2);
        }
        Result<ReportContext<T>> contextResult = registered.contextCodec()
            .decode(coder, rawContext.orElseThrow())
            .mapError(message -> CONTEXT_FIELD + ": " + message);
        if (contextResult instanceof Result.Error<?> error) {
            return error.cast();
        }
        ReportContext<T> context = contextResult.orElseThrow();

        ReportResolution<T> resolution = null;
        if (map.hasValue(RESOLUTION_FIELD)) {
            Result<D> rawResolution = map.getValue(RESOLUTION_FIELD);
            if (rawResolution instanceof Result.Error<?>(String message1)) {
                return new Result.Error<>(RESOLUTION_FIELD + ": " + message1);
            }
            Result<ReportResolution<T>> resolutionResult = registered.resolutionCodec()
                .optional()
                .decode(coder, rawResolution.orElseThrow())
                .mapError(message -> RESOLUTION_FIELD + ": " + message);
            if (resolutionResult instanceof Result.Error<?> error) {
                return error.cast();
            }
            resolution = resolutionResult.orElse(null);
        }

        @SuppressWarnings("unchecked")
        T type = (T) registered.type();
        Report<T> report = new Report<>(
            common.uuid(),
            context,
            type,
            common.reporter(),
            common.player(),
            common.submittedAt(),
            common.resolved(),
            resolution,
            common.notified()
        );
        return new Result.Ok<>(report);
    }

    @SuppressWarnings("unchecked")
    private <T extends ReportType<T>, D> Result<D> encodeTyped(Transcoder<D> coder, Report<?> value,
        RegisteredType<T> registered) {
        Report<T> report = (Report<T>) value;
        CommonFields common = new CommonFields(
            report.uuid(),
            registered.type().getKey().asString(),
            report.reporter(),
            report.player(),
            report.submittedAt(),
            report.resolved(),
            report.notified()
        );

        MapBuilder<D> map = coder.createMap();
        Result<D> commonResult = COMMON_CODEC.encodeToMap(coder, common, map);
        if (commonResult instanceof Result.Error<?> error) {
            return error.cast();
        }

        Result<D> contextResult = registered.contextCodec()
            .encode(coder, report.context())
            .mapError(message -> CONTEXT_FIELD + ": " + message);
        if (contextResult instanceof Result.Error<?> error) {
            return error.cast();
        }
        map.put(CONTEXT_FIELD, contextResult.orElseThrow());

        ReportResolution<T> resolution = report.resolution();
        if (resolution != null) {
            Result<D> resolutionResult = registered.resolutionCodec()
                .encode(coder, resolution)
                .mapError(message -> RESOLUTION_FIELD + ": " + message);
            if (resolutionResult instanceof Result.Error<?> error) {
                return error.cast();
            }
            map.put(RESOLUTION_FIELD, resolutionResult.orElseThrow());
        }

        return new Result.Ok<>(map.build());
    }

    public @NotNull String toJson(@NotNull Report<?> report) {
        return encode(Transcoder.JSON, report).orElseThrow("Failed to encode report to JSON").toString();
    }

    public @NotNull Report<?> fromJson(@NotNull String json) {
        return decode(Transcoder.JSON, JsonParser.parseString(json)).orElseThrow("Failed to decode report from JSON");
    }

    public @NotNull ReportEntity toEntity(@NotNull Report<?> report) {
        Objects.requireNonNull(report, "report");
        RegisteredType<?> registered = types.get(report.type().getKey());
        if (registered == null) {
            throw new IllegalArgumentException(
                "The report type \"" + report.type().getKey().asString() + "\" is not registered!");
        }
        return toEntityTyped(report, registered);
    }

    private <T extends ReportType<T>> ReportEntity toEntityTyped(Report<?> rawReport, RegisteredType<T> registered) {
        @SuppressWarnings("unchecked")
        Report<T> report = (Report<T>) rawReport;

        ReportEntity entity = new ReportEntity();
        entity.setId(report.uuid());
        entity.setType(registered.type().getKey().asString());
        entity.setReporter(report.reporter());
        entity.setPlayer(report.player());
        entity.setSubmittedAt(report.submittedAt());
        entity.setResolved(report.resolved());
        entity.setNotified(report.notified());
        entity.setContext(Utils.toJson(report.context(), registered.contextCodec()));
        ReportResolution<T> resolution = report.resolution();
        if (resolution != null) {
            entity.setResolutionContext(Utils.toJson(resolution, registered.resolutionCodec()));
        }
        return entity;
    }

    public @NotNull Report<?> fromEntity(@NotNull ReportEntity entity) {
        Objects.requireNonNull(entity, "entity");
        RegisteredType<?> registered = null;
        if (entity.getType() != null) {
            try {
                registered = types.get(Key.key(entity.getType()));
            } catch (IllegalArgumentException ignored) {
                // Unknown or malformed key, handled below as an unsupported type.
            }
        }
        if (registered == null) {
            throw new UnsupportedOperationException(
                "The report type \"" + entity.getType() + "\" is not supported on this server!");
        }
        return fromEntityTyped(entity, registered);
    }

    private <T extends ReportType<T>> Report<T> fromEntityTyped(ReportEntity entity, RegisteredType<T> registered) {
        ReportContext<T> context = Utils.parseJson(entity.getContext(), registered.contextCodec());
        ReportResolution<T> resolution = entity.getResolutionContext() == null
            ? null
            : Utils.parseJson(entity.getResolutionContext(), registered.resolutionCodec());
        @SuppressWarnings("unchecked")
        T type = (T) registered.type();
        return new Report<>(
            entity.getId(),
            context,
            type,
            entity.getReporter(),
            entity.getPlayer(),
            entity.getSubmittedAt(),
            entity.isResolved(),
            resolution,
            entity.isNotified()
        );
    }

    private record RegisteredType<T extends ReportType<T>>(
        ReportType<T> type,
        Codec<ReportContext<T>> contextCodec,
        Codec<ReportResolution<T>> resolutionCodec
    ) {

    }

    private record CommonFields(
        UUID uuid,
        String type,
        UUID reporter,
        UUID player,
        Instant submittedAt,
        boolean resolved,
        boolean notified
    ) {

    }
}
