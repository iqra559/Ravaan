package com.example.mdaproject.presentation.passenger;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.mdaproject.R;
import com.example.mdaproject.RavaanApp;
import com.example.mdaproject.data.repository.LiveSnapshot;
import com.example.mdaproject.databinding.FragmentWatchedBinding;
import com.example.mdaproject.databinding.ItemWatchedBusBinding;
import com.example.mdaproject.domain.ServiceType;
import com.example.mdaproject.domain.tracking.Eta;
import com.example.mdaproject.platform.BusWatcher;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The buses the passenger is watching, opened by the bell on Home. */
public class WatchedFragment extends Fragment {

    private FragmentWatchedBinding binding;
    private BusWatcher watcher;
    /** The rows on screen, so only their words change each second. */
    private final Map<BusWatcher.Watch, ItemWatchedBusBinding> rows = new LinkedHashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentWatchedBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        watcher = ((RavaanApp) requireActivity().getApplication()).getContainer().getBusWatcher();
        binding.back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
        watcher.getWatches().observe(getViewLifecycleOwner(), this::showRows);
        LiveText.tracking(this).observe(getViewLifecycleOwner(), live -> showLive());
    }

    private void showRows(List<BusWatcher.Watch> watches) {
        binding.list.removeAllViews();
        rows.clear();
        for (BusWatcher.Watch watch : watches) {
            ItemWatchedBusBinding row =
                    ItemWatchedBusBinding.inflate(getLayoutInflater(), binding.list, true);
            ServiceType type = ServiceType.valueOf(watch.serviceType);
            row.title.setText(getString(R.string.meta_two, watch.label,
                    getString(ServiceStyle.chipName(type))));
            row.eta.setTextColor(
                    ContextCompat.getColor(requireContext(), ServiceStyle.textColor(type)));
            row.stop.setOnClickListener(v -> watcher.stop(watch.busId));
            rows.put(watch, row);
        }
        binding.empty.setVisibility(watches.isEmpty() ? View.VISIBLE : View.GONE);
        showLive();
    }

    private void showLive() {
        LiveSnapshot live = LiveText.tracking(this).getValue();
        if (binding == null || live == null) {
            return;
        }
        for (Map.Entry<BusWatcher.Watch, ItemWatchedBusBinding> row : rows.entrySet()) {
            BusWatcher.Watch watch = row.getKey();
            String stop = LiveText.stopName(requireContext(), live, watch.stopId);
            Eta eta = live.isRunning() ? BusWatcher.etaFor(watch, live) : null;
            row.getValue().eta.setText(
                    eta == null ? "—" : LiveText.eta(requireContext(), eta));
            String state = eta == null ? LiveText.describe(requireContext(), live)
                    : eta.stopsAway == 0 ? getString(R.string.at_stop)
                    : getResources().getQuantityString(
                            R.plurals.stops_away, eta.stopsAway, eta.stopsAway);
            row.getValue().detail.setText(getString(R.string.meta_two,
                    getString(R.string.watched_stop, stop), state));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        rows.clear();
        binding = null;
    }
}
