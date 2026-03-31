package com.demo;

import com.demo.flag.FlagChangeListener;
import com.demo.flag.FlagUsageHook;
import dev.openfeature.contrib.providers.unleash.UnleashProvider;
import dev.openfeature.contrib.providers.unleash.UnleashProviderConfig;
import dev.openfeature.sdk.OpenFeatureAPI;
import io.getunleash.util.UnleashConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;

@Configuration
public class OpenFeatureBeans {

    @Bean
    public OpenFeatureAPI openFeatureAPI(
            FlagUsageHook flagUsageHook,
            FlagChangeListener flagChangeListener,
            @Value("${unleash.server-url}") String serverUrl,
            @Value("${unleash.client-token}") String clientToken
    ) throws Exception {
        final OpenFeatureAPI openFeatureAPI = OpenFeatureAPI.getInstance();

        // 전역 Hook 등록 → 모든 flag 평가마다 OTel Counter 기록
        openFeatureAPI.addHooks(flagUsageHook);

        // flag 설정 변경 시 FlagChangeListener 호출 → 변경 이벤트 로그 기록
        openFeatureAPI.onProviderConfigurationChanged(flagChangeListener::onConfigurationChanged);

        // UnleashProviderConfig는 Builder(빌드 전 상태)를 받는다.
        // provider 내부에서 subscriber를 추가한 뒤 build()를 호출하기 때문.
        UnleashConfig.Builder unleashConfigBuilder = UnleashConfig.builder()
                .unleashAPI(new URI(serverUrl))         // http://unleash:4242/api
                .appName("flagd-devops-java")
                .instanceId("flagd-devops-java")
                .customHttpHeader("Authorization", clientToken)  // client API token
                .synchronousFetchOnInitialisation(true); // 기동 시 flag 목록을 동기로 받아온 뒤 서빙

        UnleashProviderConfig providerConfig = UnleashProviderConfig.builder()
                .unleashConfigBuilder(unleashConfigBuilder)
                .build();

        // setProviderAndWait: Unleash 연결 및 초기 flag fetch 완료 후 반환
        openFeatureAPI.setProviderAndWait(new UnleashProvider(providerConfig));

        System.out.println("Unleash provider registered: " + serverUrl);

        return openFeatureAPI;
    }
}
