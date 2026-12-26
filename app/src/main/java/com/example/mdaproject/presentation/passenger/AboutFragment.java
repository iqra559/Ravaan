package com.example.mdaproject.presentation.passenger;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.mdaproject.R;
import com.example.mdaproject.databinding.FragmentAboutBinding;

/** App name, version and the simulation disclaimer. Hides the future admin entry. */
public class AboutFragment extends Fragment {

    private static final int ADMIN_TAPS = 5;
    /** A pause longer than this starts the count again. */
    private static final long TAP_GAP_MS = 1000;

    private FragmentAboutBinding binding;
    private int taps;
    private long lastTap;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAboutBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
        binding.version.setText(getString(R.string.version, versionName()));
        binding.version.setOnClickListener(v -> countTap());
    }

    private void countTap() {
        long now = SystemClock.elapsedRealtime();
        taps = now - lastTap <= TAP_GAP_MS ? taps + 1 : 1;
        lastTap = now;
        if (taps == ADMIN_TAPS) {
            taps = 0;
            // Phase 5 opens the administrator login here.
            Toast.makeText(requireContext(), R.string.admin_later, Toast.LENGTH_SHORT).show();
        }
    }

    private String versionName() {
        try {
            return requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException("The app cannot find itself", e);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
