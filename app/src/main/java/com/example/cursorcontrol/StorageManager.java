package com.example.cursorcontrol;

import android.content.Context;
import android.content.SharedPreferences;

public class StorageManager {

    private static final String PREFS = "cursor_control_prefs";
    private static final String KEY_ENABLED = "cursor_enabled";
    private static final String KEY_CURSOR_URI = "cursor_image_uri";
    private static final String KEY_SPEED = "cursor_speed";       // percentage, e.g. 50-500
    private static final String KEY_SIZE = "cursor_size_dp";      // 16-120

    private final SharedPreferences prefs;

    public StorageManager(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isEnabled() {
        return prefs.getBoolean(KEY_ENABLED, false);
    }

    public void setEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public String getCursorImageUri() {
        return prefs.getString(KEY_CURSOR_URI, null);
    }

    public void setCursorImageUri(String uri) {
        prefs.edit().putString(KEY_CURSOR_URI, uri).apply();
    }

    public void clearCursorImageUri() {
        prefs.edit().remove(KEY_CURSOR_URI).apply();
    }

    public int getSpeedPercent() {
        return prefs.getInt(KEY_SPEED, 200);
    }

    public void setSpeedPercent(int percent) {
        prefs.edit().putInt(KEY_SPEED, percent).apply();
    }

    public int getSizeDp() {
        return prefs.getInt(KEY_SIZE, 48);
    }

    public void setSizeDp(int sizeDp) {
        prefs.edit().putInt(KEY_SIZE, sizeDp).apply();
    }
}
