package com.example

import android.app.Application
import com.example.data.repository.QLinkRepository

class QLinkApplication : Application() {

    lateinit var repository: QLinkRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = QLinkRepository.getInstance(this)
    }
}
