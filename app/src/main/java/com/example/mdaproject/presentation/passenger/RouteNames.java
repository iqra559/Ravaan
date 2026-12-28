package com.example.mdaproject.presentation.passenger;

import android.content.Context;

import com.example.mdaproject.R;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.platform.LanguagePreference;
import com.example.mdaproject.databinding.ViewRouteEndsBinding;

/** Fills the "From [arrow] To" line (view_route_ends.xml). */
final class RouteNames {

    private RouteNames() {
    }

    static void show(ViewRouteEndsBinding ends, RouteRow route) {
        Context context = ends.getRoot().getContext();
        String from = LanguagePreference.name(context, route.fromName, route.fromNameUr);
        String to = LanguagePreference.name(context, route.toName, route.toNameUr);
        ends.from.setText(from);
        ends.to.setText(to);
        // Screen readers cannot read the icon, so describe the whole line.
        ends.getRoot().setContentDescription(
                ends.getRoot().getContext().getString(R.string.route_name_spoken, from, to));
    }
}
