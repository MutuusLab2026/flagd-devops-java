package com.demo;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

class RestHelloTest {

    @Mock
    private OpenFeatureAPI openFeatureAPI;

    @Mock
    private Client client;

    private RestHello restHello;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        restHello = new RestHello(openFeatureAPI);
    }

    @Test
    void getHello_shouldReturnWelcomeMessage_whenFeatureFlagIsTrue() {
        // given
        when(openFeatureAPI.getClient()).thenReturn(client);
        when(client.getBooleanValue("welcome-message", false)).thenReturn(true);

        // when
        String result = restHello.getHello();

        // then
        assertEquals("Hello, welcome to this OpenFeature-enabled website!", result);
    }

    @Test
    void getHello_shouldReturnDefaultHello_whenFeatureFlagIsFalse() {
        // given
        when(openFeatureAPI.getClient()).thenReturn(client);
        when(client.getBooleanValue("welcome-message", false)).thenReturn(false);

        // when
        String result = restHello.getHello();

        // then
        assertEquals("Hello!", result);
    }
}