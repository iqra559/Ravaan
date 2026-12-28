package com.example.mdaproject.presentation.passenger;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.mdaproject.MainActivity;
import com.example.mdaproject.R;
import com.example.mdaproject.platform.LanguagePreference;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.local.entity.StopRow;
import com.example.mdaproject.data.repository.LiveSnapshot;
import com.example.mdaproject.databinding.FragmentHomeBinding;
import com.example.mdaproject.databinding.ItemNearbyStopBinding;
import com.example.mdaproject.domain.NearbyStops;
import com.example.mdaproject.domain.ServiceType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/** Home tab (docs/design/Main.dc.html). */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private static final int NEARBY_SHOWN = 5;

    private final LocationAccess locationAccess = new LocationAccess(this);
    private RoutesViewModel viewModel;
    private LocationViewModel location;
    /** The nearby rows now on screen, so only their times are redrawn each second. */
    private final Map<String, ItemNearbyStopBinding> nearbyRows = new LinkedHashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(RoutesViewModel.class);

        View.OnClickListener comingSoon = v ->
                Toast.makeText(requireContext(), R.string.coming_soon, Toast.LENGTH_SHORT).show();
        binding.notifications.setOnClickListener(comingSoon);
        binding.search.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.searchFragment));
        binding.searchFilters.setOnClickListener(comingSoon);

        binding.cardRed.setOnClickListener(v -> openRoutes(ServiceType.RED));
        binding.cardPink.setOnClickListener(v -> openRoutes(ServiceType.PINK));
        binding.cardEv.setOnClickListener(v -> openRoutes(ServiceType.EV));

        location = new ViewModelProvider(requireActivity()).get(LocationViewModel.class);
        viewModel.getRows().observe(getViewLifecycleOwner(), this::show);

        location.getState().observe(getViewLifecycleOwner(), state -> showNearby());
        location.getNearby().observe(getViewLifecycleOwner(), stops -> showNearby());

        viewModel.getStops().observe(getViewLifecycleOwner(), stops -> {
            showNearby();
            showLive();
        });
        LiveText.tracking(this).observe(getViewLifecycleOwner(), live -> showLive());
    }

    private void openRoutes(ServiceType type) {
        viewModel.setFilter(type);
        ((MainActivity) requireActivity()).openTab(R.id.routesFragment);
    }

    private void show(List<RouteRow> rows) {
        binding.cardRedRoutes.setText(codes(rows, ServiceType.RED));
        binding.cardPinkRoutes.setText(
                getString(R.string.women_only_suffix, codes(rows, ServiceType.PINK)));
        binding.cardEvRoutes.setText(codes(rows, ServiceType.EV));

        if (rows.isEmpty()) {
            binding.popular.setVisibility(View.INVISIBLE);
            return;
        }
        // The first row of the sorted list (R1 Red) is featured.
        RouteRow route = rows.get(0);
        int color = ContextCompat.getColor(requireContext(),
                ServiceStyle.color(ServiceType.valueOf(route.serviceType)));
        binding.popular.setVisibility(View.VISIBLE);
        binding.popularStripe.getBackground().mutate().setTint(color);
        binding.popularCode.getBackground().mutate().setTint(color);
        binding.popularCode.setText(route.routeCode);
        RouteNames.show(binding.popularEnds, route);
        binding.popularMeta.setText(getString(R.string.from_to_meta,
                getString(ServiceStyle.shortName(ServiceType.valueOf(route.serviceType))),
                getResources().getQuantityString(R.plurals.stop_count, route.stopCount, route.stopCount),
                getResources().getQuantityString(R.plurals.bus_count, route.busCount, route.busCount)));
        binding.popular.setOnClickListener(v -> RouteDetailFragment.open(v, route));
    }

    /** The nearby card: explains itself until location is allowed, then lists stops. */
    private void showNearby() {
        LocationViewModel.State state = location.getState().getValue();
        List<NearbyStops.Result> stops = location.getNearby().getValue();
        binding.nearbyList.removeAllViews();
        nearbyRows.clear();
        binding.nearbyAction.setVisibility(View.VISIBLE);
        binding.nearbyAction.setOnClickListener(v -> locationAccess.request());

        switch (state.status) {
            case OFF:
                nearbyText(R.string.nearby_intro, R.string.location_off_hint,
                        R.string.find_nearby);
                break;
            case DENIED:
                nearbyText(R.string.location_off, R.string.location_denied, R.string.try_again);
                break;
            case UNAVAILABLE:
                nearbyText(R.string.no_location, R.string.location_unavailable,
                        R.string.try_again);
                break;
            case SEARCHING:
                nearbyText(R.string.locating, R.string.location_private, R.string.try_again);
                binding.nearbyAction.setVisibility(View.GONE);
                break;
            default:
                if (stops == null) {
                    return;
                }
                if (stops.isEmpty()) {
                    nearbyText(R.string.no_stops_nearby, R.string.no_stops_nearby_hint,
                            R.string.search_all_stops);
                    binding.nearbyAction.setOnClickListener(v ->
                            Navigation.findNavController(v).navigate(R.id.searchFragment));
                    return;
                }
                nearbyText(state.approximate ? R.string.approximate_area : R.string.near_you,
                        R.string.straight_line, R.string.refresh);
                for (NearbyStops.Result stop
                        : stops.subList(0, Math.min(NEARBY_SHOWN, stops.size()))) {
                    addNearbyRow(stop);
                }
        }
        showLive();
    }

    private void nearbyText(int title, int hint, int action) {
        binding.nearbyTitle.setText(title);
        binding.nearbyHint.setText(hint);
        binding.nearbyAction.setText(action);
    }

    private void addNearbyRow(NearbyStops.Result stop) {
        ItemNearbyStopBinding row = ItemNearbyStopBinding.inflate(
                getLayoutInflater(), binding.nearbyList, true);
        row.name.setText(stopName(stop.stopId, stop.name));
        row.distance.setText(stop.meters < 1000
                ? getString(R.string.distance_m, (int) Math.round(stop.meters / 10) * 10)
                : getString(R.string.distance_km, stop.meters / 1000));
        row.getRoot().setOnClickListener(v -> StopDetailFragment.open(v, stop.stopId));
        nearbyRows.put(stop.stopId, row);
    }

    /** The stop name in the chosen language. */
    private String stopName(String stopId, String fallback) {
        List<StopRow> all = viewModel.getStops().getValue();
        if (all != null) {
            for (StopRow stop : all) {
                if (stop.stopId.equals(stopId)) {
                    return LanguagePreference.name(requireContext(), stop.nameEn, stop.nameUr);
                }
            }
        }
        return fallback;
    }

    private void showLive() {
        LiveSnapshot live = LiveText.tracking(this).getValue();
        if (binding == null || live == null) {
            return;
        }
        for (Map.Entry<String, ItemNearbyStopBinding> row : nearbyRows.entrySet()) {
            showArrivalChips(row.getValue().arrivals, live.arrivalsAt(row.getKey()));
        }
        showNextBus(live);
    }

    /** Up to three chips such as "R1 · 4 min" under a nearby stop. */
    private void showArrivalChips(ViewGroup chips, List<LiveSnapshot.Arrival> arrivals) {
        chips.removeAllViews();
        for (LiveSnapshot.Arrival arrival : arrivals.subList(0, Math.min(3, arrivals.size()))) {
            ServiceType type = ServiceType.valueOf(arrival.bus.serviceType);
            String route = type == ServiceType.PINK
                    ? getString(R.string.route_chip, arrival.bus.routeId,
                    getString(R.string.chip_pink))
                    : arrival.bus.routeId;
            TextView chip = new TextView(requireContext());
            chip.setText(getString(R.string.meta_two, route,
                    LiveText.eta(requireContext(), arrival.eta)));
            chip.setTextSize(12);
            chip.setTypeface(ResourcesCompat.getFont(requireContext(), R.font.ui_bold));
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.on_service));
            chip.setBackgroundResource(R.drawable.bg_bus_pill);
            chip.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), ServiceStyle.color(type))));
            int side = Math.round(8 * getResources().getDisplayMetrics().density);
            chip.setPadding(side, side / 2, side, side / 2);
            chips.addView(chip);
        }
    }

    /** "Your stop" is the nearest one, else the first saved one. */
    private void showNextBus(LiveSnapshot live) {
        List<String> ids = new ArrayList<>(nearbyRows.keySet());
        if (ids.isEmpty() && viewModel.getStops().getValue() != null) {
            for (StopRow stop : viewModel.getStops().getValue()) {
                if (stop.saved) {
                    ids.add(stop.stopId);
                }
            }
        }
        // Prefer the first of those stops that has a bus coming.
        String stopId = ids.isEmpty() ? null : ids.get(0);
        LiveSnapshot.Arrival arrival = null;
        for (String id : ids) {
            List<LiveSnapshot.Arrival> arrivals = live.arrivalsAt(id);
            if (!arrivals.isEmpty()) {
                stopId = id;
                arrival = arrivals.get(0);
                break;
            }
        }

        String chosen = stopId;
        binding.nextStop.setText(chosen == null
                ? getString(R.string.choose_stop)
                : stopName(chosen, LiveText.stopName(requireContext(), live, chosen)));
        binding.nextCard.setOnClickListener(v -> {
            if (chosen == null) {
                Navigation.findNavController(v).navigate(R.id.searchFragment);
            } else {
                StopDetailFragment.open(v, chosen);
            }
        });
        binding.nextProgress.setVisibility(arrival == null ? View.GONE : View.VISIBLE);
        if (arrival == null) {
            binding.nextEta.setText("");
            binding.nextDetail.setText(!live.isRunning()
                    ? LiveText.describe(requireContext(), live)
                    : getString(chosen == null
                            ? R.string.choose_stop_hint : R.string.no_bus_approaching));
            return;
        }
        ServiceType type = ServiceType.valueOf(arrival.bus.serviceType);
        binding.nextEta.setText(LiveText.eta(requireContext(), arrival.eta));
        binding.nextProgress.setProgressCompat(
                (int) Math.max(30, 600 - arrival.eta.seconds), false);
        binding.nextDetail.setText(getString(R.string.next_bus_detail, arrival.bus.label(),
                getString(ServiceStyle.chipName(type)),
                LiveText.destination(requireContext(), live, arrival.bus.directionId),
                arrival.eta.stopsAway == 0 ? getString(R.string.at_stop)
                        : getResources().getQuantityString(R.plurals.stops_away,
                        arrival.eta.stopsAway, arrival.eta.stopsAway)));
    }

    private static String codes(List<RouteRow> rows, ServiceType type) {
        StringJoiner joiner = new StringJoiner(" · ");
        for (RouteRow row : rows) {
            if (row.serviceType.equals(type.name())) {
                joiner.add(row.routeCode);
            }
        }
        return joiner.toString();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        nearbyRows.clear();
        binding = null;
    }
}
