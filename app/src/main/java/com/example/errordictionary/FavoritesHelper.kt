package com.example.errordictionary;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

public class FavoritesHelper {

    private static final String PREF_NAME = "ErrorDictionaryPrefs";
    private static final String KEY_FAVORITES = "favorite_error_codes";

    public static Set<String> getFavorites(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return new HashSet<>(prefs.getStringSet(KEY_FAVORITES, new HashSet<>()));
    }

    public static boolean isFavorite(Context context, String code) {
        return getFavorites(context).contains(code);
    }

    public static boolean toggleFavorite(Context context, String code) {
        Set<String> favorites = getFavorites(context);
        boolean added;
        if (favorites.contains(code)) {
            favorites.remove(code);
            added = false;
        } else {
            favorites.add(code);
            added = true;
        }
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putStringSet(KEY_FAVORITES, favorites).apply();
        return added;
    }
}