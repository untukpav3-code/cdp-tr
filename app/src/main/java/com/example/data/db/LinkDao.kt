package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.CategoryStatItem
import com.example.data.model.LinkSummary
import com.example.data.model.LinkVisitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LinkDao {

    @Query("SELECT * FROM link_visits ORDER BY timestamp DESC")
    fun getAllVisits(): Flow<List<LinkVisitEntity>>

    @Query("SELECT * FROM link_visits ORDER BY timestamp DESC")
    suspend fun getAllVisitsSnapshot(): List<LinkVisitEntity>

    @Query("SELECT * FROM link_visits WHERE url = :targetUrl ORDER BY timestamp DESC")
    fun getVisitsByUrl(targetUrl: String): Flow<List<LinkVisitEntity>>

    @Query("SELECT * FROM link_visits WHERE host = :targetHost ORDER BY timestamp DESC")
    fun getVisitsByHost(targetHost: String): Flow<List<LinkVisitEntity>>

    @Query("""
        SELECT 
            url,
            host,
            category,
            COUNT(*) as visitCount,
            MIN(timestamp) as firstVisitTimestamp,
            MAX(timestamp) as lastVisitTimestamp,
            SUM(durationSeconds) as totalDurationSeconds,
            SUM(dataBytes) as totalDataBytes,
            MAX(title) as latestTitle
        FROM link_visits
        GROUP BY url
        ORDER BY lastVisitTimestamp DESC
    """)
    fun getDistinctLinksSummary(): Flow<List<LinkSummary>>

    @Query("""
        SELECT 
            url,
            host,
            category,
            COUNT(*) as visitCount,
            MIN(timestamp) as firstVisitTimestamp,
            MAX(timestamp) as lastVisitTimestamp,
            SUM(durationSeconds) as totalDurationSeconds,
            SUM(dataBytes) as totalDataBytes,
            MAX(title) as latestTitle
        FROM link_visits
        GROUP BY url
        ORDER BY lastVisitTimestamp DESC
    """)
    suspend fun getDistinctLinksSummarySnapshot(): List<LinkSummary>

    @Query("""
        SELECT 
            url,
            host,
            category,
            COUNT(*) as visitCount,
            MIN(timestamp) as firstVisitTimestamp,
            MAX(timestamp) as lastVisitTimestamp,
            SUM(durationSeconds) as totalDurationSeconds,
            SUM(dataBytes) as totalDataBytes,
            MAX(title) as latestTitle
        FROM link_visits
        WHERE url = :targetUrl
        GROUP BY url
        LIMIT 1
    """)
    fun getSummaryForUrl(targetUrl: String): Flow<LinkSummary?>

    @Query("""
        SELECT 
            category,
            COUNT(*) as visitCount,
            SUM(durationSeconds) as totalDurationSeconds,
            SUM(dataBytes) as totalDataBytes
        FROM link_visits
        GROUP BY category
        ORDER BY visitCount DESC
    """)
    fun getCategoryStats(): Flow<List<CategoryStatItem>>

    @Query("SELECT * FROM link_visits ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestVisit(): LinkVisitEntity?

    @Query("SELECT COUNT(*) FROM link_visits")
    fun getTotalVisitsCount(): Flow<Int>

    @Query("SELECT COUNT(DISTINCT url) FROM link_visits")
    fun getUniqueUrlsCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisit(visit: LinkVisitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisits(visits: List<LinkVisitEntity>)

    @Query("DELETE FROM link_visits WHERE id = :id")
    suspend fun deleteVisitById(id: Long)

    @Query("DELETE FROM link_visits WHERE url = :targetUrl")
    suspend fun deleteVisitsByUrl(targetUrl: String)

    @Query("DELETE FROM link_visits")
    suspend fun clearAllVisits()
}
