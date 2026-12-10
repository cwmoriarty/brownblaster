package com.cwmoriarty.brownblaster.audio

import java.util.Locale
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan
import kotlin.math.tanh

// MARK: - Sequencer Pattern Library (8 Bach Fugues + 5 Classic IDM + 20 Video Games + 12 TV Shows = 45)

enum class KerfPatternCategory(val label: String) {
    BACH("BACH"),
    IDM("IDM"),
    GAMES("GAMES"),
    TV("TV"),
}

data class KerfMelodyStep(
    val note: Int?,
    val bassNote: Int? = null,
    val velocity: Float = 0.85f,
    val morph: Boolean = false,
    val cut: Boolean = false,
)

enum class KerfPatternPreset(
    val category: KerfPatternCategory,
    val displayName: String,
    val shortLabel: String,
    val defaultBpm: Float,
) {
    // 8 Bach Fugues
    BACH_C_MINOR_FUGUE(KerfPatternCategory.BACH, "Bach · C Min Fugue", "BWV 847", 94f),
    BACH_LITTLE_G_MINOR(KerfPatternCategory.BACH, "Bach · Little G Min", "BWV 578", 102f),
    BACH_D_MINOR_TOCCATA(KerfPatternCategory.BACH, "Bach · D Min Fugue", "BWV 565", 112f),
    BACH_INVENTION_13(KerfPatternCategory.BACH, "Bach · Inv. 13 A Min", "BWV 784", 104f),
    BACH_C_MAJOR_FUGUE(KerfPatternCategory.BACH, "Bach · C Maj BWV 846", "BWV 846", 86f),
    BACH_G_MINOR_WTC(KerfPatternCategory.BACH, "Bach · G Min BWV 861", "BWV 861", 84f),
    BACH_ART_OF_FUGUE(KerfPatternCategory.BACH, "Bach · Art of Fugue", "BWV 1080", 82f),
    BACH_E_MINOR_FUGUE(KerfPatternCategory.BACH, "Bach · E Min BWV 855", "BWV 855", 108f),

    // 5 Classic IDM (Aphex Twin)
    APHEX_AVRIL(KerfPatternCategory.IDM, "IDM · Avril 14th", "AVRIL", 78f),
    APHEX_XTAL(KerfPatternCategory.IDM, "IDM · Xtal", "XTAL", 126f),
    APHEX_ALBERTO(KerfPatternCategory.IDM, "IDM · Alberto", "ALBERTO", 94f),
    APHEX_FLIM(KerfPatternCategory.IDM, "IDM · Flim", "FLIM", 136f),
    APHEX_HELIOSPHAN(KerfPatternCategory.IDM, "IDM · Heliosphan", "HELIOS", 130f),

    // 20 Classic Video Game Melodies
    GAME_MARIO_OVERWORLD(KerfPatternCategory.GAMES, "Mario · Overworld", "MARIO", 100f),
    GAME_MARIO_UNDERGROUND(KerfPatternCategory.GAMES, "Mario · Underground", "UNDERGRD", 104f),
    GAME_ZELDA_OVERWORLD(KerfPatternCategory.GAMES, "Zelda · Overworld", "ZELDA", 118f),
    GAME_ZELDA_LOST_WOODS(KerfPatternCategory.GAMES, "Zelda · Lost Woods", "LOST WDS", 126f),
    GAME_TETRIS(KerfPatternCategory.GAMES, "Tetris · Korobeiniki", "TETRIS", 132f),
    GAME_PAC_MAN(KerfPatternCategory.GAMES, "Pac-Man · Theme", "PAC-MAN", 116f),
    GAME_SONIC_GREEN_HILL(KerfPatternCategory.GAMES, "Sonic · Green Hill", "SONIC", 118f),
    GAME_METROID_BRINSTAR(KerfPatternCategory.GAMES, "Metroid · Brinstar", "METROID", 110f),
    GAME_CASTLEVANIA(KerfPatternCategory.GAMES, "Castlevania · Vampire", "VAMPIRE", 124f),
    GAME_MEGA_MAN_WILY(KerfPatternCategory.GAMES, "Mega Man · Dr. Wily", "WILY", 134f),
    GAME_FINAL_FANTASY(KerfPatternCategory.GAMES, "Final Fantasy · Prelude", "FF HARP", 106f),
    GAME_CHRONO_TRIGGER(KerfPatternCategory.GAMES, "Chrono · Corridors", "CHRONO", 96f),
    GAME_LAVENDER_TOWN(KerfPatternCategory.GAMES, "Pokemon · Lavender", "LAVENDER", 112f),
    GAME_MINECRAFT_SWEDEN(KerfPatternCategory.GAMES, "Minecraft · Sweden", "SWEDEN", 74f),
    GAME_MORTAL_KOMBAT(KerfPatternCategory.GAMES, "Mortal Kombat · Theme", "KOMBAT", 134f),
    GAME_DOOM_E1M1(KerfPatternCategory.GAMES, "DOOM · E1M1 Gate", "DOOM", 138f),
    GAME_GUILE_THEME(KerfPatternCategory.GAMES, "Street Fighter · Guile", "GUILE", 116f),
    GAME_HALO_CHANT(KerfPatternCategory.GAMES, "Halo · Main Theme", "HALO", 86f),
    GAME_MEGALOVANIA(KerfPatternCategory.GAMES, "Undertale · Megalovania", "MEGALO", 120f),
    GAME_KIRBY_GREENS(KerfPatternCategory.GAMES, "Kirby · Green Greens", "KIRBY", 124f),

    // 12 Classic TV Show Melodies
    TV_TWIN_PEAKS(KerfPatternCategory.TV, "Twin Peaks · Main", "TWIN PKS", 88f),
    TV_STRANGER_THINGS(KerfPatternCategory.TV, "Stranger Things", "STRANGER", 84f),
    TV_X_FILES(KerfPatternCategory.TV, "The X-Files", "X-FILES", 118f),
    TV_DOCTOR_WHO(KerfPatternCategory.TV, "Doctor Who", "DR WHO", 124f),
    TV_SIMPSONS(KerfPatternCategory.TV, "The Simpsons", "SIMPSONS", 128f),
    TV_SEINFELD(KerfPatternCategory.TV, "Seinfeld · Bass", "SEINFELD", 112f),
    TV_GAME_OF_THRONES(KerfPatternCategory.TV, "Game of Thrones", "THRONES", 126f),
    TV_SUCCESSION(KerfPatternCategory.TV, "Succession · Main", "SUCCESSN", 92f),
    TV_PINK_PANTHER(KerfPatternCategory.TV, "Pink Panther", "PANTHER", 110f),
    TV_MISSION_IMPOSSIBLE(KerfPatternCategory.TV, "Mission Impossible", "MISSION", 132f),
    TV_KNIGHT_RIDER(KerfPatternCategory.TV, "Knight Rider", "KNIGHT", 116f),
    TV_THE_OFFICE(KerfPatternCategory.TV, "The Office", "OFFICE", 120f);

    val stepsPerBeat: Double = 4.0

    val lcdCode: String
        get() = when (category) {
            KerfPatternCategory.BACH -> "bCH${ordinal + 1}"
            KerfPatternCategory.IDM -> "Idn${ordinal - 7}"
            KerfPatternCategory.GAMES -> String.format(Locale.US, "G-%02d", ordinal - 12)
            KerfPatternCategory.TV -> String.format(Locale.US, "t-%02d", ordinal - 32)
        }

    val pitchClasses: Set<Int> by lazy {
        buildSet {
            for (step in melodySteps) {
                step.note?.let { add(((it % 12) + 12) % 12) }
                step.bassNote?.let { add(((it % 12) + 12) % 12) }
            }
        }
    }

    val melodySteps: List<KerfMelodyStep> by lazy {
        when (this) {
            // 8 Bach Fugues
            BACH_C_MINOR_FUGUE -> makeSteps(
                listOf(72, 71, 72, 67, 68, 72, 71, 72, 74, 67, 72, 71, 72, 74, 65, 67,
                    68, 67, 65, 63, 65, 63, 62, 60, 62, 60, 59, 60, 62, 55, 60, 63),
                listOf(48, null, null, null, null, null, null, null, 55, null, null, null, null, null, 53, null,
                    56, null, null, null, 53, null, null, null, 55, null, null, null, null, 43, 48, null),
            )

            BACH_LITTLE_G_MINOR -> makeSteps(
                listOf(67, null, 74, null, 70, null, 69, 67, 70, 69, 67, 66, 69, null, 62, null,
                    67, 62, 69, 62, 70, 69, 67, 69, 62, 67, 62, 69, 62, 70, 69, 67),
                listOf(43, null, null, null, 46, null, null, null, 50, null, null, null, 50, null, 38, null,
                    43, null, null, null, 46, null, null, null, 50, null, null, null, null, 43, null, null),
            )

            BACH_D_MINOR_TOCCATA -> makeSteps(
                listOf(69, 67, 69, null, null, null, 67, 65, 64, 62, 61, null, 62, null, null, null,
                    69, 67, 69, 65, 69, 64, 69, 62, 69, 61, 69, 62, 69, 64, 65, 67),
                listOf(38, null, null, null, null, null, null, null, 45, null, null, null, 38, null, null, null,
                    50, null, null, null, 45, null, null, null, 45, null, null, null, 50, null, null, null),
            )

            BACH_INVENTION_13 -> makeSteps(
                listOf(null, 64, 69, 72, 71, 64, 71, 74, 72, 76, 68, 76, 69, 64, 60, 64,
                    65, 69, 74, 77, 76, 74, 72, 71, 72, 69, 68, 71, 69, 64, 60, 57),
                listOf(45, null, null, null, 44, null, null, null, 45, null, 52, null, 57, null, null, null,
                    50, null, null, null, 52, null, null, null, 45, null, 40, null, 45, null, null, null),
            )

            BACH_C_MAJOR_FUGUE -> makeSteps(
                listOf(null, 60, 62, 64, 65, null, 67, 65, 64, 69, 62, 67, null, 65, 64, 62,
                    64, 67, 69, 71, 72, null, 74, 72, 71, 69, 67, 65, 64, 62, 60, null),
                listOf(48, null, null, null, 53, null, 48, null, 52, null, 50, 43, null, null, 48, null,
                    55, null, null, null, 48, null, 50, null, 43, null, 48, null, 52, 55, 48, null),
            )

            BACH_G_MINOR_WTC -> makeSteps(
                listOf(null, 62, 63, 62, 67, null, 66, 67, 69, 67, 66, 67, 62, null, 70, 69,
                    67, 65, 63, 62, 63, 65, 67, 69, 70, null, 69, 67, 66, 69, 67, null),
                listOf(43, null, null, null, 46, null, 50, null, 43, null, 50, null, 46, null, 43, null,
                    48, null, 50, null, 51, null, 48, null, 46, null, 50, null, 38, null, 43, null),
            )

            BACH_ART_OF_FUGUE -> makeSteps(
                listOf(62, null, 69, null, 65, null, 62, null, 61, null, 62, 64, 65, null, 64, 62,
                    69, null, 74, null, 72, null, 70, 69, 67, 65, 64, 62, 61, 64, 62, null),
                listOf(38, null, null, null, 45, null, null, null, 45, null, null, null, 50, null, 48, null,
                    45, null, 50, null, 48, null, 46, null, 43, null, 45, null, 33, null, 38, null),
            )

            BACH_E_MINOR_FUGUE -> makeSteps(
                listOf(64, 67, 71, 69, 71, 68, 69, 67, 66, 67, 64, 66, 63, 64, 59, 64,
                    67, 71, 76, 75, 76, 72, 71, 69, 67, 66, 64, 63, 64, 66, 67, 64),
                listOf(40, null, null, null, 47, null, null, null, 45, null, 43, null, 47, null, 40, null,
                    52, null, 48, null, 47, null, 45, null, 43, null, 47, null, 40, null, 47, null),
            )

            // 5 Classic IDM (Aphex Twin)
            APHEX_AVRIL -> makeSteps(
                listOf(68, null, 75, null, 72, null, 70, 68, 65, null, 72, null, 68, null, null, null,
                    61, null, 68, null, 65, null, 63, 61, 63, null, 70, null, 67, null, 63, null),
                listOf(44, null, 51, null, 56, null, null, null, 41, null, 48, null, 53, null, null, null,
                    37, null, 44, null, 49, null, null, null, 39, null, 46, null, 51, null, null, null),
            )

            APHEX_XTAL -> makeSteps(
                listOf(73, null, null, 69, null, 71, null, 66, null, null, 69, null, 71, null, 73, null,
                    76, null, null, 73, null, 71, null, 69, null, null, 66, null, 64, null, 66, null),
                listOf(42, null, 54, null, null, null, 42, null, 38, null, 50, null, null, null, 40, null,
                    45, null, 57, null, null, null, 40, null, 42, null, 49, null, 54, null, null, null),
                morphSteps = setOf(0, 12, 16),
            )

            APHEX_ALBERTO -> makeSteps(
                listOf(72, null, null, 68, null, null, 67, null, 65, null, 68, null, 67, null, null, null,
                    70, null, null, 67, null, null, 65, null, 63, null, 67, null, 65, null, null, null),
                listOf(41, null, null, 41, null, 48, null, null, 37, null, null, 37, null, 44, null, null,
                    39, null, null, 39, null, 46, null, null, 41, null, 48, null, 41, null, null, null),
                morphSteps = setOf(6, 22),
                cutSteps = setOf(28),
            )

            APHEX_FLIM -> makeSteps(
                listOf(67, 70, 75, 77, 79, null, 77, 75, 74, 70, 65, 70, 74, null, 72, 70,
                    72, 67, 63, 67, 72, 74, 75, null, 70, 68, 67, 65, 67, null, 63, null),
                listOf(51, null, null, null, null, null, null, null, 46, null, null, null, null, null, null, null,
                    48, null, null, null, null, null, null, null, 44, null, null, null, 46, null, null, null),
                morphSteps = setOf(4, 22),
            )

            APHEX_HELIOSPHAN -> makeSteps(
                listOf(74, 69, 65, 69, 72, 69, 65, 67, 69, 65, 62, 65, 67, 65, 64, 67,
                    70, 65, 62, 65, 69, 65, 60, 65, 67, 64, 60, 64, 69, 67, 64, 61),
                listOf(38, null, null, 50, null, null, 38, null, 36, null, null, 48, null, null, 36, null,
                    34, null, null, 46, null, null, 33, null, 31, null, null, 43, null, null, 33, null),
                morphSteps = setOf(0, 16),
                cutSteps = setOf(12, 28),
            )

            // 20 Classic Video Game Melodies
            GAME_MARIO_OVERWORLD -> makeSteps(
                listOf(76, 76, null, 76, null, 72, 76, null, 79, null, null, null, 67, null, null, null,
                    72, null, null, 67, null, null, 64, null, null, 69, null, 71, null, 70, 69, null),
                listOf(50, 50, null, 50, null, 50, 50, null, 55, null, null, null, 43, null, null, null,
                    48, null, null, 43, null, null, 40, null, null, 45, null, 47, null, 46, 45, null),
            )

            GAME_MARIO_UNDERGROUND -> makeSteps(
                listOf(60, 72, 57, 69, 58, 70, null, null, null, null, null, null, null, null, null, null,
                    53, 65, 50, 62, 51, 63, null, null, null, null, 63, 62, 61, 60, null, null),
                listOf(48, 60, 45, 57, 46, 58, null, null, null, null, null, null, null, null, null, null,
                    41, 53, 38, 50, 39, 51, null, null, null, null, null, null, null, 48, null, null),
            )

            GAME_ZELDA_OVERWORLD -> makeSteps(
                listOf(70, null, null, 65, null, null, 70, 70, 72, 74, 75, 77, null, null, null, null,
                    77, null, 77, 78, 80, 82, null, null, 82, 80, 78, 80, 78, 77, null, null),
                listOf(46, null, null, 46, null, 46, 46, null, 44, null, null, 44, null, 44, 44, null,
                    42, null, null, 42, null, 42, 42, null, 46, null, 44, null, 42, 41, null, null),
            )

            GAME_ZELDA_LOST_WOODS -> makeSteps(
                listOf(65, 69, 71, null, 65, 69, 71, null, 65, 69, 71, 76, 74, null, 71, 72,
                    71, 67, 64, null, null, null, 62, 64, 67, 64, null, null, null, null, null, null),
                listOf(41, null, 48, null, 41, null, 48, null, 43, null, 50, null, 43, null, 50, null,
                    40, null, 47, null, 40, null, 47, null, 45, null, 52, null, 45, null, 52, null),
            )

            GAME_TETRIS -> makeSteps(
                listOf(76, null, 71, 72, 74, null, 72, 71, 69, null, 69, 72, 76, null, 74, 72,
                    71, null, null, 72, 74, null, 76, null, 72, null, 69, null, 69, null, null, null),
                listOf(40, 52, 40, 52, 40, 52, 40, 52, 45, 57, 45, 57, 45, 57, 45, 57,
                    44, 56, 44, 56, 40, 52, 40, 52, 45, 57, 45, 57, 45, null, 52, null),
            )

            GAME_PAC_MAN -> makeSteps(
                listOf(59, 71, 66, 63, 71, 66, 63, null, 60, 72, 67, 64, 72, 67, 64, null,
                    59, 71, 66, 63, 71, 66, 63, null, 63, 64, 65, 66, 67, 68, 69, 71),
                listOf(47, null, null, null, 47, null, null, null, 48, null, null, null, 48, null, null, null,
                    47, null, null, null, 47, null, null, null, 43, null, 45, null, 47, null, 47, null),
            )

            GAME_SONIC_GREEN_HILL -> makeSteps(
                listOf(null, 72, 69, 72, 71, 72, 71, 67, null, 69, 76, 74, 72, 71, 72, 71,
                    67, null, 72, 69, 72, 71, 72, 71, 67, null, 69, 69, 65, 69, 67, null),
                listOf(48, null, 48, 55, 48, null, 55, null, 45, null, 45, 52, 45, null, 52, null,
                    41, null, 41, 48, 41, null, 48, null, 43, null, 43, 50, 43, null, 50, null),
            )

            GAME_METROID_BRINSTAR -> makeSteps(
                listOf(64, null, 67, 71, 76, null, 74, 71, 72, null, 71, 69, 67, null, 66, null,
                    64, null, 71, 74, 79, null, 78, 74, 76, null, 71, 69, 67, null, 64, null),
                listOf(40, 40, null, 47, 40, 40, null, 47, 48, 48, null, 43, 47, 47, null, 42,
                    40, 40, null, 47, 43, 43, null, 50, 40, 40, null, 47, 40, null, 40, null),
            )

            GAME_CASTLEVANIA -> makeSteps(
                listOf(69, 70, 69, 67, 65, 64, 62, 61, 62, null, 65, null, 69, null, 74, null,
                    73, 74, 73, 70, 69, 67, 65, 64, 65, null, 69, null, 62, null, 62, null),
                listOf(38, 50, 38, 50, 38, 50, 38, 50, 46, 58, 46, 58, 45, 57, 45, 57,
                    45, 57, 45, 57, 43, 55, 43, 55, 41, 53, 45, 57, 38, null, 38, null),
            )

            GAME_MEGA_MAN_WILY -> makeSteps(
                listOf(61, 61, 61, 64, 66, null, 68, 66, 64, null, 61, 64, 66, null, 68, null,
                    73, 73, 73, 71, 68, null, 66, 68, 64, null, 66, 64, 61, null, 61, null),
                listOf(37, 49, 37, 49, 37, 49, 37, 49, 45, 57, 45, 57, 47, 59, 47, 59,
                    37, 49, 37, 49, 42, 54, 42, 54, 44, 56, 44, 56, 37, null, 49, null),
            )

            GAME_FINAL_FANTASY -> makeSteps(
                listOf(48, 50, 52, 55, 60, 62, 64, 67, 72, 74, 76, 79, 76, 74, 72, 67,
                    45, 47, 48, 52, 57, 59, 60, 64, 69, 71, 72, 76, 72, 71, 69, 64),
                listOf(36, null, null, null, null, null, null, null, 48, null, null, null, null, null, null, null,
                    33, null, null, null, null, null, null, null, 45, null, null, null, null, null, null, null),
            )

            GAME_CHRONO_TRIGGER -> makeSteps(
                listOf(73, null, 71, 69, 66, null, 69, 71, 73, null, 76, 73, 71, null, 69, null,
                    66, null, 69, 71, 73, null, 76, 78, 76, null, 73, 71, 69, null, 66, null),
                listOf(42, null, 49, null, 54, null, 49, null, 38, null, 45, null, 50, null, 45, null,
                    40, null, 47, null, 52, null, 47, null, 42, null, 49, null, 54, null, 49, null),
            )

            GAME_LAVENDER_TOWN -> makeSteps(
                listOf(72, null, 79, null, 83, null, 78, null, 72, null, 79, null, 83, null, 78, null,
                    72, null, 79, null, 83, null, 78, null, 72, null, 79, null, 83, null, 78, null),
                listOf(67, null, null, null, 67, null, null, null, 64, null, null, null, 64, null, null, null,
                    67, null, 66, null, 64, null, 59, null, 61, null, null, null, 64, null, null, null),
            )

            GAME_MINECRAFT_SWEDEN -> makeSteps(
                listOf(69, null, null, null, 73, null, null, null, 76, null, null, 73, 71, null, null, null,
                    69, null, null, null, 66, null, null, null, 68, null, null, 69, 73, null, null, null),
                listOf(45, null, 52, null, 57, null, null, null, 42, null, 49, null, 54, null, null, null,
                    38, null, 45, null, 50, null, null, null, 40, null, 47, null, 52, null, null, null),
            )

            GAME_MORTAL_KOMBAT -> makeSteps(
                listOf(69, 69, 72, 69, 74, 69, 76, 74, 72, 72, 76, 72, 79, 72, 76, 72,
                    67, 67, 71, 67, 72, 67, 74, 72, 65, 65, 69, 65, 72, 65, 72, 71),
                listOf(45, null, 45, null, 45, null, 45, null, 48, null, 48, null, 48, null, 48, null,
                    43, null, 43, null, 43, null, 43, null, 41, null, 41, null, 41, null, 43, null),
            )

            GAME_DOOM_E1M1 -> makeSteps(
                listOf(52, 52, 64, 52, 52, 62, 52, 52, 60, 52, 52, 58, 52, 52, 59, 60,
                    52, 52, 64, 52, 52, 62, 52, 52, 60, 52, 52, 58, null, null, null, null),
                listOf(40, 40, 52, 40, 40, 50, 40, 40, 48, 40, 40, 46, 40, 40, 47, 48,
                    40, 40, 52, 40, 40, 50, 40, 40, 48, 40, 40, 46, null, null, null, null),
            )

            GAME_GUILE_THEME -> makeSteps(
                listOf(75, null, 75, 74, null, 74, 75, null, null, 74, 75, null, 77, null, 75, null,
                    74, null, 74, 72, null, 72, 74, null, null, 70, 72, null, 75, null, 74, null),
                listOf(48, null, 48, null, 55, null, 48, null, 44, null, 44, null, 51, null, 44, null,
                    46, null, 46, null, 53, null, 46, null, 43, null, 43, null, 50, null, 46, null),
            )

            GAME_HALO_CHANT -> makeSteps(
                listOf(64, null, 66, null, 67, null, 66, null, 69, null, 67, null, 66, null, 64, null,
                    71, null, 73, null, 74, null, 73, null, 71, null, 69, null, 66, null, 64, null),
                listOf(40, null, null, null, 47, null, null, null, 45, null, null, null, 47, null, 40, null,
                    47, null, null, null, 50, null, null, null, 45, null, null, null, 47, null, 40, null),
            )

            GAME_MEGALOVANIA -> makeSteps(
                listOf(62, 62, 74, null, 69, null, null, 68, null, 67, null, 65, null, 62, 65, 67,
                    60, 60, 74, null, 69, null, null, 68, null, 67, null, 65, null, 62, 65, 67),
                listOf(38, null, 50, null, 38, null, 45, null, 38, null, 45, null, 38, null, 41, 43,
                    36, null, 48, null, 36, null, 43, null, 34, null, 46, null, 33, null, 45, null),
            )

            GAME_KIRBY_GREENS -> makeSteps(
                listOf(67, 71, 74, 79, 76, 74, 71, 67, 69, 72, 76, 74, 72, 71, 69, null,
                    67, 71, 74, 79, 81, 79, 76, 74, 71, 74, 72, 69, 67, null, 67, null),
                listOf(43, null, 50, null, 43, null, 50, null, 48, null, 55, null, 50, null, 57, null,
                    43, null, 50, null, 48, null, 55, null, 50, null, 45, null, 43, null, 43, null),
            )

            // 12 Classic TV Show Melodies
            TV_TWIN_PEAKS -> makeSteps(
                listOf(65, null, 69, null, 72, null, 74, null, 76, null, 77, null, 76, null, 72, null,
                    69, null, 72, null, 74, null, 72, null, 69, null, 67, null, 65, null, null, null),
                listOf(41, null, 48, null, 53, null, 48, null, 38, null, 45, null, 50, null, 45, null,
                    46, null, 53, null, 48, null, 55, null, 41, null, 48, null, 53, null, 48, null),
            )

            TV_STRANGER_THINGS -> makeSteps(
                listOf(60, 64, 67, 71, 72, 71, 67, 64, 60, 64, 67, 71, 72, 71, 67, 64,
                    60, 64, 67, 71, 72, 71, 67, 64, 60, 64, 67, 71, 72, 71, 67, 64),
                listOf(36, null, null, null, null, null, null, null, 36, null, null, null, null, null, null, null,
                    35, null, null, null, null, null, null, null, 33, null, null, null, 31, null, null, null),
            )

            TV_X_FILES -> makeSteps(
                listOf(69, null, 76, null, 74, null, 76, null, 79, null, 76, null, null, null, null, null,
                    69, null, 76, null, 74, null, 76, null, 81, null, 76, null, null, null, null, null),
                listOf(45, 52, 57, 52, 45, 52, 57, 52, 45, 52, 57, 52, 45, 52, 57, 52,
                    41, 48, 53, 48, 43, 50, 55, 50, 45, 52, 57, 52, 45, 52, 57, 52),
            )

            TV_DOCTOR_WHO -> makeSteps(
                listOf(null, null, 71, null, 76, null, 79, null, 78, null, 74, null, 71, null, null, null,
                    null, null, 71, null, 74, null, 76, null, 71, null, 67, null, 64, null, null, null),
                listOf(40, 40, 40, null, 40, 40, 40, null, 43, 43, 43, null, 47, 47, 47, null,
                    40, 40, 40, null, 43, 43, 43, null, 45, 45, 45, null, 40, 40, 40, null),
            )

            TV_SIMPSONS -> makeSteps(
                listOf(60, null, null, 64, null, 66, null, 69, 67, null, null, 64, null, 60, null, 57,
                    54, 54, 54, 55, null, null, 54, 54, 54, 55, 58, 60, null, null, null, null),
                listOf(48, null, null, 48, null, 48, null, 48, 48, null, null, 48, null, 48, null, 45,
                    42, 42, 42, 43, null, null, 42, 42, 42, 43, 46, 48, null, null, null, null),
            )

            TV_SEINFELD -> makeSteps(
                listOf(40, null, 43, 45, null, 46, 45, 43, 40, null, 47, null, 45, 43, 40, null,
                    43, null, 46, 48, null, 50, 48, 46, 43, null, 45, null, 43, 40, 38, null),
                listOf(40, null, null, null, 52, null, null, null, 40, null, 55, null, null, null, 40, null,
                    43, null, null, null, 55, null, null, null, 43, null, 52, null, null, null, 38, null),
            )

            TV_GAME_OF_THRONES -> makeSteps(
                listOf(67, null, null, 60, null, null, 63, 65, 67, null, null, 60, null, null, 63, 65,
                    62, null, null, 55, null, null, 58, 60, 62, null, null, 55, null, null, 58, 60),
                listOf(36, null, null, 48, null, null, 43, null, 36, null, null, 48, null, null, 43, null,
                    43, null, null, 38, null, null, 46, null, 43, null, null, 38, null, null, 43, null),
            )

            TV_SUCCESSION -> makeSteps(
                listOf(72, 71, 67, 68, 67, 63, 62, 60, 72, 71, 67, 68, 74, 72, 71, 67,
                    75, 74, 72, 71, 72, 68, 67, 63, 62, 63, 65, 67, 68, 67, 62, 60),
                listOf(36, null, null, null, 48, null, null, null, 36, null, null, null, 43, null, null, null,
                    44, null, null, null, 41, null, null, null, 43, null, null, null, 31, null, 36, null),
            )

            TV_PINK_PANTHER -> makeSteps(
                listOf(63, 64, null, null, 66, 67, null, null, 63, 64, null, 66, 67, null, 72, 71,
                    null, 64, 67, null, 71, null, 70, null, 69, 67, 64, 62, 64, null, null, null),
                listOf(40, null, null, null, 40, null, null, null, 40, null, null, null, 40, null, 47, null,
                    40, null, 43, null, 47, null, 46, null, 45, null, 43, null, 40, null, null, null),
            )

            TV_MISSION_IMPOSSIBLE -> makeSteps(
                listOf(70, null, null, 72, null, null, 74, null, 70, null, null, 67, null, null, 65, null,
                    70, null, null, 72, null, null, 74, null, 75, null, null, 74, null, 72, 70, null),
                listOf(43, null, null, 43, null, null, 46, null, 48, null, 43, null, null, 43, null, null,
                    41, null, 42, null, 43, null, null, 43, null, null, 46, null, 48, null, 43, null),
            )

            TV_KNIGHT_RIDER -> makeSteps(
                listOf(66, 67, 66, 73, 66, 67, 66, 73, 66, 67, 66, 71, 69, 67, 66, null,
                    66, 67, 66, 74, 73, 71, 69, 67, 66, 67, 66, 64, 66, null, 66, null),
                listOf(42, 42, 42, 42, 42, 42, 42, 42, 43, 43, 43, 43, 40, 40, 42, 42,
                    42, 42, 42, 42, 47, 47, 45, 45, 43, 43, 40, 40, 42, null, 42, null),
            )

            TV_THE_OFFICE -> makeSteps(
                listOf(79, null, 74, 71, 74, null, 79, null, 76, null, 72, 69, 72, null, 76, null,
                    74, null, 71, 67, 71, null, 74, null, 72, 71, 69, 67, 69, null, 67, null),
                listOf(43, null, 50, null, 43, null, 50, null, 48, null, 55, null, 48, null, 55, null,
                    40, null, 47, null, 40, null, 47, null, 48, null, 50, null, 43, null, 43, null),
            )
        }
    }

    companion object {
        fun fromOrdinal(ord: Int): KerfPatternPreset = entries.getOrElse(ord) { BACH_C_MINOR_FUGUE }

        fun presetsIn(category: KerfPatternCategory): List<KerfPatternPreset> =
            entries.filter { it.category == category }

        private fun makeSteps(
            melody: List<Int?>,
            bass: List<Int?>,
            morphSteps: Set<Int> = emptySet(),
            cutSteps: Set<Int> = emptySet(),
        ): List<KerfMelodyStep> {
            val count = max(melody.size, bass.size)
            return List(count) { i ->
                val m = melody.getOrNull(i)
                val b = bass.getOrNull(i)
                val vel = when {
                    i % 4 == 0 -> 0.94f
                    i % 2 == 0 -> 0.86f
                    else -> 0.78f
                }
                KerfMelodyStep(
                    note = m,
                    bassNote = b,
                    velocity = vel,
                    morph = i in morphSteps,
                    cut = i in cutSteps,
                )
            }
        }
    }
}

