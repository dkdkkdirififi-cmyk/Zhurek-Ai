package com.example

import android.app.Application
import com.example.data.local.PreferencesManager
import com.example.data.local.ZhurekDatabase
import com.example.data.remote.OpenRouterApiClient
import com.example.data.remote.OpenRouterBackendService
import com.example.data.repository.ZhurekRepository
import com.example.util.VoiceController

class ZhurekApplication : Application() {
    lateinit var repository: ZhurekRepository
        private set

    lateinit var voiceController: VoiceController
        private set

    override fun onCreate() {
        super.onCreate()
        val database = ZhurekDatabase.getInstance(this)
        val preferencesManager = PreferencesManager(this)
        val apiClient = OpenRouterApiClient()
        val backendService = OpenRouterBackendService(apiClient)
        repository = ZhurekRepository(
            context = this,
            database = database,
            preferencesManager = preferencesManager,
            backendService = backendService
        )
        voiceController = VoiceController(this)
    }

    override fun onTerminate() {
        voiceController.release()
        super.onTerminate()
    }
}
