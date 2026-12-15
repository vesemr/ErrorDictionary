package com.vesemr.errordictionary

import android.content.Context
import com.vesemr.errordictionary.data.migration.LegacyDataMigrator
import com.vesemr.errordictionary.data.repository.ErrorRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object FavoritesHelper {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @JvmStatic
    fun getFavorites(context: Context): MutableSet<String> {
        val prefs = context.getSharedPreferences(
            LegacyDataMigrator.PREF_NAME,
            Context.MODE_PRIVATE
        )
        val raw = prefs.getStringSet(LegacyDataMigrator.KEY_FAVORITES, emptySet())
        return if (raw != null) HashSet(raw) else HashSet()
    }

    @JvmStatic
    fun isFavorite(context: Context, code: String): Boolean {
        return getFavorites(context).contains(code)
    }

    @JvmStatic
    fun toggleFavorite(context: Context, code: String): Boolean {
        val favorites = getFavorites(context)
        val added: Boolean
        if (favorites.contains(code)) {
            favorites.remove(code)
            added = false
        } else {
            favorites.add(code)
            added = true
        }
        val prefs = context.getSharedPreferences(
            LegacyDataMigrator.PREF_NAME,
            Context.MODE_PRIVATE
        )
        prefs.edit().putStringSet(LegacyDataMigrator.KEY_FAVORITES, favorites).apply()

        val appContext = context.applicationContext
        ioScope.launch {
            ErrorRepository.getInstance(appContext).setFavoriteStatus(code, added)
        }
        return added
    }
}
