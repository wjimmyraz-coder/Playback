package com.jimpraise.instru

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.CancellationException
import kotlin.math.min

/** Renders vocal clips off the playback thread without mutating either a project or its sources. */
object StudioFxCache {
    fun prepare(
        projectDir: File,
        project: StudioProject,
        cancelled: () -> Boolean = { false }
    ): StudioProject {
        val harmony = project.tracks.filter { it.type == StudioTrackType.INSTRU }
            .flatMap { it.clips }.filter { it.key in 0..23 }.sortedBy { it.start }
        val harmonyId = harmony.joinToString(";") { "${it.start}:${it.end}:${it.key}" }
        val outDir = File(projectDir, "fx-cache")
        val prepared = project.tracks.map { track ->
            if (track.type != StudioTrackType.VOCAL || !track.fx.active) track else
                track.copy(clips = track.clips.map { clip ->
                    checkActive(cancelled)
                    if (clip.length == 0L) clip else {
                        val input = File(projectDir, clip.source)
                        val key = listOf("fx1", clip.source, input.length(), input.lastModified(),
                            clip.start, clip.offset, clip.length, project.key, harmonyId, track.fx).joinToString("|")
                        val token = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
                            .take(20).joinToString("") { "%02x".format(it.toInt() and 255) }
                        if (!outDir.exists() && !outDir.mkdirs() && !outDir.isDirectory) error("FX cache")
                        val result = File(outDir, "$token.pcm")
                        if (!result.isFile || result.length() != clip.length * 4) {
                            val dry = File.createTempFile("dry-", ".tmp", outDir)
                            val wet = File.createTempFile("wet-", ".tmp", outDir)
                            try {
                                slice(input, dry, clip, cancelled)
                                val n = StudioVocalFx.render(dry, wet, track.fx, keyAt = { offset ->
                                    val at = clip.start + offset
                                    harmony.lastOrNull { at >= it.start && at < it.end }?.key
                                        ?: project.key.takeIf { harmony.isEmpty() } ?: -1
                                }, cancelled = cancelled)
                                checkActive(cancelled)
                                check(n == clip.length)
                                if (!wet.renameTo(result) && (!result.isFile || result.length() != n * 4)) {
                                    error("Unable to publish vocal FX file")
                                }
                            } finally {
                                dry.delete()
                                wet.delete()
                            }
                        }
                        clip.copy(source = "fx-cache/${result.name}", sourceFrames = clip.length, offset = 0)
                    }
                })
        }
        return project.copy(tracks = prepared)
    }

    private fun slice(source: File, dst: File, clip: StudioClip, cancelled: () -> Boolean) {
        RandomAccessFile(source, "r").use { input ->
            require(clip.offset >= 0L && clip.length >= 0L && clip.offset <= input.length() / 4 - clip.length)
            input.seek(clip.offset * 4)
            FileOutputStream(dst).buffered().use { out ->
                val buffer = ByteArray(64 * 1024)
                var remaining = clip.length * 4
                while (remaining > 0) {
                    checkActive(cancelled)
                    val size = min(remaining, buffer.size.toLong()).toInt()
                    input.readFully(buffer, 0, size)
                    out.write(buffer, 0, size)
                    remaining -= size
                }
            }
        }
    }

    private fun checkActive(cancelled: () -> Boolean) {
        if (cancelled() || Thread.currentThread().isInterrupted) throw CancellationException()
    }
}
