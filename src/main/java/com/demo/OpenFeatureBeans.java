package com.demo;

import dev.openfeature.contrib.providers.flagd.FlagdOptions;
import dev.openfeature.contrib.providers.flagd.FlagdProvider;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.exceptions.OpenFeatureError;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenFeatureBeans {

    @Bean
    public OpenFeatureAPI openFeatureAPI() {
        final OpenFeatureAPI openFeatureAPI = OpenFeatureAPI.getInstance();

        try {
            FlagdProvider provider = new FlagdProvider(
                    FlagdOptions.builder()
                            .host("flagd") // 도커 서비스명으로 같은 네트워크 내 컨테이너 직접 연결
                            .port(8013)
                            .build()
            );

            openFeatureAPI.setProvider(provider);
            System.out.println("flagd provider registered");
        } catch (OpenFeatureError e) {
            System.err.println("Failed to set OpenFeature provider: " + e.getMessage());
        }

        return openFeatureAPI;
    }
}