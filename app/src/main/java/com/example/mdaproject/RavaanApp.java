package com.example.mdaproject;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;

import com.example.mdaproject.data.repository.SeedImporter;
import com.example.mdaproject.platform.LanguagePreference;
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
        LanguagePreference.apply(this);
        container = new AppContainer(this);
        // First launch (or new route data): load the packaged routes in the background.
        container.getIoExecutor().execute(() ->
                new SeedImporter(this, container.getDatabase()).importIfNeeded());
        // "The whole app went to the background": screen changes and rotation do not count.
        ProcessLifecycleOwner.get().getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onStart(@NonNull LifecycleOwner owner) {
                container.getSimulator().appShown();
                container.getBusWatcher().appShown();
            }

            @Override
            public void onStop(@NonNull LifecycleOwner owner) {
                container.getSimulator().appHidden();
                container.getBusWatcher().appHidden();
            }
        });
    }

    public AppContainer getContainer() {
        return container;
    }
}
