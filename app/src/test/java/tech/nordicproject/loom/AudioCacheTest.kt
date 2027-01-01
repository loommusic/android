package tech.nordicproject.loom

import org.junit.Assert.assertEquals
import org.junit.Test
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.data.CachedTrack
import tech.nordicproject.loom.data.songsToEvict

class AudioCacheTest {
    private fun song(id: String, usedAt: Long, played: Boolean = true) =
        CachedTrack(ApiTrack(id = id, title = id), "$id.m4a", bytes = 10, lastUsedAt = usedAt, played = played)

    private fun evicted(limit: Long, vararg songs: CachedTrack, keep: Set<String> = emptySet()) =
        songsToEvict(songs.toList(), limit, keep).map { it.track.id }

    @Test
    fun nothingLeavesWhileThereIsRoom() {
        assertEquals(emptyList<String>(), evicted(20, song("a", 1), song("b", 2)))
    }

    @Test
    fun oldestLeavesFirst() {
        assertEquals(listOf("b", "a"), evicted(10, song("a", 2), song("b", 1), song("c", 3)))
    }

    @Test
    fun songsNeverPlayedLeaveBeforeTheOthers() {
        assertEquals(listOf("ahead"), evicted(20, song("a", 1), song("ahead", 9, played = false), song("b", 2)))
    }

    @Test
    fun theSongPlayingStays() {
        assertEquals(listOf("b"), evicted(10, song("a", 1), song("b", 2), keep = setOf("a")))
    }
}
