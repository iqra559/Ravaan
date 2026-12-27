package com.example.mdaproject.presentation.admin;

import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mdaproject.R;
import com.example.mdaproject.databinding.FragmentAdminSimulatorBinding;
import com.example.mdaproject.databinding.ItemServiceStatusBinding;
import com.example.mdaproject.domain.ServiceType;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;

/** Start, pause, resume and stop the simulated fleet. Leaving this screen pauses it. */
public class AdminSimulatorFragment extends Fragment {

    private FragmentAdminSimulatorBinding binding;
    private SimulatorViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminSimulatorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(SimulatorViewModel.class);
        binding.back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
        binding.start.setOnClickListener(v -> viewModel.start());
        binding.pause.setOnClickListener(v -> viewModel.pause());
        binding.resume.setOnClickListener(v -> viewModel.resume());
        binding.stop.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.stop_title)
                .setMessage(R.string.stop_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.sim_stop, (dialog, which) -> viewModel.stop(null))
                .show());
        binding.signOut.setOnClickListener(v -> signOut());
        viewModel.getStatus().observe(getViewLifecycleOwner(), this::show);
    }

    /** Stops the fleet first, while we are still allowed to write. */
    private void signOut() {
        binding.signOut.setEnabled(false);
        FragmentActivity activity = requireActivity();
        NavController navigation = NavHostFragment.findNavController(this);
        viewModel.stop(() -> activity.runOnUiThread(() -> {
            FirebaseAuth.getInstance().signOut();
            if (binding != null) {
                navigation.popBackStack();
            }
        }));
    }

    @Override
    public void onStart() {
        super.onStart();
        requireActivity().getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        viewModel.screenShown();
    }

    @Override
    public void onStop() {
        requireActivity().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        viewModel.screenHidden();
        super.onStop();
    }

    private void show(SimulatorViewModel.Status status) {
        SimulatorViewModel.State state = status.state;
        binding.state.setText(stateText(state));
        binding.connection.setText(status.connected ? R.string.connected : R.string.not_connected);
        binding.lastPublish.setText(status.lastPublishAt == 0
                ? getString(R.string.never_published)
                : getString(R.string.last_publish, DateFormat.format(
                        DateFormat.is24HourFormat(requireContext()) ? "HH:mm:ss" : "h:mm:ss a",
                        status.lastPublishAt)));

        String problem = problemText(status);
        binding.problem.setText(problem);
        binding.problem.setVisibility(problem == null ? View.GONE : View.VISIBLE);

        binding.start.setEnabled(status.connected && state == SimulatorViewModel.State.STOPPED);
        binding.pause.setEnabled(state == SimulatorViewModel.State.RUNNING);
        binding.resume.setEnabled(status.connected && state == SimulatorViewModel.State.PAUSED);
        // Also usable when stopped, to clear buses left over from an app that was closed.
        binding.stop.setEnabled(status.connected);

        showServices(status);
    }

    private void showServices(SimulatorViewModel.Status status) {
        // The rows are created once and then only their text changes.
        if (binding.services.getChildCount() != status.services.size()) {
            binding.services.removeAllViews();
            for (int i = 0; i < status.services.size(); i++) {
                ItemServiceStatusBinding.inflate(getLayoutInflater(), binding.services, true);
            }
        }
        int total = 0;
        for (int i = 0; i < status.services.size(); i++) {
            SimulatorViewModel.Service service = status.services.get(i);
            total += service.buses;
            ItemServiceStatusBinding row =
                    ItemServiceStatusBinding.bind(binding.services.getChildAt(i));
            row.name.setText(getString(R.string.route_chip, service.routeId,
                    getString(serviceName(ServiceType.valueOf(service.serviceType)))));
            if (status.state == SimulatorViewModel.State.RUNNING) {
                row.detail.setText(getString(
                        R.string.service_running, service.moving, service.waiting));
            } else {
                row.detail.setText(getString(status.state == SimulatorViewModel.State.PAUSED
                        ? R.string.service_paused : R.string.service_idle, service.buses));
            }
        }
        binding.fleetSize.setText(getString(R.string.fleet_size, total));
    }

    private static int serviceName(ServiceType type) {
        return type == ServiceType.PINK ? R.string.chip_pink
                : type == ServiceType.EV ? R.string.chip_ev : R.string.service_red;
    }

    private static int stateText(SimulatorViewModel.State state) {
        switch (state) {
            case STARTING:
                return R.string.state_starting;
            case RUNNING:
                return R.string.state_running;
            case PAUSED:
                return R.string.state_paused;
            default:
                return R.string.state_stopped;
        }
    }

    @Nullable
    private String problemText(SimulatorViewModel.Status status) {
        switch (status.problem) {
            case NO_DATA:
                return getString(R.string.problem_no_data);
            case NETWORK:
                return getString(R.string.problem_network);
            case SCHEDULER_GAP:
                return getString(R.string.problem_gap);
            case WRITE_FAILED:
                return getString(R.string.problem_write, status.errorDetail == null
                        ? "" : status.errorDetail);
            default:
                return null;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
