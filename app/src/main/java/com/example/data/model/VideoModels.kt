package com.example.data.model

enum class GenerationMode(val apiValue: String, val label: String) {
    TEXT_TO_VIDEO("text_to_video", "Text to Video"),
    IMAGE_TO_VIDEO("image_to_video", "Image to Video");

    companion object {
        fun fromApiValue(value: String): GenerationMode =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: TEXT_TO_VIDEO
    }
}

enum class VideoStyle(
    val apiValue: String,
    val displayName: String,
    val subtitle: String
) {
    REALISTIC("realistic", "Realistic", "Photoreal lens"),
    CINEMATIC("cinematic", "Cinematic", "Anamorphic film"),
    ANIME("anime", "Anime", "Cel-shaded art"),
    CARTOON_3D("3d_cartoon", "3D Cartoon", "Stylized CGI"),
    FANTASY("fantasy", "Fantasy", "Mythic worlds"),
    NATURE("nature", "Nature", "Organic vistas"),
    DOCUMENTARY("documentary", "Documentary", "Editorial real");

    companion object {
        fun fromApiValue(value: String): VideoStyle =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: CINEMATIC
    }
}

enum class VideoDuration(
    val seconds: Int,
    val shortLabel: String,
    val clipHint: String
) {
    SEC_5(5, "5s", "1 clip"),
    SEC_10(10, "10s", "2 clips • FFmpeg"),
    SEC_15(15, "15s", "3 clips • FFmpeg"),
    SEC_30(30, "30s", "6 clips • FFmpeg"),
    SEC_60(60, "60s", "12 clips • FFmpeg");

    companion object {
        fun fromSeconds(seconds: Int): VideoDuration =
            entries.firstOrNull { it.seconds == seconds } ?: SEC_10
    }
}

enum class VideoResolution(
    val apiValue: String,
    val label: String,
    val pixelSize: String
) {
    P480("480p", "480p", "854×480"),
    P720("720p", "720p", "1280×720"),
    P1080("1080p", "1080p", "1920×1080");

    companion object {
        fun fromApiValue(value: String): VideoResolution =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: P720
    }
}

enum class JobStatus(val apiValue: String, val displayLabel: String) {
    QUEUED("queued", "Queued"),
    LOADING_MODEL("loading_model", "Loading Model"),
    GENERATING_CLIPS("generating_clips", "Generating Clips"),
    MERGING_VIDEO("merging_video", "Merging with FFmpeg"),
    COMPLETED("completed", "Completed"),
    FAILED("failed", "Failed");

    val isTerminal: Boolean
        get() = this == COMPLETED || this == FAILED

    val isActive: Boolean
        get() = !isTerminal

    companion object {
        fun fromApiValue(value: String): JobStatus =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: QUEUED
    }
}

data class PromptSuggestion(
    val title: String,
    val prompt: String,
    val recommendedStyle: VideoStyle,
    val recommendedDuration: VideoDuration = VideoDuration.SEC_10
)

object PromptSuggestionsCatalog {
    val suggestions: List<PromptSuggestion> = listOf(
        PromptSuggestion(
            title = "Neon Rain Tokyo",
            prompt = "A sleek cybernetic coupe gliding through rain-soaked Tokyo alleys at midnight, neon violet and cyan reflections shimmering on wet asphalt, slow anamorphic tracking shot",
            recommendedStyle = VideoStyle.CINEMATIC,
            recommendedDuration = VideoDuration.SEC_10
        ),
        PromptSuggestion(
            title = "Bioluminescent Ocean",
            prompt = "Drone aerial sweep above a nocturnal cove where glowing electric-blue bioluminescent waves curl onto volcanic black sand under a star-filled sky",
            recommendedStyle = VideoStyle.NATURE,
            recommendedDuration = VideoDuration.SEC_15
        ),
        PromptSuggestion(
            title = "Floating Sky Citadel",
            prompt = "Ancient crystalline islands drifting above golden storm clouds, waterfalls tumbling into mist, a lone airship sailing toward the glowing spire",
            recommendedStyle = VideoStyle.FANTASY,
            recommendedDuration = VideoDuration.SEC_15
        ),
        PromptSuggestion(
            title = "Sakura Train Crossing",
            prompt = "A silver commuter train rushing past blossoming cherry trees at golden hour, wind swirling pink petals across sunlit rooftops, expressive anime lighting",
            recommendedStyle = VideoStyle.ANIME,
            recommendedDuration = VideoDuration.SEC_10
        ),
        PromptSuggestion(
            title = "Tiny Robot Baker",
            prompt = "A cheerful miniature copper robot kneading glowing sourdough dough inside a cozy sunlit Parisian bakery, warm volumetric dust motes, Pixar-style 3D animation",
            recommendedStyle = VideoStyle.CARTOON_3D,
            recommendedDuration = VideoDuration.SEC_10
        ),
        PromptSuggestion(
            title = "Arctic Glacier Calving",
            prompt = "Handheld wildlife documentary shot of a massive turquoise glacier face fracturing into the calm Arctic fjord, crisp natural daylight and drifting sea ice",
            recommendedStyle = VideoStyle.DOCUMENTARY,
            recommendedDuration = VideoDuration.SEC_15
        ),
        PromptSuggestion(
            title = "Barista Latte Art",
            prompt = "Macro slow-motion close-up of steamed velvety milk pouring into dark espresso crema inside a ceramic cup, warm morning cafe window light, ultra-realistic 85mm lens",
            recommendedStyle = VideoStyle.REALISTIC,
            recommendedDuration = VideoDuration.SEC_5
        )
    )
}
