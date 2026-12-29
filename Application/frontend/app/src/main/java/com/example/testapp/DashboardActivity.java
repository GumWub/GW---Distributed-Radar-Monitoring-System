package com.example.testapp;

import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.drawerlayout.widget.DrawerLayout;

import com.example.testapp.databinding.ActivityDashboardBinding;
import com.example.testapp.databinding.DialogAdminLoginBinding;
import com.example.testapp.databinding.DialogBackendBinding;
import com.example.testapp.databinding.RadarCardBinding;
import com.example.testapp.databinding.RadarMetricBinding;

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
    private static final String KEY_BACKEND_URL = "backend_url";
    private static final String DEFAULT_BACKEND_URL = "http://192.168.1.10:8080";

    private HttpRadarRepository repository;
    private ActivityDashboardBinding ui;
    private SharedPreferences preferences;
    private boolean connected;
    private boolean scanning;
    private boolean adminMode;
    private String selectedSettingsRadarId;
    private final Map<String, RadarCardBinding> radarCards = new HashMap<>();
    private final Map<String, List<RadarReading>> readingsByRadar = new HashMap<>();
    private final Map<String, RadarSettings> settingsByRadar = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = ActivityDashboardBinding.inflate(getLayoutInflater());
        setContentView(ui.getRoot());
        preferences = getSharedPreferences("dashboard_preferences", MODE_PRIVATE);

        repository = new HttpRadarRepository(this);
        ui.getRoot().setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        int width = getResources().getDisplayMetrics().widthPixels;
        ui.manageSheet.getLayoutParams().width = Math.min(dp(340), width * 2 / 3);
        ui.getRoot().setDrawerTitle(Gravity.RIGHT, "Manage");
        renderRadars(Collections.emptyList());
        bindActions();
        bindSettings();
    }

    private void bindActions() {
        ui.connectButton.setOnClickListener(v -> {
            if (connected) {
                repository.disconnect();
            } else {
                showConnectionPopup();
            }
        });

        ui.adminAccess.setOnClickListener(this::showRoleMenu);
        ui.roleMenuButton.setOnClickListener(this::showRoleMenu);
        ui.drawerStart.setOnClickListener(v -> setScanning(true));
        ui.drawerStop.setOnClickListener(v -> setScanning(false));
        ui.adminLogout.setOnClickListener(v -> {
            repository.logout();
            setAdminMode(false);
        });
        ui.addRadarButton.setOnClickListener(v -> {
            if (adminMode && connected) {
                ui.addRadarButton.setEnabled(false);
                repository.loadClaimableRadars();
            } else if (!connected) {
                new AlertDialog.Builder(this).setMessage("Connect to the backend before claiming a radar.")
                        .setPositiveButton("OK", null).show();
            }
        });
        ui.sendSettingsButton.setOnClickListener(v -> {
            if (!adminMode || !connected || selectedSettingsRadarId == null) {
                return;
            }
            RadarSettings settings = new RadarSettings(
                    ui.coverageSeek.getProgress(),
                    ui.motorSweepSeek.getProgress(),
                    ui.sensitivitySeek.getProgress() + 2);
            repository.sendSettings(selectedSettingsRadarId, settings);
            setLabel(ui.linkMessage, "Saving settings…", R.color.muted);
        });

        ui.scanButton.setOnClickListener(v -> setScanning(!scanning));
    }

    private void bindSettings() {
        ArrayAdapter<String> modes = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, new String[]{"Fast", "Normal", "Slow"});
        long[] intervals = {250, 500, 1000};
        ui.accuracyMode.setAdapter(modes);
        ui.accuracyMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View row, int position, long id) {
                repository.setPollInterval(intervals[position]);
            }
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        ui.settingsRadarSpinner.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>()));
        ui.settingsRadarSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View row, int position, long id) {
                Object item = parent.getItemAtPosition(position);
                if (!(item instanceof RadarDevice)) {
                    selectedSettingsRadarId = null;
                    ui.sendSettingsButton.setEnabled(false);
                    return;
                }
                RadarDevice radar = (RadarDevice) item;
                selectedSettingsRadarId = radar.id;
                RadarSettings settings = settingsByRadar.get(radar.id);
                if (settings == null && connected) {
                    setLabel(ui.activeSettingsValue, "Loading settings…", R.color.muted);
                    repository.loadSettings(radar.id);
                } else {
                    showSettings(settings);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                selectedSettingsRadarId = null;
                ui.sendSettingsButton.setEnabled(false);
            }
        });
        bindSlider(ui.coverageSeek, ui.coverageValue, 0, "%");
        bindSlider(ui.motorSweepSeek, ui.motorSweepValue, 0, "°");
        bindSlider(ui.sensitivitySeek, ui.sensitivityValue, 2, " cm");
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
    public void onSettingsReceived(String radarId, RadarSettings settings) {
        settingsByRadar.put(radarId, settings);
        RadarCardBinding card = radarCards.get(radarId);
        List<RadarReading> history = readingsByRadar.get(radarId);
        if (card != null && history != null) {
            updateDetection(card, radarId, history.get(0));
        }
        if (radarId.equals(selectedSettingsRadarId)) {
            showSettings(settings);
        }
    }

    private void showSettings(RadarSettings settings) {
        if (settings == null) {
            setLabel(ui.activeSettingsValue,
                    selectedSettingsRadarId == null ? "Select a radar" : "Settings unavailable",
                    R.color.muted);
            ui.sendSettingsButton.setEnabled(false);
            return;
        }
        setLabel(ui.activeSettingsValue, settings.toDisplayLabel(), R.color.success);
        ui.coverageSeek.setProgress(settings.getRobotCoverage());
        ui.motorSweepSeek.setProgress(settings.getMotorSweepDegrees());
        ui.sensitivitySeek.setProgress(settings.getSensitivityCm() - 2);
        ui.sendSettingsButton.setEnabled(connected && adminMode);
        setLabel(ui.linkMessage, "Settings loaded for selected radar", R.color.success);
    }

    @Override
    public void onError(String message) {
        setLabel(ui.linkMessage, message, R.color.warning);
        if (!connected) {
            ui.connectButton.setEnabled(true);
            setLabel(ui.connectionStatus, "CONNECTION ERROR", R.color.warning);
        }
        ui.addRadarButton.setEnabled(true);
    }

    @Override
    public void onConnectionChanged(boolean connected) {
        this.connected = connected;
        scanning = false;
        renderState();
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
        scanning = enabled;
        renderState();
    }

    private void showRoleMenu(View anchor) {
        if (adminMode) {
            ui.getRoot().openDrawer(Gravity.RIGHT);
            return;
        }
        if (anchor == ui.adminAccess) {
            requestAdminAccess();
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
        new AdminLogin().dialog.show();
    }

    private class AdminLogin implements HttpRadarRepository.AuthenticationCallback {
        private final DialogAdminLoginBinding form = DialogAdminLoginBinding.inflate(getLayoutInflater());
        private final AlertDialog dialog = new AlertDialog.Builder(DashboardActivity.this)
                .setView(form.getRoot()).create();
        private final String backendUrl = savedUrl();

        AdminLogin() {
            form.adminLoginSubmit.setOnClickListener(view -> signIn());
            form.adminLoginCancel.setOnClickListener(view -> dialog.dismiss());
        }

        private void signIn() {
            String username = form.adminUsernameInput.getText().toString().trim();
            // Les espaces font partie du mot de passe.
            String password = form.adminPasswordInput.getText().toString();
            if (username.isEmpty()) {
                form.adminUsernameInput.setError(getString(R.string.admin_login_missing_username));
                return;
            }
            if (password.isEmpty()) {
                form.adminPasswordInput.setError(getString(R.string.admin_login_missing_password));
                return;
            }

            form.adminLoginSubmit.setEnabled(false);
            form.adminLoginSubmit.setText(R.string.admin_login_pending);
            form.adminLoginError.setVisibility(View.GONE);
            repository.authenticate(backendUrl, username, password, this);
        }

        private boolean isOpen() {
            return dialog.isShowing() && !isFinishing() && !isDestroyed();
        }

        @Override
        public void onSuccess() {
            // Seul le serveur peut confirmer la connexion administrateur.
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
                form.adminLoginError.setText(message);
                form.adminLoginError.setVisibility(View.VISIBLE);
                form.adminLoginSubmit.setText(R.string.admin_login_sign_in);
                form.adminLoginSubmit.setEnabled(true);
            }
        }
    }

    private void setAdminMode(boolean enabled) {
        adminMode = enabled;
        ui.adminAccess.setText(enabled ? "Admin • signed in" : "Admin");
        ui.sendSettingsButton.setEnabled(enabled && connected && selectedSettingsRadarId != null
                && settingsByRadar.containsKey(selectedSettingsRadarId));
        ui.getRoot().setDrawerLockMode(enabled ? DrawerLayout.LOCK_MODE_UNLOCKED
                : DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        ui.addRadarButton.setVisibility(enabled ? View.VISIBLE : View.GONE);
    }

    private void setLabel(TextView label, String message, int color) {
        label.setText(message);
        label.setTextColor(getColor(color));
    }

    private String savedUrl() {
        return preferences.getString(KEY_BACKEND_URL, DEFAULT_BACKEND_URL);
    }

    private void showConnectionPopup() {
        DialogBackendBinding form = DialogBackendBinding.inflate(getLayoutInflater());
        EditText urlInput = form.serverUrl;
        urlInput.setHint(DEFAULT_BACKEND_URL);
        urlInput.setText(savedUrl());
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Connect backend")
                .setView(form.getRoot())
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Connect", null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String url = urlInput.getText().toString().trim();
            Uri uri = Uri.parse(url);
            String scheme = uri.getScheme();
            if (uri.getHost() == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
                urlInput.setError("Enter a valid http:// or https:// URL");
                return;
            }
            preferences.edit().putString(KEY_BACKEND_URL, url).apply();
            dialog.dismiss();
            connectToBackend(url);
        });
    }

    private void connectToBackend(String baseUrl) {
        selectedSettingsRadarId = null;
        readingsByRadar.clear();
        settingsByRadar.clear();
        renderReadings();
        renderRadars(Collections.emptyList());
        setLabel(ui.connectionStatus, "CONNECTING", R.color.accent);
        setLabel(ui.linkMessage, "Connecting to " + baseUrl, R.color.muted);
        ui.connectButton.setEnabled(false);
        repository.connect(baseUrl);
    }

    private void renderState() {
        setLabel(ui.connectionStatus, connected ? "CONNECTED" : "DISCONNECTED",
                connected ? R.color.success : R.color.warning);
        setLabel(ui.scanStatus, scanning ? "SCANNING" : "STANDBY",
                scanning ? R.color.success : R.color.muted);
        ui.connectButton.setText(connected ? "Disconnect" : "Connect");
        ui.connectButton.setEnabled(true);
        ui.scanButton.setText(scanning ? "Stop scan" : "Start scan");
        ui.scanButton.setEnabled(connected);
        ui.drawerStart.setEnabled(connected && !scanning);
        ui.drawerStop.setEnabled(connected && scanning);
        ui.sendSettingsButton.setEnabled(connected && adminMode && selectedSettingsRadarId != null
                && settingsByRadar.containsKey(selectedSettingsRadarId));
        ui.addRadarButton.setEnabled(connected);
        for (RadarCardBinding card : radarCards.values()) {
            card.radarView.setSweepEnabled(scanning);
        }

        if (connected) {
            setLabel(ui.linkMessage, "Connected to Java backend", R.color.success);
        } else {
            setLabel(ui.linkMessage, adminMode
                    ? "Ready to connect to your Java backend"
                    : "Admin access is required to connect the backend", R.color.muted);
        }
    }

    @Override
    public void onRadarsChanged(List<RadarDevice> radars) {
        renderRadars(radars);
        ArrayAdapter<RadarDevice> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, new ArrayList<>(radars));
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        ui.settingsRadarSpinner.setAdapter(adapter);
        ui.addRadarButton.setEnabled(connected && adminMode);
        if (radars.isEmpty()) {
            selectedSettingsRadarId = null;
            showSettings(null);
        } else {
            selectedSettingsRadarId = radars.get(0).id;
            ui.settingsRadarSpinner.setSelection(0);
            showSettings(settingsByRadar.get(selectedSettingsRadarId));
        }
    }

    @Override
    public void onClaimableRadarsChanged(List<RadarDevice> radars) {
        ui.addRadarButton.setEnabled(connected && adminMode);
        if (radars.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setMessage("No unassigned radars are registered. The C server must register a device first.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        CharSequence[] names = new CharSequence[radars.size()];
        for (int i = 0; i < radars.size(); i++) {
            names[i] = radars.get(i).name;
        }
        new AlertDialog.Builder(this)
                .setTitle("Claim a registered radar")
                .setItems(names, (dialog, which) -> repository.claimRadar(radars.get(which).id))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void renderRadars(List<RadarDevice> radars) {
        ui.radarCardsContainer.removeAllViews();
        radarCards.clear();
        ui.emptyRadars.setVisibility(radars.isEmpty() ? View.VISIBLE : View.GONE);
        for (RadarDevice radar : radars) {
            RadarCardBinding card = RadarCardBinding.inflate(getLayoutInflater(), ui.radarCardsContainer, false);
            card.title.setText(radar.name);
            setMetric(card.distance, "DISTANCE", "-- cm");
            setMetric(card.angle, "ANGLE", "-- deg");
            setMetric(card.detection, "DETECTED", "—");
            radarCards.put(radar.id, card);
            ui.radarCardsContainer.addView(card.getRoot());
        }
    }

    private void setMetric(RadarMetricBinding metric, String caption, String value) {
        metric.caption.setText(caption);
        metric.value.setText(value);
    }

    @Override
    public void onReading(String radarId, RadarReading reading) {
        RadarCardBinding card = radarCards.get(radarId);
        if (card == null) {
            return;
        }
        card.distance.value.setText(reading.getDistanceLabel());
        card.angle.value.setText(reading.getAngleLabel());
        updateDetection(card, radarId, reading);
        card.radarView.setReading(reading, scanning);
        List<RadarReading> history = readingsByRadar.get(radarId);
        if (history == null) {
            history = new ArrayList<>();
            readingsByRadar.put(radarId, history);
        }
        history.add(0, reading);
        if (history.size() > HISTORY_LIMIT) {
            history.remove(HISTORY_LIMIT);
        }
        renderReadings();
    }

    private void updateDetection(RadarCardBinding card, String radarId, RadarReading reading) {
        String detected = "—";
        RadarSettings settings = settingsByRadar.get(radarId);
        if (settings != null) {
            detected = reading.getDistanceCm() <= settings.getSensitivityCm() ? "Yes" : "No";
        }
        card.detection.value.setText(detected);
    }

    private void renderReadings() {
        ui.readingsContainer.removeAllViews();
        if (readingsByRadar.isEmpty()) {
            ui.readingsContainer.addView(ui.emptyReadings);
            return;
        }
        SimpleDateFormat format = new SimpleDateFormat("HH:mm:ss", Locale.US);
        for (Map.Entry<String, List<RadarReading>> entry : readingsByRadar.entrySet()) {
            RadarCardBinding card = radarCards.get(entry.getKey());
            CharSequence radarName = card == null ? entry.getKey() : card.title.getText();
            for (RadarReading reading : entry.getValue()) {
                TextView row = new TextView(this);
                String time = format.format(new Date(reading.getTimestampMillis()));
                row.setText(radarName + "  ·  " + time + "  ·  " + reading.getDistanceLabel()
                        + "  ·  " + reading.getAngleLabel());
                row.setTextColor(getColor(R.color.text_primary));
                row.setTextSize(12);
                row.setPadding(0, 8, 0, 8);
                ui.readingsContainer.addView(row);
            }
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onDestroy() {
        repository.release();
        super.onDestroy();
    }
}