// MARK: - 8 Reorderable FX Units (3 Knobs Each)

enum class KerfFXType(
    val displayName: String,
    val shortCode: String,
    val knob1: String,
    val knob2: String,
    val knob3: String,
    val defaultEnabled: Boolean,
    val defaultP1: Float,
    val defaultP2: Float,
    val defaultP3: Float,
) {
    DISTORTION("Distortion", "DIST", "DRIVE", "TONE", "MIX", false, 0.45f, 0.62f, 0.55f),
    REVERB("Reverb", "REVB", "DECAY", "DAMP", "MIX", true, 0.52f, 0.42f, 0.28f),
    REVERSE_BLOOM("Reverse Bloom", "BLOM", "SWELL", "SIZE", "MIX", false, 0.58f, 0.64f, 0.46f),
    DELAY("Delay", "DLAY", "TIME", "FDBK", "MIX", false, 0.44f, 0.42f, 0.34f),
    PHASER("Phaser", "PHSR", "RATE", "DEPTH", "FDBK", false, 0.34f, 0.68f, 0.46f),
    FLANGER("Flanger", "FLNG", "RATE", "DEPTH", "FDBK", false, 0.28f, 0.60f, 0.42f),
    BITCRUSH("Bitcrush", "CRSH", "BITS", "RATE", "MIX", false, 0.42f, 0.36f, 0.55f),
    CHORUS("Chorus", "CHOR", "RATE", "DEPTH", "MIX", false, 0.36f, 0.58f, 0.45f);
}

