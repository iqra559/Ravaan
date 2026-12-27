package com.example.mdaproject.presentation.passenger;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.mdaproject.MainActivity;
import com.example.mdaproject.R;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.databinding.FragmentHomeBinding;
import com.example.mdaproject.databinding.ItemNearbyStopBinding;
import com.example.mdaproject.domain.NearbyStops;
import com.example.mdaproject.domain.ServiceType;

import java.util.List;
import java.util.StringJoiner;

/** Home tab (docs/design/Main.dc.html). Live arrivals come in a later phase. */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private static final int NEARBY_SHOWN = 5;

    private final LocationAccess locationAccess = new LocationAccess(this);
    private RoutesViewModel viewModel;
    private LocationViewModel location;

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

        viewModel.getRows().observe(getViewLifecycleOwner(), this::show);

        location = new ViewModelProvider(requireActivity()).get(LocationViewModel.class);
        location.getState().observe(getViewLifecycleOwner(), state -> showNearby());
        location.getNearby().observe(getViewLifecycleOwner(), stops -> showNearby());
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
        RouteNames.show(binding.popularEnds, route.fromName, route.toName);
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
    }

    private void nearbyText(int title, int hint, int action) {
        binding.nearbyTitle.setText(title);
        binding.nearbyHint.setText(hint);
        binding.nearbyAction.setText(action);
    }

    private void addNearbyRow(NearbyStops.Result stop) {
        ItemNearbyStopBinding row = ItemNearbyStopBinding.inflate(
                getLayoutInflater(), binding.nearbyList, true);
        row.name.setText(stop.name);
        row.distance.setText(stop.meters < 1000
                ? getString(R.string.distance_m, (int) Math.round(stop.meters / 10) * 10)
                : getString(R.string.distance_km, stop.meters / 1000));
        row.getRoot().setOnClickListener(v -> StopDetailFragment.open(v, stop.stopId));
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
        binding = null;
    }
}
