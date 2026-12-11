package com.garethevans.church.opensongtablet.appdata;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.garethevans.church.opensongtablet.BoundedMainActivity;
import com.garethevans.church.opensongtablet.R;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AlertChecksInstrumentedTest {
    @Test public void installedUpdateIsSilentButStillRequiresIndexAndPreservesAlerts() throws Exception {
        try (BoundedMainActivity driver = BoundedMainActivity.launch()) {
            driver.onActivity(activity -> {
                SharedPreferences prefs = activity.getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
                String[] intKeys = {"lastUsedVersion", "runssincebackup", "runssincebackupdismissed"};
                boolean[] present = new boolean[intKeys.length];
                int[] saved = new int[intKeys.length];
                for (int i = 0; i < intKeys.length; i++) {
                    present[i] = prefs.contains(intKeys[i]);
                    saved[i] = prefs.getInt(intKeys[i], 0);
                }
                boolean hadIgnore = prefs.contains("ignorePlayServicesWarning");
                boolean savedIgnore = prefs.getBoolean("ignorePlayServicesWarning", false);
                AlertChecks alerts = activity.getAlertChecks();
                boolean savedMoved = alerts.showBadSongMoved();
                try {
                    int current = activity.getVersionNumber().getVersionCode();
                    prefs.edit().putInt("lastUsedVersion", current - 1)
                            .putInt("runssincebackup", 0).putInt("runssincebackupdismissed", 0).commit();
                    alerts.setAlreadySeen(false);
                    alerts.setIgnorePlayServicesWarning(true);
                    alerts.setBadSongMoved(false);
                    assertTrue("Version change must still trigger database/index upgrade", alerts.appHasUpdated());
                    assertFalse("Index skip must not be allowed during an upgrade", alerts.canSkipIndex(true));
                    assertFalse("An installed update alone must not show an alert", alerts.hasImportantAlerts());

                    alerts.recordCompletedBoot(false);
                    assertEquals("Failed indexing must leave the upgrade pending", current - 1, prefs.getInt("lastUsedVersion", 0));
                    assertTrue(alerts.appHasUpdated());

                    prefs.edit().putInt("runssincebackup", 10).putInt("runssincebackupdismissed", 10).commit();
                    assertTrue("Backup reminder must remain available", alerts.showBackup());
                    assertTrue("Backup reminder must still trigger the information sheet", alerts.hasImportantAlerts());
                    prefs.edit().putInt("runssincebackup", 0).putInt("runssincebackupdismissed", 0).commit();
                    alerts.setBadSongMoved(true);
                    assertTrue("Moved-file warning must still trigger the sheet", alerts.hasImportantAlerts());
                    alerts.setBadSongMoved(false);

                    alerts.setIgnorePlayServicesWarning(false);
                    assertEquals("Google Play Services remains an alert source",
                            alerts.showPlayServicesAlert(), alerts.hasImportantAlerts());
                    alerts.setIgnorePlayServicesWarning(true);

                    alerts.recordCompletedBoot(true);
                    assertEquals(current, prefs.getInt("lastUsedVersion", 0));
                    assertFalse(alerts.appHasUpdated());
                    assertTrue(alerts.canSkipIndex(true));
                    assertFalse(alerts.canSkipIndex(false));
                    assertFalse(alerts.hasImportantAlerts());

                    View sheet = LayoutInflater.from(activity).inflate(R.layout.bottom_sheet_alert_info, null);
                    assertNotNull(sheet.findViewById(R.id.playServices));
                    assertNotNull(sheet.findViewById(R.id.timeToBackup));
                    assertNotNull(sheet.findViewById(R.id.badSongsMoved));
                    assertEquals("Removed legacy update section must not exist", 0,
                            activity.getResources().getIdentifier("appUpdated", "id", activity.getPackageName()));
                } finally {
                    alerts.setBadSongMoved(savedMoved);
                    alerts.setIgnorePlayServicesWarning(savedIgnore);
                    SharedPreferences.Editor editor = prefs.edit();
                    for (int i = 0; i < intKeys.length; i++) {
                        if (present[i]) editor.putInt(intKeys[i], saved[i]);
                        else editor.remove(intKeys[i]);
                    }
                    if (hadIgnore) editor.putBoolean("ignorePlayServicesWarning", savedIgnore);
                    else editor.remove("ignorePlayServicesWarning");
                    editor.commit();
                }
            });
        }
    }
}
