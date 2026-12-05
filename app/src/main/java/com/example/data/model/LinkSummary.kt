package com.example.data.model

data class LinkSummary(
    val url: String,
    val host: String,
    val category: String,
    val visitCount: Int,
    val firstVisitTimestamp: Long,
    val lastVisitTimestamp: Long,
    val totalDurationSeconds: Long,
    val totalDataBytes: Long,
    val latestTitle: String = ""
)

data class CategoryStatItem(
    val category: String,
    val visitCount: Int,
    val totalDurationSeconds: Long,
    val totalDataBytes: Long
)

data class GlobalStats(
    val totalLinksTracked: Int = 0,
    val totalVisitsCount: Int = 0,
    val totalDurationSeconds: Long = 0L,
    val totalDataBytes: Long = 0L,
    val todayVisitsCount: Int = 0,
    val todayDurationSeconds: Long = 0L,
    val todayDataBytes: Long = 0L
)
