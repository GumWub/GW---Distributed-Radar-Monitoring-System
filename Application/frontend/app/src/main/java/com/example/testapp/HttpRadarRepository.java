package com.example.testapp;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class HttpRadarRepository {
    public interface Listener {
        void onConnectionChanged(boolean connected);
        void onRadarsChanged(List<RadarDevice> radars);
        void onClaimableRadarsChanged(List<RadarDevice> radars);
        void onReading(String radarId, RadarReading reading);
        void onSettingsReceived(String radarId, RadarSettings settings);
        void onError(String message);
    }

    public interface AuthenticationCallback {
        void onSuccess();
        void onFailure(String message);
    }

    private static final int TIMEOUT_MS = 4000;
    private long pollIntervalMs = 250;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService executor =
            Executors.newSingleThreadScheduledExecutor();
    private Listener listener;
    private ScheduledFuture<?> pollTask;
    private Session session;
    private boolean connected;
    private int scanId;
    private volatile String accessToken;

    // Seul le thread réseau modifie les radars de cette connexion.
    private static class Session {
        final String url;
        final String accessToken;
        Map<String, RadarDevice> radars = new LinkedHashMap<>();
        final Set<String> reportedErrors = new HashSet<>();
        final Set<String> requestedSettings = ConcurrentHashMap.newKeySet();

        Session(String url, String accessToken) {
            this.url = url;
            this.accessToken = accessToken;
        }
    }

    public HttpRadarRepository(Listener listener) {
        this.listener = listener;
    }

    public void authenticate(String backendUrl, String username, String password,
                             AuthenticationCallback callback) {
        // Le réseau travaille en arrière-plan. Le résultat revient sur le thread de l'interface.
        executor.execute(() -> {
            try {
                JSONObject credentials = new JSONObject();
                credentials.put("username", username);
                credentials.put("password", password);
                String url = trimTrailingSlash(backendUrl) + "/api/auth/login";
                JSONObject response = requestJson("POST", url, credentials, null);
                String token = response.optString("accessToken", "").trim();
                String tokenType = response.optString("tokenType", "Bearer");
                if (token.isEmpty() || !"Bearer".equalsIgnoreCase(tokenType)) {
                    throw new IOException("Login server did not return a bearer access token.");
                }
                accessToken = token;
                mainHandler.post(callback::onSuccess);
            } catch (HttpError error) {
                int status = error.status;
                String message = "Login failed (HTTP " + status + ").";
                if (status == HttpURLConnection.HTTP_UNAUTHORIZED
                        || status == HttpURLConnection.HTTP_FORBIDDEN) {
                    message = "Username or password is incorrect.";
                }
                reportLoginFailure(callback, message);
            } catch (IOException | JSONException exception) {
                reportLoginFailure(callback, messageFor(exception, "Could not reach the login server."));
            }
        });
    }

    private void reportLoginFailure(AuthenticationCallback callback, String message) {
        mainHandler.post(() -> callback.onFailure(message));
    }

    public synchronized void connect(String baseUrl) {
        stopScanning();
        connected = false;
        if (accessToken == null || accessToken.isEmpty()) {
            postError(null, "Sign in before connecting to the backend.");
            return;
        }
        Session current = new Session(trimTrailingSlash(baseUrl), accessToken);
        session = current;
        executor.execute(() -> loadConnection(current));
    }

    private void loadConnection(Session current) {
        try {
            get(current, "/api/status");
            synchronized (this) {
                if (current != session) return;
                connected = true;
            }
        } catch (IOException | JSONException error) {
            postError(current, messageFor(error, "Could not connect to backend"));
            return;
        }
        notifyListener(current, observer -> observer.onConnectionChanged(true));
        try {
            current.radars = parseRadars(get(current, "/api/radars"));
            publishRadars(current);
        } catch (IOException | JSONException error) {
            postError(current, messageFor(error, "Could not load radar devices"));
            return;
        }
        for (RadarDevice radar : current.radars.values()) {
            attempt(current, "Could not load settings for " + radar.name,
                    () -> loadSettings(current, radar.id));
        }
    }

    private void loadSettings(Session current, String radarId) throws IOException, JSONException {
        if (!current.requestedSettings.add(radarId)) {
            return;
        }
        try {
            RadarSettings settings = parseSettings(
                    get(current, "/api/radars/" + Uri.encode(radarId) + "/settings"));
            notifyListener(current, observer -> observer.onSettingsReceived(radarId, settings));
        } catch (IOException | JSONException exception) {
            current.requestedSettings.remove(radarId);
            throw exception;
        }
    }

    public synchronized void loadSettings(String radarId) {
        Session current = session;
        if (!connected || current == null) {
            postError(current, "Connect to the backend before loading radar settings.");
            return;
        }
        executor.execute(() -> attempt(current, "Could not load radar settings",
                () -> loadSettings(current, radarId)));
    }

    public synchronized void disconnect() {
        stopScanning();
        connected = false;
        session = null;
        notifyListener(null, observer -> observer.onConnectionChanged(false));
    }

    public synchronized void logout() {
        accessToken = null;
        disconnect();
    }

    public synchronized void startScanning() {
        if (!connected || pollTask != null) return;
        Session current = session;
        int scan = ++scanId;
        pollTask = executor.scheduleWithFixedDelay(
                () -> pollRadars(current, scan), 0, pollIntervalMs, TimeUnit.MILLISECONDS);
    }

    public synchronized void stopScanning() {
        if (pollTask != null) {
            pollTask.cancel(false);
            pollTask = null;
            scanId++;
        }
    }

    public synchronized void setPollInterval(long intervalMs) {
        if (intervalMs == pollIntervalMs) return;
        pollIntervalMs = intervalMs;
        if (pollTask != null) {
            stopScanning();
            startScanning();
        }
    }

    private synchronized boolean isCurrentScan(int scan) {
        return scan == scanId;
    }

    private void pollRadars(Session current, int scan) {
        for (RadarDevice radar : current.radars.values()) {
            if (!isCurrentScan(scan)) return;
            String id = radar.id;
            try {
                RadarReading reading = parseReading(get(current, "/api/radars/" + Uri.encode(id) + "/reading"));
                if (!isCurrentScan(scan)) return;
                current.reportedErrors.remove(id);
                notifyListener(current, observer -> {
                    if (isCurrentScan(scan)) observer.onReading(id, reading);
                });
            } catch (IOException | JSONException error) {
                if (isCurrentScan(scan) && current.reportedErrors.add(id)) {
                    postError(current, radar.name + ": " + messageFor(error, "Could not read radar data"));
                }
            }
        }
    }

    public synchronized void loadClaimableRadars() {
        Session current = session;
        if (!connected || current == null) {
            postError(current, "Connect to the backend before claiming a radar.");
            return;
        }
        executor.execute(() -> attempt(current, "Could not load unassigned radars", () -> {
            List<RadarDevice> radars = new ArrayList<>(
                    parseRadars(get(current, "/api/radars/available-to-claim")).values());
            notifyListener(current, observer -> observer.onClaimableRadarsChanged(radars));
        }));
    }

    public synchronized void claimRadar(String radarId) {
        Session current = session;
        if (!connected || current == null) {
            postError(current, "Connect to the backend before claiming a radar.");
            return;
        }
        executor.execute(() -> attempt(current, "Could not claim radar", () -> {
            requestJson("PUT",
                    current.url + "/api/radars/" + Uri.encode(radarId) + "/claim", null, current.accessToken);
            current.radars = parseRadars(get(current, "/api/radars"));
            publishRadars(current);
            RadarDevice claimed = current.radars.get(radarId);
            if (claimed != null) {
                loadSettings(current, radarId);
            }
        }));
    }

    private void publishRadars(Session current) {
        List<RadarDevice> snapshot = new ArrayList<>(current.radars.values());
        notifyListener(current, observer -> observer.onRadarsChanged(snapshot));
    }

    public synchronized void sendSettings(String radarId, RadarSettings settings) {
        Session current = session;
        if (!connected || current == null) {
            postError(current, "Connect to the backend before saving settings");
            return;
        }
        executor.execute(() -> attempt(current, "Could not save backend settings", () -> {
            JSONObject body = new JSONObject();
            body.put("robotCoverage", settings.getRobotCoverage());
            body.put("motorSweepDegrees", settings.getMotorSweepDegrees());
            body.put("sensitivityCm", settings.getSensitivityCm());
            requestJson("PUT",
                    current.url + "/api/radars/" + Uri.encode(radarId) + "/settings",
                    body, current.accessToken);
            notifyListener(current, observer -> observer.onSettingsReceived(radarId, settings));
        }));
    }

    private interface NetworkAction {
        void run() throws IOException, JSONException;
    }

    private void attempt(Session current, String fallback, NetworkAction action) {
        try {
            action.run();
        } catch (IOException | JSONException error) {
            postError(current, messageFor(error, fallback));
        }
    }

    private JSONObject get(Session current, String path) throws IOException, JSONException {
        return requestJson("GET", current.url + path, null, current.accessToken);
    }

    private JSONObject requestJson(String method, String endpoint, JSONObject body)
            throws IOException, JSONException {
        return requestJson(method, endpoint, body, accessToken);
    }

    private JSONObject requestJson(String method, String endpoint, JSONObject body, String token)
            throws IOException, JSONException {
        String response = request(method, endpoint, body, token);
        return response.isEmpty() ? new JSONObject() : new JSONObject(response);
    }

    private static class HttpError extends IOException {
        final int status;

        HttpError(int status, String body) {
            super("Backend returned HTTP " + status + (body.isEmpty() ? "" : ": " + body));
            this.status = status;
        }
    }

    private String request(String method, String endpoint, JSONObject body, String token) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            if (token != null && !token.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }

            int statusCode = connection.getResponseCode();
            if (statusCode < 200 || statusCode >= 300) {
                throw new HttpError(statusCode, readResponse(connection.getErrorStream()));
            }
            return readResponse(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    private String readResponse(InputStream input) throws IOException {
        if (input == null) {
            return "";
        }
        StringBuilder response = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
        }
        return response.toString();
    }

    private Map<String, RadarDevice> parseRadars(JSONObject response) throws JSONException, IOException {
        JSONArray items = response.optJSONArray("data");
        if (items == null) items = response.optJSONArray("radars");
        if (items == null) items = dataObject(response).optJSONArray("radars");
        if (items == null) {
            throw new IOException("Backend response must include a radars array");
        }
        Map<String, RadarDevice> result = new LinkedHashMap<>();
        for (int index = 0; index < items.length(); index++) {
            RadarDevice radar = parseRadar(items.getJSONObject(index));
            if (result.putIfAbsent(radar.id, radar) != null) {
                throw new IOException("Backend returned duplicate radar IDs");
            }
        }
        return result;
    }

    private JSONObject dataObject(JSONObject response) {
        JSONObject data = response.optJSONObject("data");
        return data == null ? response : data;
    }

    private RadarDevice parseRadar(JSONObject response) throws JSONException, IOException {
        JSONObject radar = dataObject(response);
        String id = radar.getString("id").trim();
        String name = radar.optString("name", id).trim();
        if (id.isEmpty()) {
            throw new IOException("Backend returned a radar without an ID");
        }
        return new RadarDevice(id, name.isEmpty() ? id : name);
    }

    private RadarSettings parseSettings(JSONObject response) throws JSONException, IOException {
        JSONObject settings = dataObject(response);
        int coverage = settings.getInt("robotCoverage");
        int sweep = settings.getInt("motorSweepDegrees");
        int sensitivity = settings.getInt("sensitivityCm");
        if (coverage < 0 || coverage > 100 || sweep < 0 || sweep > 180
                || sensitivity < 2 || sensitivity > 400) {
            throw new IOException("Backend returned invalid settings");
        }
        return new RadarSettings(coverage, sweep, sensitivity);
    }

    private RadarReading parseReading(JSONObject response) throws JSONException, IOException {
        JSONObject reading = dataObject(response);
        double distance = reading.getDouble(reading.has("distanceCm") ? "distanceCm" : "distance");
        double angle = reading.getDouble(reading.has("angleDegrees") ? "angleDegrees" : "angle");
        if (!Double.isFinite(distance) || distance < 0
                || !Double.isFinite(angle) || angle < 0 || angle > 180) {
            throw new IOException("Backend returned invalid radar values");
        }
        return new RadarReading((float) distance, (float) angle, System.currentTimeMillis());
    }

    private String trimTrailingSlash(String value) {
        String normalized = value.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private String messageFor(Exception exception, String fallback) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty() ? fallback : message;
    }

    // Une ancienne connexion ne doit plus envoyer de résultats à l'écran.
    private void notifyListener(Session current, Consumer<Listener> event) {
        mainHandler.post(() -> {
            Listener observer = listenerFor(current);
            if (observer != null) {
                event.accept(observer);
            }
        });
    }

    private synchronized Listener listenerFor(Session current) {
        return session == current ? listener : null;
    }

    private void postError(Session current, String message) {
        notifyListener(current, observer -> observer.onError(message));
    }

    public synchronized void release() {
        disconnect();
        listener = null;
        executor.shutdownNow();
    }
}
