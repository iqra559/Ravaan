package com.example.mdaproject;

import android.content.Context;

import com.example.mdaproject.data.local.AppDatabase;
import com.example.mdaproject.data.repository.LiveTracking;
import com.example.mdaproject.data.repository.RouteRepository;
import com.example.mdaproject.platform.BusWatcher;
import com.example.mdaproject.platform.FleetSimulator;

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
    private LiveTracking liveTracking;
    private FleetSimulator simulator;
    private BusWatcher busWatcher;

    AppContainer(Context appContext) {
        this.appContext = appContext.getApplicationContext();
    }

    public RouteRepository getRouteRepository() {
        return new RouteRepository(getDatabase(), ioExecutor);
    }

    /** Main thread only, like the next method. */
    public LiveTracking getLiveTracking() {
        if (liveTracking == null) {
            liveTracking = new LiveTracking(appContext, getDatabase(), ioExecutor);
        }
        return liveTracking;
    }

    public FleetSimulator getSimulator() {
        if (simulator == null) {
            simulator = new FleetSimulator(getDatabase());
        }
        return simulator;
    }

    /** Main thread only. */
    public BusWatcher getBusWatcher() {
        if (busWatcher == null) {
            busWatcher = new BusWatcher(appContext, getLiveTracking());
        }
        return busWatcher;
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
