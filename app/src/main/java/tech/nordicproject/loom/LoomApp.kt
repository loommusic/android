package tech.nordicproject.loom

import android.app.Application
import tech.nordicproject.loom.audio.LoomAudioController
import tech.nordicproject.loom.audio.LoomDspAudioProcessor
import tech.nordicproject.loom.data.LoomApiClient
import tech.nordicproject.loom.data.SessionStore
import tech.nordicproject.loom.data.YouTubeClient

class LoomApp : Application() {
    lateinit var sessionStore: SessionStore
        private set
    lateinit var apiClient: LoomApiClient
        private set
    lateinit var ytClient: YouTubeClient
        private set
    lateinit var dspProcessor: LoomDspAudioProcessor
        private set
    lateinit var audioController: LoomAudioController
        private set

    override fun onCreate() {
        super.onCreate()
        sessionStore = SessionStore(this)
        apiClient = LoomApiClient(sessionStore)
        ytClient = YouTubeClient(this, sessionStore)
        dspProcessor = LoomDspAudioProcessor()
        audioController = LoomAudioController(this, dspProcessor)
    }
}
