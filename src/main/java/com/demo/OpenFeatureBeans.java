package com.demo;

import com.demo.flag.FlagChangeListener;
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
    public OpenFeatureAPI openFeatureAPI(FlagUsageHook flagUsageHook, FlagChangeListener flagChangeListener) {
        final OpenFeatureAPI openFeatureAPI = OpenFeatureAPI.getInstance();

        openFeatureAPI.addHooks(flagUsageHook);
        openFeatureAPI.onProviderConfigurationChanged(flagChangeListener::onConfigurationChanged);

        try {
            FlagdProvider provider = new FlagdProvider(
                    FlagdOptions.builder()
                            .host("flagd")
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