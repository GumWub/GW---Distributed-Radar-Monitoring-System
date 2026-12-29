package com.example.testapp;

import android.content.Context;
import android.view.View;
import android.view.inspector.WindowInspector;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.test.filters.SdkSuppress;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;

import java.util.Arrays;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/**
 * Instrumented test, which will execute on an Android device.
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
@RunWith(AndroidJUnit4.class)
public class ExampleInstrumentedTest {
    @Test
    public void useAppContext() {
        // Context of the app under test.
        Context appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("com.example.testapp", appContext.getPackageName());
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    public void adminFormValidatesBothFieldsAndCanBeCancelled() {
        try (ActivityScenario<DashboardActivity> screen = ActivityScenario.launch(DashboardActivity.class)) {
            screen.onActivity(dashboard -> {
                dashboard.findViewById(R.id.adminAccess).performClick();
                for (View window : WindowInspector.getGlobalWindowViews()) {
                    EditText username = window.findViewById(R.id.adminUsernameInput);
                    if (username == null) continue;
                    EditText password = window.findViewById(R.id.adminPasswordInput);
                    View submit = window.findViewById(R.id.adminLoginSubmit);
                    submit.performClick();
                    assertEquals("Enter your username", username.getError().toString());
                    username.setText("student");
                    submit.performClick();
                    assertEquals("Enter your password", password.getError().toString());
                    window.findViewById(R.id.adminLoginCancel).performClick();
                    assertEquals(View.GONE, dashboard.findViewById(R.id.addRadarButton).getVisibility());
                    return;
                }
                fail("Admin dialog was not opened");
            });
        }
    }

    @Test
    public void dashboardKeepsEightNewestReadingsPerRadar() {
        try (ActivityScenario<DashboardActivity> screen = ActivityScenario.launch(DashboardActivity.class)) {
            screen.onActivity(dashboard -> {
                dashboard.onRadarsChanged(Arrays.asList(
                        new RadarDevice("a", "Alpha"), new RadarDevice("b", "Beta")));
                dashboard.onSettingsReceived("a", new RadarSettings(50, 180, 80));
                for (int i = 1; i <= 10; i++) {
                    dashboard.onReading("a", new RadarReading(i, 90, i));
                }
                dashboard.onReading("b", new RadarReading(95, 45, 11));
                LinearLayout rows = dashboard.findViewById(R.id.readingsContainer);
                assertEquals(9, rows.getChildCount());
                int alpha = 0;
                int beta = 0;
                for (int i = 0; i < rows.getChildCount(); i++) {
                    String row = ((TextView) rows.getChildAt(i)).getText().toString();
                    if (row.startsWith("Alpha")) {
                        assertTrue(row.contains(" ·  " + (10 - alpha) + ".0 cm"));
                        alpha++;
                    } else if (row.startsWith("Beta")) {
                        assertTrue(row.contains("95.0 cm"));
                        beta++;
                    }
                }
                assertEquals(8, alpha);
                assertEquals(1, beta);
            });
        }
    }
}
