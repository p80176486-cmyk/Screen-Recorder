package com.example.data

enum class ResolutionPreset(
    val label: String,
    val shortLabel: String,
    val maxShortSide: Int,
) {
    NATIVE("Native Display", "Native", 0),
    FHD_1080("1080p Full HD", "1080p", 1080),
    HD_720("720p HD", "720p", 720),
}

enum class FrameRateOption(
    val fps: Int,
    val label: String,
    val shortLabel: String,
) {
    FPS_60(60, "60 fps (Ultra Smooth)", "60 fps"),
    FPS_30(30, "30 fps (Standard)", "30 fps"),
    FPS_24(24, "24 fps (Cinema)", "24 fps"),
}

enum class BitrateOption(
    val bps: Int,
    val label: String,
    val shortLabel: String,
) {
    ULTRA_20(20_000_000, "20 Mbps (Studio HD)", "20 Mbps"),
    HIGH_12(12_000_000, "12 Mbps (High Def)", "12 Mbps"),
    STANDARD_8(8_000_000, "8 Mbps (Balanced)", "8 Mbps"),
}

enum class AudioSourceOption(
    val label: String,
    val shortLabel: String,
    val needsMicPermission: Boolean,
    val requiresApi29: Boolean,
) {
    NONE("Muted", "Muted", false, false),
    MICROPHONE("Microphone", "Mic", true, false),
    INTERNAL("Internal Audio", "Internal", true, true),
    MIC_AND_INTERNAL("Mic + Internal", "Mic + Sys", true, true),
}

enum class CountdownOption(
    val seconds: Int,
    val label: String,
) {
    OFF(0, "Off"),
    SEC_3(3, "3s"),
    SEC_5(5, "5s"),
}

enum class OrientationOption(
    val label: String,
) {
    AUTO("Auto"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
}

data class RecorderSettings(
    val resolution: ResolutionPreset = ResolutionPreset.FHD_1080,
    val frameRate: FrameRateOption = FrameRateOption.FPS_60,
    val bitrate: BitrateOption = BitrateOption.HIGH_12,
    val audioSource: AudioSourceOption = AudioSourceOption.MICROPHONE,
    val countdown: CountdownOption = CountdownOption.SEC_3,
    val orientation: OrientationOption = OrientationOption.AUTO,
    val minimizeOnStart: Boolean = false,
    val floatingTimerEnabled: Boolean = true,
)
