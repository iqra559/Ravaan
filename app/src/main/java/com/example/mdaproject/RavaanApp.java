package com.example.mdaproject;

import android.app.Application;

import com.example.mdaproject.data.repository.SeedImporter;
import com.example.mdaproject.platform.ThemePreference;

/**
 * Application class. It owns the one {@link AppContainer} that the rest of the app uses
 * to get the database and background executor (no dependency-injection framework needed).
 */
public class RavaanApp extends Application {

    private AppContainer container;

    @Override
    public void onCreate() {
        super.onCreate();
        ThemePreference.apply(this);
        container = new AppContainer(this);
        // First launch (or new route data): load the packaged routes in the background.
        container.getIoExecutor().execute(() ->
                new SeedImporter(this, container.getDatabase()).importIfNeeded());
    }

    public AppContainer getContainer() {
        return container;
    }
}
