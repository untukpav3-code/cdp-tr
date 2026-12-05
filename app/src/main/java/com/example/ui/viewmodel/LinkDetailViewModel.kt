package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.QLinkApplication
import com.example.data.model.LinkSummary
import com.example.data.model.LinkVisitEntity
import com.example.data.repository.QLinkRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class LinkDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: QLinkRepository =
        (application as QLinkApplication).repository

    private val _currentUrl = MutableStateFlow("")
    val currentUrl: StateFlow<String> = _currentUrl.asStateFlow()

    val visitsHistory: StateFlow<List<LinkVisitEntity>> = _currentUrl
        .flatMapLatest { url ->
            if (url.isBlank()) flowOf(emptyList())
            else repository.getVisitsForUrl(url)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val summary: StateFlow<LinkSummary?> = _currentUrl
        .flatMapLatest { url ->
            if (url.isBlank()) flowOf(null)
            else repository.getSummaryForUrl(url)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setTargetUrl(url: String) {
        _currentUrl.value = url
    }

    fun recordNewVisitToCurrentUrl() {
        val url = _currentUrl.value
        if (url.isBlank()) return

        viewModelScope.launch {
            repository.recordVisit(
                rawUrl = url,
                sourceApp = "qlinkwatcher Live",
                durationSeconds = (30..300).random().toLong(),
                dataBytes = (200_000..4_000_000).random().toLong()
            )
        }
    }

    fun deleteVisit(visitId: Long) {
        viewModelScope.launch {
            repository.deleteVisitById(visitId)
        }
    }

    fun deleteEntireHistory(onComplete: () -> Unit) {
        val url = _currentUrl.value
        if (url.isBlank()) return

        viewModelScope.launch {
            repository.deleteVisitsByUrl(url)
            onComplete()
        }
    }

    fun getTimeOfDayDistribution(visits: List<LinkVisitEntity>): Map<String, Int> {
        val cal = Calendar.getInstance()
        var morning = 0   // 05:00 - 11:59
        var afternoon = 0 // 12:00 - 16:59
        var evening = 0   // 17:00 - 20:59
        var night = 0     // 21:00 - 04:59

        for (v in visits) {
            cal.timeInMillis = v.timestamp
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            when (hour) {
                in 5..11 -> morning++
                in 12..16 -> afternoon++
                in 17..20 -> evening++
                else -> night++
            }
        }

        return mapOf(
            "Pagi (05-11)" to morning,
            "Siang (12-16)" to afternoon,
            "Sore (17-20)" to evening,
            "Malam (21-04)" to night
        )
    }
}
