package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.db.LinkDao
import com.example.data.db.QLinkDatabase
import com.example.data.model.CategoryStatItem
import com.example.data.model.GlobalStats
import com.example.data.model.LinkSummary
import com.example.data.model.LinkVisitEntity
import com.example.data.model.WebsiteCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

class QLinkRepository(private val linkDao: LinkDao) {

    val distinctLinks: Flow<List<LinkSummary>> = linkDao.getDistinctLinksSummary()
    val allVisits: Flow<List<LinkVisitEntity>> = linkDao.getAllVisits()
    val categoryStats: Flow<List<CategoryStatItem>> = linkDao.getCategoryStats()

    fun getVisitsForUrl(url: String): Flow<List<LinkVisitEntity>> =
        linkDao.getVisitsByUrl(url)

    fun getSummaryForUrl(url: String): Flow<LinkSummary?> =
        linkDao.getSummaryForUrl(url)

    val globalStats: Flow<GlobalStats> = allVisits.map { visits ->
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfToday = cal.timeInMillis

        val totalDuration = visits.sumOf { it.durationSeconds }
        val totalBytes = visits.sumOf { it.dataBytes }
        val uniqueUrls = visits.map { it.url }.distinct().size

        val todayVisits = visits.filter { it.timestamp >= startOfToday }
        val todayDuration = todayVisits.sumOf { it.durationSeconds }
        val todayBytes = todayVisits.sumOf { it.dataBytes }

        GlobalStats(
            totalLinksTracked = uniqueUrls,
            totalVisitsCount = visits.size,
            totalDurationSeconds = totalDuration,
            totalDataBytes = totalBytes,
            todayVisitsCount = todayVisits.size,
            todayDurationSeconds = todayDuration,
            todayDataBytes = todayBytes
        )
    }

    suspend fun recordVisit(
        rawUrl: String,
        sourceApp: String = "Manual",
        durationSeconds: Long = 0,
        dataBytes: Long = 0,
        title: String = ""
    ) {
        val parsedUri = try {
            Uri.parse(rawUrl)
        } catch (_: Exception) {
            null
        }

        val host = parsedUri?.host ?: extractHostFallback(rawUrl)
        val category = WebsiteCategory.categorize(rawUrl, host).displayName
        val displayTitle = if (title.isNotBlank()) title else (host.ifBlank { rawUrl })

        val entity = LinkVisitEntity(
            url = rawUrl,
            host = host,
            category = category,
            timestamp = System.currentTimeMillis(),
            durationSeconds = durationSeconds,
            dataBytes = dataBytes,
            sourceApp = sourceApp,
            title = displayTitle
        )
        linkDao.insertVisit(entity)
    }

    private fun extractHostFallback(url: String): String {
        return try {
            val clean = url.substringAfter("://").substringBefore("/")
            clean.substringBefore(":")
        } catch (_: Exception) {
            "unknown"
        }
    }

    suspend fun deleteVisitById(visitId: Long) {
        linkDao.deleteVisitById(visitId)
    }

    suspend fun deleteVisitsByUrl(url: String) {
        linkDao.deleteVisitsByUrl(url)
    }

    suspend fun clearAll() {
        linkDao.clearAllVisits()
    }

    suspend fun getAllVisitsSnapshot(): List<LinkVisitEntity> =
        linkDao.getAllVisitsSnapshot()

    suspend fun getDistinctLinksSummarySnapshot(): List<LinkSummary> =
        linkDao.getDistinctLinksSummarySnapshot()

    companion object {
        @Volatile
        private var INSTANCE: QLinkRepository? = null

        fun getInstance(context: Context): QLinkRepository {
            return INSTANCE ?: synchronized(this) {
                val db = QLinkDatabase.getDatabase(context)
                val instance = QLinkRepository(db.linkDao())
                INSTANCE = instance
                instance
            }
        }
    }
}
