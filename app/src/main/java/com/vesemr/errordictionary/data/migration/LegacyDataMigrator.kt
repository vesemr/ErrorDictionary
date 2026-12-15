package com.vesemr.errordictionary.data.migration

import android.content.Context
import com.vesemr.errordictionary.data.local.ErrorDao

class LegacyDataMigrator(context: Context) {

    private val appContext = context.applicationContext

    suspend fun migrateIfNeeded(errorDao: ErrorDao) {
        val prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_MIGRATED_TO_ROOM, false)) {
            return
        }

        // Hatalar veritabanına yazılmadan göç tamamlandı olarak işaretlenmez
        if (errorDao.getErrorCount() == 0) {
            return
        }

        val rawSet = prefs.getStringSet(KEY_FAVORITES, emptySet())
        val legacyFavorites = if (rawSet != null) HashSet(rawSet) else emptySet()

        if (legacyFavorites.isNotEmpty()) {
            errorDao.markFavoritesByCodes(legacyFavorites.toList())
        }

        prefs.edit().putBoolean(KEY_MIGRATED_TO_ROOM, true).apply()
    }

    companion object {
        const val PREF_NAME = "ErrorDictionaryPrefs"
        const val KEY_FAVORITES = "favorite_error_codes"
        private const val KEY_MIGRATED_TO_ROOM = "migrated_favorites_to_room_v1"
    }
}
