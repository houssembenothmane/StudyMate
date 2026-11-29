package com.example.studymate2.Data;

import android.content.Context;
import android.content.SharedPreferences;

/** Stores only the short-lived access token; passwords are never persisted. */
public class SessionManager {
    private static final String PREFS_NAME = "studymate_session";
    private static final String KEY_ACCESS_TOKEN = "access_token";
    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getToken() {
        return preferences.getString(KEY_ACCESS_TOKEN, null);
    }

    public void saveToken(String token) {
        preferences.edit().putString(KEY_ACCESS_TOKEN, token).apply();
    }

    public void clear() {
        preferences.edit().clear().apply();
    }
}
