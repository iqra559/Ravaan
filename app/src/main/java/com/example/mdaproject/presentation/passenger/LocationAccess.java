package com.example.mdaproject.presentation.passenger;

import android.Manifest;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

/**
 * Asks for the location permission, only after the passenger taps a button. Create it as a field of
 * the fragment, because the permission request must be registered before the fragment starts.
 */
class LocationAccess {

    private final Fragment fragment;
    private final ActivityResultLauncher<String[]> launcher;

    LocationAccess(Fragment fragment) {
        this.fragment = fragment;
        launcher = fragment.registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                    // Approximate access alone is enough.
                    if (result.containsValue(true)) {
                        model().refresh();
                    } else {
                        model().denied();
                    }
                });
    }

    void request() {
        if (LocationViewModel.hasPermission(fragment.requireContext())) {
            model().refresh();
        } else {
            launcher.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    private LocationViewModel model() {
        return new ViewModelProvider(fragment.requireActivity()).get(LocationViewModel.class);
    }
}
