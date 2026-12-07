package com.xzyht.notifyrelay.feature.media

import com.xzyht.notifyrelay.feature.media.sample.MediaSampleKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * 采样去重键：拖动进度条必须被识别为「需要上报」。
 *
 * 跳转只改位置，标题/歌手/时长/封面/播放态都不变；
 * 键里不含位置时，跳转会被判为重复而整条丢弃。
 */
class MediaSampleKeyTest {
    private fun key(
        title: String? = "歌名",
        artist: String? = "歌手",
        pkg: String? = "com.example.player",
        duration: Long = 200_000L,
        artHash: Int = 42,
        state: Int? = 3,
        positionMs: Long = 10_000L,
    ) = MediaSampleKey.of(title, artist, pkg, duration, artHash, state, positionMs)

    @Test
    fun seekForwardChangesKey() {
        // 从 10s 跳到 50s：其余字段完全相同
        assertNotEquals(key(positionMs = 10_000L), key(positionMs = 50_000L))
    }

    @Test
    fun seekBackwardChangesKey() {
        // 从 50s 拖回 10s：方向不影响判定
        assertNotEquals(key(positionMs = 50_000L), key(positionMs = 10_000L))
    }

    @Test
    fun samePositionKeepsKey() {
        assertEquals(key(positionMs = 10_000L), key(positionMs = 10_000L))
    }

    @Test
    fun positionWithinGranularityKeepsKey() {
        // 同一秒内的细微抖动不应触发上报，否则会退化成高频推送
        assertEquals(key(positionMs = 10_000L), key(positionMs = 10_400L))
    }

    @Test
    fun metadataChangeStillChangesKey() {
        assertNotEquals(key(title = "歌名"), key(title = "另一首"))
        assertNotEquals(key(artist = "歌手"), key(artist = "另一人"))
        assertNotEquals(key(duration = 200_000L), key(duration = 210_000L))
        assertNotEquals(key(artHash = 42), key(artHash = 43))
    }

    @Test
    fun playbackStateChangeChangesKey() {
        // 暂停/恢复不改元数据，必须仍能被识别
        assertNotEquals(key(state = 3), key(state = 2))
    }

    @Test
    fun unknownPositionDoesNotVaryWithBucket() {
        // 位置未知时统一按 -1 处理，不参与区分
        assertEquals(key(positionMs = -1L), key(positionMs = -1L))
    }
}
