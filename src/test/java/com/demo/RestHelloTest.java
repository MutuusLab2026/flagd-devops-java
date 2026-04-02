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

    // welcome-message 플래그가 true일 때 환영 메시지를 반환한다
    @Test
    void getHello_success() {
        when(openFeatureAPI.getClient()).thenReturn(client);
        when(client.getBooleanValue("welcome-message", false)).thenReturn(true);

        String result = restHello.getHello();

        assertEquals("Hello, welcome to this OpenFeature-enabled website!", result);
    }

    // welcome-message 플래그가 false일 때 기본 인사말을 반환한다
    @Test
    void getHello_fail() {
        when(openFeatureAPI.getClient()).thenReturn(client);
        when(client.getBooleanValue("welcome-message", false)).thenReturn(false);

        String result = restHello.getHello();

        assertEquals("Hello!", result);
    }
}