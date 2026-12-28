package com.example.mdaproject.presentation.passenger;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.mdaproject.R;
import com.example.mdaproject.platform.LanguagePreference;
import com.example.mdaproject.data.remote.FirebaseSupport;
import com.example.mdaproject.databinding.FragmentMoreBinding;
import com.example.mdaproject.platform.ThemePreference;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;

/** More tab: theme, language, About and, for the signed-in admin, the Simulator. */
public class MoreFragment extends Fragment {

    private FragmentMoreBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMoreBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Only the administrator stays signed in (there are no passenger accounts, and the login
        // screen signs out anyone else). The database rules still check every write.
        boolean admin = FirebaseSupport.isConfigured(requireContext())
                && FirebaseAuth.getInstance().getCurrentUser() != null;
        binding.simulator.setVisibility(admin ? View.VISIBLE : View.GONE);
        binding.simulator.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.adminSimulatorFragment));

        String[] themes = getResources().getStringArray(R.array.theme_choices);
        binding.themeValue.setText(themes[ThemePreference.get(requireContext())]);
        String[] languages = {getString(R.string.language_system),
                getString(R.string.language_english), getString(R.string.language_urdu)};
        binding.languageValue.setText(languages[LanguagePreference.get(requireContext())]);

        binding.theme.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.theme_title)
                .setSingleChoiceItems(themes, ThemePreference.get(requireContext()),
                        (dialog, choice) -> {
                            dialog.dismiss();
                            binding.themeValue.setText(themes[choice]);
                            ThemePreference.set(requireContext(), choice);
                        })
                .show());
        binding.language.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.language_title)
                .setSingleChoiceItems(languages, LanguagePreference.get(requireContext()),
                        (dialog, choice) -> {
                            dialog.dismiss();
                            binding.languageValue.setText(languages[choice]);
                            // The screen redraws itself, mirrored for Urdu.
                            LanguagePreference.set(requireContext(), choice);
                        })
                .show());
        binding.about.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.aboutFragment));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
