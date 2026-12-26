package com.example.mdaproject.presentation.passenger;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mdaproject.RavaanApp;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.repository.RouteRepository;
import com.example.mdaproject.domain.ServiceType;

import java.util.List;

/**
 * Route list and selected filter. Scoped to the activity so Home can open the Routes tab
 * with a filter already chosen.
 */
public class RoutesViewModel extends AndroidViewModel {

    private final RouteRepository repository;
    private final LiveData<List<RouteRow>> rows;
    /** null means "All". */
    private final MutableLiveData<ServiceType> filter = new MutableLiveData<>(null);

    public RoutesViewModel(@NonNull Application application) {
        super(application);
        repository = ((RavaanApp) application).getContainer().getRouteRepository();
        rows = repository.observeRouteRows();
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
}