data class KerfFXSlotState(
    val type: KerfFXType,
    val isEnabled: Boolean,
    val p1: Float,
    val p2: Float,
    val p3: Float,
) {
    fun withKnob(knob: Int, value: Float): KerfFXSlotState {
        val c = value.coerceIn(0f, 1f)
        return when (knob) {
            0 -> copy(p1 = c)
            1 -> copy(p2 = c)
            else -> copy(p3 = c)
        }
    }

    companion object {
        fun defaults(): List<KerfFXSlotState> = KerfFXType.entries.map { fx ->
            KerfFXSlotState(
                type = fx,
                isEnabled = fx.defaultEnabled,
                p1 = fx.defaultP1,
                p2 = fx.defaultP2,
                p3 = fx.defaultP3,
            )
        }
    }
}

// MARK: - Complete Bluetooth MIDI CC Target Map (All Synth + FX Parameters)

enum class KerfMidiTarget(
    val displayName: String,
    val defaultCC: Int,
    val isFx: Boolean = false,
) {
    VOLUME("Master Volume", 7),
    STRIKE("Strike", 74),
    BORE("Bore", 71),
    DRIFT("Drift (Mod)", 1),
    DECAY("Note Decay", 72),
    BPM("Tempo (BPM)", 20),
    WAVE_FAMILY("Wave Family", 21),
    SCALE("Scale", 22),
    PATTERN("Sequencer Pattern", 23),
    SEQUENCER_RUN("Sequencer Run", 24),
    BLOCK_SCULPT_POS("Carve Position X", 25),
    BLOCK_SCULPT_DEPTH("Carve Depth Y", 26),

    FX_DISTORTION_ON("Distortion On/Off", 30, true),
    FX_DISTORTION_P1("Distortion Drive", 31, true),
    FX_DISTORTION_P2("Distortion Tone", 32, true),
    FX_DISTORTION_P3("Distortion Mix", 33, true),
    FX_REVERB_ON("Reverb On/Off", 34, true),
    FX_REVERB_P1("Reverb Decay", 35, true),
    FX_REVERB_P2("Reverb Damp", 36, true),
    FX_REVERB_P3("Reverb Mix", 37, true),
    FX_REVERSE_BLOOM_ON("Reverse Bloom On/Off", 38, true),
    FX_REVERSE_BLOOM_P1("Reverse Bloom Swell", 39, true),
    FX_REVERSE_BLOOM_P2("Reverse Bloom Size", 40, true),
    FX_REVERSE_BLOOM_P3("Reverse Bloom Mix", 41, true),
    FX_DELAY_ON("Delay On/Off", 42, true),
    FX_DELAY_P1("Delay Time", 43, true),
    FX_DELAY_P2("Delay Feedback", 44, true),
    FX_DELAY_P3("Delay Mix", 45, true),
    FX_PHASER_ON("Phaser On/Off", 46, true),
    FX_PHASER_P1("Phaser Rate", 47, true),
    FX_PHASER_P2("Phaser Depth", 48, true),
    FX_PHASER_P3("Phaser Feedback", 49, true),
    FX_FLANGER_ON("Flanger On/Off", 50, true),
    FX_FLANGER_P1("Flanger Rate", 51, true),
    FX_FLANGER_P2("Flanger Depth", 52, true),
    FX_FLANGER_P3("Flanger Feedback", 53, true),
    FX_BITCRUSH_ON("Bitcrush On/Off", 54, true),
    FX_BITCRUSH_P1("Bitcrush Bits", 55, true),
    FX_BITCRUSH_P2("Bitcrush Rate", 56, true),
    FX_BITCRUSH_P3("Bitcrush Mix", 57, true),
    FX_CHORUS_ON("Chorus On/Off", 58, true),
    FX_CHORUS_P1("Chorus Rate", 59, true),
    FX_CHORUS_P2("Chorus Depth", 60, true),
    FX_CHORUS_P3("Chorus Mix", 61, true);
}

