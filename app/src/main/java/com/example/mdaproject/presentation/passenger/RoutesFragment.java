package com.example.mdaproject.presentation.passenger;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mdaproject.R;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.databinding.FragmentRoutesBinding;
import com.example.mdaproject.domain.ServiceType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Routes tab (docs/design/Routes.dc.html): grouped list, service filter and bookmarks. */
public class RoutesFragment extends Fragment {

    private FragmentRoutesBinding binding;
    private RoutesViewModel viewModel;
    private RouteListAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRoutesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(RoutesViewModel.class);

        adapter = new RouteListAdapter(new RouteListAdapter.Listener() {
            @Override
            public void onOpen(View card, RouteRow row) {
                RouteDetailFragment.open(card, row);
            }

            @Override
            public void onToggleSaved(RouteRow row) {
                viewModel.toggleSaved(row);
            }
        });
        binding.list.setAdapter(adapter);
        // No change animation, so a card does not blink when its bookmark changes.
        binding.list.setItemAnimator(null);

        binding.search.setOnClickListener(v ->
                Toast.makeText(requireContext(), R.string.coming_soon, Toast.LENGTH_SHORT).show());
        binding.chipAll.setOnClickListener(v -> viewModel.setFilter(null));
        binding.chipRed.setOnClickListener(v -> viewModel.setFilter(ServiceType.RED));
        binding.chipPink.setOnClickListener(v -> viewModel.setFilter(ServiceType.PINK));
        binding.chipEv.setOnClickListener(v -> viewModel.setFilter(ServiceType.EV));

        viewModel.getRows().observe(getViewLifecycleOwner(), rows -> show());
        viewModel.getFilter().observe(getViewLifecycleOwner(), type -> show());
    }

    private void show() {
        List<RouteRow> rows = viewModel.getRows().getValue();
        if (rows == null) {
            return;
        }
        ServiceType filter = viewModel.getFilter().getValue();

        Set<String> routes = new HashSet<>();
        List<RouteRow> visible = new ArrayList<>();
        for (RouteRow row : rows) {
            routes.add(row.routeId);
            if (filter == null || row.serviceType.equals(filter.name())) {
                visible.add(row);
            }
        }
        binding.summary.setText(getString(R.string.routes_summary, routes.size(), rows.size()));

        chip(binding.chipAll, getString(R.string.filter_all, rows.size()), filter == null);
        chip(binding.chipRed, getString(R.string.filter_red, count(rows, ServiceType.RED)),
                filter == ServiceType.RED);
        chip(binding.chipPink, getString(R.string.filter_pink, count(rows, ServiceType.PINK)),
                filter == ServiceType.PINK);
        chip(binding.chipEv, getString(R.string.filter_ev, count(rows, ServiceType.EV)),
                filter == ServiceType.EV);

        adapter.submit(visible);
    }

    private static int count(List<RouteRow> rows, ServiceType type) {
        int count = 0;
        for (RouteRow row : rows) {
            if (row.serviceType.equals(type.name())) {
                count++;
            }
        }
        return count;
    }

    private static void chip(TextView chip, String text, boolean selected) {
        chip.setText(text);
        chip.setSelected(selected);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
