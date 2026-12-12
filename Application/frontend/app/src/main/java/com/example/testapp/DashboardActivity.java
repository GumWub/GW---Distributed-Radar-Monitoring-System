package com.example.testapp;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.drawerlayout.widget.DrawerLayout;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DashboardActivity extends AppCompatActivity implements HttpRadarRepository.Listener {
    private static final int HISTORY_LIMIT = 8;
    private static final String PREFERENCES_NAME = "dashboard_preferences";
    private static final String KEY_BACKEND_URL = "backend_url";
    private static final String DEFAULT_BACKEND_URL = "http://192.168.1.10:8080";

    private HttpRadarRepository repository;
    private DrawerLayout drawer;
    private LinearLayout radarCardsContainer;
    private TextView connectionStatus;
    private TextView scanStatus;
    private TextView linkMessage;
    private LinearLayout readingsContainer;
    private Button connectButton;
    private Button scanButton;
    private Button addRadarButton;
    private Button sendSettingsButton;
    private TextView activeSettingsValue;
    private SeekBar coverageSeek;
    private SeekBar motorSweepSeek;
    private SeekBar sensitivitySeek;
    private boolean connected;
    private boolean scanning;
    private boolean adminMode;
    private RadarSettings activeSettings;
    private final Map<String, RadarCardViews> radarCards = new HashMap<>();
    private final Map<String, String> radarNames = new HashMap<>();
    private final Map<String, List<RadarReading>> readingsByRadar = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        repository = new HttpRadarRepository(this);
        bindViews();
        renderRadars(Collections.emptyList());
        bindActions();
        bindSettings();
    }

    private void bindViews() {
        drawer = findViewById(R.id.manageDrawer);
        drawer.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        View sheet = findViewById(R.id.manageSheet);
        sheet.getLayoutParams().width = Math.min(dp(340), getResources().getDisplayMetrics().widthPixels * 2 / 3);
        drawer.setDrawerTitle(Gravity.RIGHT, "Manage");
        radarCardsContainer = findViewById(R.id.radarCardsContainer);
        connectionStatus = findViewById(R.id.connectionStatus);
        scanStatus = findViewById(R.id.scanStatus);
        linkMessage = findViewById(R.id.linkMessage);
        readingsContainer = findViewById(R.id.readingsContainer);
        connectButton = findViewById(R.id.connectButton);
        scanButton = findViewById(R.id.scanButton);
        addRadarButton = findViewById(R.id.addRadarButton);
        sendSettingsButton = findViewById(R.id.sendSettingsButton);
        activeSettingsValue = findViewById(R.id.activeSettingsValue);
        coverageSeek = findViewById(R.id.coverageSeek);
        motorSweepSeek = findViewById(R.id.motorSweepSeek);
        sensitivitySeek = findViewById(R.id.sensitivitySeek);
    }

    private void bindActions() {
        connectButton.setOnClickListener(v -> {
            if (connected) {
                repository.disconnect();
            } else {
                showConnectionPopup();
            }
        });

        findViewById(R.id.adminAccess).setOnClickListener(v -> {
            if (adminMode) {
                showRoleMenu(v);
            } else {
                requestAdminAccess();
            }
        });
        findViewById(R.id.roleMenuButton).setOnClickListener(v -> showRoleMenu(v));
        findViewById(R.id.drawerStart).setOnClickListener(v -> setScanning(true));
        findViewById(R.id.drawerStop).setOnClickListener(v -> setScanning(false));
        findViewById(R.id.adminLogout).setOnClickListener(v -> setAdminMode(false));
        addRadarButton.setOnClickListener(v -> {
            if (adminMode && connected) {
                addRadarButton.setEnabled(false);
                repository.addRadar();
            } else if (!connected) {
                showMessage("Connect to the backend before adding a radar.");
            }
        });
        sendSettingsButton.setOnClickListener(v -> {
            if (!adminMode || !connected) {
                return;
            }
            RadarSettings settings = new RadarSettings(
                    coverageSeek.getProgress(),
                    motorSweepSeek.getProgress(),
                    sensitivitySeek.getProgress() + 2);
            repository.sendSettings(settings);
            setLinkMessage("Saving settings…", R.color.muted);
        });

        scanButton.setOnClickListener(v -> setScanning(!scanning));
    }

    private void bindSettings() {
        Spinner accuracy = findViewById(R.id.accuracyMode);
        ArrayAdapter<String> modes = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, new String[]{"Fast", "Normal", "Slow"});
        long[] intervals = {250, 500, 1000};
        accuracy.setAdapter(modes);
        accuracy.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View row, int position, long id) {
                repository.setPollInterval(intervals[position]);
            }
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        bindSlider(coverageSeek, findViewById(R.id.coverageValue), 0, "%");
        bindSlider(motorSweepSeek, findViewById(R.id.motorSweepValue), 0, "°");
        bindSlider(sensitivitySeek, findViewById(R.id.sensitivityValue), 2, " cm");
    }

    private void bindSlider(SeekBar slider, TextView label, int offset, String unit) {
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                label.setText((value + offset) + unit);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {}
        });
    }

    @Override
    public void onSettingsReceived(RadarSettings settings) {
        activeSettings = settings;
        for (Map.Entry<String, RadarCardViews> entry : radarCards.entrySet()) {
            List<RadarReading> history = readingsByRadar.get(entry.getKey());
            if (history != null && !history.isEmpty()) {
                updateDetection(entry.getValue(), history.get(0));
            }
        }
        activeSettingsValue.setText(settings.toDisplayLabel());
        activeSettingsValue.setTextColor(getColor(R.color.success));
        coverageSeek.setProgress(settings.getRobotCoverage());
        motorSweepSeek.setProgress(settings.getMotorSweepDegrees());
        sensitivitySeek.setProgress(settings.getSensitivityCm() - 2);
        setLinkMessage("Backend settings loaded", R.color.success);
    }

    @Override
    public void onError(String message) {
        setLinkMessage(message, R.color.warning);
        if (!connected) {
            connectButton.setEnabled(true);
            connectionStatus.setText("CONNECTION ERROR");
            connectionStatus.setTextColor(getColor(R.color.warning));
        }
        addRadarButton.setEnabled(true);
    }

    @Override
    public void onConnectionChanged(boolean connected) {
        renderState(connected, false);
    }

    private void setScanning(boolean enabled) {
        if (!connected) {
            return;
        }
        if (enabled) {
            repository.startScanning();
        } else {
            repository.stopScanning();
        }
        renderState(true, enabled);
    }

    private void showRoleMenu(View anchor) {
        if (adminMode) {
            drawer.openDrawer(Gravity.RIGHT);
            return;
        }
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(R.string.admin_login_title);
        menu.setOnMenuItemClickListener(item -> {
            requestAdminAccess();
            return true;
        });
        menu.show();
    }

    private void requestAdminAccess() {
        AdminLogin login = new AdminLogin();
        login.show();
    }

    private class AdminLogin implements HttpRadarRepository.AuthenticationCallback {
        private final AlertDialog dialog;
        private final EditText usernameInput;
        private final EditText passwordInput;
        private final TextView errorMessage;
        private final Button signInButton;
        private final String backendUrl;

        AdminLogin() {
            View form = getLayoutInflater().inflate(R.layout.dialog_admin_login, null);
            dialog = new AlertDialog.Builder(DashboardActivity.this).setView(form).create();
            usernameInput = form.findViewById(R.id.adminUsernameInput);
            passwordInput = form.findViewById(R.id.adminPasswordInput);
            errorMessage = form.findViewById(R.id.adminLoginError);
            signInButton = form.findViewById(R.id.adminLoginSubmit);
            SharedPreferences settings = getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE);
            backendUrl = settings.getString(KEY_BACKEND_URL, DEFAULT_BACKEND_URL);

            signInButton.setOnClickListener(view -> signIn());
            form.findViewById(R.id.adminLoginCancel).setOnClickListener(view -> dialog.dismiss());
        }

        void show() {
            dialog.show();
        }

        private void signIn() {
            String username = usernameInput.getText().toString().trim();
            // Keep spaces in the password exactly as entered.
            String password = passwordInput.getText().toString();
            if (username.isEmpty()) {
                usernameInput.setError(getString(R.string.admin_login_missing_username));
                return;
            }
            if (password.isEmpty()) {
                passwordInput.setError(getString(R.string.admin_login_missing_password));
                return;
            }

            signInButton.setEnabled(false);
            signInButton.setText(R.string.admin_login_pending);
            errorMessage.setVisibility(View.GONE);
            repository.authenticate(backendUrl, username, password, this);
        }

        private boolean isOpen() {
            return dialog.isShowing() && !isFinishing() && !isDestroyed();
        }

        @Override
        public void onSuccess() {
            // Grant access only after the server accepts the credentials.
            if (isOpen()) {
                setAdminMode(true);
                dialog.dismiss();
                if (!connected) {
                    connectToBackend(backendUrl);
                }
            }
        }

        @Override
        public void onFailure(String message) {
            if (isOpen()) {
                errorMessage.setText(message);
                errorMessage.setVisibility(View.VISIBLE);
                signInButton.setText(R.string.admin_login_sign_in);
                signInButton.setEnabled(true);
            }
        }
    }

    private void setAdminMode(boolean enabled) {
        adminMode = enabled;
        ((Button) findViewById(R.id.adminAccess)).setText(enabled ? "Admin • signed in" : "Admin");
        sendSettingsButton.setEnabled(enabled && connected);
        drawer.setDrawerLockMode(enabled ? DrawerLayout.LOCK_MODE_UNLOCKED
                : DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        addRadarButton.setVisibility(enabled ? View.VISIBLE : View.GONE);
    }

    private void setLinkMessage(String message, int color) {
        linkMessage.setText(message);
        linkMessage.setTextColor(getColor(color));
    }

    private void showMessage(String message) {
        new AlertDialog.Builder(this)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showConnectionPopup() {
        SharedPreferences preferences = getSharedPreferences(
                PREFERENCES_NAME, Context.MODE_PRIVATE);
        EditText urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setHint(DEFAULT_BACKEND_URL);
        urlInput.setText(preferences.getString(KEY_BACKEND_URL, DEFAULT_BACKEND_URL));
        int horizontalPadding = dp(20);
        urlInput.setPadding(horizontalPadding, 0, horizontalPadding, 0);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(horizontalPadding, 0, horizontalPadding, 0);
        TextView description = new TextView(this);
        description.setText("Enter your Java backend address");
        description.setTextColor(getColor(R.color.muted));
        content.addView(description);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputParams.topMargin = dp(8);
        content.addView(urlInput, inputParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Connect backend")
                .setView(content)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Connect", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String baseUrl = urlInput.getText().toString().trim();
                    Uri uri = Uri.parse(baseUrl);
                    String scheme = uri.getScheme();
                    if (baseUrl.isEmpty() || uri.getHost() == null
                            || !("http".equalsIgnoreCase(scheme)
                            || "https".equalsIgnoreCase(scheme))) {
                        urlInput.setError("Enter a valid http:// or https:// URL");
                        return;
                    }
                    preferences.edit().putString(KEY_BACKEND_URL, baseUrl).apply();
                    dialog.dismiss();
                    connectToBackend(baseUrl);
                }));
        dialog.show();
    }

    private void connectToBackend(String baseUrl) {
        activeSettings = null;
        readingsByRadar.clear();
        renderReadings();
        renderRadars(Collections.emptyList());
        connectionStatus.setText("CONNECTING");
        connectionStatus.setTextColor(getColor(R.color.accent));
        setLinkMessage("Connecting to " + baseUrl, R.color.muted);
        connectButton.setEnabled(false);
        repository.connect(baseUrl);
    }

    private void renderState(boolean isConnected, boolean isScanning) {
        connected = isConnected;
        scanning = isScanning;

        connectionStatus.setText(isConnected ? "CONNECTED" : "DISCONNECTED");
        connectionStatus.setTextColor(isConnected
                ? getColor(R.color.success)
                : getColor(R.color.warning));
        scanStatus.setText(isScanning ? "SCANNING" : "STANDBY");
        scanStatus.setTextColor(isScanning
                ? getColor(R.color.success)
                : getColor(R.color.muted));
        connectButton.setText(isConnected ? "Disconnect" : "Connect");
        connectButton.setEnabled(true);
        scanButton.setText(isScanning ? "Stop scan" : "Start scan");
        scanButton.setEnabled(isConnected);
        findViewById(R.id.drawerStart).setEnabled(isConnected && !isScanning);
        findViewById(R.id.drawerStop).setEnabled(isConnected && isScanning);
        sendSettingsButton.setEnabled(isConnected && adminMode);
        addRadarButton.setEnabled(isConnected);
        for (RadarCardViews card : radarCards.values()) {
            card.radarView.setSweepEnabled(isScanning);
        }

        if (isConnected) {
            setLinkMessage("Connected to Java backend", R.color.success);
        } else {
            setLinkMessage(adminMode
                    ? "Ready to connect to your Java backend"
                    : "Admin access is required to connect the backend", R.color.muted);
        }
    }

    @Override
    public void onRadarsChanged(List<RadarDevice> radars) {
        renderRadars(radars);
        addRadarButton.setEnabled(true);
    }

    private void renderRadars(List<RadarDevice> radars) {
        radarCardsContainer.removeAllViews();
        radarCards.clear();
        radarNames.clear();
        if (radars.isEmpty()) {
            radars = Collections.singletonList(new RadarDevice("default-radar", "Radar"));
        }
        for (RadarDevice radar : radars) {
            radarNames.put(radar.getId(), radar.getName());
            RadarCardViews card = createRadarCard(radar);
            radarCards.put(radar.getId(), card);
            radarCardsContainer.addView(card.container);
        }
    }

    private RadarCardViews createRadarCard(RadarDevice radar) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(12));
        card.setBackgroundResource(R.drawable.card_bg);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(10);
        card.setLayoutParams(cardParams);

        TextView title = new TextView(this);
        title.setText(radar.getName());
        title.setTextColor(getColor(R.color.accent));
        title.setTextSize(11);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setLetterSpacing(0.08f);
        title.setPadding(dp(2), dp(2), dp(2), dp(6));
        card.addView(title);

        RadarView radarView = new RadarView(this, null);
        card.addView(radarView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(250)));

        LinearLayout values = new LinearLayout(this);
        values.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams valuesParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valuesParams.topMargin = dp(8);
        TextView distance = createMetric(values, "DISTANCE", "-- cm");
        TextView angle = createMetric(values, "ANGLE", "-- deg");
        TextView detection = createMetric(values, "DETECTED", "—");
        card.addView(values, valuesParams);
        return new RadarCardViews(card, radarView, distance, angle, detection);
    }

    private TextView createMetric(LinearLayout parent, String label, String initialValue) {
        LinearLayout metric = new LinearLayout(this);
        metric.setOrientation(LinearLayout.VERTICAL);
        metric.setPadding(dp(10), dp(9), dp(6), dp(9));
        LinearLayout.LayoutParams metricParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        metricParams.setMarginEnd(dp(6));
        parent.addView(metric, metricParams);
        metric.setBackgroundResource(R.drawable.card_bg);

        TextView caption = new TextView(this);
        caption.setText(label);
        caption.setTextColor(getColor(R.color.muted));
        caption.setTextSize(9);
        metric.addView(caption);

        TextView value = new TextView(this);
        value.setText(initialValue);
        value.setTextColor(getColor(R.color.accent));
        value.setTextSize(15);
        value.setTypeface(null, android.graphics.Typeface.BOLD);
        metric.addView(value);
        return value;
    }

    @Override
    public void onReading(String radarId, RadarReading reading) {
        RadarCardViews card = radarCards.get(radarId);
        if (card == null) {
            return;
        }
        card.distanceValue.setText(reading.getDistanceLabel());
        card.angleValue.setText(reading.getAngleLabel());
        updateDetection(card, reading);
        card.radarView.setReading(reading.getDistanceCm(), reading.getAngleDegrees(), scanning);
        List<RadarReading> history = readingsByRadar.computeIfAbsent(radarId, id -> new ArrayList<>());
        history.add(0, reading);
        if (history.size() > HISTORY_LIMIT) {
            history.remove(HISTORY_LIMIT);
        }
        renderReadings();
    }

    private void updateDetection(RadarCardViews card, RadarReading reading) {
        String detected = "—";
        if (activeSettings != null) {
            detected = reading.getDistanceCm() <= activeSettings.getSensitivityCm() ? "Yes" : "No";
        }
        card.detectionValue.setText(detected);
    }

    private void renderReadings() {
        readingsContainer.removeAllViews();
        SimpleDateFormat format = new SimpleDateFormat("HH:mm:ss", Locale.US);
        for (Map.Entry<String, List<RadarReading>> entry : readingsByRadar.entrySet()) {
            String radarName = radarNames.getOrDefault(entry.getKey(), entry.getKey());
            for (RadarReading reading : entry.getValue()) {
                TextView row = new TextView(this);
                row.setText(String.format(Locale.US, "%s  ·  %s  ·  %s  ·  %s",
                        radarName,
                        format.format(new Date(reading.getTimestampMillis())),
                        reading.getDistanceLabel(),
                        reading.getAngleLabel()));
                row.setTextColor(getColor(R.color.text_primary));
                row.setTextSize(12);
                row.setPadding(0, 8, 0, 8);
                readingsContainer.addView(row);
            }
        }
        if (readingsContainer.getChildCount() == 0) {
            TextView emptyState = new TextView(this);
            emptyState.setText("No readings yet");
            emptyState.setTextColor(getColor(R.color.muted));
            emptyState.setTextSize(13);
            emptyState.setPadding(0, dp(8), 0, dp(8));
            readingsContainer.addView(emptyState);
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static class RadarCardViews {
        final LinearLayout container;
        final RadarView radarView;
        final TextView distanceValue;
        final TextView angleValue;
        final TextView detectionValue;

        RadarCardViews(LinearLayout container, RadarView radarView, TextView distanceValue,
                       TextView angleValue, TextView detectionValue) {
            this.container = container;
            this.radarView = radarView;
            this.distanceValue = distanceValue;
            this.angleValue = angleValue;
            this.detectionValue = detectionValue;
        }
    }

    @Override
    protected void onDestroy() {
        repository.release();
        super.onDestroy();
    }
}
