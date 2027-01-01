package tech.nordicproject.loom

import android.app.Application
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import tech.nordicproject.loom.audio.LoomAudioController
import tech.nordicproject.loom.audio.LoomDspAudioProcessor
import tech.nordicproject.loom.data.AudioCache
import tech.nordicproject.loom.data.LoomApiClient
import tech.nordicproject.loom.data.SessionStore
import tech.nordicproject.loom.data.SongMixer
import tech.nordicproject.loom.data.TrackLoader
import tech.nordicproject.loom.data.YouTubeClient

/**
 * Owns the view model too: the queue has to go on when Android closes the screen while music plays.
 */
class LoomApp : Application(), ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()

    lateinit var sessionStore: SessionStore
        private set
    lateinit var apiClient: LoomApiClient
        private set
    lateinit var ytClient: YouTubeClient
        private set
    lateinit var trackLoader: TrackLoader
        private set
    lateinit var songMixer: SongMixer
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
        trackLoader = TrackLoader(this, apiClient, ytClient, sessionStore, AudioCache(this))
        songMixer = SongMixer(this, trackLoader, apiClient, sessionStore)
        dspProcessor = LoomDspAudioProcessor()
        audioController = LoomAudioController(this, dspProcessor, trackLoader)
    }
}
