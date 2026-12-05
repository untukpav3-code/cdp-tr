package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "link_visits",
    indices = [
        Index(value = ["url"]),
        Index(value = ["host"]),
        Index(value = ["timestamp"]),
        Index(value = ["category"])
    ]
)
data class LinkVisitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val url: String,
    val host: String,
    val scheme: String = "https",
    val path: String = "/",
    val category: String = WebsiteCategory.OTHER.displayName,
    val timestamp: Long = System.currentTimeMillis(),
    val durationSeconds: Long = 30,
    val dataBytes: Long = 150_000,
    val sourceApp: String = "Browser",
    val title: String = ""
)
