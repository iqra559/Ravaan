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
import com.example.mdaproject.domain.ServiceType;

import java.util.List;
import java.util.StringJoiner;

/** Home tab (docs/design/Main.dc.html). Live arrivals and nearby stops come in later phases. */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private RoutesViewModel viewModel;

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
