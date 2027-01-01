package tech.nordicproject.loom.audio

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import kotlinx.coroutines.runBlocking
import tech.nordicproject.loom.data.TrackLoader
import java.io.FileNotFoundException
import java.io.InterruptedIOException

/**
 * Reads "loom://track/<id>". Waiting for the download here, and not before handing the song to the
 * player, keeps the player buffering: Android then leaves the playback service running with the
 * screen off.
 */
@OptIn(UnstableApi::class)
class TrackDataSource(private val loader: TrackLoader) : BaseDataSource(false) {
    private var file: FileDataSource? = null

    override fun open(dataSpec: DataSpec): Long {
        val track = dataSpec.uri.lastPathSegment?.let(loader::track)
            ?: throw FileNotFoundException("Unknown track ${dataSpec.uri}")
        val loaded = try {
            runBlocking { loader.load(track) }
        } catch (e: InterruptedException) {
            throw InterruptedIOException()
        }
        // FileNotFoundException is the one error the player does not retry by itself.
        val audio = loaded.getOrElse { throw FileNotFoundException(it.message) }
        val source = FileDataSource().also { file = it }
        return source.open(dataSpec.buildUpon().setUri(Uri.fromFile(audio.file)).build())
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        file?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = file?.uri

    override fun close() {
        file?.close()
        file = null
    }

    class Factory(private val loader: TrackLoader) : DataSource.Factory {
        override fun createDataSource(): DataSource = TrackDataSource(loader)
    }

    companion object {
        fun uri(trackId: String): Uri =
            Uri.Builder().scheme("loom").authority("track").appendPath(trackId).build()
    }
}
