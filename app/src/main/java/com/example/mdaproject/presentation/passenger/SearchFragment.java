package com.example.mdaproject.presentation.passenger;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.mdaproject.R;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.local.entity.StopRow;
import com.example.mdaproject.databinding.FragmentSearchBinding;
import com.example.mdaproject.domain.SearchMatcher;

import java.util.ArrayList;
import java.util.List;

/** Finds routes and stops by number, English name or Urdu name, as you type. */
public class SearchFragment extends Fragment {

    private FragmentSearchBinding binding;
    private RoutesViewModel viewModel;
    private RouteListAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSearchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(RoutesViewModel.class);
        adapter = new RouteListAdapter(new ListListener(viewModel));
        binding.results.setAdapter(adapter);
        binding.results.setItemAnimator(null);
        binding.back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        binding.query.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                show();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        viewModel.getRows().observe(getViewLifecycleOwner(), rows -> show());
        viewModel.getStops().observe(getViewLifecycleOwner(), stops -> show());

        binding.query.requestFocus();
        keyboard().show(WindowInsetsCompat.Type.ime());
    }

    /** Filtering about 60 names is instant, so it can run on the main thread. */
    private void show() {
        List<RouteRow> routes = viewModel.getRows().getValue();
        List<StopRow> stops = viewModel.getStops().getValue();
        if (binding == null || routes == null || stops == null) {
            return;
        }
        String query = binding.query.getText().toString();

        List<Object> items = new ArrayList<>();
        for (RouteRow r : routes) {
            if (SearchMatcher.matches(query, r.routeCode, r.fromName, r.toName,
                    r.fromNameUr, r.toNameUr)) {
                items.add(r);
            }
        }
        if (!items.isEmpty()) {
            items.add(0, getString(R.string.search_routes_heading));
        }
        boolean stopHeading = false;
        for (StopRow s : stops) {
            if (SearchMatcher.matches(query, s.nameEn, s.nameUr)) {
                if (!stopHeading) {
                    items.add(getString(R.string.search_stops_heading));
                    stopHeading = true;
                }
                items.add(s);
            }
        }
        adapter.submitMixed(items);

        binding.empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        boolean typed = !SearchMatcher.normalize(query).isEmpty();
        binding.emptyTitle.setText(typed ? R.string.search_none_title : R.string.search_title);
        binding.emptyHint.setText(typed
                ? getString(R.string.search_none, query.trim())
                : getString(R.string.search_start));
    }

    private androidx.core.view.WindowInsetsControllerCompat keyboard() {
        return WindowCompat.getInsetsController(requireActivity().getWindow(), binding.query);
    }

    @Override
    public void onDestroyView() {
        keyboard().hide(WindowInsetsCompat.Type.ime());
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
