package com.mpx.player.util

import android.util.Log
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class LyricLine(
    val timeMs: Long?, // null for unsynced plain lyrics
    val text: String,
)

enum class LyricsSource {
    LOCAL_LRC,
}

data class LyricsResult(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val source: LyricsSource,
)

/**
 * Loads synced `.lrc` lyrics from sibling files on disk. Offline only: the
 * former LRCLIB lookup was removed with the network layer.
 */
object LyricsProvider {
    private const val TAG = "LyricsProvider"
    private val LRC_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val cache = ConcurrentHashMap<String, LyricsResult>()

    fun getCached(cacheKey: String): LyricsResult? = cache[cacheKey]

    fun loadLocalLyrics(filePath: String?, cacheKey: String): LyricsResult? {
        cache[cacheKey]?.let { return it }
        if (filePath.isNullOrBlank()) return null
        return try {
            val audioFile = File(filePath)
            val parent = audioFile.parentFile ?: return null
            val baseName = audioFile.nameWithoutExtension
            val lrcFile = File(parent, "$baseName.lrc").takeIf { it.exists() && it.isFile && it.canRead() }
                ?: File(parent, "$baseName.LRC").takeIf { it.exists() && it.isFile && it.canRead() }
                ?: return null
            val raw = lrcFile.readText(Charsets.UTF_8)
            val parsed = parseLrc(raw)
            if (parsed.isEmpty()) return null
            val result = LyricsResult(
                lines = parsed,
                isSynced = parsed.any { it.timeMs != null },
                source = LyricsSource.LOCAL_LRC,
            )
            cache[cacheKey] = result
            result
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading local .lrc file for $filePath", e)
            null
        }
    }

    fun parseLrc(raw: String): List<LyricLine> {
        val synced = mutableListOf<LyricLine>()
        val unsynced = mutableListOf<LyricLine>()
        for (rawLine in raw.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            val matches = LRC_TAG_REGEX.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val text = LRC_TAG_REGEX.replace(trimmed, "").trim()
                if (text.isEmpty()) continue
                for (m in matches) {
                    val minutes = m.groupValues[1].toLongOrNull() ?: continue
                    val seconds = m.groupValues[2].toLongOrNull() ?: continue
                    val fracStr = m.groupValues[3]
                    val millis = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> fracStr.take(3).toLongOrNull() ?: 0L
                    }
                    val totalMs = minutes * 60_000L + seconds * 1000L + millis
                    synced.add(LyricLine(timeMs = totalMs, text = text))
                }
            } else if (!trimmed.startsWith("[")) {
                unsynced.add(LyricLine(timeMs = null, text = trimmed))
            }
        }
        return if (synced.isNotEmpty()) synced.sortedBy { it.timeMs ?: 0L } else unsynced
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            val t = lines[i].timeMs ?: continue
            if (t <= positionMs + 150L) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}
