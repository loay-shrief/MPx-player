package com.mpx.player.domain.settings

/**
 * A named set of video-enhancement values (the player's EQ, deband, HDR tone
 * mapping, mirror and flip settings).
 *
 * Presets are plain local values: they are stored as one string in the app's
 * settings blob (see [VideoPresets.serialize]), which means the existing
 * settings export/import XML carries them along with everything else and no
 * network is involved anywhere.
 */
data class VideoPreset(
    val name: String,
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val gamma: Int = 0,
    val deband: Boolean = false,
    val toneMapping: String = "auto",
    val mirror: Boolean = false,
    val flip: Boolean = false,
)

object VideoPresets {

    /** Upper bound on saved presets, so one settings string stays small. */
    const val MAX_PRESETS = 24

    private const val RECORD_SEPARATOR = "\n"
    private const val FIELD_SEPARATOR = "|"
    private const val FIELD_COUNT = 9

    /** Ready-made presets. Not stored: they always exist and cannot be deleted. */
    val builtIn: List<VideoPreset> = listOf(
        VideoPreset(name = "Default"),
        VideoPreset(
            name = "Vivid",
            brightness = 5,
            contrast = 18,
            saturation = 30,
        ),
        VideoPreset(
            name = "Cinema",
            brightness = -4,
            contrast = 12,
            saturation = -8,
            toneMapping = "bt.2446a",
        ),
        VideoPreset(
            name = "Bright room",
            brightness = 22,
            contrast = 6,
            saturation = 4,
        ),
        VideoPreset(
            name = "Night",
            brightness = -18,
            contrast = 10,
            saturation = -14,
            gamma = 12,
        ),
        VideoPreset(
            name = "Soft",
            brightness = 8,
            contrast = -12,
            saturation = -6,
            deband = true,
        ),
    )

    private fun cleanName(raw: String): String =
        raw.replace(FIELD_SEPARATOR, " ")
            .replace(RECORD_SEPARATOR, " ")
            .trim()
            .take(40)

    fun parse(raw: String): List<VideoPreset> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split(FIELD_SEPARATOR)
                if (parts.size < FIELD_COUNT) return@mapNotNull null
                val name = cleanName(parts[0])
                if (name.isBlank()) return@mapNotNull null
                VideoPreset(
                    name = name,
                    brightness = parts[1].toIntOrNull()?.coerceIn(-100, 100) ?: 0,
                    contrast = parts[2].toIntOrNull()?.coerceIn(-100, 100) ?: 0,
                    saturation = parts[3].toIntOrNull()?.coerceIn(-100, 100) ?: 0,
                    gamma = parts[4].toIntOrNull()?.coerceIn(-100, 100) ?: 0,
                    deband = parts[5] == "1",
                    toneMapping = parts[6].ifBlank { "auto" },
                    mirror = parts[7] == "1",
                    flip = parts[8] == "1",
                )
            }
            .take(MAX_PRESETS)
            .toList()
    }

    fun serialize(presets: List<VideoPreset>): String = presets
        .asSequence()
        .map { preset ->
            listOf(
                cleanName(preset.name),
                preset.brightness.coerceIn(-100, 100).toString(),
                preset.contrast.coerceIn(-100, 100).toString(),
                preset.saturation.coerceIn(-100, 100).toString(),
                preset.gamma.coerceIn(-100, 100).toString(),
                if (preset.deband) "1" else "0",
                preset.toneMapping.ifBlank { "auto" },
                if (preset.mirror) "1" else "0",
                if (preset.flip) "1" else "0",
            ).joinToString(FIELD_SEPARATOR)
        }
        .filter { it.isNotBlank() }
        .take(MAX_PRESETS)
        .joinToString(RECORD_SEPARATOR)

    /** Captures the current enhancement values under [name]. */
    fun fromSettings(settings: AppSettings, name: String): VideoPreset = VideoPreset(
        name = cleanName(name),
        brightness = settings.videoBrightness,
        contrast = settings.videoContrast,
        saturation = settings.videoSaturation,
        gamma = settings.videoGamma,
        deband = settings.videoDeband,
        toneMapping = settings.hdrToneMapping,
        mirror = settings.videoMirror,
        flip = settings.videoFlipVertical,
    )

    /** Returns a copy of [settings] with [preset]'s values applied. */
    fun applyTo(settings: AppSettings, preset: VideoPreset): AppSettings = settings.copy(
        videoBrightness = preset.brightness.coerceIn(-100, 100),
        videoContrast = preset.contrast.coerceIn(-100, 100),
        videoSaturation = preset.saturation.coerceIn(-100, 100),
        videoGamma = preset.gamma.coerceIn(-100, 100),
        videoDeband = preset.deband,
        hdrToneMapping = preset.toneMapping,
        videoMirror = preset.mirror,
        videoFlipVertical = preset.flip,
    )

    /** True when [settings]' current values are exactly [preset]'s. */
    fun matches(settings: AppSettings, preset: VideoPreset): Boolean =
        settings.videoBrightness == preset.brightness &&
            settings.videoContrast == preset.contrast &&
            settings.videoSaturation == preset.saturation &&
            settings.videoGamma == preset.gamma &&
            settings.videoDeband == preset.deband &&
            settings.hdrToneMapping.equals(preset.toneMapping, ignoreCase = true) &&
            settings.videoMirror == preset.mirror &&
            settings.videoFlipVertical == preset.flip

    /**
     * Adds [preset], replacing a saved preset with the same name (that is how
     * "edit" works: save the current values under the existing name).
     */
    fun upsert(existing: List<VideoPreset>, preset: VideoPreset): List<VideoPreset> {
        if (preset.name.isBlank()) return existing
        val withoutSameName = existing.filterNot { it.name.equals(preset.name, ignoreCase = true) }
        return (withoutSameName + preset).take(MAX_PRESETS)
    }

    fun remove(existing: List<VideoPreset>, name: String): List<VideoPreset> =
        existing.filterNot { it.name.equals(name, ignoreCase = true) }
}
