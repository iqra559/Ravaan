package com.example.mdaproject.presentation.passenger;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mdaproject.RavaanApp;
import com.example.mdaproject.data.local.entity.MapStop;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.local.entity.StopRow;
import com.example.mdaproject.data.repository.RouteRepository;
import com.example.mdaproject.domain.ServiceType;

import java.util.List;

/**
 * Routes, stops and the selected filter, used by Home, Routes, Search and Saved. Scoped to the
 * activity so Home can open the Routes tab with a filter already chosen.
 */
public class RoutesViewModel extends AndroidViewModel {

    private final RouteRepository repository;
    private final LiveData<List<RouteRow>> rows;
    private final LiveData<List<StopRow>> stops;
    /** Which routes pass each stop. */
    private final LiveData<List<MapStop>> mapStops;
    /** null means "All". */
    private final MutableLiveData<ServiceType> filter = new MutableLiveData<>(null);

    public RoutesViewModel(@NonNull Application application) {
        super(application);
        repository = ((RavaanApp) application).getContainer().getRouteRepository();
        rows = repository.observeRouteRows();
        stops = repository.observeStopRows();
        mapStops = repository.observeMapStops();
    }

    LiveData<List<RouteRow>> getRows() {
        return rows;
    }

    LiveData<ServiceType> getFilter() {
        return filter;
    }

    void setFilter(@Nullable ServiceType type) {
        filter.setValue(type);
    }

    void toggleSaved(RouteRow row) {
        repository.toggleSaved(row);
    }

    LiveData<List<StopRow>> getStops() {
        return stops;
    }

    LiveData<List<MapStop>> getMapStops() {
        return mapStops;
    }

    void toggleSaved(StopRow row) {
        repository.toggleSaved(row);
    }
}
