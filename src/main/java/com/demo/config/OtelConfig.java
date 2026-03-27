package com.demo.config;

import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.autoconfigure.AutoConfiguredOpenTelemetrySdk;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OTel SDK 초기화.
 *
 * AutoConfiguredOpenTelemetrySdk.initialize() 는 OTEL_* 환경변수를 읽어
 * GlobalOpenTelemetry 싱글톤을 설정하고, OTLP HTTP exporter 를 통해
 * otel-collector 로 로그/메트릭을 전송한다.
 *
 * SDK 를 @Bean 으로 노출하면 FlagUsageHook 등 다른 빈들이
 * GlobalOpenTelemetry 에 의존하지 않고 직접 주입받을 수 있어
 * No-Op 반환 문제를 방지한다.
 */
@Configuration
public class OtelConfig {

    @Bean
    public OpenTelemetrySdk openTelemetrySdk() {
        OpenTelemetrySdk sdk = AutoConfiguredOpenTelemetrySdk.initialize().getOpenTelemetrySdk();
        // Logback 로그 이벤트를 OTel SDK 로 브릿지
        OpenTelemetryAppender.install(sdk);
        return sdk;
    }
}
