package com.metehan.mairdrop.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MainControllerTurnFallbackTest {

    private static String iceServers(String turnUrl) {
        MainController controller = new MainController(
                new ObjectMapper(), turnUrl, "user1", "pass1");
        ExtendedModelMap model = new ExtendedModelMap();
        controller.index(model, new MockHttpServletResponse());
        return (String) model.get("iceServersJson");
    }

    @Test
    void addsTcpEntryForPlainTurnUrl() {
        assertEquals("[{\"urls\":\"stun:stun.l.google.com:19302\"},"
                        + "{\"urls\":\"turn:example.com:3478\",\"username\":\"user1\",\"credential\":\"pass1\"},"
                        + "{\"urls\":\"turn:example.com:3478?transport=tcp\",\"username\":\"user1\",\"credential\":\"pass1\"}]",
                iceServers("turn:example.com:3478"));
    }

    @Test
    void replacesExplicitUdpTransportWithTcpFallback() {
        assertEquals("[{\"urls\":\"stun:stun.l.google.com:19302\"},"
                        + "{\"urls\":\"turn:example.com:3478?transport=udp\",\"username\":\"user1\",\"credential\":\"pass1\"},"
                        + "{\"urls\":\"turn:example.com:3478?transport=tcp\",\"username\":\"user1\",\"credential\":\"pass1\"}]",
                iceServers("turn:example.com:3478?transport=udp"));
    }

    @Test
    void addsTcpFallbackForEveryUrlInACommaSeparatedList() {
        assertEquals("[{\"urls\":\"stun:stun.l.google.com:19302\"},"
                        + "{\"urls\":\"turn:a.example:3478\",\"username\":\"user1\",\"credential\":\"pass1\"},"
                        + "{\"urls\":\"turn:a.example:3478?transport=tcp\",\"username\":\"user1\",\"credential\":\"pass1\"},"
                        + "{\"urls\":\"turn:b.example:3478\",\"username\":\"user1\",\"credential\":\"pass1\"},"
                        + "{\"urls\":\"turn:b.example:3478?transport=tcp\",\"username\":\"user1\",\"credential\":\"pass1\"}]",
                iceServers("turn:a.example:3478, turn:b.example:3478"));
    }

    @Test
    void turnsUrlIsAlreadyTcpAndGetsNoDuplicate() {
        assertEquals("[{\"urls\":\"stun:stun.l.google.com:19302\"},"
                        + "{\"urls\":\"turns:example.com:5349\",\"username\":\"user1\",\"credential\":\"pass1\"}]",
                iceServers("turns:example.com:5349"));
    }
}
