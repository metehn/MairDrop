package com.metehan.mairdrop.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Controller
public class MainController {

    private static final Logger log = LoggerFactory.getLogger(MainController.class);
    private static final String DEFAULT_STUN_URL = "stun:stun.l.google.com:19302";
    private static final String DEFAULT_ICE_SERVERS_JSON =
            "[{\"urls\":\"" + DEFAULT_STUN_URL + "\"}]";

    private final ObjectMapper objectMapper;
    private final String turnUrl;
    private final String turnUsername;
    private final String turnCredential;
    // Changes on every application restart/deploy, so a browser cannot keep executing a
    // pre-deploy client against a newer STOMP contract.
    private final String assetVersion = Long.toString(System.currentTimeMillis(), 36);

    public MainController(ObjectMapper objectMapper,
                          @Value("${webrtc.turn.url:}") String turnUrl,
                          @Value("${webrtc.turn.username:}") String turnUsername,
                          @Value("${webrtc.turn.credential:}") String turnCredential) {
        this.objectMapper = objectMapper;
        this.turnUrl = turnUrl;
        this.turnUsername = turnUsername;
        this.turnCredential = turnCredential;
    }

    @GetMapping("/")
    public String index(Model model, HttpServletResponse response) {
        // The HTML shell embeds the script/style version; never let a browser reuse a cached
        // shell that still points at the previous deploy's client assets.
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        model.addAttribute("assetVersion", assetVersion);
        model.addAttribute("iceServersJson", buildIceServersJson());
        return "index";
    }

    private String buildIceServersJson() {
        List<Map<String, String>> iceServers = new ArrayList<>();

        Map<String, String> stun = new LinkedHashMap<>();
        stun.put("urls", DEFAULT_STUN_URL);
        iceServers.add(stun);

        if (!turnUrl.isBlank() && !turnUsername.isBlank() && !turnCredential.isBlank()) {
            addTurnServers(iceServers);
        } else if (!turnUrl.isBlank()) {
            log.warn("webrtc.turn.url is set but username/credential is missing; "
                    + "skipping TURN and serving STUN only to avoid a broken ICE server entry");
        }

        try {
            return objectMapper.writeValueAsString(iceServers);
        } catch (JsonProcessingException e) {
            return DEFAULT_ICE_SERVERS_JSON;
        }
    }

    /**
     * Adds every configured TURN URL and, for plain UDP TURN URLs, a TCP variant of the same
     * server. Same-LAN direct candidates can be blocked by AP/client isolation or a local
     * firewall, and some Wi-Fi networks drop outbound TURN/UDP; the TCP entry gives the browser
     * a relay path even then. Comma-separated lists and explicit {@code transport=udp} are
     * supported; {@code turns:} is already TCP/TLS and gets no extra entry.
     */
    private void addTurnServers(List<Map<String, String>> iceServers) {
        Set<String> seen = new LinkedHashSet<>();
        for (String raw : turnUrl.split(",")) {
            String url = raw.trim();
            if (url.isEmpty()) {
                continue;
            }
            addIceServer(iceServers, seen, url);
            if (url.regionMatches(true, 0, "turn:", 0, 5)) {
                String tcpUrl = toTcpUrl(url);
                if (tcpUrl != null) {
                    addIceServer(iceServers, seen, tcpUrl);
                }
            }
        }
    }

    private void addIceServer(List<Map<String, String>> iceServers, Set<String> seen, String url) {
        if (!seen.add(url)) {
            return;
        }
        Map<String, String> server = new LinkedHashMap<>();
        server.put("urls", url);
        server.put("username", turnUsername);
        server.put("credential", turnCredential);
        iceServers.add(server);
    }

    private static String toTcpUrl(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.contains("transport=tcp")) {
            return null;
        }
        if (lower.contains("transport=udp")) {
            return url.replaceFirst("(?i)transport=udp", "transport=tcp");
        }
        if (lower.contains("transport=")) {
            return null;
        }
        return url + (url.contains("?") ? "&" : "?") + "transport=tcp";
    }
}
