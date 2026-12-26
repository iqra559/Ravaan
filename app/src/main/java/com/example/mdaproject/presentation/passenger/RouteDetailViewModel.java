package com.example.mdaproject.presentation.passenger;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.Transformations;

import com.example.mdaproject.RavaanApp;
import com.example.mdaproject.data.local.entity.RibbonStop;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.repository.RouteRepository;

import java.util.List;

/** One route service and the chosen direction. The arguments arrive in the SavedStateHandle. */
public class RouteDetailViewModel extends AndroidViewModel {

    private static final String KEY_UP = "up";

    private final RouteRepository repository;
    private final SavedStateHandle state;
    private final LiveData<RouteRow> route;
    private final LiveData<List<RibbonStop>> stops;

    public RouteDetailViewModel(@NonNull Application application, @NonNull SavedStateHandle state) {
        super(application);
        this.state = state;
        repository = ((RavaanApp) application).getContainer().getRouteRepository();

        String routeId = state.get(RouteDetailFragment.ARG_ROUTE_ID);
        String serviceType = state.get(RouteDetailFragment.ARG_SERVICE_TYPE);
        route = Transformations.map(repository.observeRouteRows(), rows -> {
            for (RouteRow row : rows) {
                if (row.routeId.equals(routeId) && row.serviceType.equals(serviceType)) {
                    return row;
                }
            }
            return null;
        });
        // Up is direction A, down is direction B; each has its own stop order in Room.
        stops = Transformations.switchMap(isUp(),
                up -> repository.observeRibbon(routeId + (up ? "_A" : "_B")));
    }

    LiveData<Boolean> isUp() {
        return state.getLiveData(KEY_UP, true);
    }

    void setUp(boolean up) {
        state.set(KEY_UP, up);
    }

    LiveData<RouteRow> getRoute() {
        return route;
    }

    LiveData<List<RibbonStop>> getStops() {
        return stops;
    }

    void toggleSaved() {
        RouteRow row = route.getValue();
        if (row != null) {
            repository.toggleSaved(row);
        }
    }
}
