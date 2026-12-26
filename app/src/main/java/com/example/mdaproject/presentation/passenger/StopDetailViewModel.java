package com.example.mdaproject.presentation.passenger;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.Transformations;

import com.example.mdaproject.RavaanApp;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.local.entity.StopRow;
import com.example.mdaproject.data.repository.RouteRepository;

import java.util.ArrayList;
import java.util.List;

/** One stop and the route services that pass it. */
public class StopDetailViewModel extends AndroidViewModel {

    private final RouteRepository repository;
    private final LiveData<StopRow> stop;
    private final MediatorLiveData<List<RouteRow>> routes = new MediatorLiveData<>();

    public StopDetailViewModel(@NonNull Application application, @NonNull SavedStateHandle state) {
        super(application);
        repository = ((RavaanApp) application).getContainer().getRouteRepository();
        String stopId = state.get(StopDetailFragment.ARG_STOP_ID);

        stop = Transformations.map(repository.observeStopRows(), rows -> {
            for (StopRow row : rows) {
                if (row.stopId.equals(stopId)) {
                    return row;
                }
            }
            return null;
        });

        // Combine two queries: all route services, and the route ids at this stop.
        LiveData<List<RouteRow>> all = repository.observeRouteRows();
        LiveData<List<String>> ids = repository.observeRouteIdsAt(stopId);
        routes.addSource(all, rows -> combine(rows, ids.getValue()));
        routes.addSource(ids, routeIds -> combine(all.getValue(), routeIds));
    }

    private void combine(List<RouteRow> all, List<String> routeIds) {
        if (all == null || routeIds == null) {
            return;
        }
        List<RouteRow> here = new ArrayList<>();
        for (RouteRow row : all) {
            if (routeIds.contains(row.routeId)) {
                here.add(row);
            }
        }
        routes.setValue(here);
    }

    LiveData<StopRow> getStop() {
        return stop;
    }

    LiveData<List<RouteRow>> getRoutes() {
        return routes;
    }

    void toggleSaved() {
        StopRow row = stop.getValue();
        if (row != null) {
            repository.toggleSaved(row);
        }
    }
}
