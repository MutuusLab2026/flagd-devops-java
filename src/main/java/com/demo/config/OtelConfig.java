package com.demo.config;

import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import io.opentelemetry.sdk.autoconfigure.AutoConfiguredOpenTelemetrySdk;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;

/**
 * OTel SDK 초기화.
 *
 * AutoConfiguredOpenTelemetrySdk.initialize() 는 OTEL_* 환경변수를 읽어
 * GlobalOpenTelemetry 싱글톤을 설정하고, OTLP HTTP exporter 를 통해
 * otel-collector 로 로그를 전송한다.
 *
 * 이후 OpenTelemetryAppender.install() 로 Logback 이벤트가
 * OTel SDK 로 브릿지된다.
 */
@Configuration
public class OtelConfig {

    @PostConstruct
    public void initOtel() {
        AutoConfiguredOpenTelemetrySdk sdk = AutoConfiguredOpenTelemetrySdk.initialize();
        OpenTelemetryAppender.install(sdk.getOpenTelemetrySdk());
    }
}
