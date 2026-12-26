package com.example.mdaproject.presentation.passenger;

import com.example.mdaproject.R;
import com.example.mdaproject.databinding.ViewRouteEndsBinding;

/** Fills the "From [arrow] To" line (view_route_ends.xml). */
final class RouteNames {

    private RouteNames() {
    }

    static void show(ViewRouteEndsBinding ends, String from, String to) {
        ends.from.setText(from);
        ends.to.setText(to);
        // Screen readers cannot read the icon, so describe the whole line.
        ends.getRoot().setContentDescription(
                ends.getRoot().getContext().getString(R.string.route_name_spoken, from, to));
    }
}
