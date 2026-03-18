package com.kubanpay.accesspay;

import android.content.Context;
import android.content.SharedPreferences;

public class TokenManager {
    private static final String PREF_NAME = "app_prefs";
    private static final String KEY_TOKEN = "auth_token";
    private static final String HASH_VALUE = "hash_value";
    private final SharedPreferences sharedPreferences;

    public TokenManager(Context context) {
        sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveToken(String token) {
        sharedPreferences.edit().putString(KEY_TOKEN, token).apply();
    }

    public void saveHash(String hash) {
        sharedPreferences.edit().putString(HASH_VALUE, hash).apply();
    }


    public String getToken() {
        return sharedPreferences.getString(KEY_TOKEN, null);
    }

    public String getHash() {
        return sharedPreferences.getString(HASH_VALUE, null);
    }

    public void clearToken() {
        sharedPreferences.edit().remove(KEY_TOKEN).apply();
    }

    public void clearHash() {
        sharedPreferences.edit().remove(HASH_VALUE).apply();
    }

}
