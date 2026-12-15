package com.vesemr.errordictionary

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vesemr.errordictionary.data.local.AppDatabase
import com.vesemr.errordictionary.data.local.ErrorDao
import com.vesemr.errordictionary.data.local.ErrorEntity
import com.vesemr.errordictionary.data.local.SearchHistoryDao
import com.vesemr.errordictionary.data.local.SearchHistoryEntity
import com.vesemr.errordictionary.data.migration.LegacyDataMigrator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseAndMigrationTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var errorDao: ErrorDao
    private lateinit var searchHistoryDao: SearchHistoryDao

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        errorDao = db.errorDao()
        searchHistoryDao = db.searchHistoryDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun legacyFavoritesMigration_transfersSharedPreferencesFavoritesWithoutLoss() = runTest {
        val prefs = context.getSharedPreferences(LegacyDataMigrator.PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .clear()
            .putStringSet(LegacyDataMigrator.KEY_FAVORITES, setOf("NullPointerException"))
            .commit()

        errorDao.insertErrorsIgnoreConflict(
            listOf(
                ErrorEntity(
                    code = "NullPointerException",
                    category = "Runtime",
                    enDefinition = "Null reference access",
                    trRootCause = "Null nesne",
                    trSolution = "Null kontrolü ekle",
                    codeExample = ""
                ),
                ErrorEntity(
                    code = "HTTP 500",
                    category = "Web / HTTP",
                    enDefinition = "Internal Server Error",
                    trRootCause = "Sunucu hatası",
                    trSolution = "Logları incele",
                    codeExample = ""
                )
            )
        )

        val migrator = LegacyDataMigrator(context)
        migrator.migrateIfNeeded(errorDao)

        val migratedNullPtr = errorDao.getErrorByCode("NullPointerException")
        val nonFavHttp500 = errorDao.getErrorByCode("HTTP 500")

        assertTrue("Eski favori kaydı Room'a aktarılmalıydı", migratedNullPtr?.isFavorite == true)
        assertFalse("Favori olmayan kayıt false kalmalı", nonFavHttp500?.isFavorite == true)
    }

    @Test
    fun recentlyViewedAndSearchHistory_persistAndClearCorrectly() = runTest {
        errorDao.insertErrorsIgnoreConflict(
            listOf(
                ErrorEntity(
                    code = "SQLSyntaxErrorException",
                    category = "Database / SQL",
                    enDefinition = "SQL syntax error",
                    trRootCause = "Hatalı SQL sorgusu",
                    trSolution = "Sorgu sözdizimini düzeltin",
                    codeExample = ""
                )
            )
        )

        errorDao.updateLastViewed("SQLSyntaxErrorException", 1_700_000_000L)
        val recent = errorDao.observeRecentlyViewed(10).first()
        assertEquals(1, recent.size)
        assertEquals("SQLSyntaxErrorException", recent.first().code)

        errorDao.clearRecentHistory()
        assertTrue(errorDao.observeRecentlyViewed(10).first().isEmpty())

        searchHistoryDao.upsertSearch(SearchHistoryEntity("NullPointer", 1_700_000_100L))
        val searches = searchHistoryDao.observeRecentSearches(10).first()
        assertEquals(1, searches.size)
        assertEquals("NullPointer", searches.first().query)

        searchHistoryDao.clearAllSearches()
        assertTrue(searchHistoryDao.observeRecentSearches(10).first().isEmpty())
    }
}