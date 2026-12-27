package com.example.mdaproject.presentation.passenger;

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
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.databinding.FragmentStopDetailBinding;
import com.example.mdaproject.domain.ServiceType;
import com.google.android.material.chip.Chip;

import java.util.List;

/** One stop (docs/design/Stop.dc.html). Arrival times come with the simulator. */
public class StopDetailFragment extends Fragment {

    static final String ARG_STOP_ID = "stopId";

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
            binding.name.setText(stop.nameEn);
            binding.nameUr.setText(stop.nameUr);
            Bookmarks.show(binding.save, stop.saved, stop.nameEn,
                    R.color.ravaan_text_primary, R.color.ravaan_text_primary);
        });
        viewModel.getRoutes().observe(getViewLifecycleOwner(), this::showRoutes);
    }

    /** One chip per route service, with the service written out as well as coloured. */
    private void showRoutes(List<RouteRow> routes) {
        binding.routes.removeAllViews();
        for (RouteRow route : routes) {
            ServiceType type = ServiceType.valueOf(route.serviceType);
            Chip chip = new Chip(requireContext());
            chip.setText(getString(R.string.route_chip, route.routeCode,
                    getString(ServiceStyle.chipName(type))));
            chip.setTypeface(ResourcesCompat.getFont(requireContext(), R.font.inter_bold));
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.on_service));
            chip.setChipBackgroundColor(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), ServiceStyle.color(type))));
            chip.setChipStrokeWidth(0);
            chip.setOnClickListener(v -> RouteDetailFragment.open(v, route));
            binding.routes.addView(chip);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
