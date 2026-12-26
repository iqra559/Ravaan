package com.example.mdaproject.platform;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/** The chosen theme (System, Light or Dark), kept in preferences. */
public final class ThemePreference {

    /** Order of the choices in the dialog. */
    public static final int SYSTEM = 0;
    public static final int LIGHT = 1;
    public static final int DARK = 2;

    private static final String FILE = "settings";
    private static final String KEY = "theme";

    private ThemePreference() {
    }

    public static int get(Context context) {
        return prefs(context).getInt(KEY, SYSTEM);
    }

    public static void set(Context context, int choice) {
        prefs(context).edit().putInt(KEY, choice).apply();
        apply(context);
    }

    /** Applies the saved choice; open screens are redrawn if it changed. */
    public static void apply(Context context) {
        int choice = get(context);
        AppCompatDelegate.setDefaultNightMode(choice == LIGHT
                ? AppCompatDelegate.MODE_NIGHT_NO
                : choice == DARK ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
