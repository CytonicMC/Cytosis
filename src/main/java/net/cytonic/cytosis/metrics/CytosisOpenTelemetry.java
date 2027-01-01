package net.cytonic.cytosis.metrics;

import java.time.Duration;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.logs.LoggerProvider;
import io.opentelemetry.api.metrics.Meter;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.exporter.otlp.logs.OtlpGrpcLogRecordExporter;
import io.opentelemetry.exporter.otlp.metrics.OtlpGrpcMetricExporter;
import io.opentelemetry.exporter.otlp.trace.OtlpGrpcSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.logs.SdkLoggerProvider;
import io.opentelemetry.sdk.logs.export.BatchLogRecordProcessor;
import io.opentelemetry.sdk.metrics.SdkMeterProvider;
import io.opentelemetry.sdk.metrics.export.PeriodicMetricReader;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;

import net.cytonic.cytosis.Bootstrappable;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.bootstrap.annotations.CytosisComponent;
import net.cytonic.cytosis.config.CytosisConfig;
import net.cytonic.cytosis.config.CytosisConfig.MetricsConfig;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.utils.BuildInfo;

@CytosisComponent(priority = 1)
public class CytosisOpenTelemetry implements Bootstrappable {

    private OpenTelemetrySdk sdk;

    @Override
    public void init() {
        MetricsConfig config = Cytosis.get(CytosisConfig.class).metrics();
        if (!config.enabled()) return;

        String url = "http://" + config.host() + ":" + config.port();

        Resource resource = Resource.getDefault().merge(
            Resource.create(Attributes.of(
                AttributeKey.stringKey("service.name"), "cytosis",
                AttributeKey.stringKey("service.version"), BuildInfo.BUILD_VERSION
            ))
        );

        // Configure Span Exporter (for traces)
        OtlpGrpcSpanExporter spanExporter = OtlpGrpcSpanExporter.builder().setEndpoint(url)  // OTLP endpoint
            .build();

        // Configure Tracer Provider (for traces)
        SdkTracerProvider tracerProvider = SdkTracerProvider.builder()
            .addSpanProcessor(BatchSpanProcessor.builder(spanExporter)
                .build())
            .addResource(resource)
            .build();

        // Configure Metric Exporter (for metrics)
        OtlpGrpcMetricExporter metricExporter = OtlpGrpcMetricExporter.builder()
            .setEndpoint(url)  // OTLP endpoint
            .build();

        // Configure Meter Provider (for metrics)
        SdkMeterProvider meterProvider = SdkMeterProvider.builder().registerMetricReader(PeriodicMetricReader
            .builder(metricExporter)
            .setInterval(Duration.ofSeconds(5))
            .build()
        ).addResource(resource).build();

        // Configure Log Exporter (for logs)
        OtlpGrpcLogRecordExporter logExporter = OtlpGrpcLogRecordExporter.builder()
            .setEndpoint(url)  // OTLP endpoint
            .build();

        // Configure Logger Provider (for logs)

        SdkLoggerProvider loggerProvider = SdkLoggerProvider.builder()
            .addResource(resource)
            .addLogRecordProcessor(BatchLogRecordProcessor.builder(logExporter).build())
            .build();

        // Build and register the OpenTelemetry SDK
        sdk = OpenTelemetrySdk.builder()
            .setTracerProvider(tracerProvider)
            .setMeterProvider(meterProvider)
            .setLoggerProvider(loggerProvider)
            .build();

        Cytosis.CONTEXT.setMetricsEnabled(true);
        Logger.info("Metrics collection has been enabled!");
    }

    @Override
    public void shutdown() {
        if (sdk == null) return; // metrics are disabled
        sdk.shutdown();
    }

    public Tracer getTracer(String name) {
        if (sdk == null) throw new IllegalStateException("OTel is not yet set up!");
        return sdk.getTracer(name);
    }

    public Meter getMeter(String name) {
        if (sdk == null) throw new IllegalStateException("OTel is not yet set up!");
        return sdk.getMeter(name);
    }

    public LoggerProvider getLogger() {
        if (sdk == null) throw new IllegalStateException("OTel is not yet set up!");
        return sdk.getLogsBridge();
    }
}