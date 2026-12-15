package com.vesemr.errordictionary.data.repository

import android.content.Context
import com.vesemr.errordictionary.ErrorItem
import com.vesemr.errordictionary.JsonHelper
import com.vesemr.errordictionary.data.local.AppDatabase
import com.vesemr.errordictionary.data.local.SearchHistoryEntity
import com.vesemr.errordictionary.data.migration.LegacyDataMigrator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

class ErrorRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val errorDao = database.errorDao()
    private val searchHistoryDao = database.searchHistoryDao()
    private val migrator = LegacyDataMigrator(appContext)
    private val initMutex = Mutex()

    @Volatile
    private var isInitialized = false

    val allErrorsFlow: Flow<List<ErrorItem>> =
        errorDao.observeAllErrors().map { list -> list.map { it.toErrorItem() } }

    val favoriteErrorsFlow: Flow<List<ErrorItem>> =
        errorDao.observeFavoriteErrors().map { list -> list.map { it.toErrorItem() } }

    val recentlyViewedFlow: Flow<List<ErrorItem>> =
        errorDao.observeRecentlyViewed(20).map { list -> list.map { it.toErrorItem() } }

    val recentSearchesFlow: Flow<List<SearchHistoryEntity>> =
        searchHistoryDao.observeRecentSearches(10)

    suspend fun ensureInitialized() {
        if (isInitialized) return
        initMutex.withLock {
            if (isInitialized) return
            withContext(Dispatchers.IO) {
                val parsedEntities = JsonHelper.parseErrorEntitiesFromAssets(appContext)
                if (parsedEntities.isNotEmpty()) {
                    errorDao.insertErrorsIgnoreConflict(parsedEntities)
                }
                migrator.migrateIfNeeded(errorDao)
                isInitialized = true
            }
        }
    }

    fun syncAndGetAllErrorsBlocking(): List<ErrorItem> = runBlocking(Dispatchers.IO) {
        ensureInitialized()
        val dbItems = errorDao.getAllErrorsSync().map { it.toErrorItem() }
        dbItems.ifEmpty {
            JsonHelper.parseErrorEntitiesFromAssets(appContext).map { it.toErrorItem() }
        }
    }

    suspend fun toggleFavorite(code: String): Boolean = withContext(Dispatchers.IO) {
        val current = errorDao.getErrorByCode(code) ?: return@withContext false
        val nextState = !current.isFavorite
        errorDao.updateFavoriteStatus(code, nextState)
        nextState
    }

    suspend fun setFavoriteStatus(code: String, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        errorDao.updateFavoriteStatus(code, isFavorite)
    }

    suspend fun recordErrorViewed(code: String) = withContext(Dispatchers.IO) {
        errorDao.updateLastViewed(code, System.currentTimeMillis())
    }

    suspend fun clearRecentlyViewed() = withContext(Dispatchers.IO) {
        errorDao.clearRecentHistory()
    }

    suspend fun saveSearchQuery(rawQuery: String) = withContext(Dispatchers.IO) {
        val cleaned = rawQuery.trim()
        if (cleaned.length >= 2) {
            searchHistoryDao.upsertSearch(
                SearchHistoryEntity(query = cleaned, searchedAt = System.currentTimeMillis())
            )
        }
    }

    suspend fun deleteSearchQuery(query: String) = withContext(Dispatchers.IO) {
        searchHistoryDao.deleteSearch(query)
    }

    suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        searchHistoryDao.clearAllSearches()
    }

    fun filterAndRankErrors(
        source: List<ErrorItem>,
        query: String,
        category: String
    ): List<ErrorItem> = rankErrors(source, query, category)

    companion object {
        @Volatile
        private var INSTANCE: ErrorRepository? = null

        fun getInstance(context: Context): ErrorRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ErrorRepository(context.applicationContext).also { INSTANCE = it }
            }
        }

        /**
         * Türkçe karakter ve ayraç toleranslı, alaka düzeyine göre sıralayan saf arama fonksiyonu.
         */
        fun rankErrors(
            source: List<ErrorItem>,
            query: String,
            category: String
        ): List<ErrorItem> {
            val categoryFiltered = when (category) {
                "ALL" -> source
                "FAVORITES" -> source.filter { it.isFavorite }
                else -> source.filter { it.category.equals(category, ignoreCase = true) }
            }

            val trimmedQuery = query.trim()
            if (trimmedQuery.isEmpty()) {
                return categoryFiltered
            }

            val normQuery = normalizeForSearch(trimmedQuery)
            val compactQuery = compactCode(normQuery)

            return categoryFiltered
                .mapNotNull { item ->
                    val score = calculateMatchScore(item, normQuery, compactQuery)
                    if (score > 0) Pair(item, score) else null
                }
                .sortedWith(compareByDescending<Pair<ErrorItem, Int>> { it.second }.thenBy { it.first.code })
                .map { it.first }
        }

        private fun calculateMatchScore(item: ErrorItem, normQuery: String, compactQuery: String): Int {
            val normCode = normalizeForSearch(item.code)
            val compactCodeStr = compactCode(normCode)

            if (normCode == normQuery || (compactQuery.isNotEmpty() && compactCodeStr == compactQuery)) {
                return 100
            }
            if (normCode.startsWith(normQuery) || (compactQuery.isNotEmpty() && compactCodeStr.startsWith(compactQuery))) {
                return 85
            }
            if (normCode.contains(normQuery) || (compactQuery.isNotEmpty() && compactCodeStr.contains(compactQuery))) {
                return 70
            }
            if (normalizeForSearch(item.enDefinition).contains(normQuery)) {
                return 50
            }
            if (normalizeForSearch(item.trRootCause).contains(normQuery)) {
                return 45
            }
            if (normalizeForSearch(item.trSolution).contains(normQuery)) {
                return 40
            }
            if (normalizeForSearch(item.category).contains(normQuery)) {
                return 30
            }
            if (normalizeForSearch(item.codeExample).contains(normQuery)) {
                return 20
            }
            return 0
        }

        private fun normalizeForSearch(text: String): String {
            return text
                .lowercase(Locale.forLanguageTag("tr-TR"))
                .replace('ı', 'i')
                .replace('ğ', 'g')
                .replace('ü', 'u')
                .replace('ş', 's')
                .replace('ö', 'o')
                .replace('ç', 'c')
        }

        private fun compactCode(normalizedText: String): String {
            return normalizedText.replace(Regex("[\\s_\\-./:]"), "")
        }
    }
}
