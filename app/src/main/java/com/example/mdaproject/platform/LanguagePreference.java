package com.example.mdaproject.platform;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.ConfigurationCompat;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

/** The chosen language (System, English or Urdu), kept in preferences. */
public final class LanguagePreference {

    /** Order of the choices in the dialog. */
    public static final int SYSTEM = 0;
    public static final int ENGLISH = 1;
    public static final int URDU = 2;

    /** Pakistan's Urdu, so numbers stay 1 2 3. */
    private static final String URDU_TAG = "ur-PK";
    private static final String FILE = "settings";
    private static final String KEY = "language";

    private LanguagePreference() {
    }

    public static int get(Context context) {
        return prefs(context).getInt(KEY, SYSTEM);
    }

    public static void set(Context context, int choice) {
        prefs(context).edit().putInt(KEY, choice).apply();
        apply(context);
    }

    /** Applies the saved choice; open screens are redrawn (and mirrored for Urdu) if it changed. */
    public static void apply(Context context) {
        int choice = get(context);
        AppCompatDelegate.setApplicationLocales(choice == SYSTEM
                ? LocaleListCompat.getEmptyLocaleList()
                : LocaleListCompat.forLanguageTags(choice == URDU ? URDU_TAG : "en"));
    }

    /** True if this screen is showing Urdu. */
    public static boolean isUrdu(Context context) {
        Locale locale = ConfigurationCompat
                .getLocales(context.getResources().getConfiguration()).get(0);
        return locale != null && locale.getLanguage().equals("ur");
    }

    /** A stop name in the language of the screen; English if there is no Urdu name. */
    public static String name(Context context, String english, String urdu) {
        return isUrdu(context) && urdu != null && !urdu.isEmpty() ? urdu : english;
    }

    /**
     * For text made outside a screen (map labels, notifications). Before Android 13 only screens
     * follow the chosen language, not the application context.
     */
    public static Context localized(Context context) {
        int choice = get(context);
        if (choice == SYSTEM) {
            return context;
        }
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag(choice == URDU ? URDU_TAG : "en"));
        return context.createConfigurationContext(config);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
