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
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class HttpRadarRepository {
    public interface Listener {
        void onConnectionChanged(boolean connected);
        void onRadarsChanged(List<RadarDevice> radars);
        void onReading(String radarId, RadarReading reading);
        void onSettingsReceived(RadarSettings settings);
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
    private String baseUrl;
    private List<RadarDevice> radars = Collections.emptyList();
    private final Set<String> radarErrorsReported = new HashSet<>();
    private int generation;
    private boolean connected;
    private boolean scanning;
    private int scanNumber;

    public HttpRadarRepository(Listener listener) {
        this.listener = listener;
    }

    public void authenticate(String backendUrl, String username, String password,
                             AuthenticationCallback callback) {
        // Run the request in the background and deliver the result on the UI thread.
        executor.execute(() -> {
            try {
                JSONObject credentials = new JSONObject();
                credentials.put("username", username);
                credentials.put("password", password);
                String url = trimTrailingSlash(backendUrl) + "/api/auth/login";
                int status = request("POST", url, credentials).status;
                if (status >= 200 && status < 300) {
                    mainHandler.post(callback::onSuccess);
                    return;
                }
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

    public void connect(String baseUrl) {
        final int requestGeneration;
        final String normalizedUrl = trimTrailingSlash(baseUrl);
        synchronized (this) {
            generation++;
            requestGeneration = generation;
            stopPollingLocked();
            connected = false;
            scanning = false;
            radarErrorsReported.clear();
            radars = Collections.emptyList();
            this.baseUrl = normalizedUrl;
        }

        executor.execute(() -> {
            try {
                requestJson("GET", normalizedUrl + "/api/status", null);
                synchronized (this) {
                    if (requestGeneration != generation) {
                        return;
                    }
                    connected = true;
                }
                notifyListener(requestGeneration, observer -> observer.onConnectionChanged(true));
                loadRadars(requestGeneration, normalizedUrl);
                loadSettings(requestGeneration, normalizedUrl);
            } catch (IOException | JSONException exception) {
                postError(requestGeneration, messageFor(exception, "Could not connect to backend"));
            }
        });
    }

    private void loadRadars(int requestGeneration, String normalizedUrl) {
        try {
            List<RadarDevice> loadedRadars = parseRadars(
                    requestJson("GET", normalizedUrl + "/api/radars", null));
            synchronized (this) {
                if (requestGeneration != generation) {
                    return;
                }
                radars = loadedRadars;
            }
            notifyListener(requestGeneration, observer -> observer.onRadarsChanged(loadedRadars));
        } catch (IOException | JSONException exception) {
            postError(requestGeneration,
                    messageFor(exception, "Could not load radar devices"));
        }
    }

    private void loadSettings(int requestGeneration, String normalizedUrl) {
        try {
            RadarSettings settings = parseSettings(
                    requestJson("GET", normalizedUrl + "/api/settings", null));
            notifyListener(requestGeneration, observer -> observer.onSettingsReceived(settings));
        } catch (IOException | JSONException exception) {
            postError(requestGeneration,
                    messageFor(exception, "Could not load backend settings"));
        }
    }

    public synchronized void disconnect() {
        generation++;
        scanning = false;
        connected = false;
        stopPollingLocked();
        notifyListener(generation, observer -> observer.onConnectionChanged(false));
    }

    public synchronized void startScanning() {
        if (!connected || scanning) {
            return;
        }
        scanning = true;
        int pollGeneration = generation;
        int scan = ++scanNumber;
        String url = baseUrl;
        pollTask = executor.scheduleWithFixedDelay(
                () -> pollRadars(pollGeneration, scan, url), 0, pollIntervalMs, TimeUnit.MILLISECONDS);
    }

    public synchronized void setPollInterval(long intervalMs) {
        if (intervalMs == pollIntervalMs) {
            return;
        }
        pollIntervalMs = intervalMs;
        if (scanning) {
            stopScanning();
            startScanning();
        }
    }

    private void pollRadars(int pollGeneration, int scan, String url) {
        List<RadarDevice> currentRadars;
        synchronized (this) {
            if (!scanning || pollGeneration != generation || scan != scanNumber) {
                return;
            }
            currentRadars = new ArrayList<>(radars);
        }
        for (RadarDevice radar : currentRadars) {
            if (!isCurrentScan(pollGeneration, scan)) {
                return;
            }
            pollRadar(pollGeneration, scan, url, radar);
        }
    }

    private void pollRadar(int pollGeneration, int scan, String serverUrl, RadarDevice radar) {
        String url = serverUrl + "/api/radars/" + Uri.encode(radar.getId()) + "/reading";
        try {
            RadarReading reading = parseReading(requestJson("GET", url, null));
            synchronized (this) {
                if (!isCurrentScan(pollGeneration, scan)) {
                    return;
                }
                radarErrorsReported.remove(radar.getId());
            }
            notifyListener(pollGeneration, observer -> {
                if (isCurrentScan(pollGeneration, scan)) {
                    observer.onReading(radar.getId(), reading);
                }
            });
        } catch (IOException | JSONException exception) {
            boolean report;
            synchronized (this) {
                if (!isCurrentScan(pollGeneration, scan)) {
                    return;
                }
                report = radarErrorsReported.add(radar.getId());
            }
            if (report) {
                postError(pollGeneration, radar.getName() + ": "
                        + messageFor(exception, "Could not read radar data"));
            }
        }
    }

    private synchronized boolean isCurrentScan(int pollGeneration, int scan) {
        return scanning && pollGeneration == generation && scan == scanNumber;
    }

    public synchronized void stopScanning() {
        scanning = false;
        stopPollingLocked();
    }

    public void addRadar() {
        final int requestGeneration;
        final String radarsUrl;
        final int nextNumber;
        synchronized (this) {
            if (!connected || baseUrl == null) {
                postError(generation, "Connect to the backend before adding a radar");
                return;
            }
            requestGeneration = generation;
            radarsUrl = baseUrl + "/api/radars";
            nextNumber = radars.size() + 1;
        }

        executor.execute(() -> {
            JSONObject body = new JSONObject();
            try {
                body.put("name", "Radar " + nextNumber);
                RadarDevice created = parseRadar(requestJson("POST", radarsUrl, body));
                List<RadarDevice> updated;
                synchronized (this) {
                    if (requestGeneration != generation) {
                        return;
                    }
                    updated = new ArrayList<>(radars);
                    for (RadarDevice existing : updated) {
                        if (existing.getId().equals(created.getId())) {
                            throw new IOException("Backend returned a duplicate radar ID");
                        }
                    }
                    updated.add(created);
                    radars = updated;
                }
                notifyListener(requestGeneration, observer -> observer.onRadarsChanged(updated));
            } catch (IOException | JSONException exception) {
                postError(requestGeneration, messageFor(exception, "Could not add radar"));
            }
        });
    }

    public void sendSettings(RadarSettings settings) {
        final int requestGeneration;
        final String settingsUrl;
        synchronized (this) {
            if (!connected || baseUrl == null) {
                postError(generation, "Connect to the backend before saving settings");
                return;
            }
            requestGeneration = generation;
            settingsUrl = baseUrl + "/api/settings";
        }

        executor.execute(() -> {
            JSONObject body = new JSONObject();
            try {
                body.put("robotCoverage", settings.getRobotCoverage());
                body.put("motorSweepDegrees", settings.getMotorSweepDegrees());
                body.put("sensitivityCm", settings.getSensitivityCm());
                requestJson("PUT", settingsUrl, body);
                notifyListener(requestGeneration, observer -> observer.onSettingsReceived(settings));
            } catch (IOException | JSONException exception) {
                postError(requestGeneration,
                        messageFor(exception, "Could not save backend settings"));
            }
        });
    }

    private JSONObject requestJson(String method, String endpoint, JSONObject body)
            throws IOException, JSONException {
        Response response = request(method, endpoint, body);
        if (response.status < 200 || response.status >= 300) {
            String message = "Backend returned HTTP " + response.status;
            if (!response.body.isEmpty()) {
                message += ": " + response.body;
            }
            throw new IOException(message);
        }
        return response.body.isEmpty() ? new JSONObject() : new JSONObject(response.body);
    }

    private static class Response {
        final int status;
        final String body;

        Response(int status, String body) {
            this.status = status;
            this.body = body;
        }
    }

    private Response request(String method, String endpoint, JSONObject body) throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(payload);
                }
            }

            int statusCode = connection.getResponseCode();
            InputStream responseStream = statusCode >= 200 && statusCode < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            return new Response(statusCode, readResponse(responseStream));
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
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

    private List<RadarDevice> parseRadars(JSONObject response) throws JSONException, IOException {
        JSONArray items = response.optJSONArray("data");
        if (items == null) {
            items = response.optJSONArray("radars");
        }
        if (items == null) {
            items = dataObject(response).optJSONArray("radars");
        }
        if (items == null) {
            throw new IOException("Backend response must include a radars array");
        }
        List<RadarDevice> result = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (int index = 0; index < items.length(); index++) {
            RadarDevice radar = parseRadar(items.getJSONObject(index));
            if (!ids.add(radar.getId())) {
                throw new IOException("Backend returned duplicate radar IDs");
            }
            result.add(radar);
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
        String name = radar.optString("name", "").trim();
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
        double distance = reading.has("distanceCm")
                ? reading.getDouble("distanceCm") : reading.getDouble("distance");
        double angle = reading.has("angleDegrees")
                ? reading.getDouble("angleDegrees") : reading.getDouble("angle");
        if (Double.isNaN(distance) || Double.isInfinite(distance) || distance < 0
                || Double.isNaN(angle) || Double.isInfinite(angle) || angle < 0 || angle > 180) {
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

    private void stopPollingLocked() {
        if (pollTask != null) {
            pollTask.cancel(false);
            pollTask = null;
        }
    }

    // Only deliver results for the current connection to the screen.
    private void notifyListener(int session, Consumer<Listener> event) {
        mainHandler.post(() -> {
            Listener observer;
            synchronized (this) {
                if (session != generation) {
                    return;
                }
                observer = listener;
            }
            if (observer != null) {
                event.accept(observer);
            }
        });
    }

    private void postError(int session, String message) {
        notifyListener(session, observer -> observer.onError(message));
    }

    public synchronized void release() {
        disconnect();
        listener = null;
        executor.shutdownNow();
    }
}
