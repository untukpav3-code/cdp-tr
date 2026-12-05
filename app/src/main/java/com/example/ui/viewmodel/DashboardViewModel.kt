package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.QLinkApplication
import com.example.data.model.CategoryStatItem
import com.example.data.model.GlobalStats
import com.example.data.model.LinkSummary
import com.example.data.model.LinkVisitEntity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.MonitoringMode
import com.example.data.repository.QLinkRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: QLinkRepository =
        (application as QLinkApplication).repository

    private val appPreferences: AppPreferences =
        AppPreferences.getInstance(application)

    val monitoringMode: StateFlow<MonitoringMode> = appPreferences.monitoringMode
    val selectedPackages: StateFlow<Set<String>> = appPreferences.selectedPackages

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory = _selectedCategory.asStateFlow()

    val globalStats: StateFlow<GlobalStats> = repository.globalStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GlobalStats())

    val categoryStats: StateFlow<List<CategoryStatItem>> = repository.categoryStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawVisits: StateFlow<List<LinkVisitEntity>> = repository.allVisits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredLinks: StateFlow<List<LinkSummary>> = combine(
        repository.distinctLinks,
        _searchQuery,
        _selectedCategory
    ) { links, query, category ->
        links.filter { item ->
            val matchesQuery = query.isBlank() ||
                item.url.contains(query, ignoreCase = true) ||
                item.host.contains(query, ignoreCase = true) ||
                item.latestTitle.contains(query, ignoreCase = true)

            val matchesCategory = category == null || item.category.equals(category, ignoreCase = true)

            matchesQuery && matchesCategory
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun setMonitoringMode(mode: MonitoringMode) {
        appPreferences.setMonitoringMode(mode)
    }

    fun setSelectedPackages(packages: Set<String>) {
        appPreferences.setSelectedPackages(packages)
    }

    fun logCustomLink(
        url: String,
        sourceApp: String = "Manual Input",
        durationSeconds: Long = 60,
        dataBytes: Long = 250_000,
        title: String = ""
    ) {
        viewModelScope.launch {
            repository.recordVisit(
                rawUrl = url,
                sourceApp = sourceApp,
                durationSeconds = durationSeconds,
                dataBytes = dataBytes,
                title = title
            )
        }
    }

    fun deleteUrl(url: String) {
        viewModelScope.launch {
            repository.deleteVisitsByUrl(url)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAll()
        }
    }

    fun simulateBrowsingActivity() {
        viewModelScope.launch {
            val simulationPool = listOf(
                Triple("https://github.com/kotlin/kotlin", "GitHub - Kotlin", "Google Chrome"),
                Triple("https://chat.whatsapp.com/invite/group123", "Undangan Grup WhatsApp", "WhatsApp"),
                Triple("https://t.me/techchannel/452", "Postingan Telegram Tech", "Telegram"),
                Triple("https://www.instagram.com/p/C_abc123", "Instagram Post", "Instagram"),
                Triple("https://x.com/androiddev/status/987654", "Android Dev Post di X", "X (Twitter)"),
                Triple("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "YouTube Video Stream", "YouTube"),
                Triple("https://mail.google.com/mail/u/0/#inbox/link_confirm", "Verifikasi Akun Email", "Gmail"),
                Triple("https://www.tokopedia.com/promo/flash-sale", "Tokopedia Flash Sale", "Tokopedia"),
                Triple("https://www.kompas.com/tekno", "Kompas Tekno Berita", "Google Chrome")
            )
            val selected = simulationPool.random()
            repository.recordVisit(
                rawUrl = selected.first,
                sourceApp = selected.third,
                durationSeconds = (20..480).random().toLong(),
                dataBytes = (150_000..8_500_000).random().toLong(),
                title = selected.second
            )
        }
    }
}
