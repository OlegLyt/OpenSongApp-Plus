package com.garethevans.church.opensongtablet;

import android.content.Context;
import com.garethevans.church.opensongtablet.appdata.AlertChecks;
import com.garethevans.church.opensongtablet.appdata.MyFonts;
import com.garethevans.church.opensongtablet.filemanagement.StorageAccess;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class FontCatalogTest {
    private Context context;
    private MyFonts fonts;
    private AlertChecks alerts;
    private StorageAccess storage;
    private HttpURLConnection connection;
    private final ArrayList<URL> catalogUrls = new ArrayList<>();

    @Before public void setup() {
        context = mock(Context.class, withSettings().extraInterfaces(MainActivityInterface.class));
        MainActivityInterface main = (MainActivityInterface) context;
        alerts = mock(AlertChecks.class);
        storage = mock(StorageAccess.class);
        when(main.getAlertChecks()).thenReturn(alerts);
        when(main.getStorageAccess()).thenReturn(storage);
        when(storage.listFilesInFolder("Fonts", "")).thenReturn(new ArrayList<>());
        connection = mock(HttpURLConnection.class);
        fonts = new MyFonts(context);
    }

    // URL construction mocking also sees URLs created internally by the JVM,
    // Mockito and classloaders. Count only the production catalog request.
    private MockedConstruction<URL> mockCatalogUrls() {
        String expected = "https://www.googleapis.com/webfonts/v1/webfonts?key="
                + BuildConfig.GOOGLE_FONTS_KEY + "&sort=alpha";
        return mockConstruction(URL.class, (url, construction) -> {
            if (construction.arguments().size() == 1
                    && expected.equals(construction.arguments().get(0))) {
                catalogUrls.add(url);
                when(url.openConnection()).thenReturn(connection);
            }
        });
    }

    private void verifyCatalogRequest() throws IOException {
        assertEquals("Exactly one Google Fonts catalog request", 1, catalogUrls.size());
        verify(catalogUrls.get(0)).openConnection();
        verify(connection).getInputStream();
        verify(connection).disconnect();
    }

    @Test public void offlineUsesBundledFontsAndClosesConnection() throws Exception {
        when(connection.getInputStream()).thenThrow(new IOException("offline fixture"));
        try (MockedConstruction<URL> urls = mockCatalogUrls()) {
            assertEquals(Arrays.asList("Lato"), fonts.getFontsFromGoogle());
            verifyCatalogRequest();
        }
    }

    @Test public void missingPlayServicesUsesBundledAndLocalFonts() throws Exception {
        when(alerts.getIgnorePlayServicesWarning()).thenReturn(true);
        when(storage.listFilesInFolder("Fonts", "")).thenReturn(new ArrayList<>(Arrays.asList("Z.ttf", "A.ttf")));
        when(connection.getInputStream()).thenReturn(new ByteArrayInputStream("{}".getBytes(StandardCharsets.UTF_8)));
        try (MockedConstruction<URL> urls = mockCatalogUrls()) {
            assertEquals(Arrays.asList("Fonts/A.ttf", "Fonts/Z.ttf", "Lato"), fonts.getFontsFromGoogle());
            verifyCatalogRequest();
        }
    }

    @Test public void malformedCatalogReturnsLocalFontsWithoutCrash() throws Exception {
        when(connection.getInputStream()).thenReturn(new ByteArrayInputStream("invalid JSON".getBytes(StandardCharsets.UTF_8)));
        when(storage.listFilesInFolder("Fonts", "")).thenReturn(new ArrayList<>(Arrays.asList("Local.ttf")));
        GoogleApiAvailability availability = mock(GoogleApiAvailability.class);
        when(availability.isGooglePlayServicesAvailable(context)).thenReturn(ConnectionResult.SUCCESS);
        try (MockedStatic<GoogleApiAvailability> gms = mockStatic(GoogleApiAvailability.class);
             MockedConstruction<JSONObject> json = mockConstruction(JSONObject.class, (obj, call) -> {
                 assertEquals("invalid JSON" + "\n", call.arguments().get(0));
                 when(obj.getJSONArray("items")).thenThrow(new org.json.JSONException("malformed fixture"));
             });
             MockedConstruction<URL> urls = mockCatalogUrls()) {
            gms.when(GoogleApiAvailability::getInstance).thenReturn(availability);
            assertEquals(Arrays.asList("Fonts/Local.ttf"), fonts.getFontsFromGoogle());
            assertTrue(fonts.getMonoFontsFromGoogle().isEmpty());
            assertEquals(1, json.constructed().size());
            verifyCatalogRequest();
        }
    }

    @Test public void catalogFiltersBlockedFamiliesAndUntrustedMonospace() throws Exception {
        String fixture = "{\"items\":[{\"family\":\"Roboto Mono\",\"category\":\"monospace\"},"
                + "{\"family\":\"Example Mono\",\"category\":\"monospace\"},"
                + "{\"family\":\"Noto Sans Example\",\"category\":\"sans-serif\"}]}";
        when(connection.getInputStream()).thenReturn(new ByteArrayInputStream(fixture.getBytes(StandardCharsets.UTF_8)));
        JSONArray items = mock(JSONArray.class);
        when(items.length()).thenReturn(3);
        String[] families = {"Roboto Mono", "Example Mono", "Noto Sans Example"};
        for (int i = 0; i < families.length; i++) {
            JSONObject item = mock(JSONObject.class);
            when(item.optString("family")).thenReturn(families[i]);
            when(item.optString("category")).thenReturn(i == 2 ? "sans-serif" : "monospace");
            when(items.getJSONObject(i)).thenReturn(item);
        }
        GoogleApiAvailability availability = mock(GoogleApiAvailability.class);
        when(availability.isGooglePlayServicesAvailable(context)).thenReturn(ConnectionResult.SUCCESS);
        try (MockedStatic<GoogleApiAvailability> gms = mockStatic(GoogleApiAvailability.class);
             MockedConstruction<JSONObject> json = mockConstruction(JSONObject.class, (obj, call) -> {
                 assertEquals(fixture + "\n", call.arguments().get(0));
                 when(obj.getJSONArray("items")).thenReturn(items);
             });
             MockedConstruction<URL> urls = mockCatalogUrls()) {
            gms.when(GoogleApiAvailability::getInstance).thenReturn(availability);
            assertEquals(Arrays.asList("Roboto Mono", "Example Mono"), fonts.getFontsFromGoogle());
            assertEquals(Arrays.asList("Roboto Mono"), fonts.getMonoFontsFromGoogle());
            assertEquals(1, json.constructed().size());
            verifyCatalogRequest();
        }
    }
}
