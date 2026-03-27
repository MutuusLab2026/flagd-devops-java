package com.demo;

import com.demo.flag.FlagUsageHook;
import dev.openfeature.contrib.providers.flagd.FlagdOptions;
import dev.openfeature.contrib.providers.flagd.FlagdProvider;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.exceptions.OpenFeatureError;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenFeatureBeans {

    @Bean
    public OpenFeatureAPI openFeatureAPI(FlagUsageHook flagUsageHook) {
        final OpenFeatureAPI openFeatureAPI = OpenFeatureAPI.getInstance();

        // 전역 Hook 등록 → 모든 flag 평가마다 OTel Counter 기록
        openFeatureAPI.addHooks(flagUsageHook);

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