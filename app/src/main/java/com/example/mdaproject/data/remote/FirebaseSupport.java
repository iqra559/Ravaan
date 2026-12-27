package com.example.mdaproject.data.remote;

import android.content.Context;

import com.google.firebase.FirebaseApp;

/** Whether this build has what it needs from google-services.json. */
public final class FirebaseSupport {

    private FirebaseSupport() {
    }

    public static boolean isConfigured(Context context) {
        return !FirebaseApp.getApps(context).isEmpty()
                && FirebaseApp.getInstance().getOptions().getDatabaseUrl() != null;
    }
}
