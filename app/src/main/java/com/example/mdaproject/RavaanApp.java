package com.example.mdaproject;

import android.app.Application;

/**
 * Application class. It owns the one {@link AppContainer} that the rest of the app uses
 * to get the database and background executor (no dependency-injection framework needed).
 */
public class RavaanApp extends Application {

    private AppContainer container;

    @Override
    public void onCreate() {
        super.onCreate();
        container = new AppContainer(this);
    }

    public AppContainer getContainer() {
        return container;
    }
}
