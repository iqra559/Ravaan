package com.example.mdaproject.presentation.passenger;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Application;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mdaproject.RavaanApp;
import com.example.mdaproject.data.local.entity.MapStop;
import com.example.mdaproject.domain.NearbyStops;
import com.google.android.gms.location.CurrentLocationRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * The passenger's position and the stops near it, shared by Home and Map. The position is kept in
 * memory only: it is never saved, logged or sent to our database.
 */
public class LocationViewModel extends AndroidViewModel {

    enum Status { OFF, SEARCHING, FOUND, DENIED, UNAVAILABLE }

    static final class State {
        final Status status;
        final double latitude;
        final double longitude;
        /** True when the fix is too coarse to tell which side of a road you are on. */
        final boolean approximate;

        private State(Status status, double latitude, double longitude, boolean approximate) {
            this.status = status;
            this.latitude = latitude;
            this.longitude = longitude;
            this.approximate = approximate;
        }

        private static State of(Status status) {
            return new State(status, 0, 0, false);
        }
    }

    private static final float APPROXIMATE_ACCURACY_METERS = 500;
    private static final long TIMEOUT_MS = 15_000;

    private final Executor io;
    private final MutableLiveData<State> state = new MutableLiveData<>(State.of(Status.OFF));
    private final MediatorLiveData<List<NearbyStops.Result>> nearby = new MediatorLiveData<>();
    private final CancellationTokenSource cancellation = new CancellationTokenSource();

    public LocationViewModel(@NonNull Application application) {
        super(application);
        RavaanApp app = (RavaanApp) application;
        io = app.getContainer().getIoExecutor();
        LiveData<List<MapStop>> stops =
                app.getContainer().getRouteRepository().observeMapStops();
        nearby.addSource(state, current -> findNearby(current, stops.getValue()));
        nearby.addSource(stops, rows -> findNearby(state.getValue(), rows));
    }

    LiveData<State> getState() {
        return state;
    }

    LiveData<List<NearbyStops.Result>> getNearby() {
        return nearby;
    }

    static boolean hasPermission(Context context) {
        return granted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                || granted(context, Manifest.permission.ACCESS_FINE_LOCATION);
    }

    private static boolean granted(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission)
                == PackageManager.PERMISSION_GRANTED;
    }

    void denied() {
        state.setValue(State.of(Status.DENIED));
    }

    /** Asks for one fresh position. Call only when the permission is granted. */
    @SuppressLint("MissingPermission")
    void refresh() {
        state.setValue(State.of(Status.SEARCHING));
        boolean precise = granted(getApplication(), Manifest.permission.ACCESS_FINE_LOCATION);
        CurrentLocationRequest request = new CurrentLocationRequest.Builder()
                .setPriority(precise ? Priority.PRIORITY_HIGH_ACCURACY
                        : Priority.PRIORITY_BALANCED_POWER_ACCURACY)
                .setDurationMillis(TIMEOUT_MS)
                .build();
        LocationServices.getFusedLocationProviderClient(getApplication())
                .getCurrentLocation(request, cancellation.getToken())
                .addOnSuccessListener(this::show)
                .addOnFailureListener(e -> state.setValue(State.of(Status.UNAVAILABLE)));
    }

    private void show(@Nullable Location location) {
        if (location == null) {
            state.setValue(State.of(Status.UNAVAILABLE));
            return;
        }
        state.setValue(new State(Status.FOUND, location.getLatitude(), location.getLongitude(),
                location.getAccuracy() > APPROXIMATE_ACCURACY_METERS));
    }

    private void findNearby(@Nullable State current, @Nullable List<MapStop> stops) {
        if (current == null || current.status != Status.FOUND || stops == null) {
            return;
        }
        io.execute(() -> {
            List<NearbyStops.Place> places = new ArrayList<>();
            for (MapStop stop : stops) {
                places.add(new NearbyStops.Place(
                        stop.stopId, stop.nameEn, stop.latitude, stop.longitude));
            }
            nearby.postValue(NearbyStops.find(places, current.latitude, current.longitude));
        });
    }

    @Override
    protected void onCleared() {
        cancellation.cancel();
    }
}
