package com.example.mdaproject.presentation.passenger;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.mdaproject.MainActivity;
import com.example.mdaproject.R;
import com.example.mdaproject.data.local.entity.RibbonStop;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.databinding.FragmentRouteDetailBinding;
import com.example.mdaproject.domain.ServiceType;

import java.util.List;

/** Route details, the "Live Ribbon" (docs/design/Route.dc.html). Buses come in a later phase. */
public class RouteDetailFragment extends Fragment {

    static final String ARG_ROUTE_ID = "routeId";
    static final String ARG_SERVICE_TYPE = "serviceType";

    private FragmentRouteDetailBinding binding;
    private RouteDetailViewModel viewModel;

    /** Opens the ribbon of one route service from any screen inside the navigation graph. */
    static void open(View from, RouteRow row) {
        Bundle args = new Bundle();
        args.putString(ARG_ROUTE_ID, row.routeId);
        args.putString(ARG_SERVICE_TYPE, row.serviceType);
        Navigation.findNavController(from).navigate(R.id.routeDetailFragment, args);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRouteDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(RouteDetailViewModel.class);

        RibbonAdapter adapter =
                new RibbonAdapter((row, stop) -> StopDetailFragment.open(row, stop.stopId));
        binding.ribbon.setAdapter(adapter);
        binding.ribbon.setItemAnimator(null);

        binding.back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
        binding.save.setOnClickListener(v -> viewModel.toggleSaved());
        binding.up.setOnClickListener(v -> viewModel.setUp(true));
        binding.down.setOnClickListener(v -> viewModel.setUp(false));
        binding.openMap.setOnClickListener(v -> {
            Bundle args = requireArguments();
            new ViewModelProvider(requireActivity()).get(MapViewModel.class).showRoute(
                    args.getString(ARG_ROUTE_ID),
                    ServiceType.valueOf(args.getString(ARG_SERVICE_TYPE)));
            ((MainActivity) requireActivity()).openTab(R.id.mapFragment);
        });

        viewModel.isUp().observe(getViewLifecycleOwner(), up -> {
            binding.up.setSelected(up);
            binding.down.setSelected(!up);
        });
        viewModel.getRoute().observe(getViewLifecycleOwner(), route -> {
            if (route != null) {
                showRoute(route, adapter);
            }
        });
        viewModel.getStops().observe(getViewLifecycleOwner(), stops -> showStops(stops, adapter));
    }

    private void showRoute(RouteRow route, RibbonAdapter adapter) {
        ServiceType type = ServiceType.valueOf(route.serviceType);
        int color = ContextCompat.getColor(requireContext(), ServiceStyle.color(type));
        binding.code.setText(route.routeCode);
        binding.code.setTextColor(color);
        binding.status.setText(getString(R.string.no_buses_running,
                getString(ServiceStyle.shortName(type))));
        binding.up.setText(getString(R.string.direction_up, route.toName));
        binding.down.setText(getString(R.string.direction_down, route.fromName));
        Bookmarks.show(binding.save, route.saved,
                route.routeCode + " " + getString(ServiceStyle.chipName(type)),
                R.color.ravaan_text_primary, R.color.ravaan_text_primary);
        adapter.setColor(color);
    }

    private void showStops(List<RibbonStop> stops, RibbonAdapter adapter) {
        if (!stops.isEmpty()) {
            binding.title.setText(getString(R.string.from_to,
                    stops.get(0).nameEn, stops.get(stops.size() - 1).nameEn));
        }
        adapter.submit(stops);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
