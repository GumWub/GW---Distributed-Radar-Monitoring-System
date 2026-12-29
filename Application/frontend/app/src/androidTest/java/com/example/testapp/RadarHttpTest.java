package com.example.testapp;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class RadarHttpTest implements HttpRadarRepository.Listener, HttpRadarRepository.AuthenticationCallback {
    private final BlockingQueue<String> events = new LinkedBlockingQueue<>();

    @Override public void onSuccess() { events.add("login accepted"); }
    @Override public void onFailure(String message) { events.add(message); }
    @Override public void onError(String message) { events.add(message); }
    @Override public void onConnectionChanged(boolean connected) { events.add("connected " + connected); }

    @Override
    public void onClaimableRadarsChanged(List<RadarDevice> radars) {
        events.add("claimable " + radars.size());
    }

    @Override
    public void onRadarsChanged(List<RadarDevice> radars) {
        events.add("radars " + radars.size());
    }

    @Override
    public void onSettingsReceived(String id, RadarSettings settings) {
        events.add("settings " + id + " range " + settings.getSensitivityCm());
    }

    @Override
    public void onReading(String id, RadarReading reading) {
        events.add(id + " " + reading.getDistanceCm() + " " + reading.getAngleDegrees());
    }

    private String nextEvent() throws InterruptedException {
        String event = events.poll(5, TimeUnit.SECONDS);
        assertNotNull("Expected a callback", event);
        return event;
    }

    // Answer one real HTTP request on loopback. All test payloads are ASCII.
    private JSONObject reply(ServerSocket server, String route, int status, String json) throws Exception {
        return reply(server, route, status, json, null);
    }

    private JSONObject reply(
            ServerSocket server, String route, int status, String json, String expectedAuthorization)
            throws Exception {
        try (Socket socket = server.accept()) {
            socket.setSoTimeout(5000);
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.UTF_8));
            assertEquals(route + " HTTP/1.1", reader.readLine());
            int length = 0;
            String authorization = null;
            String header;
            while ((header = reader.readLine()) != null && !header.isEmpty()) {
                if (header.regionMatches(true, 0, "Content-Length:", 0, 15)) {
                    length = Integer.parseInt(header.substring(15).trim());
                } else if (header.regionMatches(true, 0, "Authorization:", 0, 14)) {
                    authorization = header.substring(14).trim();
                }
            }
            if (expectedAuthorization != null) {
                assertEquals(expectedAuthorization, authorization);
            }
            StringBuilder body = new StringBuilder();
            for (int i = 0; i < length; i++) {
                int character = reader.read();
                assertTrue(character >= 0);
                body.append((char) character);
            }
            String response = "HTTP/1.1 " + status + " Test\r\nConnection: close\r\n"
                    + "Content-Length: " + json.length() + "\r\n\r\n" + json;
            OutputStream output = socket.getOutputStream();
            output.write(response.getBytes(StandardCharsets.UTF_8));
            output.flush();
            return length == 0 ? new JSONObject() : new JSONObject(body.toString());
        }
    }

    @Test
    public void existingRoutesAndLoginResults() throws Exception {
        HttpRadarRepository client = new HttpRadarRepository(this);
        try (ServerSocket server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))) {
            server.setSoTimeout(5000);
            String url = "http://127.0.0.1:" + server.getLocalPort() + "/";
            for (int status : new int[]{401, 403, 200}) {
                client.authenticate(url, "student", " test ", this);
                String response = status == 200
                        ? "{\"accessToken\":\"test-token\",\"tokenType\":\"Bearer\",\"expiresIn\":1800}"
                        : "text response";
                JSONObject login = reply(server, "POST /api/auth/login", status, response);
                assertEquals("student", login.getString("username"));
                assertEquals(" test ", login.getString("password"));
                assertEquals(status == 200 ? "login accepted" : "Username or password is incorrect.", nextEvent());
            }
            client.connect(url);
            reply(server, "GET /api/status", 200, "{\"status\":\"UP\"}", "Bearer test-token");
            reply(server, "GET /api/radars", 200,
                    "{\"radars\":[{\"id\":\"a\",\"name\":\"Alpha\"}]}",
                    "Bearer test-token");
            reply(server, "GET /api/radars/a/settings", 200,
                    "{\"robotCoverage\":50,\"motorSweepDegrees\":90,\"sensitivityCm\":80}",
                    "Bearer test-token");
            assertEquals("connected true", nextEvent());
            assertEquals("radars 1", nextEvent());
            assertEquals("settings a range 80", nextEvent());

            client.setPollInterval(1000);
            client.startScanning();
            reply(server, "GET /api/radars/a/reading", 200,
                    "{\"distance\":30,\"angle\":181}", "Bearer test-token");
            assertTrue(nextEvent().contains("invalid radar values"));
            reply(server, "GET /api/radars/a/reading", 200,
                    "{\"data\":{\"distance\":30,\"angle\":45}}", "Bearer test-token");
            assertEquals("a 30.0 45.0", nextEvent());
            client.stopScanning();

            client.loadClaimableRadars();
            reply(server, "GET /api/radars/available-to-claim", 200,
                    "{\"radars\":[{\"id\":\"b\",\"name\":\"Beta\"}]}",
                    "Bearer test-token");
            assertEquals("claimable 1", nextEvent());
            client.claimRadar("b");
            reply(server, "PUT /api/radars/b/claim", 200,
                    "{\"id\":\"b\",\"name\":\"Beta\"}", "Bearer test-token");
            reply(server, "GET /api/radars", 200,
                    "{\"radars\":[{\"id\":\"a\",\"name\":\"Alpha\"},{\"id\":\"b\",\"name\":\"Beta\"}]}",
                    "Bearer test-token");
            reply(server, "GET /api/radars/b/settings", 200,
                    "{\"robotCoverage\":50,\"motorSweepDegrees\":90,\"sensitivityCm\":80}",
                    "Bearer test-token");
            assertEquals("radars 2", nextEvent());
            assertEquals("settings b range 80", nextEvent());
            client.sendSettings("a", new RadarSettings(60, 120, 70));
            JSONObject settings = reply(server, "PUT /api/radars/a/settings", 200, "",
                    "Bearer test-token");
            assertEquals(60, settings.getInt("robotCoverage"));
            assertEquals(120, settings.getInt("motorSweepDegrees"));
            assertEquals(70, settings.getInt("sensitivityCm"));
            assertEquals("settings a range 70", nextEvent());
            client.disconnect();
            assertEquals("connected false", nextEvent());
        } finally {
            client.release();
        }
    }
}
