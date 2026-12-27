package com.example.mdaproject;

import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import androidx.activity.EdgeToEdge;
import androidx.annotation.IdRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.example.mdaproject.databinding.ActivityMainBinding;
import com.example.mdaproject.platform.FleetSimulator;

/** Single activity that hosts the five passenger tabs and the floating bottom navigation. */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private NavController navController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Keep content and the floating nav clear of the status bar and system navigation bar.
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        NavHostFragment navHost = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host);
        navController = navHost.getNavController();
        NavigationUI.setupWithNavController(binding.bottomNav, navController);
        // Keep the screen awake while this phone is running the simulator.
        ((RavaanApp) getApplication()).getContainer().getSimulator().getStatus()
                .observe(this, status -> {
                    if (status.state == FleetSimulator.State.RUNNING) {
                        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    } else {
                        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    }
                });
        // The bottom bar shows only on the five tabs; other screens have a back button.
        navController.addOnDestinationChangedListener((controller, destination, args) ->
                binding.bottomNav.setVisibility(
                        binding.bottomNav.getMenu().findItem(destination.getId()) != null
                                ? View.VISIBLE : View.GONE));
    }

    /** Switches to a tab and shows its first screen. */
    public void openTab(@IdRes int tabId) {
        binding.bottomNav.setSelectedItemId(tabId);
        navController.popBackStack(tabId, false);
    }
}
