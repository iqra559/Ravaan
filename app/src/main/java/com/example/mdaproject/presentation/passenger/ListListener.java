package com.example.mdaproject.presentation.passenger;

import android.view.View;

import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.local.entity.StopRow;

/** What tapping a card or its bookmark does; the same on Routes, Search and Saved. */
class ListListener implements RouteListAdapter.Listener {

    private final RoutesViewModel viewModel;

    ListListener(RoutesViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @Override
    public void onOpen(View view, RouteRow row) {
        RouteDetailFragment.open(view, row);
    }

    @Override
    public void onToggleSaved(RouteRow row) {
        viewModel.toggleSaved(row);
    }

    @Override
    public void onOpen(View view, StopRow row) {
        StopDetailFragment.open(view, row.stopId);
    }

    @Override
    public void onToggleSaved(StopRow row) {
        viewModel.toggleSaved(row);
    }
}
