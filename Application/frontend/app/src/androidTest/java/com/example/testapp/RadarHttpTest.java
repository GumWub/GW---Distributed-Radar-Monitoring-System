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
    public void onRadarsChanged(List<RadarDevice> radars) {
        events.add("radars " + radars.size());
    }

    @Override
    public void onSettingsReceived(RadarSettings settings) {
        events.add("range " + settings.getSensitivityCm());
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
        try (Socket socket = server.accept()) {
            socket.setSoTimeout(5000);
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.UTF_8));
            assertEquals(route + " HTTP/1.1", reader.readLine());
            int length = 0;
            String header;
            while ((header = reader.readLine()) != null && !header.isEmpty()) {
                if (header.regionMatches(true, 0, "Content-Length:", 0, 15)) {
                    length = Integer.parseInt(header.substring(15).trim());
                }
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
                JSONObject login = reply(server, "POST /api/auth/login", status, "text response");
                assertEquals("student", login.getString("username"));
                assertEquals(" test ", login.getString("password"));
                assertEquals(status == 200 ? "login accepted" : "Username or password is incorrect.", nextEvent());
            }
            client.connect(url);
            reply(server, "GET /api/status", 200, "{}");
            reply(server, "GET /api/radars", 200, "{\"data\":{\"radars\":[{\"id\":\"a\"}]}}");
            reply(server, "GET /api/settings", 200, "{\"robotCoverage\":50,\"motorSweepDegrees\":90,\"sensitivityCm\":80}");
            assertEquals("connected true", nextEvent());
            assertEquals("radars 1", nextEvent());
            assertEquals("range 80", nextEvent());

            client.setPollInterval(1000);
            client.startScanning();
            reply(server, "GET /api/radars/a/reading", 200, "{\"distance\":30,\"angle\":181}");
            assertTrue(nextEvent().contains("invalid radar values"));
            reply(server, "GET /api/radars/a/reading", 200, "{\"data\":{\"distance\":30,\"angle\":45}}");
            assertEquals("a 30.0 45.0", nextEvent());
            client.stopScanning();

            client.addRadar();
            JSONObject added = reply(server, "POST /api/radars", 200, "{\"id\":\"b\"}");
            assertEquals("Radar 2", added.getString("name"));
            assertEquals("radars 2", nextEvent());
            client.sendSettings(new RadarSettings(60, 120, 70));
            JSONObject settings = reply(server, "PUT /api/settings", 200, "");
            assertEquals(60, settings.getInt("robotCoverage"));
            assertEquals(120, settings.getInt("motorSweepDegrees"));
            assertEquals(70, settings.getInt("sensitivityCm"));
            assertEquals("range 70", nextEvent());
            client.disconnect();
            assertEquals("connected false", nextEvent());
        } finally {
            client.release();
        }
    }
}
