package com.example.mdaproject.presentation.passenger;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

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
import com.example.mdaproject.data.repository.LiveSnapshot;
import com.example.mdaproject.databinding.FragmentStopDetailBinding;
import com.example.mdaproject.databinding.ItemArrivalBinding;
import com.example.mdaproject.domain.ServiceType;
import com.google.android.material.chip.Chip;

import java.util.List;

/** One stop (docs/design/Stop.dc.html). Arrival times are from the simulator. */
public class StopDetailFragment extends Fragment {

    static final String ARG_STOP_ID = "stopId";

    private static final int ARRIVALS_SHOWN = 5;

    private FragmentStopDetailBinding binding;

    /** Opens a stop from any screen inside the navigation graph. */
    static void open(View from, String stopId) {
        Bundle args = new Bundle();
        args.putString(ARG_STOP_ID, stopId);
        Navigation.findNavController(from).navigate(R.id.stopDetailFragment, args);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentStopDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        StopDetailViewModel viewModel =
                new ViewModelProvider(this).get(StopDetailViewModel.class);

        binding.back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
        binding.save.setOnClickListener(v -> viewModel.toggleSaved());
        binding.seeOnMap.setOnClickListener(v -> {
            new ViewModelProvider(requireActivity()).get(MapViewModel.class)
                    .showStop(requireArguments().getString(ARG_STOP_ID));
            ((MainActivity) requireActivity()).openTab(R.id.mapFragment);
        });

        viewModel.getStop().observe(getViewLifecycleOwner(), stop -> {
            if (stop == null) {
                return;
            }
            String name = LanguagePreference.name(requireContext(), stop.nameEn, stop.nameUr);
            binding.name.setText(name);
            binding.nameUr.setText(stop.nameUr);
            binding.nameUr.setVisibility(LanguagePreference.isUrdu(requireContext())
                    ? View.GONE : View.VISIBLE);
            Bookmarks.show(binding.save, stop.saved, name,
                    R.color.ravaan_text_primary, R.color.ravaan_text_primary);
        });
        viewModel.getRoutes().observe(getViewLifecycleOwner(), this::showRoutes);
        LiveText.tracking(this).observe(getViewLifecycleOwner(), this::showArrivals);
    }

    private void showArrivals(LiveSnapshot live) {
        binding.updated.setText(getString(R.string.meta_two, getString(R.string.simulated),
                live.isRunning() ? getString(R.string.updated_ago,
                        LiveText.age(requireContext(), live.ageSeconds))
                        : getString(LiveText.title(live.state))));
        List<LiveSnapshot.Arrival> arrivals =
                live.arrivalsAt(requireArguments().getString(ARG_STOP_ID));
        binding.arrivals.removeAllViews();
        for (LiveSnapshot.Arrival arrival
                : arrivals.subList(0, Math.min(ARRIVALS_SHOWN, arrivals.size()))) {
            addArrival(live, arrival);
        }
        binding.noArrivals.setVisibility(arrivals.isEmpty() ? View.VISIBLE : View.GONE);
        binding.noArrivals.setText(live.isRunning()
                ? getString(R.string.no_bus_approaching) : LiveText.describe(requireContext(), live));
    }

    private void addArrival(LiveSnapshot live, LiveSnapshot.Arrival arrival) {
        ItemArrivalBinding card =
                ItemArrivalBinding.inflate(getLayoutInflater(), binding.arrivals, true);
        ServiceType type = ServiceType.valueOf(arrival.bus.serviceType);
        long minutes = arrival.eta.minutes();
        card.number.setText(minutes == 0 ? getString(R.string.now) : String.valueOf(minutes));
        card.unit.setText(minutes == 0 ? R.string.arriving : R.string.min);
        card.number.setTextColor(
                ContextCompat.getColor(requireContext(), ServiceStyle.textColor(type)));
        card.title.setText(getString(R.string.arrival_title, arrival.bus.routeId,
                getString(ServiceStyle.chipName(type)),
                LiveText.destination(requireContext(), live, arrival.bus.directionId)));
        card.detail.setText(getString(R.string.meta_two, arrival.bus.label(),
                arrival.eta.stopsAway == 0 ? getString(R.string.at_stop)
                        : getResources().getQuantityString(R.plurals.stops_away,
                        arrival.eta.stopsAway, arrival.eta.stopsAway)));
        card.getRoot().setOnClickListener(v -> RouteDetailFragment.open(v, arrival.bus.routeId,
                arrival.bus.serviceType, arrival.bus.directionId.endsWith("_A")));
    }

    /** One chip per route service, with the service written out as well as coloured. */
    private void showRoutes(List<RouteRow> routes) {
        binding.routes.removeAllViews();
        for (RouteRow route : routes) {
            binding.routes.addView(routeChip(requireContext(), route));
        }
    }

    /** A tappable "R1 Red" chip that opens the route. Also used by the map's stop sheet. */
    static Chip routeChip(Context context, RouteRow route) {
        ServiceType type = ServiceType.valueOf(route.serviceType);
        Chip chip = new Chip(context);
        chip.setText(context.getString(R.string.route_chip, route.routeCode,
                context.getString(ServiceStyle.chipName(type))));
        chip.setTypeface(ResourcesCompat.getFont(context, R.font.ui_bold));
        chip.setTextColor(ContextCompat.getColor(context, R.color.on_service));
        chip.setChipBackgroundColor(ColorStateList.valueOf(
                ContextCompat.getColor(context, ServiceStyle.color(type))));
        chip.setChipStrokeWidth(0);
        chip.setChipMinHeight(context.getResources().getDimension(R.dimen.chip_height));
        chip.setOnClickListener(v -> RouteDetailFragment.open(v, route));
        return chip;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
