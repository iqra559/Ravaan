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
import com.example.mdaproject.platform.LanguagePreference;
import com.example.mdaproject.data.local.entity.RibbonStop;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.repository.LiveSnapshot;
import com.example.mdaproject.databinding.FragmentRouteDetailBinding;
import com.example.mdaproject.domain.simulation.RouteLine;
import com.example.mdaproject.domain.tracking.Eta;
import com.example.mdaproject.domain.tracking.LiveBus;
import com.example.mdaproject.domain.ServiceType;

import java.util.ArrayList;
import java.util.List;

/** Route details, the "Live Ribbon" (docs/design/Route.dc.html). Simulated buses move along it. */
public class RouteDetailFragment extends Fragment {

    static final String ARG_ROUTE_ID = "routeId";
    static final String ARG_SERVICE_TYPE = "serviceType";

    private FragmentRouteDetailBinding binding;
    private RouteDetailViewModel viewModel;

    /** The route and its latest ribbon stops, to place the live buses on. */
    private RouteRow route;
    private List<RibbonStop> stops;

    /** Opens the ribbon of one route service from any screen inside the navigation graph. */
    static void open(View from, RouteRow row) {
        open(from, row.routeId, row.serviceType, true);
    }

    static void open(View from, String routeId, String serviceType, boolean up) {
        Bundle args = new Bundle();
        args.putString(ARG_ROUTE_ID, routeId);
        args.putString(ARG_SERVICE_TYPE, serviceType);
        // The view model reads this as its starting direction.
        args.putBoolean(RouteDetailViewModel.KEY_UP, up);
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
        viewModel.getStops().observe(getViewLifecycleOwner(), newStops -> {
            showStops(newStops, adapter);
            stops = newStops;
            showLive(adapter);
        });
        LiveText.tracking(this).observe(getViewLifecycleOwner(), live -> showLive(adapter));
    }

    private void showRoute(RouteRow route, RibbonAdapter adapter) {
        this.route = route;
        ServiceType type = ServiceType.valueOf(route.serviceType);
        int color = ContextCompat.getColor(requireContext(), ServiceStyle.color(type));
        binding.code.setText(route.routeCode);
        binding.code.setTextColor(
                ContextCompat.getColor(requireContext(), ServiceStyle.textColor(type)));
        binding.up.setText(getString(R.string.direction_up,
                LanguagePreference.name(requireContext(), route.toName, route.toNameUr)));
        binding.down.setText(getString(R.string.direction_down,
                LanguagePreference.name(requireContext(), route.fromName, route.fromNameUr)));
        Bookmarks.show(binding.save, route.saved,
                route.routeCode + " " + getString(ServiceStyle.chipName(type)),
                R.color.ravaan_text_primary, R.color.ravaan_text_primary);
        adapter.setColor(color);
        showLive(adapter);
    }

    private void showStops(List<RibbonStop> stops, RibbonAdapter adapter) {
        if (!stops.isEmpty()) {
            binding.title.setText(getString(R.string.from_to,
                    name(stops.get(0)), name(stops.get(stops.size() - 1))));
        }
        adapter.submit(stops);
    }

    private String name(RibbonStop stop) {
        return LanguagePreference.name(requireContext(), stop.nameEn, stop.nameUr);
    }

    /** Puts the buses of this service and direction on the ribbon, with a time for each stop. */
    private void showLive(RibbonAdapter adapter) {
        LiveSnapshot live = LiveText.tracking(this).getValue();
        if (binding == null || route == null || stops == null || live == null) {
            return;
        }
        String service = getString(ServiceStyle.shortName(ServiceType.valueOf(route.serviceType)));
        String directionId = route.routeId
                + (Boolean.FALSE.equals(viewModel.isUp().getValue()) ? "_B" : "_A");
        RouteLine line = live.line(directionId);

        int running = 0;
        List<RibbonAdapter.Pill> pills = new ArrayList<>();
        Eta[] soonest = new Eta[stops.size()];
        for (LiveBus bus : live.buses) {
            if (!bus.routeId.equals(route.routeId)
                    || !bus.serviceType.equals(route.serviceType)) {
                continue;
            }
            running++;
            if (line == null || !bus.directionId.equals(directionId)
                    || line.stopCount() != stops.size()) {
                continue;
            }
            int current = Eta.indexOfSequence(line, bus.currentStopSequenceNo);
            int next = Eta.indexOfSequence(line, bus.nextStopSequenceNo);
            boolean waiting = !bus.status.equals("MOVING");
            int position = waiting ? current : next - 1;
            String note = !live.isRunning() ? getString(LiveText.title(live.state))
                    : bus.status.equals("TERMINAL_DWELL") ? getString(R.string.turning_around)
                    : waiting ? getString(R.string.at_stop)
                    : getString(R.string.to_stop, LiveText.stopName(requireContext(), live,
                    line.stopId(Math.max(0, next))));
            pills.add(new RibbonAdapter.Pill(
                    Math.max(0, position), bus.label(), note, live.isRunning()));
            for (int i = 0; live.isRunning() && i < stops.size(); i++) {
                Eta eta = Eta.to(bus, line, i);
                if (eta != null && (soonest[i] == null || eta.seconds < soonest[i].seconds)) {
                    soonest[i] = eta;
                }
            }
        }

        String[] etas = new String[stops.size()];
        int firstWithBus = -1;
        for (int i = 0; i < etas.length; i++) {
            etas[i] = soonest[i] == null ? "" : LiveText.eta(requireContext(), soonest[i]);
            if (firstWithBus < 0 && soonest[i] != null) {
                firstWithBus = i;
            }
        }
        binding.status.setText(getString(R.string.meta_two, service, live.isRunning()
                ? getResources().getQuantityString(R.plurals.buses_running, running, running)
                : LiveText.describe(requireContext(), live)));
        adapter.setLive(etas, pills, Math.max(0, firstWithBus));
    }

    @Override
    public void onDestroyView() {
        route = null;
        stops = null;
        super.onDestroyView();
        binding = null;
    }
}
