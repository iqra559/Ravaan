package com.example.mdaproject.presentation.passenger;

import android.content.Context;

import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import com.example.mdaproject.R;
import com.example.mdaproject.platform.LanguagePreference;
import com.example.mdaproject.RavaanApp;
import com.example.mdaproject.data.repository.LiveSnapshot;
import com.example.mdaproject.data.repository.LiveTracking;
import com.example.mdaproject.domain.tracking.Eta;
import com.example.mdaproject.domain.tracking.LiveState;

/** The words for live states and arrival times, the same on every screen. */
final class LiveText {

    private LiveText() {
    }

    /** Observe this with the view lifecycle, so it only works while the screen is visible. */
    static LiveTracking tracking(Fragment fragment) {
        return ((RavaanApp) fragment.requireActivity().getApplication())
                .getContainer().getLiveTracking();
    }

    static String stopName(Context context, LiveSnapshot live, String stopId) {
        return live.stopName(stopId, LanguagePreference.isUrdu(context));
    }

    static String destination(Context context, LiveSnapshot live, String directionId) {
        return live.destination(directionId, LanguagePreference.isUrdu(context));
    }

    @StringRes
    static int title(LiveState state) {
        switch (state) {
            case NOT_CONFIGURED:
                return R.string.live_not_configured;
            case LOADING:
                return R.string.live_loading;
            case OFFLINE:
                return R.string.live_offline;
            case DATA_MISMATCH:
                return R.string.live_mismatch;
            case PAUSED:
                return R.string.live_paused;
            case STALE:
                return R.string.live_stale;
            case RUNNING:
                return R.string.live_running;
            default:
                return R.string.simulator_not_running;
        }
    }

    /** The state, with how old the information is when it is stale. */
    static String describe(Context context, LiveSnapshot live) {
        if (live.state == LiveState.STALE) {
            return context.getString(R.string.live_stale_age, age(context, live.ageSeconds));
        }
        return context.getString(title(live.state));
    }

    static String age(Context context, long seconds) {
        return seconds < 60 ? context.getString(R.string.age_seconds, seconds)
                : context.getString(R.string.age_minutes, seconds / 60);
    }

    static String eta(Context context, Eta eta) {
        return eta.minutes() == 0 ? context.getString(R.string.arriving)
                : context.getString(R.string.eta_minutes, eta.minutes());
    }
}