// MARK: - Lock-Free Real-Time 8-FX Stereo Chain Processor

private class FXCombFilter(length: Int) {
    private val buf = DoubleArray(max(16, length))
    private var idx = 0
    private var filterStore = 0.0

    fun clear() {
        buf.fill(0.0)
        idx = 0
        filterStore = 0.0
    }

    fun process(x: Double, feedback: Double, damp: Double): Double {
        val out = buf[idx]
        filterStore = out * (1.0 - damp) + filterStore * damp
        buf[idx] = x + filterStore * feedback
        idx++
        if (idx >= buf.size) idx = 0
        return out
    }
}

private class FXAllpassDelay(length: Int) {
    private val buf = DoubleArray(max(8, length))
    private var idx = 0

    fun clear() {
        buf.fill(0.0)
        idx = 0
    }

    fun process(x: Double, coeff: Double = 0.5): Double {
        val delayed = buf[idx]
        val v = x + delayed * coeff
        buf[idx] = v
        idx++
        if (idx >= buf.size) idx = 0
        return delayed - v * coeff
    }
}

private class FXDelayLine(minSamples: Int) {
    private val size: Int
    private val mask: Int
    private val buf: DoubleArray
    private var writeIdx = 0

    init {
        var n = 64
        while (n < minSamples) n = n shl 1
        size = n
        mask = n - 1
        buf = DoubleArray(n)
    }

