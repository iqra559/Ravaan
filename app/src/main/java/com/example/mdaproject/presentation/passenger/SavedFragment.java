package com.example.mdaproject.presentation.passenger;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mdaproject.MainActivity;
import com.example.mdaproject.R;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.local.entity.StopRow;
import com.example.mdaproject.databinding.FragmentSavedBinding;

import java.util.ArrayList;
import java.util.List;

/** Saved tab: bookmarked routes and stops. */
public class SavedFragment extends Fragment {

    private FragmentSavedBinding binding;
    private RoutesViewModel viewModel;
    private RouteListAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSavedBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(RoutesViewModel.class);
        adapter = new RouteListAdapter(new ListListener(viewModel));
        binding.list.setAdapter(adapter);
        binding.list.setItemAnimator(null);
        binding.browse.setOnClickListener(v -> {
            viewModel.setFilter(null);
            ((MainActivity) requireActivity()).openTab(R.id.routesFragment);
        });

        viewModel.getRows().observe(getViewLifecycleOwner(), rows -> show());
        viewModel.getStops().observe(getViewLifecycleOwner(), stops -> show());
    }

    private void show() {
        List<RouteRow> routes = viewModel.getRows().getValue();
        List<StopRow> stops = viewModel.getStops().getValue();
        if (routes == null || stops == null) {
            return;
        }
        List<Object> items = new ArrayList<>();
        for (RouteRow route : routes) {
            if (route.saved) {
                items.add(route);
            }
        }
        if (!items.isEmpty()) {
            items.add(0, getString(R.string.search_routes_heading));
        }
        boolean stopHeading = false;
        for (StopRow stop : stops) {
            if (stop.saved) {
                if (!stopHeading) {
                    items.add(getString(R.string.search_stops_heading));
                    stopHeading = true;
                }
                items.add(stop);
            }
        }
        adapter.submitMixed(items);
        binding.empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        binding.list.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
