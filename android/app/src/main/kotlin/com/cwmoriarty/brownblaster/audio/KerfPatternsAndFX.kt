package com.cwmoriarty.brownblaster.audio

import java.util.Locale
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan
import kotlin.math.tanh

// MARK: - Sequencer Pattern Library (32 PD Bach BWV + 16 PD Classical + 16 Original IDM/Techno + 24 Original Chiptune/PD Folk + 12 Original Cinema = 100)

enum class KerfPatternCategory(val label: String) {
    BACH("BACH"),
    CLASSICAL("CLASS"),
    IDM("IDM·TEC"),
    CHIP("CHIP"),
    CINEMA("CINEMA"),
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
    BACH_C_MINOR_FUGUE(KerfPatternCategory.BACH, "Bach · C Min Fugue", "BWV 847", 94f),
    BACH_LITTLE_GMINOR(KerfPatternCategory.BACH, "Bach · Little G Min", "BWV 578", 102f),
    BACH_DMINOR_TOCCATA(KerfPatternCategory.BACH, "Bach · D Min Fugue", "BWV 565", 112f),
    BACH_INVENTION_13(KerfPatternCategory.BACH, "Bach · Inv. 13 A Min", "BWV 784", 104f),
    BACH_CMAJOR_FUGUE(KerfPatternCategory.BACH, "Bach · C Maj BWV 846", "BWV 846", 86f),
    BACH_GMINOR_WTC(KerfPatternCategory.BACH, "Bach · G Min BWV 861", "BWV 861", 84f),
    BACH_ART_OF_FUGUE(KerfPatternCategory.BACH, "Bach · Art of Fugue", "BWV 1080", 82f),
    BACH_EMINOR_FUGUE(KerfPatternCategory.BACH, "Bach · E Min BWV 855", "BWV 855", 108f),
    BACH_CELLO_SUITE_1(KerfPatternCategory.BACH, "Bach · Cello Suite 1", "BWV 1007", 92f),
    BACH_BADINERIE(KerfPatternCategory.BACH, "Bach · Badinerie", "BWV 1067", 128f),
    BACH_AIR_GSTRING(KerfPatternCategory.BACH, "Bach · Air on G String", "BWV 1068", 72f),
    BACH_JESU_JOY(KerfPatternCategory.BACH, "Bach · Jesu, Joy", "BWV 147", 96f),
    BACH_GOLDBERG_ARIA(KerfPatternCategory.BACH, "Bach · Goldberg Aria", "BWV 988", 76f),
    BACH_INVENTION_1(KerfPatternCategory.BACH, "Bach · Inv. 1 C Maj", "BWV 772", 104f),
    BACH_INVENTION_4(KerfPatternCategory.BACH, "Bach · Inv. 4 D Min", "BWV 775", 116f),
    BACH_INVENTION_8(KerfPatternCategory.BACH, "Bach · Inv. 8 F Maj", "BWV 779", 118f),
    BACH_WTC_1_DMINOR(KerfPatternCategory.BACH, "Bach · D Min BWV 851", "BWV 851", 112f),
    BACH_WTC_1_FMINOR(KerfPatternCategory.BACH, "Bach · F Min BWV 857", "BWV 857", 78f),
    BACH_WTC_1_BB_MINOR(KerfPatternCategory.BACH, "Bach · Bb Min BWV 867", "BWV 867", 74f),
    BACH_WTC_2_CMINOR(KerfPatternCategory.BACH, "Bach · C Min BWV 871", "BWV 871", 92f),
    BACH_WTC_2_FMINOR(KerfPatternCategory.BACH, "Bach · F Min BWV 881", "BWV 881", 106f),
    BACH_CHACONNE(KerfPatternCategory.BACH, "Bach · Chaconne D Min", "BWV 1004", 84f),
    BACH_PARTITA_3_PRELUDIO(KerfPatternCategory.BACH, "Bach · Partita 3 E Maj", "BWV 1006", 126f),
    BACH_DOUBLE_VIOLIN(KerfPatternCategory.BACH, "Bach · Double Violin", "BWV 1043", 114f),
    BACH_BRANDENBURG_3(KerfPatternCategory.BACH, "Bach · Brandenburg 3", "BWV 1048", 116f),
    BACH_BRANDENBURG_5(KerfPatternCategory.BACH, "Bach · Brandenburg 5", "BWV 1050", 120f),
    BACH_HARPSICHORD_DMIN(KerfPatternCategory.BACH, "Bach · Concerto D Min", "BWV 1052", 118f),
    BACH_MUSICAL_OFFERING(KerfPatternCategory.BACH, "Bach · Musical Offering", "BWV 1079", 78f),
    BACH_PASSACAGLIA(KerfPatternCategory.BACH, "Bach · Passacaglia C Min", "BWV 582", 86f),
    BACH_GREAT_GMINOR(KerfPatternCategory.BACH, "Bach · Great G Min", "BWV 542", 110f),
    BACH_ICH_RUF_ZU_DIR(KerfPatternCategory.BACH, "Bach · Ich ruf zu dir", "BWV 639", 74f),
    BACH_MINUET_G(KerfPatternCategory.BACH, "Bach · Minuet in G", "BWV 114", 108f),
    PD_MOZART_TURCA(KerfPatternCategory.CLASSICAL, "Mozart · Alla Turca", "ALLA TUR", 126f),
    PD_MOZART_K_525(KerfPatternCategory.CLASSICAL, "Mozart · Eine Kleine", "EINE KLE", 132f),
    PD_MOZART_SYM_40(KerfPatternCategory.CLASSICAL, "Mozart · Sym. 40 G Min", "SYM. 40", 136f),
    PD_BEETHOVEN_ELISE(KerfPatternCategory.CLASSICAL, "Beethoven · Für Elise", "FÜR ELIS", 104f),
    PD_BEETHOVEN_MOONLIGHT(KerfPatternCategory.CLASSICAL, "Beethoven · Moonlight", "MOONLIGH", 72f),
    PD_BEETHOVEN_ODE(KerfPatternCategory.CLASSICAL, "Beethoven · Ode to Joy", "ODE TO J", 118f),
    PD_BEETHOVEN_SYM_5(KerfPatternCategory.CLASSICAL, "Beethoven · Sym. 5 C Min", "SYM. 5 C", 116f),
    PD_SATIE_GYMNO_1(KerfPatternCategory.CLASSICAL, "Satie · Gymnopédie 1", "GYMNOPÉD", 76f),
    PD_SATIE_GNOS_1(KerfPatternCategory.CLASSICAL, "Satie · Gnossienne 1", "GNOSSIEN", 82f),
    PD_CHOPIN_NOCTURNE(KerfPatternCategory.CLASSICAL, "Chopin · Nocturne Eb", "NOCTURNE", 78f),
    PD_CHOPIN_PREL_4(KerfPatternCategory.CLASSICAL, "Chopin · Prelude E Min", "PRELUDE", 74f),
    PD_SCARLATTI_K_141(KerfPatternCategory.CLASSICAL, "Scarlatti · Sonata K.141", "SONATA K", 138f),
    PD_PAGANINI_CAP_24(KerfPatternCategory.CLASSICAL, "Paganini · Caprice 24", "CAPRICE", 128f),
    PD_PACHELBEL_CANON(KerfPatternCategory.CLASSICAL, "Pachelbel · Canon in D", "CANON IN", 96f),
    PD_VIVALDI_WINTER(KerfPatternCategory.CLASSICAL, "Vivaldi · Winter Allegro", "WINTER A", 136f),
    PD_DEBUSSY_CLAIR(KerfPatternCategory.CLASSICAL, "Debussy · Clair de Lune", "CLAIR DE", 76f),
    ORIG_ACID_303(KerfPatternCategory.IDM, "Acid · 303 Squelch", "303 SQUE", 132f),
    ORIG_BERLIN_132(KerfPatternCategory.IDM, "Berlin · Warehouse 132", "WAREHOUS", 132f),
    ORIG_IDM_CLOCK(KerfPatternCategory.IDM, "IDM · Broken Clock", "BROKEN C", 118f),
    ORIG_IDM_GLASS(KerfPatternCategory.IDM, "IDM · Glass Rain", "GLASS RA", 104f),
    ORIG_ELECTRO_WALK(KerfPatternCategory.IDM, "Electro · Robotic Walk", "ROBOTIC", 124f),
    ORIG_DUB_ECHO(KerfPatternCategory.IDM, "Dub · Chord Echo", "CHORD EC", 114f),
    ORIG_DETROIT_ARP(KerfPatternCategory.IDM, "Detroit · Motor Arp", "MOTOR AR", 128f),
    ORIG_MINIMAL_16(KerfPatternCategory.IDM, "Minimal · Micro Pulse", "MICRO PU", 126f),
    ORIG_TAPE_DRIFT(KerfPatternCategory.IDM, "Ambient · Tape Drift", "TAPE DRI", 86f),
    ORIG_POLY_BREAK(KerfPatternCategory.IDM, "IDM · Polyrhythm 5/16", "POLYRHYT", 134f),
    ORIG_SYNTH_84(KerfPatternCategory.IDM, "Synth · Arpeggio 84", "ARPEGGIO", 120f),
    ORIG_HYPNO_16(KerfPatternCategory.IDM, "Techno · Hypnotic 16", "HYPNOTIC", 136f),
    ORIG_MUSIC_BOX(KerfPatternCategory.IDM, "IDM · Toy Piano", "TOY PIAN", 98f),
    ORIG_VOCODER(KerfPatternCategory.IDM, "Electro · Vocoder Line", "VOCODER", 122f),
    ORIG_SILVER_SLIDE(KerfPatternCategory.IDM, "Acid · Silver Slide", "SILVER S", 130f),
    ORIG_SUB_HORIZON(KerfPatternCategory.IDM, "Ambient · Sub Horizon", "SUB HORI", 82f),
    CHIP_OVERWORLD(KerfPatternCategory.CHIP, "8-Bit · Overworld Run", "OVERWORL", 140f),
    CHIP_DUNGEON(KerfPatternCategory.CHIP, "8-Bit · Dungeon Crawl", "DUNGEON", 128f),
    CHIP_BOSS(KerfPatternCategory.CHIP, "8-Bit · Boss Phase", "BOSS PHA", 150f),
    CHIP_SKY_CASTLE(KerfPatternCategory.CHIP, "8-Bit · Sky Castle", "SKY CAST", 132f),
    CHIP_STARLIGHT(KerfPatternCategory.CHIP, "8-Bit · Starlight Stage", "STARLIGH", 134f),
    CHIP_WARP(KerfPatternCategory.CHIP, "8-Bit · Warp Zone", "WARP ZON", 142f),
    C_64_SID_ARP(KerfPatternCategory.CHIP, "C64 · SID Arpeggio", "SID ARPE", 136f),
    C_64_NINJA(KerfPatternCategory.CHIP, "C64 · Shadow Alley", "SHADOW A", 124f),
    C_64_MARCH(KerfPatternCategory.CHIP, "C64 · Pixel March", "PIXEL MA", 132f),
    C_64_CYBER(KerfPatternCategory.CHIP, "C64 · Cyber Runner", "CYBER RU", 138f),
    ARC_MAZE(KerfPatternCategory.CHIP, "Arcade · Maze Chase", "MAZE CHA", 136f),
    ARC_SPACE(KerfPatternCategory.CHIP, "Arcade · Lunar Patrol", "LUNAR PA", 126f),
    ARC_CANYON(KerfPatternCategory.CHIP, "Arcade · Canyon Jump", "CANYON J", 132f),
    ARC_RACER(KerfPatternCategory.CHIP, "Arcade · Neon Racer", "NEON RAC", 144f),
    DOS_METAL(KerfPatternCategory.CHIP, "DOS · Heavy Riff", "HEAVY RI", 146f),
    DOS_COMMANDER(KerfPatternCategory.CHIP, "DOS · Mars Explorer", "MARS EXP", 128f),
    DOS_CAVE(KerfPatternCategory.CHIP, "DOS · Crystal Cavern", "CRYSTAL", 120f),
    DOS_PIRATE(KerfPatternCategory.CHIP, "DOS · Harbor Jig", "HARBOR J", 124f),
    DOS_JETPACK(KerfPatternCategory.CHIP, "DOS · Sky Fortress", "SKY FORT", 136f),
    PD_KOROBEINIKI(KerfPatternCategory.CHIP, "Folk · Korobeiniki (PD)", "KOROBEIN", 138f),
    PD_GREENSLEEVES(KerfPatternCategory.CHIP, "Folk · Greensleeves (PD)", "GREENSLE", 98f),
    PD_MOUNTAIN_KING(KerfPatternCategory.CHIP, "Grieg · Mountain King (PD)", "MOUNTAIN", 126f),
    CHIP_WALTZ(KerfPatternCategory.CHIP, "Chip · Underwater Waltz", "UNDERWAT", 108f),
    CHIP_FANFARE(KerfPatternCategory.CHIP, "Chip · Victory Fanfare", "VICTORY", 136f),
    CIN_NOIR_FOG(KerfPatternCategory.CINEMA, "Noir · Pine Fog", "PINE FOG", 86f),
    CIN_ANALOG_PULSE(KerfPatternCategory.CINEMA, "Sci-Fi · Analog Pulse", "ANALOG P", 88f),
    CIN_MIDNIGHT(KerfPatternCategory.CINEMA, "Mystery · Midnight Signal", "MIDNIGHT", 116f),
    CIN_GALLOP(KerfPatternCategory.CINEMA, "Time · Galloping Bass", "GALLOPIN", 124f),
    CIN_ODD_METER(KerfPatternCategory.CINEMA, "Tension · Odd Meter", "ODD METE", 126f),
    CIN_SNEAK(KerfPatternCategory.CINEMA, "Heist · Chromatic Sneak", "CHROMATI", 108f),
    CIN_SPY_54(KerfPatternCategory.CINEMA, "Spy · 5/4 Pulse", "5/4 PULS", 132f),
    CIN_HIGHWAY(KerfPatternCategory.CINEMA, "Synth · Highway Night", "HIGHWAY", 118f),
    CIN_STRINGS(KerfPatternCategory.CINEMA, "Drama · Minor Strings", "MINOR ST", 92f),
    CIN_MUSIC_BOX(KerfPatternCategory.CINEMA, "Suspense · Music Box", "MUSIC BO", 90f),
    CIN_ORBIT(KerfPatternCategory.CINEMA, "Space · Deep Orbit", "DEEP ORB", 84f),
    CIN_RAIN_ALLEY(KerfPatternCategory.CINEMA, "Noir · Rainy Alley", "RAINY AL", 94f);