    fun clear() {
        buf.fill(0.0)
        writeIdx = 0
    }

    fun write(x: Double) {
        buf[writeIdx] = x
        writeIdx = (writeIdx + 1) and mask
    }

    fun read(delaySamples: Double): Double {
        val clamped = delaySamples.coerceIn(1.0, (size - 2).toDouble())
        val pos = writeIdx.toDouble() - clamped
        val i0 = floor(pos).toInt() and mask
        val i1 = (i0 + 1) and mask
        val frac = pos - floor(pos)
        return buf[i0] * (1.0 - frac) + buf[i1] * frac
    }
}

/**
 * Lock-free 8-slot reorderable stereo FX rack processed directly on the real-time audio thread.
 * Zero heap allocations per frame.
 */
class KerfFXChain(
    val sampleRate: Double = BrownBandCurve.SAMPLE_RATE,
) {
    companion object {
        val FX_COUNT = KerfFXType.entries.size
    }

    private val orderAtoms = AtomicIntegerArray(FX_COUNT)
    private val enabledAtoms = AtomicIntegerArray(FX_COUNT)
    private val paramAtoms = AtomicIntegerArray(FX_COUNT * 3)
    private val smoothParams = DoubleArray(FX_COUNT * 3)

    private var distToneL = 0.0
    private var distToneR = 0.0

    private val revCombsL: Array<FXCombFilter>
    private val revCombsR: Array<FXCombFilter>
    private val revApL: Array<FXAllpassDelay>
    private val revApR: Array<FXAllpassDelay>

    private val bloomSize: Int
    private val bloomMask: Int
    private val bloomBufL: DoubleArray
    private val bloomBufR: DoubleArray
    private var bloomWriteIdx = 0
    private var bloomGrainPhase = 0.0
    private val bloomApL: Array<FXAllpassDelay>
    private val bloomApR: Array<FXAllpassDelay>
    private var bloomFbL = 0.0
    private var bloomFbR = 0.0
    private var bloomLpL = 0.0
    private var bloomLpR = 0.0

    private val delayLineL = FXDelayLine((sampleRate * 1.1).toInt())
    private val delayLineR = FXDelayLine((sampleRate * 1.1).toInt())
    private var delayLpL = 0.0
    private var delayLpR = 0.0

    private var phaserPhase = 0.0
    private val phaserStateL = DoubleArray(6)
    private val phaserStateR = DoubleArray(6)
    private var phaserFbL = 0.0
    private var phaserFbR = 0.0

    private val flangerLineL = FXDelayLine((sampleRate * 0.03).toInt())
    private val flangerLineR = FXDelayLine((sampleRate * 0.03).toInt())
    private var flangerPhase = 0.0

    private var crushCounter = 0.0
    private var crushHoldL = 0.0
    private var crushHoldR = 0.0

    private val chorusLineL = FXDelayLine((sampleRate * 0.06).toInt())
    private val chorusLineR = FXDelayLine((sampleRate * 0.06).toInt())
    private var chorusPhase = 0.0

    @JvmField var outLeft = 0.0
    @JvmField var outRight = 0.0

    init {
        for (fx in KerfFXType.entries) {
            val idx = fx.ordinal
            orderAtoms.set(idx, idx)
            enabledAtoms.set(idx, if (fx.defaultEnabled) 1 else 0)
            paramAtoms.set(idx * 3 + 0, fx.defaultP1.toRawBits())
            paramAtoms.set(idx * 3 + 1, fx.defaultP2.toRawBits())
            paramAtoms.set(idx * 3 + 2, fx.defaultP3.toRawBits())
            smoothParams[idx * 3 + 0] = fx.defaultP1.toDouble()
            smoothParams[idx * 3 + 1] = fx.defaultP2.toDouble()
            smoothParams[idx * 3 + 2] = fx.defaultP3.toDouble()
        }

        val srScale = sampleRate / 44_100.0
        revCombsL = arrayOf(1116, 1188, 1277, 1356).map { FXCombFilter((it * srScale).toInt()) }.toTypedArray()
        revCombsR = arrayOf(1139, 1211, 1300, 1379).map { FXCombFilter((it * srScale).toInt()) }.toTypedArray()
        revApL = arrayOf(556, 441).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()
        revApR = arrayOf(579, 464).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()

        var bSize = 1024
        while (bSize < (sampleRate * 1.8).toInt()) bSize = bSize shl 1
        bloomSize = bSize
        bloomMask = bSize - 1
        bloomBufL = DoubleArray(bSize)
        bloomBufR = DoubleArray(bSize)
        bloomApL = arrayOf(313, 617, 941).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()
        bloomApR = arrayOf(337, 643, 977).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()
    }

    fun syncSlots(slots: List<KerfFXSlotState>) {
        val count = min(slots.size, FX_COUNT)
        for (i in 0 until count) {
            val s = slots[i]
            val idx = s.type.ordinal
            orderAtoms.set(i, idx)
            enabledAtoms.set(idx, if (s.isEnabled) 1 else 0)
            paramAtoms.set(idx * 3 + 0, s.p1.coerceIn(0f, 1f).toRawBits())
            paramAtoms.set(idx * 3 + 1, s.p2.coerceIn(0f, 1f).toRawBits())
            paramAtoms.set(idx * 3 + 2, s.p3.coerceIn(0f, 1f).toRawBits())
        }
    }

    fun setOrder(types: List<KerfFXType>) {
        val count = min(types.size, FX_COUNT)
        for (i in 0 until count) {
            orderAtoms.set(i, types[i].ordinal)
        }
    }

    fun setEnabled(type: KerfFXType, enabled: Boolean) {
        enabledAtoms.set(type.ordinal, if (enabled) 1 else 0)
    }

    fun setParam(type: KerfFXType, knob: Int, value: Float) {
        if (knob !in 0..2) return
        paramAtoms.set(type.ordinal * 3 + knob, value.coerceIn(0f, 1f).toRawBits())
    }

    fun clearAudioState() {
        distToneL = 0.0; distToneR = 0.0
        for (c in revCombsL) c.clear()
        for (c in revCombsR) c.clear()
        for (a in revApL) a.clear()
        for (a in revApR) a.clear()
        bloomBufL.fill(0.0); bloomBufR.fill(0.0)
        bloomWriteIdx = 0; bloomGrainPhase = 0.0
        bloomFbL = 0.0; bloomFbR = 0.0; bloomLpL = 0.0; bloomLpR = 0.0
        for (a in bloomApL) a.clear()
        for (a in bloomApR) a.clear()
        delayLineL.clear(); delayLineR.clear()
        delayLpL = 0.0; delayLpR = 0.0
        phaserStateL.fill(0.0); phaserStateR.fill(0.0)
        phaserFbL = 0.0; phaserFbR = 0.0
        flangerLineL.clear(); flangerLineR.clear()
        crushCounter = 0.0; crushHoldL = 0.0; crushHoldR = 0.0
        chorusLineL.clear(); chorusLineR.clear()
    }

    fun process(inL: Double, inR: Double) {
        var l = inL
        var r = inR

        for (slot in 0 until FX_COUNT) {
            val fxIdx = orderAtoms.get(slot)
            if (fxIdx !in 0 until FX_COUNT) continue
            if (enabledAtoms.get(fxIdx) == 0) continue

            val base = fxIdx * 3
            val t0 = Float.fromBits(paramAtoms.get(base + 0)).toDouble()
            val t1 = Float.fromBits(paramAtoms.get(base + 1)).toDouble()
            val t2 = Float.fromBits(paramAtoms.get(base + 2)).toDouble()
            smoothParams[base + 0] += (t0 - smoothParams[base + 0]) * 0.002
            smoothParams[base + 1] += (t1 - smoothParams[base + 1]) * 0.002
            smoothParams[base + 2] += (t2 - smoothParams[base + 2]) * 0.002
            val p1 = smoothParams[base + 0]
            val p2 = smoothParams[base + 1]
            val p3 = smoothParams[base + 2]

            when (fxIdx) {
                KerfFXType.DISTORTION.ordinal -> {
                    val drive = 1.0 + p1 * 17.0
                    val normDiv = tanh(max(1.0, drive * 0.55))
                    val shapedL = tanh(l * drive + 0.14 * l * l * drive * 0.25) / normDiv
                    val shapedR = tanh(r * drive + 0.14 * r * r * drive * 0.25) / normDiv
                    val lpCoeff = 0.05 + p2 * p2 * 0.85
                    distToneL += (shapedL - distToneL) * lpCoeff
                    distToneR += (shapedR - distToneR) * lpCoeff
                    l = l * (1.0 - p3) + distToneL * p3
                    r = r * (1.0 - p3) + distToneR * p3
                }

                KerfFXType.REVERB.ordinal -> {
                    val fb = 0.62 + p1 * 0.31
                    val damp = 0.12 + p2 * 0.68
                    val monoIn = (l + r) * 0.35
                    var sumL = 0.0
                    var sumR = 0.0
                    for (c in 0 until 4) {
                        sumL += revCombsL[c].process(monoIn, fb, damp)
                        sumR += revCombsR[c].process(monoIn, fb, damp)
                    }
                    sumL *= 0.28
                    sumR *= 0.28
                    for (a in 0 until 2) {
                        sumL = revApL[a].process(sumL, 0.5)
                        sumR = revApR[a].process(sumR, 0.5)
                    }
                    l = l * (1.0 - p3 * 0.45) + sumL * p3
                    r = r * (1.0 - p3 * 0.45) + sumR * p3
                }

                KerfFXType.REVERSE_BLOOM.ordinal -> {
                    val fbGain = 0.18 + p2 * 0.52
                    bloomBufL[bloomWriteIdx] = tanh(l * 0.72 + bloomFbR * fbGain)
                    bloomBufR[bloomWriteIdx] = tanh(r * 0.72 + bloomFbL * fbGain)

                    val grainSamples = sampleRate * (0.16 + p1 * 0.68)
                    bloomGrainPhase += 1.0 / grainSamples
                    if (bloomGrainPhase >= 1.0) bloomGrainPhase -= 1.0

                    val phaseA = bloomGrainPhase
                    val phaseB = if (phaseA >= 0.5) phaseA - 0.5 else phaseA + 0.5
                    val idxA = (bloomWriteIdx - (8.0 + phaseA * grainSamples).toInt()) and bloomMask
                    val idxB = (bloomWriteIdx - (8.0 + phaseB * grainSamples).toInt()) and bloomMask
                    val winA = 0.5 - 0.5 * cos(phaseA * 2.0 * PI)
                    val winB = 0.5 - 0.5 * cos(phaseB * 2.0 * PI)

                    var revL = bloomBufL[idxA] * winA + bloomBufL[idxB] * winB
                    var revR = bloomBufR[idxA] * winA + bloomBufR[idxB] * winB
                    val diffG = 0.42 + p2 * 0.24
                    for (a in 0 until 3) {
                        revL = bloomApL[a].process(revL, diffG)
                        revR = bloomApR[a].process(revR, diffG)
                    }
                    bloomLpL += (revL - bloomLpL) * 0.34
                    bloomLpR += (revR - bloomLpR) * 0.34
                    bloomFbL = bloomLpL
                    bloomFbR = bloomLpR
                    bloomWriteIdx = (bloomWriteIdx + 1) and bloomMask

                    l = l * (1.0 - p3 * 0.42) + bloomLpL * p3 * 1.15
                    r = r * (1.0 - p3 * 0.42) + bloomLpR * p3 * 1.15
                }

                KerfFXType.DELAY.ordinal -> {
                    val delaySecL = 0.045 + p1 * 0.775
                    val delaySecR = delaySecL * 0.75
                    val tapL = delayLineL.read(delaySecL * sampleRate)
                    val tapR = delayLineR.read(delaySecR * sampleRate)
                    delayLpL += (tapL - delayLpL) * 0.38
                    delayLpR += (tapR - delayLpR) * 0.38
                    val fb = p2 * 0.80
                    delayLineL.write(tanh(l + delayLpR * fb))
                    delayLineR.write(tanh(r + delayLpL * fb))
                    l = l * (1.0 - p3 * 0.35) + tapL * p3
                    r = r * (1.0 - p3 * 0.35) + tapR * p3
                }

                KerfFXType.PHASER.ordinal -> {
                    val rateHz = 0.08 + p1 * p1 * 5.4
                    phaserPhase += rateHz / sampleRate
                    if (phaserPhase >= 1.0) phaserPhase -= 1.0
                    val lfoL = 0.5 + 0.5 * sin(phaserPhase * 2.0 * PI)
                    val lfoR = 0.5 + 0.5 * cos(phaserPhase * 2.0 * PI)
                    val fL = 180.0 + lfoL * (2400.0 * p2 + 240.0)
                    val fR = 180.0 + lfoR * (2400.0 * p2 + 240.0)
                    val tL = tan(PI * min(fL / sampleRate, 0.42))
                    val tR = tan(PI * min(fR / sampleRate, 0.42))
                    val kL = (tL - 1.0) / (tL + 1.0)
                    val kR = (tR - 1.0) / (tR + 1.0)
                    val fb = p3 * 0.72
                    var yL = tanh(l + phaserFbL * fb)
                    var yR = tanh(r + phaserFbR * fb)
                    for (s in 0 until 6) {
                        val nextL = kL * yL + phaserStateL[s]
                        phaserStateL[s] = yL - kL * nextL
                        yL = nextL

                        val nextR = kR * yR + phaserStateR[s]
                        phaserStateR[s] = yR - kR * nextR
                        yR = nextR
                    }
                    phaserFbL = yL
                    phaserFbR = yR
                    val mix = 0.25 + p2 * 0.50
                    l = l * (1.0 - mix * 0.4) + yL * mix
                    r = r * (1.0 - mix * 0.4) + yR * mix
                }

                KerfFXType.FLANGER.ordinal -> {
                    val rateHz = 0.06 + p1 * p1 * 4.2
                    flangerPhase += rateHz / sampleRate
                    if (flangerPhase >= 1.0) flangerPhase -= 1.0
                    val lfoL = 0.5 + 0.5 * sin(flangerPhase * 2.0 * PI)
                    val lfoR = 0.5 + 0.5 * sin((flangerPhase + 0.25) * 2.0 * PI)
                    val tapL = flangerLineL.read((0.0005 + lfoL * p2 * 0.0075) * sampleRate)
                    val tapR = flangerLineR.read((0.0005 + lfoR * p2 * 0.0075) * sampleRate)
                    val fb = (p3 * 1.44) - 0.72
                    flangerLineL.write(tanh(l + tapL * fb))
                    flangerLineR.write(tanh(r + tapR * fb))
                    l = l * 0.65 + tapL * 0.55
                    r = r * 0.65 + tapR * 0.55
                }

                KerfFXType.BITCRUSH.ordinal -> {
                    val holdPeriod = 1.0 + p2 * p2 * 35.0
                    crushCounter += 1.0
                    if (crushCounter >= holdPeriod) {
                        crushCounter -= holdPeriod
                        val bits = 16.0 - p1 * 13.8
                        val levels = 2.0.pow(bits) * 0.5
                        crushHoldL = floor(l * levels + 0.5) / levels
                        crushHoldR = floor(r * levels + 0.5) / levels
                    }
                    l = l * (1.0 - p3) + crushHoldL * p3
                    r = r * (1.0 - p3) + crushHoldR * p3
                }

                KerfFXType.CHORUS.ordinal -> {
                    val rateHz = 0.15 + p1 * 3.8
                    chorusPhase += rateHz / sampleRate
                    if (chorusPhase >= 1.0) chorusPhase -= 1.0
                    val lfoL = 0.5 + 0.5 * sin(chorusPhase * 2.0 * PI)
                    val lfoR = 0.5 + 0.5 * cos(chorusPhase * 2.0 * PI)
                    val tapL = chorusLineL.read((0.008 + lfoL * p2 * 0.014) * sampleRate)
                    val tapR = chorusLineR.read((0.009 + lfoR * p2 * 0.014) * sampleRate)
                    chorusLineL.write(l)
                    chorusLineR.write(r)
                    l = l * (1.0 - p3 * 0.45) + tapL * p3
                    r = r * (1.0 - p3 * 0.45) + tapR * p3
                }
            }
        }

        outLeft = if (l.isFinite()) l else 0.0
        outRight = if (r.isFinite()) r else 0.0
    }
}
