package net.cytonic.cytosis.report;

import net.minestom.server.codec.Codec;
import net.minestom.server.utils.Unit;
import org.jetbrains.annotations.NotNull;

/**
 * The base type for data attached to a report when it is resolved.
 *
 * <p>Report implementations may define their own resolution data type and expose a codec for it through
 * {@link ReportType#getResolutionCodec()}. The central {@link ReportCodec} uses that codec whenever the report is
 * serialized or deserialized, allowing every report type to use a different representation for its resolution
 * data.</p>
 *
 * @param <T> the report type this resolution data belongs to
 */
public abstract class ReportResolution<T extends ReportType<T>> {

    /**
     * Returns a codec for resolution data that carries no additional information.
     *
     * <p>This is the default codec used by report types that do not need custom resolution data. It encodes to an
     * empty object and decodes an empty object into an empty resolution instance.</p>
     *
     * @param <T> the report type
     * @return an empty resolution codec
     */
    @SuppressWarnings("unchecked")
    public static <T extends ReportType<T>> @NotNull Codec<ReportResolution<T>> emptyCodec() {
        return (Codec<?>) Codec.UNIT.transform(
            _ -> new EmptyReportResolution<T>(),
            _ -> Unit.INSTANCE
        );
    }

    private static final class EmptyReportResolution<T extends ReportType<T>> extends ReportResolution<T> {

    }
}
