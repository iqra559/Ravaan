package com.example.mdaproject.presentation.admin;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavOptions;
import androidx.navigation.Navigation;

import com.example.mdaproject.R;
import com.example.mdaproject.data.remote.FirebaseSupport;
import com.example.mdaproject.data.remote.FleetPublisher;
import com.example.mdaproject.databinding.FragmentAdminLoginBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

/**
 * Administrator sign-in. There is no registration. The password goes straight to Firebase and is
 * never stored by the app; Firebase keeps its own sign-in token.
 */
public class AdminLoginFragment extends Fragment {

    private FragmentAdminLoginBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminLoginBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
        if (!FirebaseSupport.isConfigured(requireContext())) {
            binding.signIn.setEnabled(false);
            showMessage(R.string.firebase_missing);
            return;
        }
        binding.signIn.setOnClickListener(v -> signIn());
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            checkAdmin();
        }
    }

    private void signIn() {
        String email = String.valueOf(binding.email.getText()).trim();
        String password = String.valueOf(binding.password.getText());
        if (email.isEmpty() || password.isEmpty()) {
            showMessage(R.string.login_empty);
            return;
        }
        setBusy(true);
        FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (binding == null) {
                        return;
                    }
                    if (task.isSuccessful()) {
                        binding.password.setText(null);
                        checkAdmin();
                    } else {
                        setBusy(false);
                        // Deliberately vague: do not say which of the two was wrong.
                        showMessage(R.string.login_failed);
                    }
                });
    }

    /** The database rules let only the administrator read this path. */
    private void checkAdmin() {
        setBusy(true);
        FirebaseDatabase.getInstance().getReference(FleetPublisher.ROOT).child("adminCheck")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (binding != null) {
                            openSimulator();
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        FirebaseAuth.getInstance().signOut();
                        if (binding != null) {
                            setBusy(false);
                            showMessage(R.string.not_admin);
                        }
                    }
                });
    }

    private void openSimulator() {
        Navigation.findNavController(binding.getRoot()).navigate(R.id.adminSimulatorFragment, null,
                new NavOptions.Builder().setPopUpTo(R.id.adminLoginFragment, true).build());
    }

    private void setBusy(boolean busy) {
        binding.signIn.setEnabled(!busy);
        binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (busy) {
            binding.message.setVisibility(View.GONE);
        }
    }

    private void showMessage(@StringRes int text) {
        binding.message.setText(text);
        binding.message.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
