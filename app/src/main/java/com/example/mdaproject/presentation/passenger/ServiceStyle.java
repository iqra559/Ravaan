package com.example.mdaproject.presentation.passenger;

import androidx.annotation.ColorRes;
import androidx.annotation.StringRes;

import com.example.mdaproject.R;
import com.example.mdaproject.domain.ServiceType;

/** Colour and labels of each service. Colour is always shown together with text. */
final class ServiceStyle {

    private ServiceStyle() {
    }

    @ColorRes
    static int color(ServiceType type) {
        switch (type) {
            case PINK:
                return R.color.service_pink;
            case EV:
                return R.color.service_ev;
            default:
                return R.color.service_red;
        }
    }

    /** For text on the page background (the plain colour is for filled shapes). */
    @ColorRes
    static int textColor(ServiceType type) {
        switch (type) {
            case PINK:
                return R.color.service_pink_text;
            case EV:
                return R.color.service_ev_text;
            default:
                return R.color.service_red_text;
        }
    }

    @StringRes
    static int shortName(ServiceType type) {
        switch (type) {
            case PINK:
                return R.string.service_pink;
            case EV:
                return R.string.service_ev;
            default:
                return R.string.service_red;
        }
    }

    /** The shortest name, for small route chips. */
    @StringRes
    static int chipName(ServiceType type) {
        switch (type) {
            case PINK:
                return R.string.chip_pink;
            case EV:
                return R.string.chip_ev;
            default:
                return R.string.service_red;
        }
    }

    @StringRes
    static int groupTitle(ServiceType type) {
        switch (type) {
            case PINK:
                return R.string.group_pink;
            case EV:
                return R.string.group_ev;
            default:
                return R.string.group_red;
        }
    }
}