    val stepsPerBeat: Double = 4.0

    val lcdCode: String
        get() = when (category) {
            KerfPatternCategory.BACH -> String.format(Locale.US, "b-%02d", ordinal + 1)
            KerfPatternCategory.CLASSICAL -> String.format(Locale.US, "C-%02d", ordinal - 31)
            KerfPatternCategory.IDM -> String.format(Locale.US, "I-%02d", ordinal - 47)
            KerfPatternCategory.CHIP -> String.format(Locale.US, "H-%02d", ordinal - 63)
            KerfPatternCategory.CINEMA -> String.format(Locale.US, "F-%02d", ordinal - 87)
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
            BACH_C_MINOR_FUGUE -> makeSteps(
                listOf(72, 71, 72, 67, 68, 72, 71, 72, 74, 67, 72, 71, 72, 74, 65, 67,
                    68, 67, 65, 63, 65, 63, 62, 60, 62, 60, 59, 60, 62, 55, 60, 63),
                listOf(48, null, null, null, null, null, null, null, 55, null, null, null, null, null, 53, null,
                    56, null, null, null, 53, null, null, null, 55, null, null, null, null, 43, 48, null),
            )
            BACH_LITTLE_GMINOR -> makeSteps(
                listOf(67, null, 74, null, 70, null, 69, 67, 70, 69, 67, 66, 69, null, 62, null,
                    67, 62, 69, 62, 70, 69, 67, 69, 62, 67, 62, 69, 62, 70, 69, 67),
                listOf(43, null, null, null, 46, null, null, null, 50, null, null, null, 50, null, 38, null,
                    43, null, null, null, 46, null, null, null, 50, null, null, null, null, 43, null, null),
            )
            BACH_DMINOR_TOCCATA -> makeSteps(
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
            BACH_CMAJOR_FUGUE -> makeSteps(
                listOf(null, 60, 62, 64, 65, null, 67, 65, 64, 69, 62, 67, null, 65, 64, 62,
                    64, 67, 69, 71, 72, null, 74, 72, 71, 69, 67, 65, 64, 62, 60, null),
                listOf(48, null, null, null, 53, null, 48, null, 52, null, 50, 43, null, null, 48, null,
                    55, null, null, null, 48, null, 50, null, 43, null, 48, null, 52, 55, 48, null),
            )
            BACH_GMINOR_WTC -> makeSteps(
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
            BACH_EMINOR_FUGUE -> makeSteps(
                listOf(64, 67, 71, 69, 71, 68, 69, 67, 66, 67, 64, 66, 63, 64, 59, 64,
                    67, 71, 76, 75, 76, 72, 71, 69, 67, 66, 64, 63, 64, 66, 67, 64),
                listOf(40, null, null, null, 47, null, null, null, 45, null, 43, null, 47, null, 40, null,
                    52, null, 48, null, 47, null, 45, null, 43, null, 47, null, 40, null, 47, null),
            )
            BACH_CELLO_SUITE_1 -> makeSteps(
                listOf(55, 62, 71, 69, 71, 62, 71, 62, 55, 64, 72, 71, 72, 64, 72, 64,
                    55, 66, 72, 71, 72, 66, 72, 66, 55, 67, 71, 69, 71, 67, 71, 67),
                listOf(43, null, null, null, null, null, null, null, 43, null, null, null, null, null, null, null,
                    43, null, null, null, null, null, null, null, 43, null, null, null, 50, null, 43, null),
            )
            BACH_BADINERIE -> makeSteps(
                listOf(71, 74, 71, 66, 71, 66, 62, 66, 59, null, 62, 66, 71, 66, 71, 74,
                    73, 71, 73, 69, 71, 69, 67, 66, 67, 66, 64, 62, 61, 66, 59, null),
                listOf(47, null, 54, null, 47, null, 54, null, 47, null, 50, null, 54, null, 47, null,
                    49, null, 54, null, 47, null, 52, null, 43, null, 42, null, 49, null, 47, null),
            )
            BACH_AIR_GSTRING -> makeSteps(
                listOf(78, null, null, null, 76, 74, 73, 71, 69, null, 71, 73, 74, null, 71, 69,
                    67, null, 66, 64, 66, null, 69, 71, 73, null, 74, 76, 74, null, null, null),
                listOf(50, null, 38, null, 49, null, 37, null, 47, null, 35, null, 45, null, 33, null,
                    43, null, 31, null, 44, null, 32, null, 45, null, 33, null, 50, null, 38, null),
            )
            BACH_JESU_JOY -> makeSteps(
                listOf(67, 69, 71, 74, 72, 72, 76, 74, 74, 79, 78, 79, 74, 71, 67, 69,
                    71, 72, 74, 76, 74, 72, 71, 69, 71, 67, 66, 67, 69, 74, 71, 67),
                listOf(43, null, null, 47, null, null, 48, null, null, 50, null, null, 47, null, 43, null,
                    47, null, null, 48, null, null, 50, null, 43, null, 50, null, 50, null, 43, null),
            )
            BACH_GOLDBERG_ARIA -> makeSteps(
                listOf(79, null, 79, null, 81, 79, 78, 76, 74, null, 71, null, 72, 74, 76, 74,
                    72, null, 71, 69, 67, null, 66, 67, 69, null, 71, 69, 67, null, null, null),
                listOf(55, null, null, null, 54, null, null, null, 52, null, null, null, 50, null, null, null,
                    47, null, null, null, 48, null, null, null, 50, null, 38, null, 43, null, null, null),
            )
            BACH_INVENTION_1 -> makeSteps(
                listOf(null, 60, 62, 64, 65, 62, 64, 60, 67, 72, 71, 72, 74, 67, 69, 71,
                    72, 69, 71, 67, 74, 76, 74, 72, 71, 69, 67, 65, 64, 62, 60, null),
                listOf(null, null, null, null, null, null, null, null, null, 48, 50, 52, 53, 50, 52, 48,
                    55, 60, 59, 60, 62, 55, 57, 59, 60, 53, 55, 50, 48, null, 48, null),
            )
            BACH_INVENTION_4 -> makeSteps(
                listOf(62, 64, 65, 67, 69, 70, 61, 70, 69, 67, 65, 64, 65, 69, 74, 69,
                    70, 69, 67, 65, 64, 67, 72, 67, 69, 67, 65, 64, 62, 61, 62, null),
                listOf(38, null, null, null, 45, null, 37, null, 38, null, 41, null, 50, 52, 53, 55,
                    57, 58, 49, 58, 57, 55, 53, 52, 53, 50, 45, 49, 50, null, 38, null),
            )
            BACH_INVENTION_8 -> makeSteps(
                listOf(null, 65, 69, 65, 72, 65, 77, 76, 74, 72, 70, 69, 67, 65, 67, 69,
                    70, 67, 72, 70, 69, 67, 65, 64, 65, 69, 72, 77, 72, 69, 65, null),
                listOf(null, null, null, null, null, 53, 57, 53, 60, 53, 65, 64, 62, 60, 58, 57,
                    55, 53, 55, 57, 58, 55, 60, 52, 53, null, 48, null, 41, null, 41, null),
            )
            BACH_WTC_1_DMINOR -> makeSteps(
                listOf(62, 65, 69, 74, 70, 69, 67, 65, 64, 67, 70, 73, 70, 69, 67, 64,
                    65, 69, 74, 77, 76, 74, 73, 74, 70, 69, 67, 65, 64, 61, 62, null),
                listOf(38, null, 50, null, 38, null, 50, null, 45, null, 52, null, 45, null, 49, null,
                    50, null, 46, null, 43, null, 45, null, 46, null, 43, null, 45, null, 38, null),
            )
            BACH_WTC_1_FMINOR -> makeSteps(
                listOf(65, null, 64, null, 65, null, 61, null, 60, null, 59, null, 60, null, 67, null,
                    68, null, 67, 65, 64, null, 65, 67, 68, 67, 65, 63, 62, 60, 65, null),
                listOf(41, null, null, null, 41, null, 49, null, 48, null, 47, null, 48, null, 43, null,
                    44, null, 41, null, 48, null, 41, null, 46, null, 44, null, 43, 48, 41, null),
            )
            BACH_WTC_1_BB_MINOR -> makeSteps(
                listOf(70, null, null, null, 65, null, 66, null, 65, 63, 61, 60, 58, null, 57, null,
                    58, 60, 61, 63, 65, null, 66, 65, 63, 61, 60, 58, 60, 65, 58, null),
                listOf(46, null, null, null, 41, null, 42, null, 46, null, 49, null, 46, null, 45, null,
                    46, null, 49, null, 41, null, 42, null, 49, null, 41, null, 45, null, 46, null),
            )
            BACH_WTC_2_CMINOR -> makeSteps(
                listOf(60, 59, 60, 67, 68, 67, 65, 63, 62, 60, 62, 65, 63, 62, 60, null,
                    72, 71, 72, 75, 74, 72, 71, 72, 68, 67, 65, 63, 62, 59, 60, null),
                listOf(48, null, null, null, 44, null, 41, null, 43, null, 47, null, 48, 47, 48, 55,
                    56, 55, 53, 51, 50, 48, 50, 43, 44, null, 41, null, 43, null, 48, null),
            )
            BACH_WTC_2_FMINOR -> makeSteps(
                listOf(null, 60, 65, 68, 67, 65, 64, 65, 60, null, 61, 60, 58, 56, 55, 53,
                    60, 65, 68, 72, 70, 68, 67, 65, 64, 67, 72, 70, 68, 67, 65, null),
                listOf(41, null, 48, null, 44, null, 48, null, 41, null, 49, null, 46, null, 48, null,
                    41, null, 44, null, 46, null, 48, null, 48, null, 43, null, 48, null, 41, null),
            )
            BACH_CHACONNE -> makeSteps(
                listOf(62, null, 69, 65, 64, null, 67, 64, 65, null, 70, 69, 67, 65, 64, 61,
                    62, 65, 69, 74, 73, 74, 70, 69, 67, 65, 64, 67, 65, 64, 62, null),
                listOf(38, null, null, null, 49, null, null, null, 50, null, null, null, 46, null, null, null,
                    43, null, null, null, 45, null, null, null, 46, null, 43, null, 45, null, 38, null),
            )
            BACH_PARTITA_3_PRELUDIO -> makeSteps(
                listOf(76, 75, 76, 71, 68, 71, 76, 75, 76, 71, 68, 71, 76, 78, 80, 81,
                    83, 81, 80, 78, 76, 75, 73, 71, 73, 75, 76, 78, 76, 71, 68, 76),
                listOf(40, null, null, null, 47, null, 40, null, null, null, 47, null, 40, null, 44, null,
                    47, null, 44, null, 40, null, 49, null, 45, null, 47, null, 40, null, 47, null),
            )
            BACH_DOUBLE_VIOLIN -> makeSteps(
                listOf(62, 64, 65, 67, 69, 65, 62, 70, 69, 67, 65, 64, 62, 69, 74, 69,
                    72, 70, 69, 67, 65, 67, 69, 65, 67, 65, 64, 62, 61, 64, 62, null),
                listOf(38, null, 45, null, 50, null, 46, null, 45, null, 43, null, 50, 52, 53, 55,
                    57, 53, 50, 58, 57, 55, 53, 52, 50, null, 45, null, 45, null, 38, null),
            )
            BACH_BRANDENBURG_3 -> makeSteps(
                listOf(67, 66, 67, 62, 67, 66, 67, 62, 67, 69, 71, 69, 67, 66, 67, 69,
                    71, 72, 74, 72, 71, 69, 67, 69, 71, 67, 74, 71, 69, 66, 67, null),
                listOf(43, null, 43, 50, 43, null, 43, 50, 43, null, 47, null, 48, null, 50, null,
                    43, null, 47, null, 48, null, 50, null, 43, null, 47, null, 50, null, 43, null),
            )
            BACH_BRANDENBURG_5 -> makeSteps(
                listOf(62, 66, 69, 74, 73, 71, 69, 67, 66, 69, 74, 78, 76, 74, 73, 71,
                    69, 73, 76, 81, 79, 78, 76, 74, 73, 74, 76, 73, 74, 69, 66, 62),
                listOf(38, null, 45, null, 50, null, 45, null, 38, null, 42, null, 47, null, 43, null,
                    45, null, 49, null, 43, null, 42, null, 45, null, 45, null, 38, null, 38, null),
            )
            BACH_HARPSICHORD_DMIN -> makeSteps(
                listOf(62, 64, 65, 67, 69, 65, 62, 61, 64, 67, 70, 69, 67, 65, 64, 62,
                    69, 70, 74, 70, 69, 67, 65, 64, 65, 69, 74, 70, 69, 61, 62, null),
                listOf(38, 40, 41, 43, 45, 41, 38, 37, 40, 43, 46, 45, 43, 41, 40, 38,
                    45, null, 46, null, 43, null, 41, null, 38, null, 46, null, 45, null, 38, null),
            )
            BACH_MUSICAL_OFFERING -> makeSteps(
                listOf(60, null, 63, null, 67, null, 68, null, 59, null, null, null, 67, null, 66, null,
                    65, null, 64, null, 63, null, 62, 61, 60, null, 59, null, 60, 62, 60, null),
                listOf(48, null, null, null, 51, null, 44, null, 43, null, null, null, 48, null, 46, null,
                    44, null, 43, null, 41, null, 43, null, 44, null, 43, null, 48, null, 48, null),
            )
            BACH_PASSACAGLIA -> makeSteps(
                listOf(67, null, 72, null, 74, 75, 72, null, 74, null, 75, 74, 72, 71, 72, null,
                    75, null, 74, 72, 70, null, 68, 67, 65, null, 63, 62, 60, 59, 60, null),
                listOf(43, null, 48, null, 50, null, 51, null, 53, null, 55, null, 56, null, 53, null,
                    55, null, 48, null, 50, null, 43, null, 48, null, 41, null, 43, null, 36, null),
            )
            BACH_GREAT_GMINOR -> makeSteps(
                listOf(62, 67, 70, 69, 67, 66, 67, 62, 63, 62, 60, 58, 57, 62, 66, 69,
                    70, 69, 67, 65, 63, 67, 70, 74, 72, 70, 69, 67, 66, 69, 67, null),
                listOf(43, null, 46, null, 50, null, 43, null, 48, null, 43, null, 50, null, 38, null,
                    43, null, 46, null, 48, null, 43, null, 48, null, 50, null, 38, null, 43, null),
            )
            BACH_ICH_RUF_ZU_DIR -> makeSteps(
                listOf(72, null, 68, null, 67, null, 65, null, 64, null, 65, 67, 68, null, 70, null,
                    68, null, 67, 65, 67, null, 65, 63, 61, null, 60, null, 65, null, null, null),
                listOf(41, 41, 41, 41, 44, 44, 41, 41, 48, 48, 41, 41, 44, 44, 46, 46,
                    44, 44, 46, 46, 48, 48, 44, 44, 49, 49, 48, 48, 41, 41, 41, null),
            )
            BACH_MINUET_G -> makeSteps(
                listOf(74, null, 67, 69, 71, 72, 74, null, 67, null, 67, null, 76, null, 72, 74,
                    76, 78, 79, null, 67, null, 67, null, 72, null, 74, 72, 71, 69, 67, null),
                listOf(43, null, null, null, 47, null, 50, null, 47, null, 43, null, 48, null, null, null,
                    52, null, 43, null, 47, null, 50, null, 48, null, 50, null, 47, 50, 43, null),
            )
            PD_MOZART_TURCA -> makeSteps(
                listOf(71, 69, 68, 69, 72, null, 74, 72, 71, 72, 76, null, 77, 76, 75, 76,
                    83, 81, 80, 81, 83, 81, 80, 81, 84, null, 81, 72, 71, 69, 68, 69),
                listOf(45, null, null, null, 52, null, null, null, 45, null, null, null, 52, null, null, null,
                    45, null, null, null, 52, null, null, null, 45, null, 52, null, 40, null, null, null),
            )
            PD_MOZART_K_525 -> makeSteps(
                listOf(67, null, 62, 67, null, 62, 67, 62, 67, 71, 74, null, null, null, 72, null,
                    69, 72, null, 69, 72, 69, 66, 69, 62, null, null, null, 67, 71, 74, 79),
                listOf(43, null, null, null, 43, null, null, null, 43, null, 50, null, null, null, 50, null,
                    42, null, null, null, 42, null, null, null, 38, null, null, null, 43, null, 50, null),
            )
            PD_MOZART_SYM_40 -> makeSteps(
                listOf(75, 74, 74, null, 75, 74, 74, null, 75, 74, 74, null, 79, null, 79, 77,
                    75, 75, 74, 72, 72, 70, 70, 69, 67, null, 74, 72, 72, null, 74, 72),
                listOf(43, null, null, null, 43, null, null, null, 43, null, null, null, 46, null, null, null,
                    48, null, null, null, 48, null, null, null, 50, null, null, null, 42, null, null, null),
            )
            PD_BEETHOVEN_ELISE -> makeSteps(
                listOf(76, 75, 76, 75, 76, 71, 74, 72, 69, null, 60, 64, 69, 71, null, 64,
                    68, 71, 72, null, 64, 76, 75, 76, 75, 76, 71, 74, 72, 69, null, null),
                listOf(45, null, null, null, null, null, null, null, 45, 52, 57, null, null, null, 40, 47,
                    52, null, 45, 52, 57, null, null, null, null, null, null, null, null, 45, 52, 57),
            )
            PD_BEETHOVEN_MOONLIGHT -> makeSteps(
                listOf(56, 61, 64, 56, 61, 64, 56, 61, 64, 56, 61, 64, 56, 61, 64, 56,
                    57, 61, 64, 57, 61, 64, 57, 62, 66, 57, 62, 66, 56, 60, 66, 56),
                listOf(37, null, null, null, null, null, null, null, 35, null, null, null, null, null, null, null,
                    33, null, null, null, null, null, 30, null, null, null, null, null, 32, null, null, null),
            )
            PD_BEETHOVEN_ODE -> makeSteps(
                listOf(64, 64, 65, 67, 67, 65, 64, 62, 60, 60, 62, 64, 64, null, 62, 62,
                    64, 64, 65, 67, 67, 65, 64, 62, 60, 60, 62, 64, 62, null, 60, 60),
                listOf(48, null, null, null, 43, null, null, null, 48, null, null, null, 43, null, null, null,
                    48, null, null, null, 43, null, null, null, 48, null, 41, null, 43, null, 48, null),
            )
            PD_BEETHOVEN_SYM_5 -> makeSteps(
                listOf(67, 67, 67, 63, null, null, null, null, 65, 65, 65, 62, null, null, null, null,
                    67, 67, 67, 63, 68, 68, 68, 67, 72, 72, 72, 75, 74, 72, 71, 72),
                listOf(48, null, null, 48, null, null, null, null, 43, null, null, 43, null, null, null, null,
                    48, null, null, 48, 44, null, null, 43, 48, null, null, 48, 43, null, 43, 48),
            )
            PD_SATIE_GYMNO_1 -> makeSteps(
                listOf(null, null, 78, 81, 79, 78, 73, 71, 73, 74, null, null, 69, null, null, null,
                    null, null, 78, 81, 79, 78, 73, 71, 73, 74, null, null, 69, null, 71, null),
                listOf(43, null, 54, 59, null, null, 38, null, 54, 57, null, null, 43, null, 54, 59,
                    38, null, 54, 57, null, null, 43, null, 54, 59, 38, null, 54, 57, null, null),
            )
            PD_SATIE_GNOS_1 -> makeSteps(
                listOf(65, 68, 72, 71, 68, null, 65, 68, 72, 71, 68, null, 64, 67, 71, 69,
                    67, 65, 64, null, 65, 68, 72, 74, 72, 71, 68, 65, 64, 65, null, null),
                listOf(41, null, 53, 56, null, null, 41, null, 53, 56, null, null, 48, null, 52, 55,
                    null, null, 48, null, 41, null, 53, 56, null, null, 48, null, 41, null, null, null),
            )
            PD_CHOPIN_NOCTURNE -> makeSteps(
                listOf(58, 67, null, 65, 67, 65, 63, 58, 67, null, 72, 70, 68, 67, 65, 67,
                    62, 63, 60, 58, null, 63, 65, 67, 68, 67, 65, 63, 62, 63, null, null),
                listOf(39, null, 51, 55, null, null, 46, null, 51, 55, null, null, 44, null, 51, 56,
                    46, null, 50, 53, null, null, 39, null, 51, 55, 46, null, 50, 53, 39, null),
            )
            PD_CHOPIN_PREL_4 -> makeSteps(
                listOf(59, 71, null, null, null, null, 72, 71, null, null, 71, 70, 69, null, null, 69,
                    68, 67, null, null, 66, 67, 69, 67, 66, 64, 62, 64, 66, 64, null, null),
                listOf(40, null, 47, 52, null, null, 40, null, 47, 52, null, null, 38, null, 45, 50,
                    36, null, 43, 48, null, null, 35, null, 42, 47, 40, null, 47, 52, null, null),
            )
            PD_SCARLATTI_K_141 -> makeSteps(
                listOf(62, 69, 69, 69, 65, 69, 69, 69, 64, 69, 69, 69, 62, 69, 69, 69,
                    65, 70, 70, 70, 64, 69, 69, 69, 62, 67, 67, 67, 61, 69, 69, 69),
                listOf(38, null, null, null, 41, null, null, null, 40, null, null, null, 38, null, null, null,
                    46, null, null, null, 45, null, null, null, 43, null, null, null, 45, null, null, null),
            )
            PD_PAGANINI_CAP_24 -> makeSteps(
                listOf(69, null, 69, 72, 71, 69, 76, null, 76, 77, 76, 74, 72, 71, 69, null,
                    69, null, 69, 72, 71, 69, 76, null, 76, 80, 76, 74, 72, 71, 69, null),
                listOf(45, null, null, null, 40, null, null, null, 45, null, null, null, 40, null, 45, null,
                    45, null, null, null, 40, null, null, null, 40, null, null, null, 40, null, 45, null),
            )
            PD_PACHELBEL_CANON -> makeSteps(
                listOf(78, null, 76, null, 74, null, 73, null, 71, null, 69, null, 71, null, 73, null,
                    74, 78, 81, 79, 78, 74, 78, 76, 74, 71, 74, 73, 71, 69, 71, 73),
                listOf(50, null, null, null, 45, null, null, null, 47, null, null, null, 42, null, null, null,
                    43, null, null, null, 38, null, null, null, 43, null, null, null, 45, null, null, null),
            )
            PD_VIVALDI_WINTER -> makeSteps(
                listOf(72, 72, 72, 72, 73, 73, 73, 73, 74, 74, 74, 74, 75, 75, 75, 75,
                    77, 75, 73, 72, 73, 72, 70, 68, 70, 68, 67, 65, 67, 65, 64, 65),
                listOf(41, null, 41, null, 41, null, 41, null, 41, null, 41, null, 41, null, 41, null,
                    41, null, 46, null, 48, null, 41, null, 46, null, 48, null, 48, null, 41, null),
            )
            PD_DEBUSSY_CLAIR -> makeSteps(
                listOf(null, 77, 73, null, 70, 73, 70, 68, 70, 68, 66, 68, 66, 65, 66, 65,
                    63, 65, 63, 61, null, 66, 68, 70, 73, 70, 68, 66, 65, 63, 61, null),
                listOf(37, null, 49, 53, null, null, 37, null, 49, 53, null, null, 42, null, 49, 54,
                    44, null, 51, 56, null, null, 37, null, 49, 53, 44, null, 51, 56, 37, null),
            )
            ORIG_ACID_303 -> makeSteps(
                listOf(48, null, 48, 60, 51, null, 55, 48, null, 58, 60, null, 55, 51, 48, 63,
                    48, null, 55, 60, 51, null, 48, 58, 60, null, 55, 51, 48, null, 46, 55),
                listOf(36, null, null, null, 36, null, null, null, 36, null, null, null, 36, null, null, null,
                    36, null, null, null, 36, null, null, null, 36, null, null, null, 36, null, 34, null),
            )
            ORIG_BERLIN_132 -> makeSteps(
                listOf(57, null, 60, null, 64, 57, null, 67, 64, null, 60, 57, null, 62, 64, null,
                    57, null, 60, 64, 69, null, 67, 64, 60, null, 57, null, 64, 62, 60, 57),
                listOf(45, null, null, null, 45, null, null, null, 45, null, null, null, 43, null, null, null,
                    45, null, null, null, 45, null, null, null, 41, null, null, null, 43, null, null, null),
            )
            ORIG_IDM_CLOCK -> makeSteps(
                listOf(72, null, 79, 74, null, 76, null, 69, 72, 74, null, 79, 81, null, 76, 74,
                    72, null, 67, 74, null, 76, 79, null, 74, 72, null, 69, 67, null, 72, null),
                listOf(48, null, null, null, null, null, 43, null, null, null, 45, null, null, null, null, null,
                    41, null, null, null, null, null, 43, null, null, null, 45, null, null, null, 48, null),
            )
            ORIG_IDM_GLASS -> makeSteps(
                listOf(76, 79, 83, null, 74, 79, 81, null, 72, 76, 79, null, 71, 74, 78, null,
                    76, 81, 83, null, 74, 79, 83, null, 72, 76, 81, null, 71, 74, 79, null),
                listOf(40, null, null, null, 43, null, null, null, 48, null, null, null, 47, null, null, null,
                    45, null, null, null, 43, null, null, null, 48, null, null, null, 47, null, null, null),
            )
            ORIG_ELECTRO_WALK -> makeSteps(
                listOf(50, null, 50, 62, null, 53, 57, null, 55, null, 50, 62, 60, 57, 53, null,
                    50, null, 50, 62, null, 57, 60, null, 62, null, 60, 57, 55, 53, 50, null),
                listOf(38, null, null, null, null, null, 38, null, 41, null, null, null, 43, null, null, null,
                    38, null, null, null, null, null, 38, null, 46, null, null, null, 45, null, 38, null),
            )
            ORIG_DUB_ECHO -> makeSteps(
                listOf(60, null, null, 63, null, null, 67, null, 70, null, null, 67, null, 63, null, null,
                    60, null, null, 65, null, null, 67, null, 72, null, null, 70, null, 67, 63, null),
                listOf(36, null, null, null, null, null, null, null, 41, null, null, null, null, null, null, null,
                    43, null, null, null, null, null, null, null, 36, null, null, null, null, null, null, null),
            )
            ORIG_DETROIT_ARP -> makeSteps(
                listOf(62, 65, 69, 72, 74, 72, 69, 65, 60, 64, 67, 71, 72, 71, 67, 64,
                    58, 62, 65, 69, 70, 69, 65, 62, 57, 60, 64, 67, 69, 67, 64, 60),
                listOf(38, null, null, null, 38, null, null, null, 36, null, null, null, 36, null, null, null,
                    34, null, null, null, 34, null, null, null, 33, null, null, null, 33, null, null, null),
            )
            ORIG_MINIMAL_16 -> makeSteps(
                listOf(60, null, null, 60, null, 67, null, null, 63, null, null, 60, null, null, 65, null,
                    60, null, 67, null, null, 63, null, 60, null, 70, null, null, 67, null, 63, null),
                listOf(48, null, null, null, null, null, null, null, 48, null, null, null, null, null, null, null,
                    48, null, null, null, null, null, null, null, 46, null, null, null, 48, null, null, null),
            )
            ORIG_TAPE_DRIFT -> makeSteps(
                listOf(64, null, 69, null, 71, null, 76, null, 74, null, 71, null, 69, null, 64, null,
                    67, null, 71, null, 74, null, 79, null, 76, null, 74, null, 71, null, 69, null),
                listOf(45, null, null, null, null, null, null, null, 43, null, null, null, null, null, null, null,
                    41, null, null, null, null, null, null, null, 40, null, null, null, null, null, null, null),
            )
            ORIG_POLY_BREAK -> makeSteps(
                listOf(67, 70, 74, null, 77, 67, 70, 74, null, 79, 67, 70, 74, null, 77, 65,
                    69, 72, null, 76, 65, 69, 72, null, 77, 65, 69, 72, null, 74, 70, 67),
                listOf(43, null, null, null, null, 43, null, null, null, null, 43, null, null, null, null, 41,
                    null, null, null, null, 41, null, null, null, null, 41, null, null, null, null, 43, null),
            )
            ORIG_SYNTH_84 -> makeSteps(
                listOf(57, 60, 64, 69, 64, 60, 57, 64, 53, 57, 60, 65, 60, 57, 53, 60,
                    55, 59, 62, 67, 62, 59, 55, 62, 52, 55, 59, 64, 59, 55, 52, 59),
                listOf(45, null, null, null, 45, null, null, null, 41, null, null, null, 41, null, null, null,
                    43, null, null, null, 43, null, null, null, 40, null, null, null, 40, null, null, null),
            )
            ORIG_HYPNO_16 -> makeSteps(
                listOf(53, 53, 65, 56, 53, 60, 56, 53, 53, 65, 58, 56, 53, 60, 56, 53,
                    53, 53, 65, 56, 53, 63, 60, 56, 53, 65, 60, 58, 56, 53, 51, 53),
                listOf(41, null, null, null, 41, null, null, null, 41, null, null, null, 41, null, null, null,
                    41, null, null, null, 41, null, null, null, 41, null, null, null, 39, null, 41, null),
            )
            ORIG_MUSIC_BOX -> makeSteps(
                listOf(72, null, 76, 79, null, 74, 71, null, 72, 76, 81, null, 79, null, 76, 74,
                    72, null, 77, 81, null, 79, 76, null, 74, 71, 74, 79, 76, null, 72, null),
                listOf(48, null, null, null, 43, null, null, null, 45, null, null, null, 40, null, null, null,
                    41, null, null, null, 48, null, null, null, 43, null, null, null, 48, null, null, null),
            )
            ORIG_VOCODER -> makeSteps(
                listOf(64, null, 64, 67, 69, null, 67, 64, 62, null, 62, 64, 67, null, 64, null,
                    60, null, 60, 64, 67, null, 64, 60, 59, null, 62, 64, 62, null, 60, null),
                listOf(45, null, null, null, 45, null, null, null, 43, null, null, null, 43, null, null, null,
                    41, null, null, null, 41, null, null, null, 40, null, null, null, 43, null, 45, null),
            )
            ORIG_SILVER_SLIDE -> makeSteps(
                listOf(50, 62, 50, 53, 57, 62, 50, 55, 50, 60, 57, 53, 50, 62, 50, 53,
                    50, 65, 62, 57, 53, 50, 60, 57, 55, 53, 50, 62, 57, 53, 50, 48),
                listOf(38, null, null, null, 38, null, null, null, 38, null, null, null, 38, null, null, null,
                    38, null, null, null, 38, null, null, null, 41, null, null, null, 38, null, 36, null),
            )
            ORIG_SUB_HORIZON -> makeSteps(
                listOf(60, null, null, 67, null, null, 72, null, 74, null, null, 72, null, 67, null, null,
                    65, null, null, 69, null, null, 72, null, 76, null, null, 74, null, 72, 67, null),
                listOf(36, null, null, null, null, null, null, null, 36, null, null, null, null, null, null, null,
                    41, null, null, null, null, null, null, null, 43, null, null, null, null, null, 36, null),
            )
            CHIP_OVERWORLD -> makeSteps(
                listOf(72, 76, 79, null, 76, 79, 84, null, 81, 79, 76, 74, 72, null, 74, 76,
                    79, 76, 72, 74, 76, null, 79, 81, 83, 81, 79, 76, 74, 72, 74, null),
                listOf(48, null, 55, null, 48, null, 55, null, 41, null, 48, null, 43, null, 50, null,
                    48, null, 55, null, 45, null, 52, null, 43, null, 50, null, 43, null, 48, null),
            )
            CHIP_DUNGEON -> makeSteps(
                listOf(60, 63, 66, 67, 66, 63, 60, null, 58, 61, 64, 65, 64, 61, 58, null,
                    60, 63, 67, 72, 70, 67, 63, null, 62, 65, 68, 71, 67, 65, 62, null),
                listOf(36, null, null, null, 36, null, null, null, 34, null, null, null, 34, null, null, null,
                    36, null, null, null, 43, null, null, null, 38, null, null, null, 43, null, 36, null),
            )
            CHIP_BOSS -> makeSteps(
                listOf(64, 67, 71, 72, 71, 67, 64, 71, 65, 69, 72, 74, 72, 69, 65, 72,
                    64, 68, 71, 76, 74, 71, 68, 64, 69, 72, 76, 77, 76, 72, 71, 69),
                listOf(40, 40, null, 40, 40, null, 40, 40, 41, 41, null, 41, 41, null, 41, 41,
                    40, 40, null, 40, 40, null, 40, 40, 45, 45, null, 45, 43, null, 40, null),
            )
            CHIP_SKY_CASTLE -> makeSteps(
                listOf(74, 78, 81, null, 86, 83, 81, 78, 79, 83, 86, null, 83, 81, 79, 76,
                    74, 78, 81, 86, 85, 81, 78, 74, 76, 79, 83, 81, 78, 76, 74, null),
                listOf(50, null, 57, null, 50, null, 57, null, 43, null, 50, null, 45, null, 52, null,
                    50, null, 57, null, 42, null, 49, null, 43, null, 45, null, 50, null, null, null),
            )
            CHIP_STARLIGHT -> makeSteps(
                listOf(69, 72, 76, 81, 79, 76, 72, 69, 65, 69, 72, 77, 76, 72, 69, 65,
                    67, 71, 74, 79, 77, 74, 71, 67, 64, 68, 71, 76, 74, 71, 68, 64),
                listOf(45, null, 52, null, 45, null, 52, null, 41, null, 48, null, 41, null, 48, null,
                    43, null, 50, null, 43, null, 50, null, 40, null, 47, null, 40, null, 47, null),
            )
            CHIP_WARP -> makeSteps(
                listOf(72, 75, 79, 84, 79, 75, 72, 79, 70, 74, 77, 82, 77, 74, 70, 77,
                    68, 72, 75, 80, 75, 72, 68, 75, 67, 71, 74, 79, 74, 71, 67, 74),
                listOf(48, null, null, null, 48, null, null, null, 46, null, null, null, 46, null, null, null,
                    44, null, null, null, 44, null, null, null, 43, null, null, null, 43, null, null, null),
            )
            C_64_SID_ARP -> makeSteps(
                listOf(57, 60, 64, 57, 60, 64, 57, 64, 53, 57, 60, 53, 57, 60, 53, 60,
                    55, 59, 62, 55, 59, 62, 55, 62, 52, 55, 59, 52, 55, 59, 52, 59),
                listOf(45, null, 45, null, 45, null, 45, null, 41, null, 41, null, 41, null, 41, null,
                    43, null, 43, null, 43, null, 43, null, 40, null, 40, null, 40, null, 40, null),
            )
            C_64_NINJA -> makeSteps(
                listOf(62, null, 65, 69, 67, 65, 62, null, 60, null, 64, 67, 65, 64, 60, null,
                    62, 65, 69, 74, 72, 69, 65, 62, 61, null, 64, 69, 67, 64, 61, null),
                listOf(38, null, null, null, 38, null, null, null, 36, null, null, null, 36, null, null, null,
                    38, null, null, null, 41, null, null, null, 45, null, null, null, 45, null, 38, null),
            )
            C_64_MARCH -> makeSteps(
                listOf(67, 67, 70, 74, null, 70, 74, 79, 77, 74, 70, 72, 74, null, 67, null,
                    67, 67, 70, 74, null, 72, 75, 79, 77, 75, 74, 72, 70, 69, 67, null),
                listOf(43, null, 43, null, 43, null, 43, null, 46, null, 46, null, 50, null, 43, null,
                    43, null, 43, null, 48, null, 48, null, 46, null, 50, null, 43, null, null, null),
            )
            C_64_CYBER -> makeSteps(
                listOf(60, 67, 72, 67, 63, 67, 72, 67, 65, 68, 72, 68, 62, 67, 71, 67,
                    60, 67, 75, 72, 68, 67, 63, 60, 62, 65, 67, 71, 74, 71, 67, 62),
                listOf(48, null, 48, null, 48, null, 48, null, 44, null, 44, null, 43, null, 43, null,
                    48, null, 48, null, 44, null, 44, null, 43, null, 43, null, 43, null, 48, null),
            )
            ARC_MAZE -> makeSteps(
                listOf(60, 72, 67, 64, 72, 67, 64, null, 62, 74, 69, 66, 74, 69, 66, null,
                    60, 72, 67, 64, 72, 67, 64, null, 64, 65, 66, 67, 68, 69, 71, 72),
                listOf(48, null, null, null, 48, null, null, null, 50, null, null, null, 50, null, null, null,
                    48, null, null, null, 48, null, null, null, 43, null, null, null, 43, null, 48, null),
            )
            ARC_SPACE -> makeSteps(
                listOf(55, null, 55, 58, 60, null, 58, 55, 53, null, 53, 55, 58, null, 55, null,
                    55, null, 58, 62, 65, null, 62, 58, 60, null, 58, 55, 53, 55, 58, null),
                listOf(43, null, null, null, 43, null, null, null, 41, null, null, null, 43, null, null, null,
                    43, null, null, null, 46, null, null, null, 48, null, null, null, 43, null, null, null),
            )
            ARC_CANYON -> makeSteps(
                listOf(69, null, 72, 74, 76, null, 74, 72, 69, 72, 67, null, 64, 67, 69, null,
                    72, null, 74, 76, 79, null, 76, 74, 72, 74, 76, 72, 69, null, 67, null),
                listOf(45, null, null, null, 45, null, null, null, 43, null, null, null, 40, null, 45, null,
                    48, null, null, null, 48, null, null, null, 43, null, null, null, 45, null, 43, null),
            )
            ARC_RACER -> makeSteps(
                listOf(64, 64, 67, 69, null, 67, 69, 71, 72, 71, 69, 67, 64, null, 62, 64,
                    67, 67, 71, 74, null, 71, 74, 76, 79, 76, 74, 71, 69, 67, 64, null),
                listOf(40, null, 40, null, 45, null, 45, null, 48, null, 48, null, 40, null, 43, null,
                    43, null, 43, null, 47, null, 47, null, 48, null, 43, null, 45, null, 40, null),
            )
            DOS_METAL -> makeSteps(
                listOf(52, 52, 64, 52, 52, 62, 52, 52, 60, 52, 52, 58, 52, 52, 59, 60,
                    52, 52, 64, 52, 52, 62, 52, 52, 60, 52, 52, 58, null, null, 55, 58),
                listOf(40, null, 40, null, 40, null, 40, null, 40, null, 40, null, 40, null, 40, null,
                    40, null, 40, null, 40, null, 40, null, 40, null, 40, null, null, null, 38, 40),
            )
            DOS_COMMANDER -> makeSteps(
                listOf(60, 64, 67, null, 69, 67, 64, 60, 62, 65, 69, null, 71, 69, 65, 62,
                    60, 64, 67, 72, 71, 69, 67, 64, 62, 67, 71, 74, 72, null, 67, null),
                listOf(48, null, null, null, 48, null, null, null, 50, null, null, null, 43, null, null, null,
                    48, null, null, null, 45, null, null, null, 43, null, null, null, 48, null, null, null),
            )
            DOS_CAVE -> makeSteps(
                listOf(69, 72, 76, 72, 69, 72, 76, 79, 77, 74, 71, 74, 77, 74, 71, 67,
                    69, 72, 76, 81, 79, 76, 72, 69, 68, 71, 76, 79, 76, 71, 68, 64),
                listOf(45, null, null, null, 45, null, null, null, 43, null, null, null, 43, null, null, null,
                    45, null, null, null, 41, null, null, null, 40, null, null, null, 40, null, 45, null),
            )
            DOS_PIRATE -> makeSteps(
                listOf(67, null, 72, 74, 76, 74, 72, 71, 69, null, 72, 69, 67, null, 64, null,
                    65, 67, 69, 72, 71, 69, 67, 65, 64, 67, 72, 74, 72, null, null, null),
                listOf(48, null, null, null, 48, null, null, null, 45, null, null, null, 48, null, null, null,
                    41, null, null, null, 43, null, null, null, 48, null, 43, null, 48, null, null, null),
            )
            DOS_JETPACK -> makeSteps(
                listOf(62, 66, 69, 74, null, 73, 71, 69, 67, 71, 74, 79, null, 78, 76, 74,
                    73, 69, 64, 69, 73, 76, 79, 76, 74, 71, 69, 66, 62, null, 69, null),
                listOf(38, null, 45, null, 38, null, 45, null, 43, null, 50, null, 43, null, 50, null,
                    45, null, 52, null, 45, null, 52, null, 50, null, 45, null, 38, null, null, null),
            )
            PD_KOROBEINIKI -> makeSteps(
                listOf(76, null, 71, 72, 74, null, 72, 71, 69, null, 69, 72, 76, null, 74, 72,
                    71, null, 71, 72, 74, null, 76, null, 72, null, 69, null, 69, null, null, null),
                listOf(40, null, 47, null, 40, null, 47, null, 45, null, 52, null, 45, null, 52, null,
                    40, null, 47, null, 40, null, 47, null, 45, null, 52, null, 45, null, null, null),
            )
            PD_GREENSLEEVES -> makeSteps(
                listOf(69, 72, null, 74, 76, 77, 76, 74, 71, null, 67, 69, 71, 72, 69, null,
                    69, 68, 69, 71, 68, null, 64, null, 69, 72, null, 74, 76, 74, 72, 69),
                listOf(45, null, null, null, 48, null, null, null, 43, null, null, null, 45, null, null, null,
                    45, null, null, null, 40, null, null, null, 45, null, null, null, 40, null, 45, null),
            )
            PD_MOUNTAIN_KING -> makeSteps(
                listOf(59, 61, 62, 64, 66, 62, 66, null, 65, 61, 65, null, 64, 60, 64, null,
                    59, 61, 62, 64, 66, 62, 66, 71, 69, 66, 62, 66, 69, null, null, null),
                listOf(47, null, null, null, 47, null, null, null, 46, null, null, null, 45, null, null, null,
                    47, null, null, null, 47, null, null, null, 50, null, null, null, 50, null, 47, null),
            )
            CHIP_WALTZ -> makeSteps(
                listOf(64, 67, 72, 71, 69, 67, 65, 69, 74, 72, 71, 69, 67, 71, 76, 74,
                    72, 71, 69, 72, 76, 74, 72, 69, 67, 64, 60, 64, 67, 72, null, null),
                listOf(48, null, null, 48, null, null, 41, null, null, 41, null, null, 43, null, null, 43,
                    null, null, 45, null, null, 41, null, null, 43, null, null, 48, null, null, null, null),
            )
            CHIP_FANFARE -> makeSteps(
                listOf(72, 72, 72, 72, null, 68, null, 70, 72, null, 70, 72, null, null, 79, null,
                    76, 79, 84, null, 81, 79, 76, 74, 72, 76, 79, 84, null, null, null, null),
                listOf(48, null, 48, null, null, 44, null, 46, 48, null, 46, 48, null, null, 43, null,
                    48, null, 48, null, 41, null, 43, null, 48, null, 43, 48, null, null, null, null),
            )
            CIN_NOIR_FOG -> makeSteps(
                listOf(65, null, 69, 72, 74, null, 72, 69, 65, null, 69, 72, 76, null, 74, 72,
                    67, null, 70, 74, 77, null, 74, 70, 65, null, 69, 72, 74, null, 72, 69),
                listOf(41, null, null, null, 41, null, null, null, 45, null, null, null, 45, null, null, null,
                    46, null, null, null, 43, null, null, null, 41, null, null, null, 41, null, null, null),
            )
            CIN_ANALOG_PULSE -> makeSteps(
                listOf(60, 64, 67, 71, 72, 71, 67, 64, 60, 64, 67, 71, 72, 71, 67, 64,
                    57, 60, 64, 67, 69, 67, 64, 60, 57, 60, 64, 67, 69, 67, 64, 60),
                listOf(36, null, null, null, null, null, null, null, 36, null, null, null, null, null, null, null,
                    33, null, null, null, null, null, null, null, 33, null, null, null, null, null, null, null),
            )
            CIN_MIDNIGHT -> makeSteps(
                listOf(69, null, 76, 74, 76, 79, 76, null, 69, null, 76, 74, 76, 81, 76, null,
                    69, null, 76, 74, 76, 79, 76, 74, 72, 71, 69, null, 64, null, 69, null),
                listOf(45, null, null, null, 45, null, null, null, 41, null, null, null, 41, null, null, null,
                    43, null, null, null, 43, null, null, null, 40, null, null, null, 45, null, null, null),
            )
            CIN_GALLOP -> makeSteps(
                listOf(52, null, 52, 52, 55, null, 52, 52, 57, null, 52, 52, 59, 57, 55, 52,
                    64, null, 67, 71, 74, null, 71, 67, 64, null, 62, 64, 59, null, 52, null),
                listOf(40, null, 40, 40, 40, null, 40, 40, 40, null, 40, 40, 40, null, 40, 40,
                    40, null, 40, 40, 43, null, 43, 43, 45, null, 45, 45, 47, null, 40, null),
            )
            CIN_ODD_METER -> makeSteps(
                listOf(60, 64, 66, 69, 67, 64, 60, 57, 54, 54, 54, 55, null, 54, 55, 57,
                    60, 64, 66, 69, 71, 69, 66, 64, 60, 57, 55, 57, 60, null, null, null),
                listOf(48, null, null, null, 43, null, null, null, 42, null, null, 43, null, null, null, null,
                    48, null, null, null, 45, null, null, null, 43, null, null, null, 48, null, null, null),
            )
            CIN_SNEAK -> makeSteps(
                listOf(63, 64, null, 66, 67, null, 63, 64, 66, 67, 72, 71, 64, 67, 71, 70,
                    null, 69, 67, 64, 62, 64, null, null, 63, 64, 66, 67, 71, 70, 69, 67),
                listOf(40, null, null, null, 40, null, null, null, 40, null, null, null, 40, null, null, 46,
                    null, 45, null, 40, null, 40, null, null, 40, null, null, null, 40, null, 47, null),
            )
            CIN_SPY_54 -> makeSteps(
                listOf(55, null, 55, null, 58, 60, 55, null, 55, null, 53, 54, 55, null, 55, null,
                    58, 60, 55, null, 55, null, 53, 54, 70, 67, 62, null, 70, 67, 61, null),
                listOf(43, null, null, null, 46, 48, 43, null, null, null, 41, 42, 43, null, null, null,
                    46, 48, 43, null, null, null, 41, 42, 43, null, 43, null, 43, null, 43, null),
            )
            CIN_HIGHWAY -> makeSteps(
                listOf(64, 65, 64, 69, 64, 65, 64, 69, 64, 65, 64, 67, 65, 64, 62, 64,
                    64, 65, 64, 71, 64, 65, 64, 72, 71, 69, 67, 65, 64, 62, 64, null),
                listOf(40, 40, 40, 40, 40, 40, 40, 40, 41, 41, 41, 41, 43, 43, 43, 43,
                    40, 40, 40, 40, 45, 45, 45, 45, 43, 43, 43, 43, 40, 40, 40, 40),
            )
            CIN_STRINGS -> makeSteps(
                listOf(72, null, 75, 79, 74, null, 77, 80, 75, null, 79, 84, 74, null, 77, 79,
                    72, null, 75, 79, 70, null, 74, 77, 68, null, 72, 75, 67, null, 71, 74),
                listOf(48, null, null, null, 43, null, null, null, 48, null, null, null, 43, null, null, null,
                    48, null, null, null, 46, null, null, null, 44, null, null, null, 43, null, null, null),
            )
            CIN_MUSIC_BOX -> makeSteps(
                listOf(72, 79, 76, 72, 71, 79, 74, 71, 69, 76, 72, 69, 68, 76, 71, 68,
                    72, 81, 76, 72, 71, 79, 74, 71, 69, 77, 72, 69, 68, 76, 71, null),
                listOf(48, null, null, null, 47, null, null, null, 45, null, null, null, 44, null, null, null,
                    48, null, null, null, 47, null, null, null, 45, null, null, null, 40, null, null, null),
            )
            CIN_ORBIT -> makeSteps(
                listOf(62, null, 69, null, 74, null, 76, 74, 69, null, 65, null, 69, null, 72, 69,
                    62, null, 69, null, 77, null, 76, 74, 72, null, 69, null, 67, null, 69, null),
                listOf(38, null, null, null, null, null, null, null, 41, null, null, null, null, null, null, null,
                    46, null, null, null, null, null, null, null, 45, null, null, null, 38, null, null, null),
            )
            CIN_RAIN_ALLEY -> makeSteps(
                listOf(60, 63, 67, null, 70, 67, 63, 62, 60, 63, 67, null, 72, 70, 67, 63,
                    65, 68, 72, null, 70, 68, 65, 63, 62, 65, 67, 71, 74, 71, 67, null),
                listOf(36, null, null, null, 36, null, null, null, 48, null, null, null, 46, null, null, null,
                    41, null, null, null, 41, null, null, null, 43, null, null, null, 43, null, 36, null),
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

// MARK: - 16 Open-Source Mutable Instruments Plaits Engines ("Hair" Mode)

enum class KerfPlaitsEngine(
    val displayName: String,
    val lcdCode: String,
    val knob0: String,
    val knob1: String,
    val knob2: String,
    val knob3: String = "DECAY",
) {
    // Green Bank (Pitched / Harmonic)
    VIRTUAL_ANALOG("01 · Virtual Analog", "UA", "DETUNE", "PW", "SYNC"),
    WAVESHAPING("02 · Waveshaper", "SHP", "SHAPE", "FOLD", "ASYM"),
    TWO_OP_FM("03 · 2-Op FM", "Fn", "RATIO", "INDEX", "FDBK"),
    GRAIN_FORMANT("04 · Grain Formant", "Frn", "F-RAT", "FORMNT", "WIDTH"),
    HARMONIC_ADDITIVE("05 · Additive", "Add", "BUMP", "PEAK", "SHAPE"),
    WAVETABLE("06 · Wavetable", "Utb", "BANK", "ROW", "COL"),
    CHORD("07 · Chord", "CHd", "CHORD", "INVERT", "SHAPE"),
    SPEECH("08 · Speech Formant", "SPCH", "VOICE", "VOWEL", "FORMNT"),

    // Red Bank (Physical Modeling, Swarm, Noise & Percussion)
    SWARM("09 · Swarm Saw", "SUrn", "SPREAD", "DENSE", "GAIN"),
    FILTERED_NOISE("10 · Filtered Noise", "nOIZ", "TYPE", "CLOCK", "RESO"),
    PARTICLE("11 · Particle Dust", "dUSt", "FREQ-R", "DENSE", "FILTER"),
    STRING("12 · String", "StrG", "INHARM", "BRIGHT", "DAMP"),
    MODAL("13 · Modal Bell", "nOdL", "INHARM", "BRIGHT", "DAMP"),
    BASS_DRUM("14 · Analog Kick", "bd", "PUNCH", "TONE", "DRIVE"),
    SNARE_DRUM("15 · Analog Snare", "Snr", "SNAP", "TONE", "NOISE"),
    HI_HAT("16 · Metallic Hat", "HH", "METAL", "TONE", "HPF");

    val isRedBank: Boolean
        get() = ordinal >= 8

    val bankLabel: String
        get() = if (isRedBank) "RED" else "GRN"

    val knobLabels: List<String>
        get() = listOf(knob0, knob1, knob2, knob3)

    fun next(): KerfPlaitsEngine = entries[(ordinal + 1) % entries.size]

    fun stepped(delta: Int): KerfPlaitsEngine {
        val count = entries.size
        val idx = ((ordinal + delta) % count + count) % count
        return entries[idx]
    }

    /** Generates a deterministic 128-sample waveform contour for the Braun LCD in Hair mode. */
    fun previewWaveform(harmonics: Float, timbre: Float, morph: Float, count: Int = 128): FloatArray {
        val hd = harmonics.coerceIn(0f, 1f).toDouble()
        val td = timbre.coerceIn(0f, 1f).toDouble()
        val md = morph.coerceIn(0f, 1f).toDouble()
        val twoPi = 2.0 * PI
        val denom = max(1, count - 1).toDouble()
        val ratios = doubleArrayOf(0.5, 1.0, 1.5, 2.0, 3.0, 4.0, 5.0, 7.0)
        return FloatArray(count) { i ->
            val p = i.toDouble() / denom
            val v = when (this) {
                VIRTUAL_ANALOG -> {
                    val pw = 0.1 + td * 0.8
                    val sq = if (p < pw) 0.65 else -0.65
                    val saw = (2.0 * ((p * (1.0 + hd * 0.5)) % 1.0) - 1.0) * 0.7
                    sq * (1.0 - md * 0.6) + saw * (0.4 + md * 0.6)
                }
                WAVESHAPING -> {
                    val tri = 1.0 - 4.0 * abs(p - 0.5)
                    sin((tri + (md - 0.5) * 0.55) * (1.0 + td * 4.5) * PI * 0.5)
                }
                TWO_OP_FM -> {
                    val r = ratios[(hd * ratios.size).toInt().coerceIn(0, ratios.lastIndex)]
                    val mod = sin(p * twoPi * r + md * sin(p * twoPi * r)) * (td * 4.5)
                    sin(p * twoPi + mod)
                }
                GRAIN_FORMANT -> {
                    val win = 0.5 * (1.0 - cos(p * twoPi))
                    val env = win.coerceAtLeast(0.0).pow(0.5 + md * 2.5)
                    sin(p * twoPi * (2.0 + td * 8.0)) * env * 0.95
                }
                HARMONIC_ADDITIVE -> {
                    var sum = 0.0
                    val center = 1.0 + hd * 6.0
                    for (k in 1..8) {
                        val dist = abs(k.toDouble() - center)
                        val amp = exp(-dist * (0.25 + td * 1.1)) * (if (k % 2 == 0) (0.3 + md * 0.7) else 1.0)
                        sum += sin(p * twoPi * k.toDouble()) * amp
                    }
                    tanh(sum * 0.45)
                }
                WAVETABLE -> {
                    val bank = sin(p * twoPi) * (1.0 - hd) + sin(p * twoPi * 3.0) * hd
                    tanh((bank + sin(p * twoPi * (2.0 + td * 5.0)) * (0.25 + md * 0.65)) * 0.85)
                }
                CHORD -> {
                    (sin(p * twoPi) + sin(p * twoPi * (1.25 + hd * 0.25)) + sin(p * twoPi * 1.5) + sin(p * twoPi * (1.75 + td * 0.5))) * 0.24
                }
                SPEECH -> {
                    val f1 = 2.0 + td * 3.0
                    val f2 = 5.0 + hd * 6.0
                    (sin(p * twoPi * f1) * 0.55 + sin(p * twoPi * f2) * 0.35) * (0.55 + 0.45 * sin(p * twoPi + md * 1.8))
                }
                SWARM -> {
                    var s = 0.0
                    for (k in 0 until 5) {
                        val det = 1.0 + (k.toDouble() - 2.0) * (0.04 + hd * 0.14)
                        val ph = (p * det) % 1.0
                        s += (2.0 * ph - 1.0) * (0.4 + td * 0.6)
                    }
                    tanh(s * (0.24 + md * 0.3))
                }
                FILTERED_NOISE -> {
                    val qStep = max(4.0, 6.0 + td * 44.0)
                    val q = floor(p * qStep) / qStep
                    val hash = sin(q * 127.1 + hd * 19.3) * 43758.5453
                    val n = (hash - floor(hash)) * 2.0 - 1.0
                    n * (0.45 + md * 0.5) * sin(p * PI)
                }
                PARTICLE -> {
                    val dense = 4.0 + td * 14.0
                    val grain = sin(p * twoPi * dense)
                    val env = max(0.0, sin(p * PI * (2.0 + hd * 5.0))).pow(3.0)
                    grain * env * (0.65 + md * 0.35)
                }
                STRING -> {
                    val damp = exp(-p * (1.2 + md * 2.8))
                    (sin(p * twoPi * 2.0) + sin(p * twoPi * (4.0 + hd * 0.7)) * (0.3 + td * 0.55) + sin(p * twoPi * (6.0 + hd * 1.6)) * td * 0.35) * damp * 0.62
                }
                MODAL -> {
                    val damp = exp(-p * (1.0 + md * 2.5))
                    (sin(p * twoPi * 1.0) + sin(p * twoPi * (2.756 + hd * 0.6)) * (0.4 + td * 0.5) + sin(p * twoPi * 5.404) * td * 0.35) * damp * 0.62
                }
                BASS_DRUM -> {
                    val sweep = exp(-p * (2.5 + hd * 5.0))
                    val env = exp(-p * (1.2 + (1.0 - md) * 1.5))
                    tanh(sin(p * twoPi * (1.2 + sweep * (2.5 + td * 3.0))) * (1.0 + md * 1.8)) * env
                }
                SNARE_DRUM -> {
                    val body = sin(p * twoPi * (2.0 + hd * 2.0)) * exp(-p * 3.5)
                    val hVal = sin(i.toDouble() * 91.7 + td * 13.0) * 19381.1
                    val noise = ((hVal - floor(hVal)) * 2.0 - 1.0) * exp(-p * 2.2) * (0.25 + md * 0.75)
                    tanh(body * 0.75 + noise * 0.75)
                }
                HI_HAT -> {
                    val c = sin(p * twoPi * (7.0 + hd * 4.0)) * sin(p * twoPi * (11.3 + td * 6.0))
                    c * exp(-p * (1.8 + (1.0 - md) * 2.5)) * 0.85
                }
            }
            v.coerceIn(-1.0, 1.0).toFloat()
        }
    }

    companion object {
        fun fromOrdinal(ord: Int): KerfPlaitsEngine = entries.getOrElse(ord) { VIRTUAL_ANALOG }
    }
}

// MARK: - 10 Classic 8-Bit Video Game Sound Generators (PWM, Triangle & HPF)

enum class KerfEightBitEngine(
    val bankLabel: String,
    val displayName: String,
    val lcdCode: String,
    val knob0: String,
    val knob1: String,
    val knob2: String,
    val knob3: String = "DECAY",
) {
    NES_PULSE("PWM", "01 · NES Pulse", "P25", "DUTY", "BIT", "HPF"),
    SID_PWM("PWM", "02 · SID PWM", "PUn", "WIDTH", "PWM", "HPF"),
    DUAL_PWM("PWM", "03 · Dual PWM", "dPU", "WIDTH", "DETUNE", "HPF"),
    NES_TRIANGLE("TRI", "04 · NES 4-Bit Tri", "trI", "STEPS", "SUB", "HPF"),
    GB_WAVE_TRI("TRI", "05 · GB Wave Tri", "GbU", "MORPH", "CRUSH", "HPF"),
    SID_TRI_RING("TRI", "06 · SID Tri Ring", "rIn", "RATIO", "RING", "HPF"),
    HPF_PULSE("HPF", "07 · HPF Pulse", "HPF", "CUTOFF", "RESO", "DUTY"),
    HPF_TRIANGLE("HPF", "08 · HPF Triangle", "Htr", "CUTOFF", "RESO", "FOLD"),
    ATARI_POLY_HPF("HPF", "09 · Atari Poly HPF", "AtA", "POLY", "HPF", "DUTY"),
    CHIP_ARP_PWM("PWM", "10 · Chip Arp PWM", "ArP", "CHORD", "WIDTH", "HPF");

    val knobLabels: List<String>
        get() = listOf(knob0, knob1, knob2, knob3)

    fun next(): KerfEightBitEngine = entries[(ordinal + 1) % entries.size]

    fun stepped(delta: Int): KerfEightBitEngine {
        val count = entries.size
        val idx = ((ordinal + delta) % count + count) % count
        return entries[idx]
    }

    /** Generates a deterministic 128-sample chiptune waveform contour for the Braun LCD in 8-bit mode. */
    fun previewWaveform(p1: Float, p2: Float, p3: Float, count: Int = 128): FloatArray {
        val a = p1.coerceIn(0f, 1f).toDouble()
        val b = p2.coerceIn(0f, 1f).toDouble()
        val c = p3.coerceIn(0f, 1f).toDouble()
        val twoPi = 2.0 * PI
        val denom = max(1, count - 1).toDouble()
        val out = FloatArray(count)
        var hpPrevIn = 0.0
        var hpPrevOut = 0.0

        for (i in 0 until count) {
            val p = i.toDouble() / denom
            val cyc = (p * 2.0) % 1.0
            val raw: Double
            val hpfMix: Double
            when (this) {
                NES_PULSE -> {
                    val pw = 0.08 + a * 0.44
                    val sq = if (cyc < pw) 0.80 else -0.80
                    val steps = max(2.0, 16.0 - b * 12.0)
                    raw = floor(sq * steps + 0.5) / steps
                    hpfMix = c * 0.65
                }
                SID_PWM -> {
                    val pw = (0.12 + a * 0.68 + sin(p * twoPi) * (0.06 + b * 0.30)).coerceIn(0.06, 0.94)
                    raw = if (cyc < pw) 0.80 else -0.80
                    hpfMix = c * 0.65
                }
                DUAL_PWM -> {
                    val pw = 0.12 + a * 0.68
                    val c2 = (p * (2.05 + b * 0.45)) % 1.0
                    raw = ((if (cyc < pw) 0.5 else -0.5) + (if (c2 < (1.0 - pw)) 0.5 else -0.5)) * 0.85
                    hpfMix = c * 0.65
                }
                NES_TRIANGLE -> {
                    val tri = 1.0 - 4.0 * abs(cyc - 0.5)
                    val levels = max(3.0, 16.0 - a * 12.0)
                    val q = floor(tri * levels + 0.5) / levels
                    val sub = 1.0 - 4.0 * abs(p - 0.5)
                    raw = (q + sub * b * 0.45) / (1.0 + b * 0.45)
                    hpfMix = c * 0.55
                }
                GB_WAVE_TRI -> {
                    val knee = 0.12 + a * 0.76
                    val wave = if (cyc < knee) (2.0 * (cyc / knee) - 1.0) else (1.0 - 2.0 * ((cyc - knee) / (1.0 - knee)))
                    val lv = max(2.0, 14.0 - b * 11.0)
                    raw = floor(wave * lv + 0.5) / lv
                    hpfMix = c * 0.60
                }
                SID_TRI_RING -> {
                    val triA = 1.0 - 4.0 * abs(cyc - 0.5)
                    val mult = 1.0 + floor(a * 5.0) * 0.5
                    val c2 = (p * 2.0 * mult) % 1.0
                    val triB = 1.0 - 4.0 * abs(c2 - 0.5)
                    raw = triA * (1.0 - b * 0.7) + (triA * triB) * (0.3 + b * 0.85)
                    hpfMix = c * 0.60
                }
                HPF_PULSE -> {
                    val pw = 0.08 + c * 0.44
                    raw = (if (cyc < pw) 0.82 else -0.82) + sin(cyc * twoPi * (2.0 + a * 6.0)) * (b * 0.32)
                    hpfMix = 0.30 + a * 0.62
                }
                HPF_TRIANGLE -> {
                    val tri = 1.0 - 4.0 * abs(cyc - 0.5)
                    raw = sin(tri * (1.0 + c * 3.5) * PI * 0.5) + sin(cyc * twoPi * (3.0 + a * 5.0)) * (b * 0.28)
                    hpfMix = 0.30 + a * 0.62
                }
                ATARI_POLY_HPF -> {
                    val pw = 0.15 + c * 0.40
                    val sq = if (cyc < pw) 0.65 else -0.65
                    val polyBit = ((i * (3 + a * 11).toInt()) xor (i ushr 1)) and 1
                    val poly = if (polyBit == 0) 0.72 else -0.72
                    raw = sq * (1.0 - a * 0.65) + poly * (0.25 + a * 0.65)
                    hpfMix = 0.25 + b * 0.68
                }
                CHIP_ARP_PWM -> {
                    val pw = 0.10 + b * 0.42
                    val step = (p * 6.0).toInt() % 3
                    val mult = when (step) {
                        0 -> 2.0
                        1 -> 2.4 + a * 0.4
                        else -> 3.0
                    }
                    val ac = (p * mult) % 1.0
                    raw = if (ac < pw) 0.82 else -0.82
                    hpfMix = c * 0.60
                }
            }

            val alpha = 0.92 - hpfMix * 0.55
            val hp = alpha * (hpPrevOut + raw - hpPrevIn)
            hpPrevIn = raw
            hpPrevOut = hp
            val blended = raw * (1.0 - hpfMix * 0.78) + hp * (hpfMix * 0.95)
            out[i] = blended.coerceIn(-1.0, 1.0).toFloat()
        }
        return out
    }

    companion object {
        fun fromOrdinal(ord: Int): KerfEightBitEngine = entries.getOrElse(ord) { NES_PULSE }
    }
}

// MARK: - 11 Reorderable FX Units (4 Knobs Each)

enum class KerfFXType(
    val displayName: String,
    val shortCode: String,
    val knob1: String,
    val knob2: String,
    val knob3: String,
    val knob4: String,
    val defaultEnabled: Boolean,
    val defaultP1: Float,
    val defaultP2: Float,
    val defaultP3: Float,
    val defaultP4: Float,
) {
    DISTORTION("Distortion", "DIST", "DRIVE", "TONE", "ASYM", "MIX", false, 0.45f, 0.62f, 0.35f, 0.55f),
    REVERB("Reverb", "REVB", "DECAY", "DAMP", "PRE", "MIX", true, 0.52f, 0.42f, 0.25f, 0.34f),
    REVERSE_BLOOM("Reverse Bloom", "BLOM", "SWELL", "SIZE", "DAMP", "MIX", false, 0.62f, 0.58f, 0.38f, 0.64f),
    DELAY("Delay", "DLAY", "TIME", "FDBK", "TONE", "MIX", false, 0.44f, 0.45f, 0.52f, 0.38f),
    PHASER("Phaser", "PHSR", "RATE", "DEPTH", "FDBK", "MIX", false, 0.34f, 0.68f, 0.46f, 0.72f),
    FLANGER("Flanger", "FLNG", "RATE", "DEPTH", "FDBK", "MIX", false, 0.28f, 0.60f, 0.42f, 0.68f),
    BITCRUSH("Bitcrush", "CRSH", "BITS", "RATE", "JITTER", "MIX", false, 0.42f, 0.36f, 0.22f, 0.55f),
    CHORUS("Chorus", "CHOR", "RATE", "DEPTH", "WIDTH", "MIX", false, 0.36f, 0.58f, 0.65f, 0.48f),
    TAPE("Tape", "TAPE", "WOW", "DRIVE", "AGE", "MIX", false, 0.42f, 0.48f, 0.34f, 0.72f),
    FREEZE("Granular Freeze", "FREZ", "FREEZE", "SIZE", "SHIMR", "MIX", false, 0.58f, 0.52f, 0.30f, 0.65f),
    HARMONIC_TREMOLO("Harmonic Tremolo", "TREM", "RATE", "DEPTH", "XOVER", "MIX", false, 0.38f, 0.68f, 0.46f, 0.78f);
}

data class KerfFXSlotState(
    val type: KerfFXType,
    val isEnabled: Boolean,
    val p1: Float,
    val p2: Float,
    val p3: Float,
    val p4: Float,
) {
    fun withKnob(knob: Int, value: Float): KerfFXSlotState {
        val c = value.coerceIn(0f, 1f)
        return when (knob) {
            0 -> copy(p1 = c)
            1 -> copy(p2 = c)
            2 -> copy(p3 = c)
            else -> copy(p4 = c)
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
                p4 = fx.defaultP4,
            )
        }
    }
}

// MARK: - Complete Bluetooth MIDI CC Target Map (All Synth + 11 FX Parameters)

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
    PLAITS_ENGINE("Plaits Engine (Hair)", 27),
    SWING("Sequencer Swing", 28),
    TURING_MACHINE("Turing Machine", 29),
    EIGHT_BIT_ENGINE("8-Bit Chip Engine", 62),
    ARP_MODE("Arpeggiator Mode", 63),
    ARP_LATCH("Arpeggiator Latch", 64),

    FX_DISTORTION_ON("Distortion On/Off", 30, true),
    FX_DISTORTION_P1("Distortion Drive", 31, true),
    FX_DISTORTION_P2("Distortion Tone", 32, true),
    FX_DISTORTION_P3("Distortion Asym", 33, true),
    FX_DISTORTION_P4("Distortion Mix", 75, true),
    FX_REVERB_ON("Reverb On/Off", 34, true),
    FX_REVERB_P1("Reverb Decay", 35, true),
    FX_REVERB_P2("Reverb Damp", 36, true),
    FX_REVERB_P3("Reverb Pre-Delay", 37, true),
    FX_REVERB_P4("Reverb Mix", 76, true),
    FX_REVERSE_BLOOM_ON("Reverse Bloom On/Off", 38, true),
    FX_REVERSE_BLOOM_P1("Reverse Bloom Swell", 39, true),
    FX_REVERSE_BLOOM_P2("Reverse Bloom Size", 40, true),
    FX_REVERSE_BLOOM_P3("Reverse Bloom Damp", 41, true),
    FX_REVERSE_BLOOM_P4("Reverse Bloom Mix", 77, true),
    FX_DELAY_ON("Delay On/Off", 42, true),
    FX_DELAY_P1("Delay Time", 43, true),
    FX_DELAY_P2("Delay Feedback", 44, true),
    FX_DELAY_P3("Delay Tone", 45, true),
    FX_DELAY_P4("Delay Mix", 78, true),
    FX_PHASER_ON("Phaser On/Off", 46, true),
    FX_PHASER_P1("Phaser Rate", 47, true),
    FX_PHASER_P2("Phaser Depth", 48, true),
    FX_PHASER_P3("Phaser Feedback", 49, true),
    FX_PHASER_P4("Phaser Mix", 79, true),
    FX_FLANGER_ON("Flanger On/Off", 50, true),
    FX_FLANGER_P1("Flanger Rate", 51, true),
    FX_FLANGER_P2("Flanger Depth", 52, true),
    FX_FLANGER_P3("Flanger Feedback", 53, true),
    FX_FLANGER_P4("Flanger Mix", 80, true),
    FX_BITCRUSH_ON("Bitcrush On/Off", 54, true),
    FX_BITCRUSH_P1("Bitcrush Bits", 55, true),
    FX_BITCRUSH_P2("Bitcrush Rate", 56, true),
    FX_BITCRUSH_P3("Bitcrush Jitter", 57, true),
    FX_BITCRUSH_P4("Bitcrush Mix", 81, true),
    FX_CHORUS_ON("Chorus On/Off", 58, true),
    FX_CHORUS_P1("Chorus Rate", 59, true),
    FX_CHORUS_P2("Chorus Depth", 60, true),
    FX_CHORUS_P3("Chorus Width", 61, true),
    FX_CHORUS_P4("Chorus Mix", 82, true),
    FX_TAPE_ON("Tape On/Off", 83, true),
    FX_TAPE_P1("Tape Wow", 84, true),
    FX_TAPE_P2("Tape Drive", 85, true),
    FX_TAPE_P3("Tape Age", 86, true),
    FX_TAPE_P4("Tape Mix", 87, true),
    FX_FREEZE_ON("Freeze On/Off", 88, true),
    FX_FREEZE_P1("Freeze Hold", 89, true),
    FX_FREEZE_P2("Freeze Size", 90, true),
    FX_FREEZE_P3("Freeze Shimmer", 91, true),
    FX_FREEZE_P4("Freeze Mix", 92, true),
    FX_HARMONIC_TREM_ON("Harmonic Trem On/Off", 93, true),
    FX_HARMONIC_TREM_P1("Harmonic Trem Rate", 94, true),
    FX_HARMONIC_TREM_P2("Harmonic Trem Depth", 95, true),
    FX_HARMONIC_TREM_P3("Harmonic Trem Xover", 96, true),
    FX_HARMONIC_TREM_P4("Harmonic Trem Mix", 97, true);
}

// MARK: - Lock-Free Real-Time 11-FX Stereo Chain Processor (4 Knobs Each)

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
 * Lock-free 11-slot reorderable stereo FX rack (4 knobs each) processed directly on the real-time audio thread.
 * Zero heap allocations per frame.
 */
class KerfFXChain(
    val sampleRate: Double = BrownBandCurve.SAMPLE_RATE,
) {
    companion object {
        val FX_COUNT = KerfFXType.entries.size
        const val PARAMS_PER_FX = 4
    }

    private val orderAtoms = AtomicIntegerArray(FX_COUNT)
    private val enabledAtoms = AtomicIntegerArray(FX_COUNT)
    private val paramAtoms = AtomicIntegerArray(FX_COUNT * PARAMS_PER_FX)
    private val smoothParams = DoubleArray(FX_COUNT * PARAMS_PER_FX)

    private var distToneL = 0.0
    private var distToneR = 0.0

    private val revPreL = FXDelayLine((sampleRate * 0.12).toInt())
    private val revPreR = FXDelayLine((sampleRate * 0.12).toInt())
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
    private val bloomPreApL: Array<FXAllpassDelay>
    private val bloomPreApR: Array<FXAllpassDelay>
    private val bloomApL: Array<FXAllpassDelay>
    private val bloomApR: Array<FXAllpassDelay>
    private var bloomFbL = 0.0
    private var bloomFbR = 0.0
    private var bloomLpL = 0.0
    private var bloomLpR = 0.0
    private var bloomHpStateL = 0.0
    private var bloomHpStateR = 0.0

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

    // Tape FX state
    private val tapeLineL = FXDelayLine((sampleRate * 0.045).toInt())
    private val tapeLineR = FXDelayLine((sampleRate * 0.045).toInt())
    private var tapeWowPhase = 0.0
    private var tapeFlutterPhase = 0.0
    private var tapeLpL = 0.0
    private var tapeLpR = 0.0
    private var tapeBumpL = 0.0
    private var tapeBumpR = 0.0
    private var fxNoiseSeed = -0x2e4ab5cd2e6d12fdL // 0xD1B54A32D192ED03UL

    // Granular Freeze FX state
    private val freezeSize: Int
    private val freezeMask: Int
    private val freezeBufL: DoubleArray
    private val freezeBufR: DoubleArray
    private var freezeWriteIdx = 0
    private var freezeGrainPhase = 0.0
    private var freezeShimPhase = 0.0
    private var freezeLpL = 0.0
    private var freezeLpR = 0.0

    // Harmonic Tremolo state
    private var tremPhase = 0.0
    private var tremLpL = 0.0
    private var tremLpR = 0.0

    @JvmField var outLeft = 0.0
    @JvmField var outRight = 0.0

    init {
        for (fx in KerfFXType.entries) {
            val idx = fx.ordinal
            val base = idx * PARAMS_PER_FX
            orderAtoms.set(idx, idx)
            enabledAtoms.set(idx, if (fx.defaultEnabled) 1 else 0)
            paramAtoms.set(base + 0, fx.defaultP1.toRawBits())
            paramAtoms.set(base + 1, fx.defaultP2.toRawBits())
            paramAtoms.set(base + 2, fx.defaultP3.toRawBits())
            paramAtoms.set(base + 3, fx.defaultP4.toRawBits())
            smoothParams[base + 0] = fx.defaultP1.toDouble()
            smoothParams[base + 1] = fx.defaultP2.toDouble()
            smoothParams[base + 2] = fx.defaultP3.toDouble()
            smoothParams[base + 3] = fx.defaultP4.toDouble()
        }

        val srScale = sampleRate / 44_100.0
        revCombsL = arrayOf(1116, 1188, 1277, 1356).map { FXCombFilter((it * srScale).toInt()) }.toTypedArray()
        revCombsR = arrayOf(1139, 1211, 1300, 1379).map { FXCombFilter((it * srScale).toInt()) }.toTypedArray()
        revApL = arrayOf(556, 441).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()
        revApR = arrayOf(579, 464).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()

        var bSize = 1024
        while (bSize < (sampleRate * 2.2).toInt()) bSize = bSize shl 1
        bloomSize = bSize
        bloomMask = bSize - 1
        bloomBufL = DoubleArray(bSize)
        bloomBufR = DoubleArray(bSize)
        bloomPreApL = arrayOf(193, 353, 521).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()
        bloomPreApR = arrayOf(211, 379, 547).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()
        bloomApL = arrayOf(419, 733, 1087).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()
        bloomApR = arrayOf(443, 761, 1123).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()

        var fSize = 1024
        while (fSize < (sampleRate * 1.6).toInt()) fSize = fSize shl 1
        freezeSize = fSize
        freezeMask = fSize - 1
        freezeBufL = DoubleArray(fSize)
        freezeBufR = DoubleArray(fSize)
    }

    fun syncSlots(slots: List<KerfFXSlotState>) {
        val count = min(slots.size, FX_COUNT)
        for (i in 0 until count) {
            val s = slots[i]
            val idx = s.type.ordinal
            val base = idx * PARAMS_PER_FX
            orderAtoms.set(i, idx)
            enabledAtoms.set(idx, if (s.isEnabled) 1 else 0)
            paramAtoms.set(base + 0, s.p1.coerceIn(0f, 1f).toRawBits())
            paramAtoms.set(base + 1, s.p2.coerceIn(0f, 1f).toRawBits())
            paramAtoms.set(base + 2, s.p3.coerceIn(0f, 1f).toRawBits())
            paramAtoms.set(base + 3, s.p4.coerceIn(0f, 1f).toRawBits())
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
        if (knob !in 0 until PARAMS_PER_FX) return
        paramAtoms.set(type.ordinal * PARAMS_PER_FX + knob, value.coerceIn(0f, 1f).toRawBits())
    }

    fun clearAudioState() {
        distToneL = 0.0; distToneR = 0.0
        revPreL.clear(); revPreR.clear()
        for (c in revCombsL) c.clear()
        for (c in revCombsR) c.clear()
        for (a in revApL) a.clear()
        for (a in revApR) a.clear()
        bloomBufL.fill(0.0); bloomBufR.fill(0.0)
        bloomWriteIdx = 0; bloomGrainPhase = 0.0
        bloomFbL = 0.0; bloomFbR = 0.0; bloomLpL = 0.0; bloomLpR = 0.0
        bloomHpStateL = 0.0; bloomHpStateR = 0.0
        for (a in bloomPreApL) a.clear()
        for (a in bloomPreApR) a.clear()
        for (a in bloomApL) a.clear()
        for (a in bloomApR) a.clear()
        delayLineL.clear(); delayLineR.clear()
        delayLpL = 0.0; delayLpR = 0.0
        phaserStateL.fill(0.0); phaserStateR.fill(0.0)
        phaserFbL = 0.0; phaserFbR = 0.0
        flangerLineL.clear(); flangerLineR.clear()
        crushCounter = 0.0; crushHoldL = 0.0; crushHoldR = 0.0
        chorusLineL.clear(); chorusLineR.clear()
        tapeLineL.clear(); tapeLineR.clear()
        tapeWowPhase = 0.0; tapeFlutterPhase = 0.0
        tapeLpL = 0.0; tapeLpR = 0.0; tapeBumpL = 0.0; tapeBumpR = 0.0
        freezeBufL.fill(0.0); freezeBufR.fill(0.0)
        freezeWriteIdx = 0; freezeGrainPhase = 0.0; freezeShimPhase = 0.0
        freezeLpL = 0.0; freezeLpR = 0.0
        tremPhase = 0.0; tremLpL = 0.0; tremLpR = 0.0
    }

    private fun nextFxNoise(): Double {
        var s = fxNoiseSeed
        s = s xor (s ushr 12)
        s = s xor (s shl 25)
        s = s xor (s ushr 27)
        fxNoiseSeed = s
        val bits = (s * 0x2545F4914F6CDD1DL) ushr 40
        return (bits.toDouble() * (2.0 / 16_777_216.0)) - 1.0
    }

    private fun sampleFreeze(buf: DoubleArray, pos: Double): Double {
        val i0 = floor(pos).toInt() and freezeMask
        val i1 = (i0 + 1) and freezeMask
        val frac = pos - floor(pos)
        return buf[i0] * (1.0 - frac) + buf[i1] * frac
    }

    fun process(inL: Double, inR: Double) {
        var l = inL
        var r = inR

        for (slot in 0 until FX_COUNT) {
            val fxIdx = orderAtoms.get(slot)
            if (fxIdx !in 0 until FX_COUNT) continue
            if (enabledAtoms.get(fxIdx) == 0) continue

            val base = fxIdx * PARAMS_PER_FX
            val t0 = Float.fromBits(paramAtoms.get(base + 0)).toDouble()
            val t1 = Float.fromBits(paramAtoms.get(base + 1)).toDouble()
            val t2 = Float.fromBits(paramAtoms.get(base + 2)).toDouble()
            val t3 = Float.fromBits(paramAtoms.get(base + 3)).toDouble()
            smoothParams[base + 0] += (t0 - smoothParams[base + 0]) * 0.002
            smoothParams[base + 1] += (t1 - smoothParams[base + 1]) * 0.002
            smoothParams[base + 2] += (t2 - smoothParams[base + 2]) * 0.002
            smoothParams[base + 3] += (t3 - smoothParams[base + 3]) * 0.002
            val p1 = smoothParams[base + 0]
            val p2 = smoothParams[base + 1]
            val p3 = smoothParams[base + 2]
            val p4 = smoothParams[base + 3]

            when (fxIdx) {
                KerfFXType.DISTORTION.ordinal -> {
                    val drive = 1.6 + p1 * 18.0
                    val driveTrim = 0.15 + (0.46 / (1.0 + p1 * 7.5))
                    val bias = p3 * 0.62
                    val biasDC = tanh(bias)
                    val shapedL = (tanh(l * drive + bias + 0.18 * p3 * l * l * drive) - biasDC) * driveTrim
                    val shapedR = (tanh(r * drive + bias + 0.18 * p3 * r * r * drive) - biasDC) * driveTrim
                    val lpCoeff = 0.08 + p2 * p2 * 0.86
                    distToneL += (shapedL - distToneL) * lpCoeff
                    distToneR += (shapedR - distToneR) * lpCoeff
                    val toneMakeup = 1.0 + (1.0 - p2) * 0.45
                    val wetL = distToneL * toneMakeup
                    val wetR = distToneR * toneMakeup
                    l = l * (1.0 - p4) + wetL * p4 * 1.06
                    r = r * (1.0 - p4) + wetR * p4 * 1.06
                }

                KerfFXType.REVERB.ordinal -> {
                    val fb = 0.66 + p1 * 0.29
                    val damp = 0.10 + p2 * 0.66
                    val preSamples = 1.0 + p3 * 0.095 * sampleRate
                    revPreL.write(l * 0.72 + r * 0.28)
                    revPreR.write(r * 0.72 + l * 0.28)
                    val inRevL = revPreL.read(preSamples)
                    val inRevR = revPreR.read(preSamples)
                    var sumL = 0.0
                    var sumR = 0.0
                    for (c in 0 until 4) {
                        sumL += revCombsL[c].process(inRevL, fb, damp)
                        sumR += revCombsR[c].process(inRevR, fb, damp)
                    }
                    sumL *= 0.44
                    sumR *= 0.44
                    for (a in 0 until 2) {
                        sumL = revApL[a].process(sumL, 0.54)
                        sumR = revApR[a].process(sumR, 0.54)
                    }
                    val dryG = cos(p4 * 0.44 * PI)
                    val wetG = sin(p4 * 0.50 * PI) * 1.18
                    l = l * dryG + sumL * wetG
                    r = r * dryG + sumR * wetG
                }

                KerfFXType.REVERSE_BLOOM.ordinal -> {
                    // Tamed Alesis MidiVerb II Bloom / Reverse Gate: SWELL (p1), SIZE (p2), DAMP (p3), MIX (p4)
                    val preDiffG = 0.50 + p2 * 0.14
                    var preL = l
                    var preR = r
                    for (a in 0 until 3) {
                        preL = bloomPreApL[a].process(preL, preDiffG)
                        preR = bloomPreApR[a].process(preR, preDiffG)
                    }

                    val fbGain = 0.10 + p2.pow(1.40) * 0.54
                    bloomBufL[bloomWriteIdx] = tanh(preL * 0.92 + bloomFbR * fbGain)
                    bloomBufR[bloomWriteIdx] = tanh(preR * 0.92 + bloomFbL * fbGain)

                    val bloomSpan = sampleRate * (0.14 + p1 * 0.64)
                    var tapSumL = 0.0
                    var tapSumR = 0.0
                    tapSumL += bloomBufL[(bloomWriteIdx - (bloomSpan * 0.11).toInt()) and bloomMask] * 0.05
                    tapSumL -= bloomBufL[(bloomWriteIdx - (bloomSpan * 0.20).toInt()) and bloomMask] * 0.09
                    tapSumL += bloomBufL[(bloomWriteIdx - (bloomSpan * 0.29).toInt()) and bloomMask] * 0.14
                    tapSumL -= bloomBufL[(bloomWriteIdx - (bloomSpan * 0.39).toInt()) and bloomMask] * 0.21
                    tapSumL += bloomBufL[(bloomWriteIdx - (bloomSpan * 0.49).toInt()) and bloomMask] * 0.29
                    tapSumL -= bloomBufL[(bloomWriteIdx - (bloomSpan * 0.59).toInt()) and bloomMask] * 0.39
                    tapSumL += bloomBufL[(bloomWriteIdx - (bloomSpan * 0.69).toInt()) and bloomMask] * 0.51
                    tapSumL -= bloomBufL[(bloomWriteIdx - (bloomSpan * 0.79).toInt()) and bloomMask] * 0.65
                    tapSumL += bloomBufL[(bloomWriteIdx - (bloomSpan * 0.89).toInt()) and bloomMask] * 0.82
                    tapSumL -= bloomBufL[(bloomWriteIdx - (bloomSpan * 0.99).toInt()) and bloomMask] * 1.00

                    tapSumR -= bloomBufR[(bloomWriteIdx - (bloomSpan * 0.13).toInt()) and bloomMask] * 0.05
                    tapSumR += bloomBufR[(bloomWriteIdx - (bloomSpan * 0.22).toInt()) and bloomMask] * 0.09
                    tapSumR -= bloomBufR[(bloomWriteIdx - (bloomSpan * 0.32).toInt()) and bloomMask] * 0.14
                    tapSumR += bloomBufR[(bloomWriteIdx - (bloomSpan * 0.42).toInt()) and bloomMask] * 0.21
                    tapSumR -= bloomBufR[(bloomWriteIdx - (bloomSpan * 0.52).toInt()) and bloomMask] * 0.29
                    tapSumR += bloomBufR[(bloomWriteIdx - (bloomSpan * 0.62).toInt()) and bloomMask] * 0.39
                    tapSumR -= bloomBufR[(bloomWriteIdx - (bloomSpan * 0.72).toInt()) and bloomMask] * 0.51
                    tapSumR += bloomBufR[(bloomWriteIdx - (bloomSpan * 0.82).toInt()) and bloomMask] * 0.65
                    tapSumR -= bloomBufR[(bloomWriteIdx - (bloomSpan * 0.92).toInt()) and bloomMask] * 0.82
                    tapSumR += bloomBufR[(bloomWriteIdx - (bloomSpan * 1.00).toInt()) and bloomMask] * 1.00
                    tapSumL *= 0.34
                    tapSumR *= 0.34

                    val grainSamples = sampleRate * (0.16 + p1 * 0.60)
                    bloomGrainPhase += 1.0 / grainSamples
                    if (bloomGrainPhase >= 1.0) bloomGrainPhase -= 1.0
                    val phaseA = bloomGrainPhase
                    val phaseB = if (phaseA >= 0.5) phaseA - 0.5 else phaseA + 0.5
                    val idxA = (bloomWriteIdx - (8.0 + 2.0 * phaseA * grainSamples).toInt()) and bloomMask
                    val idxB = (bloomWriteIdx - (8.0 + 2.0 * phaseB * grainSamples).toInt()) and bloomMask
                    val winA = sin(phaseA * PI)
                    val winB = sin(phaseB * PI)
                    val revGrainL = bloomBufL[idxA] * winA + bloomBufL[idxB] * winB
                    val revGrainR = bloomBufR[idxA] * winA + bloomBufR[idxB] * winB

                    var bloomL = tapSumL * 0.72 + revGrainL * 0.44
                    var bloomR = tapSumR * 0.72 + revGrainR * 0.44
                    val postDiffG = 0.48 + p2 * 0.16
                    for (a in 0 until 3) {
                        bloomL = bloomApL[a].process(bloomL, postDiffG)
                        bloomR = bloomApR[a].process(bloomR, postDiffG)
                    }
                    val bloomCut = 0.78 - p3 * 0.64
                    bloomLpL += (bloomL - bloomLpL) * bloomCut
                    bloomLpR += (bloomR - bloomLpR) * bloomCut

                    val hpL = bloomLpL - bloomHpStateL
                    bloomHpStateL += hpL * 0.014
                    val hpR = bloomLpR - bloomHpStateR
                    bloomHpStateR += hpR * 0.014

                    bloomFbL = tanh(hpL * 0.74)
                    bloomFbR = tanh(hpR * 0.74)
                    bloomWriteIdx = (bloomWriteIdx + 1) and bloomMask

                    val dryG = cos(p4 * 0.5 * PI)
                    val wetG = sin(p4 * 0.5 * PI) * 1.88
                    l = l * dryG + bloomLpL * wetG
                    r = r * dryG + bloomLpR * wetG
                }

                KerfFXType.DELAY.ordinal -> {
                    val delaySecL = 0.045 + p1 * 0.775
                    val delaySecR = delaySecL * 0.75
                    val tapL = delayLineL.read(delaySecL * sampleRate)
                    val tapR = delayLineR.read(delaySecR * sampleRate)
                    val toneCut = 0.08 + p3 * p3 * 0.84
                    delayLpL += (tapL - delayLpL) * toneCut
                    delayLpR += (tapR - delayLpR) * toneCut
                    val fb = p2 * 0.80
                    delayLineL.write(tanh(l + delayLpR * fb))
                    delayLineR.write(tanh(r + delayLpL * fb))
                    val dryG = cos(p4 * 0.36 * PI)
                    val wetG = sin(p4 * 0.50 * PI) * 1.24
                    l = l * dryG + delayLpL * wetG
                    r = r * dryG + delayLpR * wetG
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
                    val fb = p3 * 0.74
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
                    val makeup = 1.0 + p4 * 0.14
                    l = (l * (1.0 - p4 * 0.30) + yL * p4 * 0.74) * makeup
                    r = (r * (1.0 - p4 * 0.30) + yR * p4 * 0.74) * makeup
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
                    val dryW = 1.0 - p4 * 0.32
                    val wetW = p4 * 0.88
                    l = (l * dryW + tapL * wetW) * 1.02
                    r = (r * dryW + tapR * wetW) * 1.02
                }

                KerfFXType.BITCRUSH.ordinal -> {
                    val basePeriod = 1.0 + p2 * p2 * 35.0
                    val jitterAmt = p3 * basePeriod * 0.55
                    val holdPeriod = max(1.0, basePeriod + nextFxNoise() * jitterAmt)
                    crushCounter += 1.0
                    if (crushCounter >= holdPeriod) {
                        crushCounter = 0.0
                        val bits = 16.0 - p1 * 13.5
                        val levels = 2.0.pow(bits) * 0.5
                        val pre = 2.0
                        crushHoldL = floor(l * pre * levels + 0.5) / (levels * pre)
                        crushHoldR = floor(r * pre * levels + 0.5) / (levels * pre)
                    }
                    l = l * (1.0 - p4) + crushHoldL * p4 * 1.08
                    r = r * (1.0 - p4) + crushHoldR * p4 * 1.08
                }

                KerfFXType.CHORUS.ordinal -> {
                    val rateHz = 0.15 + p1 * 3.8
                    chorusPhase += rateHz / sampleRate
                    if (chorusPhase >= 1.0) chorusPhase -= 1.0
                    val stereoOffset = p3 * 0.35
                    val lfoL = 0.5 + 0.5 * sin(chorusPhase * 2.0 * PI)
                    val lfoR = 0.5 + 0.5 * sin((chorusPhase + stereoOffset) * 2.0 * PI)
                    val tapL = chorusLineL.read((0.008 + lfoL * p2 * 0.014) * sampleRate)
                    val tapR = chorusLineR.read((0.008 + p3 * 0.003 + lfoR * p2 * 0.014) * sampleRate)
                    chorusLineL.write(l)
                    chorusLineR.write(r)
                    val mid = (tapL + tapR) * 0.5
                    val side = (tapL - tapR) * 0.5 * (0.4 + p3 * 1.2)
                    val wideL = mid + side
                    val wideR = mid - side
                    val dryG = cos(p4 * 0.40 * PI)
                    val wetG = sin(p4 * 0.50 * PI) * 1.08
                    l = l * dryG + wideL * wetG
                    r = r * dryG + wideR * wetG
                }

                KerfFXType.TAPE.ordinal -> {
                    val wowHz = 0.55 + p1 * 1.35
                    val flutterHz = 5.4 + p1 * 3.6
                    tapeWowPhase += wowHz / sampleRate
                    if (tapeWowPhase >= 1.0) tapeWowPhase -= 1.0
                    tapeFlutterPhase += flutterHz / sampleRate
                    if (tapeFlutterPhase >= 1.0) tapeFlutterPhase -= 1.0
                    val twoPi = 2.0 * PI
                    val wowL = sin(tapeWowPhase * twoPi) * 0.72 + sin(tapeFlutterPhase * twoPi) * 0.28
                    val wowR = sin((tapeWowPhase + 0.14) * twoPi) * 0.72 + sin((tapeFlutterPhase + 0.22) * twoPi) * 0.28
                    val modDepth = p1 * p1 * 0.0075
                    val delayL = (0.009 + (wowL * 0.5 + 0.5) * modDepth) * sampleRate
                    val delayR = (0.0095 + (wowR * 0.5 + 0.5) * modDepth) * sampleRate
                    tapeLineL.write(l)
                    tapeLineR.write(r)
                    var tL = tapeLineL.read(delayL)
                    var tR = tapeLineR.read(delayR)

                    val tapeGain = 1.0 + p2 * 3.8
                    val tapeTrim = 1.06 / (1.0 + p2 * 2.35)
                    tL = tanh(tL * tapeGain + 0.06 * p2 * tL * tL * tapeGain) * tapeTrim
                    tR = tanh(tR * tapeGain + 0.06 * p2 * tR * tR * tapeGain) * tapeTrim
                    tapeBumpL += (tL - tapeBumpL) * 0.025
                    tapeBumpR += (tR - tapeBumpR) * 0.025
                    tL += tapeBumpL * (0.10 + p2 * 0.16)
                    tR += tapeBumpR * (0.10 + p2 * 0.16)

                    val ageCut = 0.88 - p3 * 0.74
                    tapeLpL += (tL - tapeLpL) * ageCut
                    tapeLpR += (tR - tapeLpR) * ageCut
                    val hiss = p3 * p3 * 0.010
                    val wetL = tapeLpL + nextFxNoise() * hiss
                    val wetR = tapeLpR + nextFxNoise() * hiss

                    val dryG = cos(p4 * 0.5 * PI)
                    val wetG = sin(p4 * 0.5 * PI) * 1.06
                    l = l * dryG + wetL * wetG
                    r = r * dryG + wetR * wetG
                }

                KerfFXType.FREEZE.ordinal -> {
                    val isFrozen = p1 >= 0.48
                    if (!isFrozen) {
                        val writeBlend = 1.0 - (p1 / 0.48) * 0.72
                        freezeBufL[freezeWriteIdx] = freezeBufL[freezeWriteIdx] * (1.0 - writeBlend) + l * writeBlend
                        freezeBufR[freezeWriteIdx] = freezeBufR[freezeWriteIdx] * (1.0 - writeBlend) + r * writeBlend
                        freezeWriteIdx = (freezeWriteIdx + 1) and freezeMask
                    }

                    val grainLen = sampleRate * (0.032 + p2 * 0.288)
                    freezeGrainPhase += 1.0 / grainLen
                    if (freezeGrainPhase >= 1.0) freezeGrainPhase -= 1.0
                    val gA = freezeGrainPhase
                    val gB = if (gA >= 0.5) gA - 0.5 else gA + 0.5
                    val driftSpread = if (isFrozen) (p1 - 0.48) * 0.55 * grainLen else 0.0

                    val basePos = freezeWriteIdx.toDouble() - grainLen - 16.0 - driftSpread
                    val wA = sin(gA * PI)
                    val wB = sin(gB * PI)
                    var padL = sampleFreeze(freezeBufL, basePos + gA * grainLen) * wA +
                        sampleFreeze(freezeBufL, basePos + gB * grainLen) * wB
                    var padR = sampleFreeze(freezeBufR, basePos + gA * grainLen - grainLen * 0.17) * wA +
                        sampleFreeze(freezeBufR, basePos + gB * grainLen - grainLen * 0.17) * wB

                    if (p3 > 0.01) {
                        freezeShimPhase += 2.0 / grainLen
                        if (freezeShimPhase >= 1.0) freezeShimPhase -= 1.0
                        val sA = freezeShimPhase
                        val sB = if (sA >= 0.5) sA - 0.5 else sA + 0.5
                        val swA = sin(sA * PI)
                        val swB = sin(sB * PI)
                        val shimBase = freezeWriteIdx.toDouble() - grainLen - 16.0
                        val sL = sampleFreeze(freezeBufL, shimBase + sA * grainLen) * swA +
                            sampleFreeze(freezeBufL, shimBase + sB * grainLen) * swB
                        val sR = sampleFreeze(freezeBufR, shimBase + sA * grainLen - grainLen * 0.23) * swA +
                            sampleFreeze(freezeBufR, shimBase + sB * grainLen - grainLen * 0.23) * swB
                        padL = padL * (1.0 - p3 * 0.35) + sL * (p3 * 0.72)
                        padR = padR * (1.0 - p3 * 0.35) + sR * (p3 * 0.72)
                    }

                    val fCut = 0.22 + (1.0 - p2 * 0.45) * 0.55
                    freezeLpL += (padL - freezeLpL) * fCut
                    freezeLpR += (padR - freezeLpR) * fCut

                    val dryG = cos(p4 * 0.5 * PI)
                    val wetG = sin(p4 * 0.5 * PI) * 1.32
                    l = l * dryG + freezeLpL * wetG
                    r = r * dryG + freezeLpR * wetG
                }

                KerfFXType.HARMONIC_TREMOLO.ordinal -> {
                    val rateHz = 0.35 + p1 * p1 * 11.65
                    tremPhase += rateHz / sampleRate
                    if (tremPhase >= 1.0) tremPhase -= 1.0
                    val twoPi = 2.0 * PI
                    val sL = sin(tremPhase * twoPi)
                    val sR = sin((tremPhase + 0.25) * twoPi)

                    val xoverHz = 180.0 * 16.0.pow(p3)
                    val alpha = 1.0 - kotlin.math.exp(-twoPi * min(xoverHz, sampleRate * 0.35) / sampleRate)
                    tremLpL += (l - tremLpL) * alpha
                    tremLpR += (r - tremLpR) * alpha
                    val lowL = tremLpL
                    val highL = l - tremLpL
                    val lowR = tremLpR
                    val highR = r - tremLpR

                    val gLowL = 1.0 - p2 * (0.5 - 0.5 * sL)
                    val gHighL = 1.0 - p2 * (0.5 + 0.5 * sL)
                    val gLowR = 1.0 - p2 * (0.5 - 0.5 * sR)
                    val gHighR = 1.0 - p2 * (0.5 + 0.5 * sR)
                    val makeup = 1.0 / (1.0 - 0.36 * p2)

                    val wetL = (lowL * gLowL + highL * gHighL) * makeup
                    val wetR = (lowR * gLowR + highR * gHighR) * makeup
                    l = l * (1.0 - p4) + wetL * p4
                    r = r * (1.0 - p4) + wetR * p4
                }
            }
        }

        if (!l.isFinite()) l = 0.0
        if (!r.isFinite()) r = 0.0
        val knee = 0.80
        val head = 0.18
        val al = abs(l)
        if (al > knee) l = (if (l >= 0.0) 1.0 else -1.0) * (knee + head * tanh((al - knee) / head))
        val ar = abs(r)
        if (ar > knee) r = (if (r >= 0.0) 1.0 else -1.0) * (knee + head * tanh((ar - knee) / head))
        outLeft = l
        outRight = r
    }
}
