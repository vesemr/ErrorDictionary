package com.vesemr.errordictionary.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ErrorDao {

    @Query("SELECT * FROM errors ORDER BY code ASC")
    fun observeAllErrors(): Flow<List<ErrorEntity>>

    @Query("SELECT * FROM errors ORDER BY code ASC")
    suspend fun getAllErrorsSync(): List<ErrorEntity>

    @Query("SELECT * FROM errors WHERE is_favorite = 1 ORDER BY code ASC")
    fun observeFavoriteErrors(): Flow<List<ErrorEntity>>

    @Query("SELECT * FROM errors WHERE last_viewed_at > 0 ORDER BY last_viewed_at DESC LIMIT :limit")
    fun observeRecentlyViewed(limit: Int = 20): Flow<List<ErrorEntity>>

    @Query("SELECT * FROM errors WHERE code = :code LIMIT 1")
    suspend fun getErrorByCode(code: String): ErrorEntity?

    @Query("SELECT COUNT(*) FROM errors")
    suspend fun getErrorCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertErrorsIgnoreConflict(errors: List<ErrorEntity>)

    @Query("UPDATE errors SET is_favorite = :isFavorite WHERE code = :code")
    suspend fun updateFavoriteStatus(code: String, isFavorite: Boolean)

    @Query("UPDATE errors SET is_favorite = 1 WHERE code IN (:codes)")
    suspend fun markFavoritesByCodes(codes: List<String>)

    @Query("UPDATE errors SET last_viewed_at = :timestamp WHERE code = :code")
    suspend fun updateLastViewed(code: String, timestamp: Long)

    @Query("UPDATE errors SET last_viewed_at = 0 WHERE last_viewed_at > 0")
    suspend fun clearRecentHistory()
}
