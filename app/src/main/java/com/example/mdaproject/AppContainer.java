package com.example.mdaproject;

import android.content.Context;

import com.example.mdaproject.data.local.AppDatabase;
import com.example.mdaproject.data.repository.RouteRepository;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Application-scoped holder for shared objects. Later phases add repositories here.
 * The database is created lazily; every database call must run on {@link #getIoExecutor()},
 * never on the main thread.
 */
public class AppContainer {

    private final Context appContext;
    private final ExecutorService ioExecutor = Executors.newFixedThreadPool(2);
    private volatile AppDatabase database;

    AppContainer(Context appContext) {
        this.appContext = appContext.getApplicationContext();
    }

    public RouteRepository getRouteRepository() {
        return new RouteRepository(getDatabase(), ioExecutor);
    }

    public ExecutorService getIoExecutor() {
        return ioExecutor;
    }

    public AppDatabase getDatabase() {
        AppDatabase result = database;
        if (result == null) {
            synchronized (this) {
                result = database;
                if (result == null) {
                    result = AppDatabase.create(appContext);
                    database = result;
                }
            }
        }
        return result;
    }
}
