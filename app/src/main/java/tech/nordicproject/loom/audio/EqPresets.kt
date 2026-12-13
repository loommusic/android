package tech.nordicproject.loom.audio

enum class EqCategory(val label: String) {
    Enhance("Enhance"),
    Genres("Genres"),
    Devices("Devices"),
}

data class EqPreset(
    val name: String,
    val category: EqCategory,
    val bandsDb: List<Float>,
)

val EQ_BAND_FREQS = floatArrayOf(
    32f, 64f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
)

val EQ_BAND_LABELS = listOf(
    "32", "64", "125", "250", "500", "1K", "2K", "4K", "8K", "16K"
)

val STUDIO_EQ_PRESETS: List<EqPreset> = listOf(
    // Enhance
    EqPreset("Flat", EqCategory.Enhance, listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    EqPreset("Bass Boost", EqCategory.Enhance, listOf(6.5f, 5.5f, 4.0f, 2.0f, 0.5f, 0f, 0f, 0.5f, 1.0f, 1.0f)),
    EqPreset("Sub-Bass", EqCategory.Enhance, listOf(8.0f, 6.0f, 2.5f, 0f, -0.5f, 0f, 0.5f, 0.5f, 1.0f, 0.5f)),
    EqPreset("Mid-Bass", EqCategory.Enhance, listOf(2.0f, 4.5f, 6.0f, 4.0f, 1.0f, 0f, 0f, 0.5f, 0.5f, 0f)),
    EqPreset("Vocal Clarity", EqCategory.Enhance, listOf(-1.5f, -1.0f, -0.5f, 0.5f, 2.5f, 4.5f, 5.0f, 3.5f, 1.5f, 0.5f)),
    EqPreset("Crisp Treble", EqCategory.Enhance, listOf(0f, 0f, 0f, 0f, 0.5f, 1.0f, 2.5f, 4.5f, 6.0f, 6.5f)),
    EqPreset("Loudness", EqCategory.Enhance, listOf(5.5f, 4.5f, 2.0f, 0f, -1.5f, -1.0f, 0.5f, 2.5f, 4.5f, 5.0f)),

    // Genres
    EqPreset("Hip-Hop", EqCategory.Genres, listOf(6.0f, 5.0f, 3.5f, 1.5f, -1.0f, 0.5f, 1.5f, 2.5f, 3.0f, 3.5f)),
    EqPreset("Pop", EqCategory.Genres, listOf(2.5f, 2.0f, 1.0f, 0f, -0.5f, 1.0f, 2.5f, 3.0f, 2.5f, 2.0f)),
    EqPreset("Electronic", EqCategory.Genres, listOf(6.5f, 5.5f, 3.0f, 0f, -1.5f, 0.5f, 2.0f, 3.5f, 5.0f, 5.5f)),
    EqPreset("Rock", EqCategory.Genres, listOf(4.5f, 3.5f, 1.5f, -0.5f, -1.0f, 1.0f, 3.0f, 4.0f, 4.5f, 3.5f)),
    EqPreset("R&B / Soul", EqCategory.Genres, listOf(5.0f, 4.5f, 3.0f, 1.5f, 0.5f, 1.5f, 2.5f, 2.0f, 2.5f, 3.0f)),
    EqPreset("Jazz", EqCategory.Genres, listOf(2.5f, 2.0f, 1.0f, 1.5f, 2.0f, 1.5f, 1.0f, 2.0f, 3.0f, 2.5f)),
    EqPreset("Classical", EqCategory.Genres, listOf(2.0f, 1.5f, 0.5f, 0f, 0f, 0.5f, 1.5f, 2.5f, 3.5f, 4.0f)),

    // Devices
    EqPreset("Headphones", EqCategory.Devices, listOf(3.0f, 2.5f, 1.0f, 0f, 0.5f, 1.0f, 2.0f, 2.5f, 3.0f, 2.0f)),
    EqPreset("Earbuds", EqCategory.Devices, listOf(4.5f, 3.5f, 1.5f, 0f, -0.5f, 1.0f, 2.5f, 3.0f, 3.5f, 2.5f)),
    EqPreset("Phone Speakers", EqCategory.Devices, listOf(-3.0f, -1.5f, 2.5f, 3.5f, 2.0f, 2.0f, 3.0f, 2.5f, 1.5f, 0.5f)),
    EqPreset("Car Audio", EqCategory.Devices, listOf(5.0f, 4.0f, 2.0f, -1.5f, -1.0f, 0.5f, 2.0f, 3.0f, 3.5f, 2.5f)),
    EqPreset("Studio Monitor", EqCategory.Devices, listOf(0.5f, 0.5f, 0f, 0f, 0f, 0f, 0.5f, 0.5f, 1.0f, 0.5f)),
    EqPreset("Late Night", EqCategory.Devices, listOf(-2.5f, -1.0f, 0.5f, 1.5f, 2.5f, 2.5f, 2.0f, 0.5f, -1.0f, -2.0f)),
)
