package com.example.mdaproject.presentation.passenger;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.mdaproject.R;
import com.example.mdaproject.data.local.entity.MapStop;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.local.entity.StopRow;
import com.example.mdaproject.databinding.FragmentSearchBinding;
import com.example.mdaproject.domain.SearchMatcher;
import com.example.mdaproject.domain.ServiceType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds routes and stops by number, English name or Urdu name, as you type, for all services or one.
 * Opened by the filter icon it lists everything straight away, without the keyboard.
 */
public class SearchFragment extends Fragment {

    private static final String ARG_BROWSE = "browse";
    private static final String KEY_SERVICE = "service";

    private FragmentSearchBinding binding;
    /** The chosen chip; null means all services. */
    private ServiceType service;
    private boolean browse;
    private RoutesViewModel viewModel;
    private RouteListAdapter adapter;

    static void openWithFilters(View from) {
        Bundle args = new Bundle();
        args.putBoolean(ARG_BROWSE, true);
        Navigation.findNavController(from).navigate(R.id.searchFragment, args);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        browse = getArguments() != null && getArguments().getBoolean(ARG_BROWSE);
        if (savedInstanceState != null) {
            String saved = savedInstanceState.getString(KEY_SERVICE);
            service = saved == null ? null : ServiceType.valueOf(saved);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_SERVICE, service == null ? null : service.name());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSearchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(RoutesViewModel.class);
        adapter = new RouteListAdapter(new ListListener(viewModel));
        binding.results.setAdapter(adapter);
        binding.results.setItemAnimator(null);
        binding.back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        binding.query.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                show();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        viewModel.getRows().observe(getViewLifecycleOwner(), rows -> show());
        viewModel.getStops().observe(getViewLifecycleOwner(), stops -> show());

        viewModel.getMapStops().observe(getViewLifecycleOwner(), stops -> show());

        binding.chipAll.setOnClickListener(v -> choose(null));
        binding.chipRed.setOnClickListener(v -> choose(ServiceType.RED));
        binding.chipPink.setOnClickListener(v -> choose(ServiceType.PINK));
        binding.chipEv.setOnClickListener(v -> choose(ServiceType.EV));
        choose(service);

        if (!browse) {
            binding.query.requestFocus();
            keyboard().show(WindowInsetsCompat.Type.ime());
        }
    }

    private void choose(@Nullable ServiceType type) {
        service = type;
        binding.chipAll.setSelected(type == null);
        binding.chipRed.setSelected(type == ServiceType.RED);
        binding.chipPink.setSelected(type == ServiceType.PINK);
        binding.chipEv.setSelected(type == ServiceType.EV);
        show();
    }

    /** Filtering about 60 names is instant, so it can run on the main thread. */
    private void show() {
        List<RouteRow> routes = viewModel.getRows().getValue();
        List<StopRow> stops = viewModel.getStops().getValue();
        List<MapStop> mapStops = viewModel.getMapStops().getValue();
        if (binding == null || routes == null || stops == null || mapStops == null) {
            return;
        }
        String query = binding.query.getText().toString();
        boolean typed = !SearchMatcher.normalize(query).isEmpty();
        // With nothing typed, a chosen service (or the filter icon) still lists what there is.
        boolean listAll = !typed && (browse || service != null);
        Set<String> serviceStops = stopsOfService(routes, mapStops);

        List<Object> items = new ArrayList<>();
        for (RouteRow r : routes) {
            if ((service == null || r.serviceType.equals(service.name()))
                    && (listAll || SearchMatcher.matches(query, r.routeCode, r.fromName, r.toName,
                    r.fromNameUr, r.toNameUr))) {
                items.add(r);
            }
        }
        if (!items.isEmpty()) {
            items.add(0, getString(R.string.search_routes_heading));
        }
        boolean stopHeading = false;
        for (StopRow s : stops) {
            if ((service == null || serviceStops.contains(s.stopId))
                    && (listAll || SearchMatcher.matches(query, s.nameEn, s.nameUr))) {
                if (!stopHeading) {
                    items.add(getString(R.string.search_stops_heading));
                    stopHeading = true;
                }
                items.add(s);
            }
        }
        adapter.submitMixed(items);

        binding.empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        binding.emptyTitle.setText(typed ? R.string.search_none_title : R.string.search_title);
        binding.emptyHint.setText(typed
                ? getString(R.string.search_none, query.trim())
                : getString(R.string.search_start));
    }

    /** The stops on any route that has the chosen service. */
    private Set<String> stopsOfService(List<RouteRow> routes, List<MapStop> mapStops) {
        Set<String> routeIds = new HashSet<>();
        for (RouteRow route : routes) {
            if (service != null && route.serviceType.equals(service.name())) {
                routeIds.add(route.routeId);
            }
        }
        Set<String> result = new HashSet<>();
        for (MapStop stop : mapStops) {
            for (String routeId : stop.routeIds.split(",")) {
                if (routeIds.contains(routeId)) {
                    result.add(stop.stopId);
                }
            }
        }
        return result;
    }

    private androidx.core.view.WindowInsetsControllerCompat keyboard() {
        return WindowCompat.getInsetsController(requireActivity().getWindow(), binding.query);
    }

    @Override
    public void onDestroyView() {
        keyboard().hide(WindowInsetsCompat.Type.ime());
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
