import Foundation
import Synchronization

// All real-time audio types opt out of the module's default MainActor isolation.

// MARK: - Sequencer Pattern Library (32 Bach BWV + 16 IDM/Techno + 27 VGM/Atari + 16 PC + 9 TV = 100)

nonisolated enum KerfPatternCategory: Int, CaseIterable, Identifiable, Sendable {
    case bach = 0
    case idm = 1
    case games = 2
    case pc = 3
    case tv = 4

    var id: Int { rawValue }

    var label: String {
        switch self {
        case .bach:  return "BACH"
        case .idm:   return "IDM·TEC"
        case .games: return "VGM"
        case .pc:    return "PC"
        case .tv:    return "TV"
        }
    }
}

nonisolated struct KerfMelodyStep: Sendable {
    let note: Int?      // Primary melodic MIDI note (nil = rest)
    let bassNote: Int?  // Optional second contrapuntal / bass MIDI note
    let velocity: Float
    let morph: Bool
    let cut: Bool

    init(
        _ note: Int?,
        bass: Int? = nil,
        vel: Float = 0.85,
        morph: Bool = false,
        cut: Bool = false
    ) {
        self.note = note
        self.bassNote = bass
        self.velocity = vel
        self.morph = morph
        self.cut = cut
    }
}

nonisolated enum KerfPatternPreset: Int, CaseIterable, Identifiable, Sendable {
    // 32 Johann Sebastian Bach BWV Melodies
    case bachCMinorFugue = 0
    case bachLittleGMinor = 1
    case bachDMinorToccata = 2
    case bachInvention13 = 3
    case bachCMajorFugue = 4
    case bachGMinorWtc = 5
    case bachArtOfFugue = 6
    case bachEMinorFugue = 7
    case bachCelloSuite1 = 8
    case bachBadinerie = 9
    case bachAirGString = 10
    case bachJesuJoy = 11
    case bachGoldbergAria = 12
    case bachInvention1 = 13
    case bachInvention4 = 14
    case bachInvention8 = 15
    case bachWtc1DMinor = 16
    case bachWtc1FMinor = 17
    case bachWtc1BbMinor = 18
    case bachWtc2CMinor = 19
    case bachWtc2FMinor = 20
    case bachChaconne = 21
    case bachPartita3Preludio = 22
    case bachDoubleViolin = 23
    case bachBrandenburg3 = 24
    case bachBrandenburg5 = 25
    case bachHarpsichordDMin = 26
    case bachMusicalOffering = 27
    case bachPassacaglia = 28
    case bachGreatGMinor = 29
    case bachIchRufZuDir = 30
    case bachMinuetG = 31

    // 16 Classic IDM & Techno Melodies (Aphex Twin, Kraftwerk, Zombie Nation, BoC, Techno Classics)
    case aphexAvril = 32
    case aphexXtal = 33
    case aphexAlberto = 34
    case aphexFlim = 35
    case aphexHeliosphan = 36
    case kraftwerkModel = 37
    case kraftwerkComputerLove = 38
    case kraftwerkTransEurope = 39
    case kraftwerkTourDeFrance = 40
    case zombieNationKernkraft = 41
    case bocRoygbiv = 42
    case newOrderBlueMonday = 43
    case moroderIFeelLove = 44
    case orbitalHalcyon = 45
    case underworldBornSlippy = 46
    case daftPunkDaFunk = 47

    // 27 Classic Video Game & Atari Melodies (VGM)
    case gameMarioOverworld = 48
    case gameAtariPitfall2 = 49
    case gameAtariFrogger = 50
    case gameAtariMoonPatrol = 51
    case gameAtariDigDug = 52
    case gameAtariPaperboy = 53
    case gameAtariMarbleMadness = 54
    case gameAtariGauntlet = 55
    case gameAtariPolePosition = 56
    case gameMarioUnderground = 57
    case gameZeldaOverworld = 58
    case gameZeldaLostWoods = 59
    case gameTetris = 60
    case gamePacMan = 61
    case gameSonicGreenHill = 62
    case gameMetroidBrinstar = 63
    case gameCastlevania = 64
    case gameMegaManWily = 65
    case gameFinalFantasy = 66
    case gameChronoTrigger = 67
    case gameLavenderTown = 68
    case gameMinecraftSweden = 69
    case gameMortalKombat = 70
    case gameGuileTheme = 71
    case gameHaloChant = 72
    case gameMegalovania = 73
    case gameKirbyGreens = 74

    // 16 Classic PC, Apogee / DOS & Commodore 64 Melodies (PC)
    case pcDoomE1M1 = 75
    case pcKeen4Shadowlands = 76
    case pcDukeNukemGrabbag = 77
    case pcWolfenstein3D = 78
    case pcRiseOfTheTriad = 79
    case pcRaptorApogee = 80
    case pcCosmoApogee = 81
    case pcCrystalCavesApogee = 82
    case pcJazzJackrabbit = 83
    case pcMonkeyIsland = 84
    case pcLastNinja2C64 = 85
    case pcCommandoC64 = 86
    case pcMontyOnTheRunC64 = 87
    case pcGianaSistersC64 = 88
    case pcTurrican2C64 = 89
    case pcIntlKarateC64 = 90

    // 9 Classic TV Show Melodies
    case tvTwinPeaks = 91
    case tvStrangerThings = 92
    case tvXFiles = 93
    case tvDoctorWho = 94
    case tvSimpsons = 95
    case tvSuccession = 96
    case tvPinkPanther = 97
    case tvMissionImpossible = 98
    case tvKnightRider = 99

    var id: Int { rawValue }

    var category: KerfPatternCategory {
        switch rawValue {
        case 0...31:  return .bach
        case 32...47: return .idm
        case 48...74: return .games
        case 75...90: return .pc
        default:      return .tv
        }
    }

    static func presets(in category: KerfPatternCategory) -> [KerfPatternPreset] {
        allCases.filter { $0.category == category }
    }

    var name: String {
        switch self {
        case .bachCMinorFugue:       return "Bach · C Min Fugue"
        case .bachLittleGMinor:      return "Bach · Little G Min"
        case .bachDMinorToccata:     return "Bach · D Min Fugue"
        case .bachInvention13:       return "Bach · Inv. 13 A Min"
        case .bachCMajorFugue:       return "Bach · C Maj BWV 846"
        case .bachGMinorWtc:         return "Bach · G Min BWV 861"
        case .bachArtOfFugue:        return "Bach · Art of Fugue"
        case .bachEMinorFugue:       return "Bach · E Min BWV 855"
        case .bachCelloSuite1:       return "Bach · Cello Suite 1"
        case .bachBadinerie:         return "Bach · Badinerie"
        case .bachAirGString:        return "Bach · Air on G String"
        case .bachJesuJoy:           return "Bach · Jesu, Joy"
        case .bachGoldbergAria:      return "Bach · Goldberg Aria"
        case .bachInvention1:        return "Bach · Inv. 1 C Maj"
        case .bachInvention4:        return "Bach · Inv. 4 D Min"
        case .bachInvention8:        return "Bach · Inv. 8 F Maj"
        case .bachWtc1DMinor:        return "Bach · D Min BWV 851"
        case .bachWtc1FMinor:        return "Bach · F Min BWV 857"
        case .bachWtc1BbMinor:       return "Bach · Bb Min BWV 867"
        case .bachWtc2CMinor:        return "Bach · C Min BWV 871"
        case .bachWtc2FMinor:        return "Bach · F Min BWV 881"
        case .bachChaconne:          return "Bach · Chaconne D Min"
        case .bachPartita3Preludio:  return "Bach · Partita 3 E Maj"
        case .bachDoubleViolin:      return "Bach · Double Violin"
        case .bachBrandenburg3:      return "Bach · Brandenburg 3"
        case .bachBrandenburg5:      return "Bach · Brandenburg 5"
        case .bachHarpsichordDMin:   return "Bach · Concerto D Min"
        case .bachMusicalOffering:   return "Bach · Musical Offering"
        case .bachPassacaglia:       return "Bach · Passacaglia C Min"
        case .bachGreatGMinor:       return "Bach · Great G Min"
        case .bachIchRufZuDir:       return "Bach · Ich ruf zu dir"
        case .bachMinuetG:           return "Bach · Minuet in G"

        case .aphexAvril:            return "IDM · Avril 14th"
        case .aphexXtal:             return "IDM · Xtal"
        case .aphexAlberto:          return "IDM · Alberto"
        case .aphexFlim:             return "IDM · Flim"
        case .aphexHeliosphan:       return "IDM · Heliosphan"
        case .kraftwerkModel:        return "Kraftwerk · The Model"
        case .kraftwerkComputerLove: return "Kraftwerk · Computer Love"
        case .kraftwerkTransEurope:  return "Kraftwerk · Trans-Europe"
        case .kraftwerkTourDeFrance: return "Kraftwerk · Tour de France"
        case .zombieNationKernkraft: return "Zombie Nation · Kernkraft 400"
        case .bocRoygbiv:            return "BoC · Roygbiv"
        case .newOrderBlueMonday:    return "New Order · Blue Monday"
        case .moroderIFeelLove:      return "Moroder · I Feel Love"
        case .orbitalHalcyon:        return "Orbital · Halcyon"
        case .underworldBornSlippy:  return "Underworld · Born Slippy"
        case .daftPunkDaFunk:        return "Daft Punk · Da Funk"

        case .gameMarioOverworld:     return "Mario · Overworld"
        case .gameAtariPitfall2:      return "Atari · Pitfall II"
        case .gameAtariFrogger:       return "Atari · Frogger"
        case .gameAtariMoonPatrol:    return "Atari · Moon Patrol"
        case .gameAtariDigDug:        return "Atari · Dig Dug"
        case .gameAtariPaperboy:      return "Atari · Paperboy"
        case .gameAtariMarbleMadness: return "Atari · Marble Madness"
        case .gameAtariGauntlet:      return "Atari · Gauntlet"
        case .gameAtariPolePosition:  return "Atari · Pole Position"
        case .gameMarioUnderground:   return "Mario · Underground"
        case .gameZeldaOverworld:     return "Zelda · Overworld"
        case .gameZeldaLostWoods:     return "Zelda · Lost Woods"
        case .gameTetris:             return "Tetris · Korobeiniki"
        case .gamePacMan:             return "Pac-Man · Theme"
        case .gameSonicGreenHill:     return "Sonic · Green Hill"
        case .gameMetroidBrinstar:    return "Metroid · Brinstar"
        case .gameCastlevania:        return "Castlevania · Vampire"
        case .gameMegaManWily:        return "Mega Man · Dr. Wily"
        case .gameFinalFantasy:       return "Final Fantasy · Prelude"
        case .gameChronoTrigger:      return "Chrono · Corridors"
        case .gameLavenderTown:       return "Pokemon · Lavender"
        case .gameMinecraftSweden:    return "Minecraft · Sweden"
        case .gameMortalKombat:       return "Mortal Kombat · Theme"
        case .gameGuileTheme:         return "Street Fighter · Guile"
        case .gameHaloChant:          return "Halo · Main Theme"
        case .gameMegalovania:        return "Undertale · Megalovania"
        case .gameKirbyGreens:        return "Kirby · Green Greens"

        case .pcDoomE1M1:             return "DOOM · E1M1 Gate"
        case .pcKeen4Shadowlands:     return "Commander Keen 4"
        case .pcDukeNukemGrabbag:     return "Duke Nukem 3D · Grabbag"
        case .pcWolfenstein3D:        return "Wolfenstein 3D"
        case .pcRiseOfTheTriad:       return "Apogee · Rise of the Triad"
        case .pcRaptorApogee:         return "Apogee · Raptor"
        case .pcCosmoApogee:          return "Apogee · Cosmo's Cosmic"
        case .pcCrystalCavesApogee:   return "Apogee · Crystal Caves"
        case .pcJazzJackrabbit:       return "Jazz Jackrabbit"
        case .pcMonkeyIsland:         return "Monkey Island · Theme"
        case .pcLastNinja2C64:        return "C64 · Last Ninja 2"
        case .pcCommandoC64:          return "C64 · Commando"
        case .pcMontyOnTheRunC64:     return "C64 · Monty on the Run"
        case .pcGianaSistersC64:      return "C64 · Giana Sisters"
        case .pcTurrican2C64:         return "C64 · Turrican II"
        case .pcIntlKarateC64:        return "C64 · Intl Karate"

        case .tvTwinPeaks:           return "Twin Peaks · Main"
        case .tvStrangerThings:      return "Stranger Things"
        case .tvXFiles:              return "The X-Files"
        case .tvDoctorWho:           return "Doctor Who"
        case .tvSimpsons:            return "The Simpsons"
        case .tvSuccession:          return "Succession · Main"
        case .tvPinkPanther:         return "Pink Panther"
        case .tvMissionImpossible:   return "Mission Impossible"
        case .tvKnightRider:         return "Knight Rider"
        }
    }

    var shortLabel: String {
        switch self {
        case .bachCMinorFugue:       return "BWV 847"
        case .bachLittleGMinor:      return "BWV 578"
        case .bachDMinorToccata:     return "BWV 565"
        case .bachInvention13:       return "BWV 784"
        case .bachCMajorFugue:       return "BWV 846"
        case .bachGMinorWtc:         return "BWV 861"
        case .bachArtOfFugue:        return "BWV 1080"
        case .bachEMinorFugue:       return "BWV 855"
        case .bachCelloSuite1:       return "BWV 1007"
        case .bachBadinerie:         return "BWV 1067"
        case .bachAirGString:        return "BWV 1068"
        case .bachJesuJoy:           return "BWV 147"
        case .bachGoldbergAria:      return "BWV 988"
        case .bachInvention1:        return "BWV 772"
        case .bachInvention4:        return "BWV 775"
        case .bachInvention8:        return "BWV 779"
        case .bachWtc1DMinor:        return "BWV 851"
        case .bachWtc1FMinor:        return "BWV 857"
        case .bachWtc1BbMinor:       return "BWV 867"
        case .bachWtc2CMinor:        return "BWV 871"
        case .bachWtc2FMinor:        return "BWV 881"
        case .bachChaconne:          return "BWV 1004"
        case .bachPartita3Preludio:  return "BWV 1006"
        case .bachDoubleViolin:      return "BWV 1043"
        case .bachBrandenburg3:      return "BWV 1048"
        case .bachBrandenburg5:      return "BWV 1050"
        case .bachHarpsichordDMin:   return "BWV 1052"
        case .bachMusicalOffering:   return "BWV 1079"
        case .bachPassacaglia:       return "BWV 582"
        case .bachGreatGMinor:       return "BWV 542"
        case .bachIchRufZuDir:       return "BWV 639"
        case .bachMinuetG:           return "BWV 114"

        case .aphexAvril:            return "AVRIL"
        case .aphexXtal:             return "XTAL"
        case .aphexAlberto:          return "ALBERTO"
        case .aphexFlim:             return "FLIM"
        case .aphexHeliosphan:       return "HELIOS"
        case .kraftwerkModel:        return "MODEL"
        case .kraftwerkComputerLove: return "COMP LUV"
        case .kraftwerkTransEurope:  return "TRANS-EU"
        case .kraftwerkTourDeFrance: return "TOUR FR"
        case .zombieNationKernkraft: return "KERNKRFT"
        case .bocRoygbiv:            return "ROYGBIV"
        case .newOrderBlueMonday:    return "BLUE MON"
        case .moroderIFeelLove:      return "MORODER"
        case .orbitalHalcyon:        return "HALCYON"
        case .underworldBornSlippy:  return "SLIPPY"
        case .daftPunkDaFunk:        return "DA FUNK"

        case .gameMarioOverworld:     return "MARIO"
        case .gameAtariPitfall2:      return "PITFALL2"
        case .gameAtariFrogger:       return "FROGGER"
        case .gameAtariMoonPatrol:    return "MOON PTR"
        case .gameAtariDigDug:        return "DIG DUG"
        case .gameAtariPaperboy:      return "PAPERBOY"
        case .gameAtariMarbleMadness: return "MARBLE M"
        case .gameAtariGauntlet:      return "GAUNTLET"
        case .gameAtariPolePosition:  return "POLE POS"
        case .gameMarioUnderground:   return "UNDERGRD"
        case .gameZeldaOverworld:     return "ZELDA"
        case .gameZeldaLostWoods:     return "LOST WDS"
        case .gameTetris:             return "TETRIS"
        case .gamePacMan:             return "PAC-MAN"
        case .gameSonicGreenHill:     return "SONIC"
        case .gameMetroidBrinstar:    return "METROID"
        case .gameCastlevania:        return "VAMPIRE"
        case .gameMegaManWily:        return "WILY"
        case .gameFinalFantasy:       return "FF HARP"
        case .gameChronoTrigger:      return "CHRONO"
        case .gameLavenderTown:       return "LAVENDER"
        case .gameMinecraftSweden:    return "SWEDEN"
        case .gameMortalKombat:       return "KOMBAT"
        case .gameGuileTheme:         return "GUILE"
        case .gameHaloChant:          return "HALO"
        case .gameMegalovania:        return "MEGALO"
        case .gameKirbyGreens:        return "KIRBY"

        case .pcDoomE1M1:             return "DOOM"
        case .pcKeen4Shadowlands:     return "KEEN 4"
        case .pcDukeNukemGrabbag:     return "DUKE 3D"
        case .pcWolfenstein3D:        return "WOLF 3D"
        case .pcRiseOfTheTriad:       return "ROTT"
        case .pcRaptorApogee:         return "RAPTOR"
        case .pcCosmoApogee:          return "COSMO"
        case .pcCrystalCavesApogee:   return "CRYSTAL"
        case .pcJazzJackrabbit:       return "JAZZ JR"
        case .pcMonkeyIsland:         return "MONKEY I"
        case .pcLastNinja2C64:        return "L. NINJA"
        case .pcCommandoC64:          return "COMMANDO"
        case .pcMontyOnTheRunC64:     return "MONTY64"
        case .pcGianaSistersC64:      return "GIANA64"
        case .pcTurrican2C64:         return "TURRICAN"
        case .pcIntlKarateC64:        return "INTL KAR"

        case .tvTwinPeaks:           return "TWIN PKS"
        case .tvStrangerThings:      return "STRANGER"
        case .tvXFiles:              return "X-FILES"
        case .tvDoctorWho:           return "DR WHO"
        case .tvSimpsons:            return "SIMPSONS"
        case .tvSuccession:          return "SUCCESSN"
        case .tvPinkPanther:         return "PANTHER"
        case .tvMissionImpossible:   return "MISSION"
        case .tvKnightRider:         return "KNIGHT"
        }
    }

    var lcdCode: String {
        switch category {
        case .bach:  return String(format: "b-%02d", rawValue + 1)
        case .idm:   return String(format: "I-%02d", rawValue - 31)
        case .games: return String(format: "G-%02d", rawValue - 47)
        case .pc:    return String(format: "P-%02d", rawValue - 74)
        case .tv:    return String(format: "t-%02d", rawValue - 90)
        }
    }

    var defaultBPM: Float {
        switch self {
        case .bachCMinorFugue:       return 94
        case .bachLittleGMinor:      return 102
        case .bachDMinorToccata:     return 112
        case .bachInvention13:       return 104
        case .bachCMajorFugue:       return 86
        case .bachGMinorWtc:         return 84
        case .bachArtOfFugue:        return 82
        case .bachEMinorFugue:       return 108
        case .bachCelloSuite1:       return 92
        case .bachBadinerie:         return 128
        case .bachAirGString:        return 72
        case .bachJesuJoy:           return 96
        case .bachGoldbergAria:      return 76
        case .bachInvention1:        return 104
        case .bachInvention4:        return 116
        case .bachInvention8:        return 118
        case .bachWtc1DMinor:        return 112
        case .bachWtc1FMinor:        return 78
        case .bachWtc1BbMinor:       return 74
        case .bachWtc2CMinor:        return 92
        case .bachWtc2FMinor:        return 106
        case .bachChaconne:          return 84
        case .bachPartita3Preludio:  return 126
        case .bachDoubleViolin:      return 114
        case .bachBrandenburg3:      return 116
        case .bachBrandenburg5:      return 120
        case .bachHarpsichordDMin:   return 118
        case .bachMusicalOffering:   return 78
        case .bachPassacaglia:       return 86
        case .bachGreatGMinor:       return 110
        case .bachIchRufZuDir:       return 74
        case .bachMinuetG:           return 108

        case .aphexAvril:            return 78
        case .aphexXtal:             return 126
        case .aphexAlberto:          return 94
        case .aphexFlim:             return 136
        case .aphexHeliosphan:       return 130
        case .kraftwerkModel:        return 122
        case .kraftwerkComputerLove: return 124
        case .kraftwerkTransEurope:  return 116
        case .kraftwerkTourDeFrance: return 130
        case .zombieNationKernkraft: return 140
        case .bocRoygbiv:            return 84
        case .newOrderBlueMonday:    return 130
        case .moroderIFeelLove:      return 126
        case .orbitalHalcyon:        return 130
        case .underworldBornSlippy:  return 140
        case .daftPunkDaFunk:        return 111

        case .gameMarioOverworld:     return 100
        case .gameAtariPitfall2:      return 126
        case .gameAtariFrogger:       return 132
        case .gameAtariMoonPatrol:    return 122
        case .gameAtariDigDug:        return 134
        case .gameAtariPaperboy:      return 136
        case .gameAtariMarbleMadness: return 128
        case .gameAtariGauntlet:      return 118
        case .gameAtariPolePosition:  return 132
        case .gameMarioUnderground:   return 104
        case .gameZeldaOverworld:     return 118
        case .gameZeldaLostWoods:     return 126
        case .gameTetris:             return 132
        case .gamePacMan:             return 116
        case .gameSonicGreenHill:     return 118
        case .gameMetroidBrinstar:    return 110
        case .gameCastlevania:        return 124
        case .gameMegaManWily:        return 134
        case .gameFinalFantasy:       return 106
        case .gameChronoTrigger:      return 96
        case .gameLavenderTown:       return 112
        case .gameMinecraftSweden:    return 74
        case .gameMortalKombat:       return 134
        case .gameGuileTheme:         return 116
        case .gameHaloChant:          return 86
        case .gameMegalovania:        return 120
        case .gameKirbyGreens:        return 124

        case .pcDoomE1M1:             return 138
        case .pcKeen4Shadowlands:     return 128
        case .pcDukeNukemGrabbag:     return 126
        case .pcWolfenstein3D:        return 124
        case .pcRiseOfTheTriad:       return 132
        case .pcRaptorApogee:         return 130
        case .pcCosmoApogee:          return 124
        case .pcCrystalCavesApogee:   return 126
        case .pcJazzJackrabbit:       return 136
        case .pcMonkeyIsland:         return 114
        case .pcLastNinja2C64:        return 118
        case .pcCommandoC64:          return 132
        case .pcMontyOnTheRunC64:     return 136
        case .pcGianaSistersC64:      return 124
        case .pcTurrican2C64:         return 126
        case .pcIntlKarateC64:        return 118

        case .tvTwinPeaks:           return 88
        case .tvStrangerThings:      return 84
        case .tvXFiles:              return 118
        case .tvDoctorWho:           return 124
        case .tvSimpsons:            return 128
        case .tvSuccession:          return 92
        case .tvPinkPanther:         return 110
        case .tvMissionImpossible:   return 132
        case .tvKnightRider:         return 116
        }
    }

    var stepsPerBeat: Double { 4.0 }

    /// Unique pitch classes (`0..11`) present in this melody for constraining the playable keyboard.
    var pitchClasses: Set<Int> {
        var set = Set<Int>()
        for step in melodySteps {
            if let n = step.note { set.insert(((n % 12) + 12) % 12) }
            if let b = step.bassNote { set.insert(((b % 12) + 12) % 12) }
        }
        return set
    }

    /// 32-step melodic + contrapuntal/bass sequence.
    var melodySteps: [KerfMelodyStep] {
        switch self {
        // MARK: 8 Bach Fugues
        case .bachCMinorFugue:
            // WTC I, Fugue No. 2 in C Minor (BWV 847)
            return Self.makeSteps(
                [72, 71, 72, 67, 68, 72, 71, 72, 74, 67, 72, 71, 72, 74, 65, 67,
                 68, 67, 65, 63, 65, 63, 62, 60, 62, 60, 59, 60, 62, 55, 60, 63],
                bass: [48, nil, nil, nil, nil, nil, nil, nil, 55, nil, nil, nil, nil, nil, 53, nil,
                       56, nil, nil, nil, 53, nil, nil, nil, 55, nil, nil, nil, nil, 43, 48, nil]
            )

        case .bachLittleGMinor:
            // Organ "Little" Fugue in G Minor (BWV 578)
            return Self.makeSteps(
                [67, nil, 74, nil, 70, nil, 69, 67, 70, 69, 67, 66, 69, nil, 62, nil,
                 67, 62, 69, 62, 70, 69, 67, 69, 62, 67, 62, 69, 62, 70, 69, 67],
                bass: [43, nil, nil, nil, 46, nil, nil, nil, 50, nil, nil, nil, 50, nil, 38, nil,
                       43, nil, nil, nil, 46, nil, nil, nil, 50, nil, nil, nil, nil, 43, nil, nil]
            )

        case .bachDMinorToccata:
            // Toccata & Fugue in D Minor (BWV 565)
            return Self.makeSteps(
                [69, 67, 69, nil, nil, nil, 67, 65, 64, 62, 61, nil, 62, nil, nil, nil,
                 69, 67, 69, 65, 69, 64, 69, 62, 69, 61, 69, 62, 69, 64, 65, 67],
                bass: [38, nil, nil, nil, nil, nil, nil, nil, 45, nil, nil, nil, 38, nil, nil, nil,
                       50, nil, nil, nil, 45, nil, nil, nil, 45, nil, nil, nil, 50, nil, nil, nil]
            )

        case .bachInvention13:
            // Two-Part Invention No. 13 in A Minor (BWV 784)
            return Self.makeSteps(
                [nil, 64, 69, 72, 71, 64, 71, 74, 72, 76, 68, 76, 69, 64, 60, 64,
                 65, 69, 74, 77, 76, 74, 72, 71, 72, 69, 68, 71, 69, 64, 60, 57],
                bass: [45, nil, nil, nil, 44, nil, nil, nil, 45, nil, 52, nil, 57, nil, nil, nil,
                       50, nil, nil, nil, 52, nil, nil, nil, 45, nil, 40, nil, 45, nil, nil, nil]
            )

        case .bachCMajorFugue:
            // WTC I, Fugue No. 1 in C Major (BWV 846) subject + tonal answer
            return Self.makeSteps(
                [nil, 60, 62, 64, 65, nil, 67, 65, 64, 69, 62, 67, nil, 65, 64, 62,
                 64, 67, 69, 71, 72, nil, 74, 72, 71, 69, 67, 65, 64, 62, 60, nil],
                bass: [48, nil, nil, nil, 53, nil, 48, nil, 52, nil, 50, 43, nil, nil, 48, nil,
                       55, nil, nil, nil, 48, nil, 50, nil, 43, nil, 48, nil, 52, 55, 48, nil]
            )

        case .bachGMinorWtc:
            // WTC I, Fugue No. 16 in G Minor (BWV 861) subject + answer
            return Self.makeSteps(
                [nil, 62, 63, 62, 67, nil, 66, 67, 69, 67, 66, 67, 62, nil, 70, 69,
                 67, 65, 63, 62, 63, 65, 67, 69, 70, nil, 69, 67, 66, 69, 67, nil],
                bass: [43, nil, nil, nil, 46, nil, 50, nil, 43, nil, 50, nil, 46, nil, 43, nil,
                       48, nil, 50, nil, 51, nil, 48, nil, 46, nil, 50, nil, 38, nil, 43, nil]
            )

        case .bachArtOfFugue:
            // The Art of Fugue, Contrapunctus I in D Minor (BWV 1080)
            return Self.makeSteps(
                [62, nil, 69, nil, 65, nil, 62, nil, 61, nil, 62, 64, 65, nil, 64, 62,
                 69, nil, 74, nil, 72, nil, 70, 69, 67, 65, 64, 62, 61, 64, 62, nil],
                bass: [38, nil, nil, nil, 45, nil, nil, nil, 45, nil, nil, nil, 50, nil, 48, nil,
                       45, nil, 50, nil, 48, nil, 46, nil, 43, nil, 45, nil, 33, nil, 38, nil]
            )

        case .bachEMinorFugue:
            // WTC I, Fugue No. 10 in E Minor (BWV 855) chromatic two-voice fugue
            return Self.makeSteps(
                [64, 67, 71, 69, 71, 68, 69, 67, 66, 67, 64, 66, 63, 64, 59, 64,
                 67, 71, 76, 75, 76, 72, 71, 69, 67, 66, 64, 63, 64, 66, 67, 64],
                bass: [40, nil, nil, nil, 47, nil, nil, nil, 45, nil, 43, nil, 47, nil, 40, nil,
                       52, nil, 48, nil, 47, nil, 45, nil, 43, nil, 47, nil, 40, nil, 47, nil]
            )

        case .bachCelloSuite1:
            // Cello Suite No. 1 in G Major, Prelude (BWV 1007)
            return Self.makeSteps(
                [55, 62, 71, 69, 71, 62, 71, 62, 55, 64, 72, 71, 72, 64, 72, 64,
                 55, 66, 72, 71, 72, 66, 72, 66, 55, 67, 71, 69, 71, 67, 71, 67],
                bass: [43, nil, nil, nil, nil, nil, nil, nil, 43, nil, nil, nil, nil, nil, nil, nil,
                       43, nil, nil, nil, nil, nil, nil, nil, 43, nil, nil, nil, 50, nil, 43, nil]
            )

        case .bachBadinerie:
            // Orchestral Suite No. 2 in B Minor, Badinerie (BWV 1067)
            return Self.makeSteps(
                [71, 74, 71, 66, 71, 66, 62, 66, 59, nil, 62, 66, 71, 66, 71, 74,
                 73, 71, 73, 69, 71, 69, 67, 66, 67, 66, 64, 62, 61, 66, 59, nil],
                bass: [47, nil, 54, nil, 47, nil, 54, nil, 47, nil, 50, nil, 54, nil, 47, nil,
                       49, nil, 54, nil, 47, nil, 52, nil, 43, nil, 42, nil, 49, nil, 47, nil]
            )

        case .bachAirGString:
            // Orchestral Suite No. 3 in D Major, Air on the G String (BWV 1068)
            return Self.makeSteps(
                [78, nil, nil, nil, 76, 74, 73, 71, 69, nil, 71, 73, 74, nil, 71, 69,
                 67, nil, 66, 64, 66, nil, 69, 71, 73, nil, 74, 76, 74, nil, nil, nil],
                bass: [50, nil, 38, nil, 49, nil, 37, nil, 47, nil, 35, nil, 45, nil, 33, nil,
                       43, nil, 31, nil, 44, nil, 32, nil, 45, nil, 33, nil, 50, nil, 38, nil]
            )

        case .bachJesuJoy:
            // Cantata BWV 147 — Jesu, Joy of Man's Desiring in G Major
            return Self.makeSteps(
                [67, 69, 71, 74, 72, 72, 76, 74, 74, 79, 78, 79, 74, 71, 67, 69,
                 71, 72, 74, 76, 74, 72, 71, 69, 71, 67, 66, 67, 69, 74, 71, 67],
                bass: [43, nil, nil, 47, nil, nil, 48, nil, nil, 50, nil, nil, 47, nil, 43, nil,
                       47, nil, nil, 48, nil, nil, 50, nil, 43, nil, 50, nil, 50, nil, 43, nil]
            )

        case .bachGoldbergAria:
            // Goldberg Variations, Aria in G Major (BWV 988)
            return Self.makeSteps(
                [79, nil, 79, nil, 81, 79, 78, 76, 74, nil, 71, nil, 72, 74, 76, 74,
                 72, nil, 71, 69, 67, nil, 66, 67, 69, nil, 71, 69, 67, nil, nil, nil],
                bass: [55, nil, nil, nil, 54, nil, nil, nil, 52, nil, nil, nil, 50, nil, nil, nil,
                       47, nil, nil, nil, 48, nil, nil, nil, 50, nil, 38, nil, 43, nil, nil, nil]
            )

        case .bachInvention1:
            // Two-Part Invention No. 1 in C Major (BWV 772)
            return Self.makeSteps(
                [nil, 60, 62, 64, 65, 62, 64, 60, 67, 72, 71, 72, 74, 67, 69, 71,
                 72, 69, 71, 67, 74, 76, 74, 72, 71, 69, 67, 65, 64, 62, 60, nil],
                bass: [nil, nil, nil, nil, nil, nil, nil, nil, nil, 48, 50, 52, 53, 50, 52, 48,
                       55, 60, 59, 60, 62, 55, 57, 59, 60, 53, 55, 50, 48, nil, 48, nil]
            )

        case .bachInvention4:
            // Two-Part Invention No. 4 in D Minor (BWV 775)
            return Self.makeSteps(
                [62, 64, 65, 67, 69, 70, 61, 70, 69, 67, 65, 64, 65, 69, 74, 69,
                 70, 69, 67, 65, 64, 67, 72, 67, 69, 67, 65, 64, 62, 61, 62, nil],
                bass: [38, nil, nil, nil, 45, nil, 37, nil, 38, nil, 41, nil, 50, 52, 53, 55,
                       57, 58, 49, 58, 57, 55, 53, 52, 53, 50, 45, 49, 50, nil, 38, nil]
            )

        case .bachInvention8:
            // Two-Part Invention No. 8 in F Major (BWV 779)
            return Self.makeSteps(
                [nil, 65, 69, 65, 72, 65, 77, 76, 74, 72, 70, 69, 67, 65, 67, 69,
                 70, 67, 72, 70, 69, 67, 65, 64, 65, 69, 72, 77, 72, 69, 65, nil],
                bass: [nil, nil, nil, nil, nil, 53, 57, 53, 60, 53, 65, 64, 62, 60, 58, 57,
                       55, 53, 55, 57, 58, 55, 60, 52, 53, nil, 48, nil, 41, nil, 41, nil]
            )

        case .bachWtc1DMinor:
            // WTC I, Prelude & Fugue No. 6 in D Minor (BWV 851)
            return Self.makeSteps(
                [62, 65, 69, 74, 70, 69, 67, 65, 64, 67, 70, 73, 70, 69, 67, 64,
                 65, 69, 74, 77, 76, 74, 73, 74, 70, 69, 67, 65, 64, 61, 62, nil],
                bass: [38, nil, 50, nil, 38, nil, 50, nil, 45, nil, 52, nil, 45, nil, 49, nil,
                       50, nil, 46, nil, 43, nil, 45, nil, 46, nil, 43, nil, 45, nil, 38, nil]
            )

        case .bachWtc1FMinor:
            // WTC I, Fugue No. 12 in F Minor (BWV 857) chromatic subject
            return Self.makeSteps(
                [65, nil, 64, nil, 65, nil, 61, nil, 60, nil, 59, nil, 60, nil, 67, nil,
                 68, nil, 67, 65, 64, nil, 65, 67, 68, 67, 65, 63, 62, 60, 65, nil],
                bass: [41, nil, nil, nil, 41, nil, 49, nil, 48, nil, 47, nil, 48, nil, 43, nil,
                       44, nil, 41, nil, 48, nil, 41, nil, 46, nil, 44, nil, 43, 48, 41, nil]
            )

        case .bachWtc1BbMinor:
            // WTC I, Fugue No. 22 in Bb Minor (BWV 867)
            return Self.makeSteps(
                [70, nil, nil, nil, 65, nil, 66, nil, 65, 63, 61, 60, 58, nil, 57, nil,
                 58, 60, 61, 63, 65, nil, 66, 65, 63, 61, 60, 58, 60, 65, 58, nil],
                bass: [46, nil, nil, nil, 41, nil, 42, nil, 46, nil, 49, nil, 46, nil, 45, nil,
                       46, nil, 49, nil, 41, nil, 42, nil, 49, nil, 41, nil, 45, nil, 46, nil]
            )

        case .bachWtc2CMinor:
            // WTC II, Fugue No. 2 in C Minor (BWV 871)
            return Self.makeSteps(
                [60, 59, 60, 67, 68, 67, 65, 63, 62, 60, 62, 65, 63, 62, 60, nil,
                 72, 71, 72, 75, 74, 72, 71, 72, 68, 67, 65, 63, 62, 59, 60, nil],
                bass: [48, nil, nil, nil, 44, nil, 41, nil, 43, nil, 47, nil, 48, 47, 48, 55,
                       56, 55, 53, 51, 50, 48, 50, 43, 44, nil, 41, nil, 43, nil, 48, nil]
            )

        case .bachWtc2FMinor:
            // WTC II, Fugue No. 12 in F Minor (BWV 881)
            return Self.makeSteps(
                [nil, 60, 65, 68, 67, 65, 64, 65, 60, nil, 61, 60, 58, 56, 55, 53,
                 60, 65, 68, 72, 70, 68, 67, 65, 64, 67, 72, 70, 68, 67, 65, nil],
                bass: [41, nil, 48, nil, 44, nil, 48, nil, 41, nil, 49, nil, 46, nil, 48, nil,
                       41, nil, 44, nil, 46, nil, 48, nil, 48, nil, 43, nil, 48, nil, 41, nil]
            )

        case .bachChaconne:
            // Violin Partita No. 2 in D Minor, Chaconne (BWV 1004)
            return Self.makeSteps(
                [62, nil, 69, 65, 64, nil, 67, 64, 65, nil, 70, 69, 67, 65, 64, 61,
                 62, 65, 69, 74, 73, 74, 70, 69, 67, 65, 64, 67, 65, 64, 62, nil],
                bass: [38, nil, nil, nil, 49, nil, nil, nil, 50, nil, nil, nil, 46, nil, nil, nil,
                       43, nil, nil, nil, 45, nil, nil, nil, 46, nil, 43, nil, 45, nil, 38, nil]
            )

        case .bachPartita3Preludio:
            // Violin Partita No. 3 in E Major, Preludio (BWV 1006)
            return Self.makeSteps(
                [76, 75, 76, 71, 68, 71, 76, 75, 76, 71, 68, 71, 76, 78, 80, 81,
                 83, 81, 80, 78, 76, 75, 73, 71, 73, 75, 76, 78, 76, 71, 68, 76],
                bass: [40, nil, nil, nil, 47, nil, 40, nil, nil, nil, 47, nil, 40, nil, 44, nil,
                       47, nil, 44, nil, 40, nil, 49, nil, 45, nil, 47, nil, 40, nil, 47, nil]
            )

        case .bachDoubleViolin:
            // Concerto for Two Violins in D Minor, Vivace (BWV 1043)
            return Self.makeSteps(
                [62, 64, 65, 67, 69, 65, 62, 70, 69, 67, 65, 64, 62, 69, 74, 69,
                 72, 70, 69, 67, 65, 67, 69, 65, 67, 65, 64, 62, 61, 64, 62, nil],
                bass: [38, nil, 45, nil, 50, nil, 46, nil, 45, nil, 43, nil, 50, 52, 53, 55,
                       57, 53, 50, 58, 57, 55, 53, 52, 50, nil, 45, nil, 45, nil, 38, nil]
            )

        case .bachBrandenburg3:
            // Brandenburg Concerto No. 3 in G Major (BWV 1048)
            return Self.makeSteps(
                [67, 66, 67, 62, 67, 66, 67, 62, 67, 69, 71, 69, 67, 66, 67, 69,
                 71, 72, 74, 72, 71, 69, 67, 69, 71, 67, 74, 71, 69, 66, 67, nil],
                bass: [43, nil, 43, 50, 43, nil, 43, 50, 43, nil, 47, nil, 48, nil, 50, nil,
                       43, nil, 47, nil, 48, nil, 50, nil, 43, nil, 47, nil, 50, nil, 43, nil]
            )

        case .bachBrandenburg5:
            // Brandenburg Concerto No. 5 in D Major, Allegro (BWV 1050)
            return Self.makeSteps(
                [62, 66, 69, 74, 73, 71, 69, 67, 66, 69, 74, 78, 76, 74, 73, 71,
                 69, 73, 76, 81, 79, 78, 76, 74, 73, 74, 76, 73, 74, 69, 66, 62],
                bass: [38, nil, 45, nil, 50, nil, 45, nil, 38, nil, 42, nil, 47, nil, 43, nil,
                       45, nil, 49, nil, 43, nil, 42, nil, 45, nil, 45, nil, 38, nil, 38, nil]
            )

        case .bachHarpsichordDMin:
            // Harpsichord Concerto No. 1 in D Minor (BWV 1052)
            return Self.makeSteps(
                [62, 64, 65, 67, 69, 65, 62, 61, 64, 67, 70, 69, 67, 65, 64, 62,
                 69, 70, 74, 70, 69, 67, 65, 64, 65, 69, 74, 70, 69, 61, 62, nil],
                bass: [38, 40, 41, 43, 45, 41, 38, 37, 40, 43, 46, 45, 43, 41, 40, 38,
                       45, nil, 46, nil, 43, nil, 41, nil, 38, nil, 46, nil, 45, nil, 38, nil]
            )

        case .bachMusicalOffering:
            // The Musical Offering — Royal Theme / Ricercar in C Minor (BWV 1079)
            return Self.makeSteps(
                [60, nil, 63, nil, 67, nil, 68, nil, 59, nil, nil, nil, 67, nil, 66, nil,
                 65, nil, 64, nil, 63, nil, 62, 61, 60, nil, 59, nil, 60, 62, 60, nil],
                bass: [48, nil, nil, nil, 51, nil, 44, nil, 43, nil, nil, nil, 48, nil, 46, nil,
                       44, nil, 43, nil, 41, nil, 43, nil, 44, nil, 43, nil, 48, nil, 48, nil]
            )

        case .bachPassacaglia:
            // Passacaglia and Fugue in C Minor (BWV 582)
            return Self.makeSteps(
                [67, nil, 72, nil, 74, 75, 72, nil, 74, nil, 75, 74, 72, 71, 72, nil,
                 75, nil, 74, 72, 70, nil, 68, 67, 65, nil, 63, 62, 60, 59, 60, nil],
                bass: [43, nil, 48, nil, 50, nil, 51, nil, 53, nil, 55, nil, 56, nil, 53, nil,
                       55, nil, 48, nil, 50, nil, 43, nil, 48, nil, 41, nil, 43, nil, 36, nil]
            )

        case .bachGreatGMinor:
            // Great Fantasia and Fugue in G Minor (BWV 542)
            return Self.makeSteps(
                [62, 67, 70, 69, 67, 66, 67, 62, 63, 62, 60, 58, 57, 62, 66, 69,
                 70, 69, 67, 65, 63, 67, 70, 74, 72, 70, 69, 67, 66, 69, 67, nil],
                bass: [43, nil, 46, nil, 50, nil, 43, nil, 48, nil, 43, nil, 50, nil, 38, nil,
                       43, nil, 46, nil, 48, nil, 43, nil, 48, nil, 50, nil, 38, nil, 43, nil]
            )

        case .bachIchRufZuDir:
            // Chorale Prelude "Ich ruf zu dir, Herr Jesu Christ" in F Minor (BWV 639)
            return Self.makeSteps(
                [72, nil, 68, nil, 67, nil, 65, nil, 64, nil, 65, 67, 68, nil, 70, nil,
                 68, nil, 67, 65, 67, nil, 65, 63, 61, nil, 60, nil, 65, nil, nil, nil],
                bass: [41, 41, 41, 41, 44, 44, 41, 41, 48, 48, 41, 41, 44, 44, 46, 46,
                       44, 44, 46, 46, 48, 48, 44, 44, 49, 49, 48, 48, 41, 41, 41, nil]
            )

        case .bachMinuetG:
            // Minuet in G Major (Notebook for Anna Magdalena Bach, BWV Anh. 114)
            return Self.makeSteps(
                [74, nil, 67, 69, 71, 72, 74, nil, 67, nil, 67, nil, 76, nil, 72, 74,
                 76, 78, 79, nil, 67, nil, 67, nil, 72, nil, 74, 72, 71, 69, 67, nil],
                bass: [43, nil, nil, nil, 47, nil, 50, nil, 47, nil, 43, nil, 48, nil, nil, nil,
                       52, nil, 43, nil, 47, nil, 50, nil, 48, nil, 50, nil, 47, 50, 43, nil]
            )

        // MARK: 5 Classic IDM (Aphex Twin)
        case .aphexAvril:
            return Self.makeSteps(
                [68, nil, 75, nil, 72, nil, 70, 68, 65, nil, 72, nil, 68, nil, nil, nil,
                 61, nil, 68, nil, 65, nil, 63, 61, 63, nil, 70, nil, 67, nil, 63, nil],
                bass: [44, nil, 51, nil, 56, nil, nil, nil, 41, nil, 48, nil, 53, nil, nil, nil,
                       37, nil, 44, nil, 49, nil, nil, nil, 39, nil, 46, nil, 51, nil, nil, nil]
            )

        case .aphexXtal:
            return Self.makeSteps(
                [73, nil, nil, 69, nil, 71, nil, 66, nil, nil, 69, nil, 71, nil, 73, nil,
                 76, nil, nil, 73, nil, 71, nil, 69, nil, nil, 66, nil, 64, nil, 66, nil],
                bass: [42, nil, 54, nil, nil, nil, 42, nil, 38, nil, 50, nil, nil, nil, 40, nil,
                       45, nil, 57, nil, nil, nil, 40, nil, 42, nil, 49, nil, 54, nil, nil, nil],
                morphSteps: [0, 12, 16]
            )

        case .aphexAlberto:
            return Self.makeSteps(
                [72, nil, nil, 68, nil, nil, 67, nil, 65, nil, 68, nil, 67, nil, nil, nil,
                 70, nil, nil, 67, nil, nil, 65, nil, 63, nil, 67, nil, 65, nil, nil, nil],
                bass: [41, nil, nil, 41, nil, 48, nil, nil, 37, nil, nil, 37, nil, 44, nil, nil,
                       39, nil, nil, 39, nil, 46, nil, nil, 41, nil, 48, nil, 41, nil, nil, nil],
                morphSteps: [6, 22],
                cutSteps: [28]
            )

        case .aphexFlim:
            return Self.makeSteps(
                [67, 70, 75, 77, 79, nil, 77, 75, 74, 70, 65, 70, 74, nil, 72, 70,
                 72, 67, 63, 67, 72, 74, 75, nil, 70, 68, 67, 65, 67, nil, 63, nil],
                bass: [51, nil, nil, nil, nil, nil, nil, nil, 46, nil, nil, nil, nil, nil, nil, nil,
                       48, nil, nil, nil, nil, nil, nil, nil, 44, nil, nil, nil, 46, nil, nil, nil],
                morphSteps: [4, 22]
            )

        case .aphexHeliosphan:
            return Self.makeSteps(
                [74, 69, 65, 69, 72, 69, 65, 67, 69, 65, 62, 65, 67, 65, 64, 67,
                 70, 65, 62, 65, 69, 65, 60, 65, 67, 64, 60, 64, 69, 67, 64, 61],
                bass: [38, nil, nil, 50, nil, nil, 38, nil, 36, nil, nil, 48, nil, nil, 36, nil,
                       34, nil, nil, 46, nil, nil, 33, nil, 31, nil, nil, 43, nil, nil, 33, nil],
                morphSteps: [0, 16],
                cutSteps: [12, 28]
            )

        case .kraftwerkModel:
            // Kraftwerk — The Model (64 steps, D minor iconic synth hook)
            return Self.makeSteps(
                [74, nil, 74, nil, 76, nil, 74, nil, 72, nil, 69, nil, 67, nil, 69, nil,
                 70, nil, 70, nil, 72, nil, 70, nil, 69, nil, 65, nil, 64, nil, 62, nil,
                 74, nil, 74, nil, 77, nil, 76, nil, 74, nil, 72, nil, 70, nil, 69, nil,
                 67, nil, 69, nil, 70, nil, 67, nil, 69, nil, nil, nil, 62, nil, nil, nil],
                bass: [38, nil, 50, nil, 38, nil, 50, nil, 36, nil, 48, nil, 36, nil, 48, nil,
                       34, nil, 46, nil, 34, nil, 46, nil, 33, nil, 45, nil, 33, nil, 45, nil,
                       38, nil, 50, nil, 38, nil, 50, nil, 36, nil, 48, nil, 36, nil, 48, nil,
                       31, nil, 43, nil, 34, nil, 46, nil, 33, nil, 45, nil, 38, nil, 50, nil]
            )

        case .kraftwerkComputerLove:
            // Kraftwerk — Computer Love (64 steps, F major / D minor lead)
            return Self.makeSteps(
                [65, nil, 67, nil, 69, nil, 72, nil, 70, nil, 69, nil, 67, nil, 65, nil,
                 69, nil, 67, nil, 65, nil, 64, nil, 62, nil, nil, nil, nil, nil, nil, nil,
                 65, nil, 67, nil, 69, nil, 74, nil, 72, nil, 70, nil, 69, nil, 67, nil,
                 70, nil, 69, nil, 67, nil, 64, nil, 65, nil, nil, nil, nil, nil, nil, nil],
                bass: [41, nil, 41, 53, 41, nil, 53, nil, 34, nil, 34, 46, 34, nil, 46, nil,
                       36, nil, 36, 48, 36, nil, 48, nil, 38, nil, 38, 50, 38, nil, 50, nil,
                       41, nil, 41, 53, 41, nil, 53, nil, 34, nil, 34, 46, 34, nil, 46, nil,
                       36, nil, 36, 48, 36, nil, 48, nil, 41, nil, 41, 53, 41, nil, 48, nil]
            )

        case .kraftwerkTransEurope:
            // Kraftwerk — Trans-Europe Express (64 steps, motorik electro groove)
            return Self.makeSteps(
                [64, nil, nil, nil, 64, nil, 67, nil, 69, nil, nil, nil, 67, nil, 64, nil,
                 62, nil, nil, nil, 62, nil, 64, nil, 67, nil, nil, nil, 64, nil, 62, nil,
                 71, nil, nil, nil, 71, nil, 74, nil, 76, nil, nil, nil, 74, nil, 71, nil,
                 69, nil, 67, nil, 64, nil, 62, nil, 64, nil, nil, nil, 64, nil, nil, nil],
                bass: [40, 52, 40, 52, 40, 52, 40, 52, 45, 57, 45, 57, 43, 55, 40, 52,
                       38, 50, 38, 50, 38, 50, 38, 50, 43, 55, 43, 55, 40, 52, 38, 50,
                       47, 59, 47, 59, 47, 59, 47, 59, 40, 52, 40, 52, 47, 59, 45, 57,
                       43, 55, 40, 52, 38, 50, 43, 55, 40, 52, 40, 52, 40, nil, 52, nil]
            )

        case .kraftwerkTourDeFrance:
            // Kraftwerk — Tour de France (64 steps, rhythmic electro arp)
            return Self.makeSteps(
                [76, nil, 74, nil, 71, nil, 67, nil, 69, nil, 71, nil, 74, nil, 71, nil,
                 76, nil, 74, nil, 71, nil, 69, nil, 67, nil, 69, nil, 71, nil, nil, nil,
                 79, nil, 76, nil, 74, nil, 71, nil, 72, nil, 74, nil, 76, nil, 74, nil,
                 71, nil, 69, nil, 67, nil, 66, nil, 64, nil, nil, nil, 71, nil, nil, nil],
                bass: [40, nil, 47, nil, 52, nil, 47, nil, 45, nil, 52, nil, 57, nil, 52, nil,
                       40, nil, 47, nil, 52, nil, 47, nil, 43, nil, 50, nil, 55, nil, 50, nil,
                       48, nil, 55, nil, 60, nil, 55, nil, 50, nil, 57, nil, 62, nil, 57, nil,
                       47, nil, 54, nil, 43, nil, 50, nil, 40, nil, 47, nil, 40, nil, 47, nil]
            )

        case .zombieNationKernkraft:
            // Zombie Nation — Kernkraft 400 (64 steps, iconic stadium techno riff)
            return Self.makeSteps(
                [64, nil, 67, nil, 66, nil, 67, nil, 64, nil, 62, nil, 59, nil, 62, nil,
                 64, nil, 67, nil, 66, nil, 67, nil, 71, nil, nil, nil, 67, nil, nil, nil,
                 64, nil, 67, nil, 66, nil, 67, nil, 64, nil, 62, nil, 59, nil, 62, nil,
                 64, nil, 64, nil, 67, nil, 66, nil, 64, nil, nil, nil, 64, nil, nil, nil],
                bass: [40, nil, 52, nil, 40, nil, 52, nil, 40, nil, 52, nil, 38, nil, 50, nil,
                       40, nil, 52, nil, 40, nil, 52, nil, 43, nil, 55, nil, 47, nil, 59, nil,
                       40, nil, 52, nil, 40, nil, 52, nil, 40, nil, 52, nil, 38, nil, 50, nil,
                       36, nil, 48, nil, 38, nil, 50, nil, 40, nil, 52, nil, 40, nil, 52, nil],
                cutSteps: [24, 56]
            )

        case .bocRoygbiv:
            // Boards of Canada — Roygbiv (64 steps, warm nostalgic analog synth)
            return Self.makeSteps(
                [66, nil, nil, 68, 70, nil, 73, nil, 75, nil, 73, nil, 70, nil, 68, nil,
                 66, nil, nil, 61, 66, nil, 68, nil, 70, nil, nil, nil, 68, nil, nil, nil,
                 73, nil, nil, 75, 78, nil, 75, nil, 73, nil, 70, nil, 68, nil, 66, nil,
                 70, nil, 68, nil, 66, nil, 61, nil, 66, nil, nil, nil, nil, nil, nil, nil],
                bass: [42, nil, 42, nil, 49, nil, 42, nil, 39, nil, 39, nil, 46, nil, 39, nil,
                       37, nil, 37, nil, 44, nil, 37, nil, 42, nil, 49, nil, 44, nil, 37, nil,
                       42, nil, 42, nil, 49, nil, 42, nil, 47, nil, 47, nil, 42, nil, 47, nil,
                       39, nil, 46, nil, 37, nil, 44, nil, 42, nil, 49, nil, 42, nil, nil, nil],
                morphSteps: [0, 32]
            )

        case .newOrderBlueMonday:
            // New Order — Blue Monday (64 steps, driving octave synth-pop/techno)
            return Self.makeSteps(
                [65, nil, 65, nil, 65, nil, 62, nil, 60, nil, 62, nil, 65, nil, nil, nil,
                 67, nil, 67, nil, 67, nil, 65, nil, 62, nil, 65, nil, 67, nil, nil, nil,
                 69, nil, 69, nil, 69, nil, 67, nil, 65, nil, 67, nil, 69, nil, nil, nil,
                 72, nil, 70, nil, 69, nil, 67, nil, 65, nil, 62, nil, 62, nil, nil, nil],
                bass: [41, 53, 41, 53, 41, 53, 41, 53, 36, 48, 36, 48, 36, 48, 36, 48,
                       38, 50, 38, 50, 38, 50, 38, 50, 38, 50, 38, 50, 38, 50, 38, 50,
                       41, 53, 41, 53, 41, 53, 41, 53, 36, 48, 36, 48, 36, 48, 36, 48,
                       38, 50, 38, 50, 43, 55, 43, 55, 38, 50, 38, 50, 38, 50, 38, 50]
            )

        case .moroderIFeelLove:
            // Giorgio Moroder — I Feel Love (32 steps, hypnotic rolling 16th Moog sequence)
            return Self.makeSteps(
                [48, 48, 60, 48, 55, 48, 58, 48, 48, 48, 60, 48, 55, 48, 58, 48,
                 51, 51, 63, 51, 58, 51, 60, 51, 53, 53, 65, 53, 60, 53, 63, 53],
                bass: [36, nil, 48, nil, 43, nil, 46, nil, 36, nil, 48, nil, 43, nil, 46, nil,
                       39, nil, 51, nil, 46, nil, 48, nil, 41, nil, 53, nil, 48, nil, 51, nil],
                morphSteps: [0, 16, 24]
            )

        case .orbitalHalcyon:
            // Orbital — Halcyon + On + On (64 steps, classic euphoric IDM/rave arpeggio)
            return Self.makeSteps(
                [73, 76, 80, 76, 73, 76, 80, 76, 71, 76, 80, 76, 71, 76, 80, 76,
                 69, 73, 76, 73, 69, 73, 76, 73, 68, 71, 76, 71, 68, 71, 76, 71,
                 73, 76, 81, 76, 73, 76, 80, 76, 71, 75, 78, 75, 71, 75, 78, 75,
                 69, 73, 76, 73, 71, 75, 78, 75, 73, 76, 80, 76, 73, nil, 76, nil],
                bass: [45, nil, nil, nil, 57, nil, nil, nil, 47, nil, nil, nil, 59, nil, nil, nil,
                       49, nil, nil, nil, 61, nil, nil, nil, 44, nil, nil, nil, 56, nil, nil, nil,
                       45, nil, nil, nil, 57, nil, nil, nil, 47, nil, nil, nil, 59, nil, nil, nil,
                       45, nil, nil, nil, 47, nil, nil, nil, 49, nil, nil, nil, 49, nil, nil, nil],
                morphSteps: [0, 32]
            )

        case .underworldBornSlippy:
            // Underworld — Born Slippy (64 steps, driving 90s anthem chord stab sequence)
            return Self.makeSteps(
                [69, nil, 69, 69, nil, 69, nil, 69, 71, nil, 71, 71, nil, 71, nil, 71,
                 74, nil, 74, 74, nil, 74, nil, 74, 73, nil, 73, 73, nil, 73, nil, 71,
                 69, nil, 69, 69, nil, 73, nil, 73, 76, nil, 76, 76, nil, 74, nil, 73,
                 74, nil, 74, 74, nil, 73, nil, 71, 69, nil, 69, 69, nil, 69, nil, nil],
                bass: [45, nil, nil, 45, nil, nil, 45, nil, 47, nil, nil, 47, nil, nil, 47, nil,
                       50, nil, nil, 50, nil, nil, 50, nil, 49, nil, nil, 49, nil, nil, 47, nil,
                       45, nil, nil, 45, nil, nil, 45, nil, 52, nil, nil, 52, nil, nil, 52, nil,
                       50, nil, nil, 50, nil, nil, 47, nil, 45, nil, nil, 45, nil, nil, 45, nil],
                cutSteps: [0, 16, 32, 48]
            )

        case .daftPunkDaFunk:
            // Daft Punk — Da Funk (64 steps, classic 303 acid-techno funk riff)
            return Self.makeSteps(
                [55, nil, 58, nil, 60, 58, 55, nil, 53, nil, 55, nil, 58, nil, 55, nil,
                 55, nil, 58, nil, 61, 60, 58, nil, 55, nil, 53, nil, 55, nil, nil, nil,
                 67, nil, 70, nil, 72, 70, 67, nil, 65, nil, 67, nil, 70, nil, 67, nil,
                 67, nil, 70, nil, 73, 72, 70, nil, 67, nil, 65, nil, 67, nil, nil, nil],
                bass: [43, nil, 43, nil, 48, nil, 43, nil, 41, nil, 43, nil, 46, nil, 43, nil,
                       43, nil, 43, nil, 49, nil, 46, nil, 43, nil, 41, nil, 43, nil, 43, nil,
                       43, nil, 43, nil, 48, nil, 43, nil, 41, nil, 43, nil, 46, nil, 43, nil,
                       43, nil, 43, nil, 49, nil, 46, nil, 43, nil, 41, nil, 43, nil, 43, nil],
                morphSteps: [4, 20, 36, 52]
            )

        // MARK: 20 Classic Video Game Melodies
        case .gameMarioOverworld:
            return Self.makeSteps(
                [76, 76, nil, 76, nil, 72, 76, nil, 79, nil, nil, nil, 67, nil, nil, nil,
                 72, nil, nil, 67, nil, nil, 64, nil, nil, 69, nil, 71, nil, 70, 69, nil],
                bass: [50, 50, nil, 50, nil, 50, 50, nil, 55, nil, nil, nil, 43, nil, nil, nil,
                       48, nil, nil, 43, nil, nil, 40, nil, nil, 45, nil, 47, nil, 46, 45, nil]
            )

        case .gameAtariPitfall2:
            // Atari 2600 Pitfall II: Lost Caverns (David Crane DPC chip theme)
            return Self.makeSteps(
                [64, 67, 72, nil, 69, 67, 64, nil, 62, 64, 65, 67, 69, 67, 64, 60,
                 64, 67, 72, 74, 72, 69, 67, nil, 65, 67, 69, 67, 64, 62, 60, nil],
                bass: [48, nil, 55, nil, 48, nil, 55, nil, 43, nil, 50, nil, 48, nil, 55, nil,
                       48, nil, 55, nil, 41, nil, 48, nil, 43, nil, 50, nil, 48, nil, 48, nil]
            )

        case .gameAtariFrogger:
            // Atari 2600 / Arcade Frogger main hop melody
            return Self.makeSteps(
                [72, nil, 67, 67, 64, nil, 67, 69, 67, nil, 64, nil, 60, 62, 64, 67,
                 72, nil, 67, 67, 64, nil, 67, 69, 72, nil, 69, 67, 64, 62, 60, nil],
                bass: [48, nil, 55, nil, 48, nil, 55, nil, 41, nil, 48, nil, 43, nil, 50, nil,
                       48, nil, 55, nil, 48, nil, 55, nil, 41, nil, 43, nil, 48, nil, 48, nil]
            )

        case .gameAtariMoonPatrol:
            // Atari 2600 / Arcade Moon Patrol iconic walking bass & lead
            return Self.makeSteps(
                [67, nil, 70, nil, 72, 74, 72, 70, 67, nil, 65, 67, 70, nil, 67, nil,
                 74, nil, 72, 70, 67, nil, 70, 72, 74, 72, 70, 67, 65, nil, 67, nil],
                bass: [43, 43, 46, 48, 50, 48, 46, 45, 43, 43, 46, 48, 50, 48, 46, 45,
                       43, 43, 46, 48, 50, 48, 46, 45, 43, 43, 46, 48, 50, 46, 43, nil]
            )

        case .gameAtariDigDug:
            // Atari / Namco Dig Dug bouncy walking theme
            return Self.makeSteps(
                [67, nil, 67, 67, 64, nil, 67, 69, 67, nil, 64, 62, 64, nil, 67, nil,
                 67, nil, 67, 67, 69, nil, 71, 74, 71, nil, 69, 67, 64, 62, 67, nil],
                bass: [43, nil, 50, nil, 48, nil, 55, nil, 43, nil, 50, nil, 45, nil, 50, nil,
                       43, nil, 50, nil, 48, nil, 55, nil, 50, nil, 45, nil, 43, nil, 43, nil]
            )

        case .gameAtariPaperboy:
            // Atari Games Paperboy upbeat arcade synth lead
            return Self.makeSteps(
                [67, 69, 72, nil, 74, 72, 69, 67, 64, nil, 67, 69, 72, nil, 69, nil,
                 67, 69, 72, nil, 76, 74, 72, 69, 67, nil, 69, 71, 72, nil, 72, nil],
                bass: [48, 48, nil, 48, 53, 53, nil, 53, 43, 43, nil, 43, 48, 48, 55, nil,
                       48, 48, nil, 48, 53, 53, nil, 53, 55, 55, 50, 43, 48, nil, 48, nil]
            )

        case .gameAtariMarbleMadness:
            // Atari Games Marble Madness YM2151 angular FM synth theme
            return Self.makeSteps(
                [62, 65, 69, 67, 65, 64, 62, 60, 62, 65, 69, 72, 70, 69, 67, 65,
                 62, 65, 69, 74, 72, 70, 69, 67, 65, 67, 69, 65, 64, 61, 62, nil],
                bass: [38, 50, 38, 50, 38, 50, 36, 48, 38, 50, 38, 50, 46, 58, 45, 57,
                       38, 50, 38, 50, 43, 55, 43, 55, 41, 53, 45, 57, 38, nil, 38, nil]
            )

        case .gameAtariGauntlet:
            // Atari Games Gauntlet heroic arcade dungeon theme
            return Self.makeSteps(
                [62, nil, 69, nil, 67, 65, 64, 65, 67, nil, 69, nil, 70, nil, 69, nil,
                 67, nil, 65, 64, 62, nil, 65, 67, 69, nil, 67, 65, 64, 61, 62, nil],
                bass: [38, nil, 38, 45, 38, nil, 38, 45, 43, nil, 43, 50, 46, nil, 45, nil,
                       43, nil, 43, 50, 38, nil, 38, 45, 46, nil, 43, nil, 45, nil, 38, nil]
            )

        case .gameAtariPolePosition:
            // Atari Pole Position start fanfare & racing groove
            return Self.makeSteps(
                [67, nil, nil, nil, 67, nil, nil, nil, 67, nil, nil, nil, 72, nil, 74, 76,
                 79, 76, 74, 72, 74, 76, 72, nil, 69, 72, 74, 76, 72, nil, 72, nil],
                bass: [43, nil, nil, nil, 43, nil, nil, nil, 43, nil, nil, nil, 48, 48, 55, 55,
                       48, 48, 55, 55, 41, 41, 48, 48, 43, 43, 50, 50, 48, nil, 48, nil]
            )

        case .gameMarioUnderground:
            return Self.makeSteps(
                [60, 72, 57, 69, 58, 70, nil, nil, nil, nil, nil, nil, nil, nil, nil, nil,
                 53, 65, 50, 62, 51, 63, nil, nil, nil, nil, 63, 62, 61, 60, nil, nil],
                bass: [48, 60, 45, 57, 46, 58, nil, nil, nil, nil, nil, nil, nil, nil, nil, nil,
                       41, 53, 38, 50, 39, 51, nil, nil, nil, nil, nil, nil, nil, 48, nil, nil]
            )

        case .gameZeldaOverworld:
            return Self.makeSteps(
                [70, nil, nil, 65, nil, nil, 70, 70, 72, 74, 75, 77, nil, nil, nil, nil,
                 77, nil, 77, 78, 80, 82, nil, nil, 82, 80, 78, 80, 78, 77, nil, nil],
                bass: [46, nil, nil, 46, nil, 46, 46, nil, 44, nil, nil, 44, nil, 44, 44, nil,
                       42, nil, nil, 42, nil, 42, 42, nil, 46, nil, 44, nil, 42, 41, nil, nil]
            )

        case .gameZeldaLostWoods:
            return Self.makeSteps(
                [65, 69, 71, nil, 65, 69, 71, nil, 65, 69, 71, 76, 74, nil, 71, 72,
                 71, 67, 64, nil, nil, nil, 62, 64, 67, 64, nil, nil, nil, nil, nil, nil],
                bass: [41, nil, 48, nil, 41, nil, 48, nil, 43, nil, 50, nil, 43, nil, 50, nil,
                       40, nil, 47, nil, 40, nil, 47, nil, 45, nil, 52, nil, 45, nil, 52, nil]
            )

        case .gameTetris:
            return Self.makeSteps(
                [76, nil, 71, 72, 74, nil, 72, 71, 69, nil, 69, 72, 76, nil, 74, 72,
                 71, nil, nil, 72, 74, nil, 76, nil, 72, nil, 69, nil, 69, nil, nil, nil],
                bass: [40, 52, 40, 52, 40, 52, 40, 52, 45, 57, 45, 57, 45, 57, 45, 57,
                       44, 56, 44, 56, 40, 52, 40, 52, 45, 57, 45, 57, 45, nil, 52, nil]
            )

        case .gamePacMan:
            return Self.makeSteps(
                [59, 71, 66, 63, 71, 66, 63, nil, 60, 72, 67, 64, 72, 67, 64, nil,
                 59, 71, 66, 63, 71, 66, 63, nil, 63, 64, 65, 66, 67, 68, 69, 71],
                bass: [47, nil, nil, nil, 47, nil, nil, nil, 48, nil, nil, nil, 48, nil, nil, nil,
                       47, nil, nil, nil, 47, nil, nil, nil, 43, nil, 45, nil, 47, nil, 47, nil]
            )

        case .gameSonicGreenHill:
            return Self.makeSteps(
                [nil, 72, 69, 72, 71, 72, 71, 67, nil, 69, 76, 74, 72, 71, 72, 71,
                 67, nil, 72, 69, 72, 71, 72, 71, 67, nil, 69, 69, 65, 69, 67, nil],
                bass: [48, nil, 48, 55, 48, nil, 55, nil, 45, nil, 45, 52, 45, nil, 52, nil,
                       41, nil, 41, 48, 41, nil, 48, nil, 43, nil, 43, 50, 43, nil, 50, nil]
            )

        case .gameMetroidBrinstar:
            return Self.makeSteps(
                [64, nil, 67, 71, 76, nil, 74, 71, 72, nil, 71, 69, 67, nil, 66, nil,
                 64, nil, 71, 74, 79, nil, 78, 74, 76, nil, 71, 69, 67, nil, 64, nil],
                bass: [40, 40, nil, 47, 40, 40, nil, 47, 48, 48, nil, 43, 47, 47, nil, 42,
                       40, 40, nil, 47, 43, 43, nil, 50, 40, 40, nil, 47, 40, nil, 40, nil]
            )

        case .gameCastlevania:
            return Self.makeSteps(
                [69, 70, 69, 67, 65, 64, 62, 61, 62, nil, 65, nil, 69, nil, 74, nil,
                 73, 74, 73, 70, 69, 67, 65, 64, 65, nil, 69, nil, 62, nil, 62, nil],
                bass: [38, 50, 38, 50, 38, 50, 38, 50, 46, 58, 46, 58, 45, 57, 45, 57,
                       45, 57, 45, 57, 43, 55, 43, 55, 41, 53, 45, 57, 38, nil, 38, nil]
            )

        case .gameMegaManWily:
            return Self.makeSteps(
                [61, 61, 61, 64, 66, nil, 68, 66, 64, nil, 61, 64, 66, nil, 68, nil,
                 73, 73, 73, 71, 68, nil, 66, 68, 64, nil, 66, 64, 61, nil, 61, nil],
                bass: [37, 49, 37, 49, 37, 49, 37, 49, 45, 57, 45, 57, 47, 59, 47, 59,
                       37, 49, 37, 49, 42, 54, 42, 54, 44, 56, 44, 56, 37, nil, 49, nil]
            )

        case .gameFinalFantasy:
            return Self.makeSteps(
                [48, 50, 52, 55, 60, 62, 64, 67, 72, 74, 76, 79, 76, 74, 72, 67,
                 45, 47, 48, 52, 57, 59, 60, 64, 69, 71, 72, 76, 72, 71, 69, 64],
                bass: [36, nil, nil, nil, nil, nil, nil, nil, 48, nil, nil, nil, nil, nil, nil, nil,
                       33, nil, nil, nil, nil, nil, nil, nil, 45, nil, nil, nil, nil, nil, nil, nil]
            )

        case .gameChronoTrigger:
            return Self.makeSteps(
                [73, nil, 71, 69, 66, nil, 69, 71, 73, nil, 76, 73, 71, nil, 69, nil,
                 66, nil, 69, 71, 73, nil, 76, 78, 76, nil, 73, 71, 69, nil, 66, nil],
                bass: [42, nil, 49, nil, 54, nil, 49, nil, 38, nil, 45, nil, 50, nil, 45, nil,
                       40, nil, 47, nil, 52, nil, 47, nil, 42, nil, 49, nil, 54, nil, 49, nil]
            )

        case .gameLavenderTown:
            return Self.makeSteps(
                [72, nil, 79, nil, 83, nil, 78, nil, 72, nil, 79, nil, 83, nil, 78, nil,
                 72, nil, 79, nil, 83, nil, 78, nil, 72, nil, 79, nil, 83, nil, 78, nil],
                bass: [67, nil, nil, nil, 67, nil, nil, nil, 64, nil, nil, nil, 64, nil, nil, nil,
                       67, nil, 66, nil, 64, nil, 59, nil, 61, nil, nil, nil, 64, nil, nil, nil]
            )

        case .gameMinecraftSweden:
            return Self.makeSteps(
                [69, nil, nil, nil, 73, nil, nil, nil, 76, nil, nil, 73, 71, nil, nil, nil,
                 69, nil, nil, nil, 66, nil, nil, nil, 68, nil, nil, 69, 73, nil, nil, nil],
                bass: [45, nil, 52, nil, 57, nil, nil, nil, 42, nil, 49, nil, 54, nil, nil, nil,
                       38, nil, 45, nil, 50, nil, nil, nil, 40, nil, 47, nil, 52, nil, nil, nil]
            )

        case .gameMortalKombat:
            return Self.makeSteps(
                [69, 69, 72, 69, 74, 69, 76, 74, 72, 72, 76, 72, 79, 72, 76, 72,
                 67, 67, 71, 67, 72, 67, 74, 72, 65, 65, 69, 65, 72, 65, 72, 71],
                bass: [45, nil, 45, nil, 45, nil, 45, nil, 48, nil, 48, nil, 48, nil, 48, nil,
                       43, nil, 43, nil, 43, nil, 43, nil, 41, nil, 41, nil, 41, nil, 43, nil]
            )

        case .gameGuileTheme:
            return Self.makeSteps(
                [75, nil, 75, 74, nil, 74, 75, nil, nil, 74, 75, nil, 77, nil, 75, nil,
                 74, nil, 74, 72, nil, 72, 74, nil, nil, 70, 72, nil, 75, nil, 74, nil],
                bass: [48, nil, 48, nil, 55, nil, 48, nil, 44, nil, 44, nil, 51, nil, 44, nil,
                       46, nil, 46, nil, 53, nil, 46, nil, 43, nil, 43, nil, 50, nil, 46, nil]
            )

        case .gameHaloChant:
            return Self.makeSteps(
                [64, nil, 66, nil, 67, nil, 66, nil, 69, nil, 67, nil, 66, nil, 64, nil,
                 71, nil, 73, nil, 74, nil, 73, nil, 71, nil, 69, nil, 66, nil, 64, nil],
                bass: [40, nil, nil, nil, 47, nil, nil, nil, 45, nil, nil, nil, 47, nil, 40, nil,
                       47, nil, nil, nil, 50, nil, nil, nil, 45, nil, nil, nil, 47, nil, 40, nil]
            )

        case .gameMegalovania:
            return Self.makeSteps(
                [62, 62, 74, nil, 69, nil, nil, 68, nil, 67, nil, 65, nil, 62, 65, 67,
                 60, 60, 74, nil, 69, nil, nil, 68, nil, 67, nil, 65, nil, 62, 65, 67],
                bass: [38, nil, 50, nil, 38, nil, 45, nil, 38, nil, 45, nil, 38, nil, 41, 43,
                       36, nil, 48, nil, 36, nil, 43, nil, 34, nil, 46, nil, 33, nil, 45, nil]
            )

        case .gameKirbyGreens:
            return Self.makeSteps(
                [67, 71, 74, 79, 76, 74, 71, 67, 69, 72, 76, 74, 72, 71, 69, nil,
                 67, 71, 74, 79, 81, 79, 76, 74, 71, 74, 72, 69, 67, nil, 67, nil],
                bass: [43, nil, 50, nil, 43, nil, 50, nil, 48, nil, 55, nil, 50, nil, 57, nil,
                       43, nil, 50, nil, 48, nil, 55, nil, 50, nil, 45, nil, 43, nil, 43, nil]
            )

        // MARK: 16 Classic PC, Apogee / DOS & Commodore 64 Melodies
        case .pcDoomE1M1:
            // DOOM (1993) — E1M1 At Doom's Gate (Bobby Prince)
            return Self.makeSteps(
                [52, 52, 64, 52, 52, 62, 52, 52, 60, 52, 52, 58, 52, 52, 59, 60,
                 52, 52, 64, 52, 52, 62, 52, 52, 60, 52, 52, 58, nil, nil, nil, nil],
                bass: [40, 40, 52, 40, 40, 50, 40, 40, 48, 40, 40, 46, 40, 40, 47, 48,
                       40, 40, 52, 40, 40, 50, 40, 40, 48, 40, 40, 46, nil, nil, nil, nil]
            )

        case .pcKeen4Shadowlands:
            // Commander Keen 4 (1991, id / Apogee) — Eat Your Veggies / Shadowlands blues shuffle (Bobby Prince)
            return Self.makeSteps(
                [64, nil, 67, 69, 70, 69, 67, nil, 64, nil, 62, 64, 67, nil, 64, nil,
                 71, nil, 70, 69, 67, nil, 69, 71, 76, nil, 74, 71, 69, 67, 64, nil],
                bass: [40, nil, 43, nil, 45, nil, 47, nil, 50, nil, 47, nil, 45, nil, 43, nil,
                       45, nil, 48, nil, 50, nil, 52, nil, 47, nil, 45, nil, 43, nil, 40, nil]
            )

        case .pcDukeNukemGrabbag:
            // Duke Nukem 3D (1996, 3D Realms / Apogee) — Grabbag (Lee Jackson)
            return Self.makeSteps(
                [62, nil, 65, 67, 62, nil, 65, 68, 67, nil, 62, 65, 67, 65, 62, nil,
                 74, nil, 72, 70, 69, nil, 67, 65, 67, nil, 65, 62, 60, 62, 62, nil],
                bass: [38, 38, 41, 43, 38, 38, 41, 44, 43, 43, 38, 41, 43, 41, 38, nil,
                       38, 38, 48, 46, 45, 45, 43, 41, 43, 43, 41, 38, 36, 38, 38, nil]
            )

        case .pcWolfenstein3D:
            // Wolfenstein 3D (1992, id / Apogee) — Get Them Before They Get You (Bobby Prince)
            return Self.makeSteps(
                [62, nil, 65, 69, 65, nil, 62, nil, 67, nil, 70, 69, 67, nil, 65, nil,
                 69, nil, 70, 74, 72, nil, 70, 69, 67, 65, 64, 61, 62, nil, 62, nil],
                bass: [38, 50, 38, 50, 38, 50, 38, 50, 43, 55, 43, 55, 45, 57, 41, 53,
                       38, 50, 46, 58, 48, 60, 46, 58, 43, 55, 45, 57, 38, nil, 38, nil]
            )

        case .pcRiseOfTheTriad:
            // Rise of the Triad (1994, Apogee) — Going Down the Fast Way (Lee Jackson)
            return Self.makeSteps(
                [69, 69, 72, 74, 76, nil, 74, 72, 69, nil, 67, 69, 72, nil, 71, nil,
                 69, 69, 72, 74, 76, 79, 76, 74, 72, 71, 69, 67, 69, nil, 69, nil],
                bass: [45, 45, 45, 45, 48, 48, 50, 50, 45, 45, 43, 43, 48, 48, 47, 47,
                       45, 45, 45, 45, 41, 41, 43, 43, 48, 47, 45, 43, 45, nil, 45, nil]
            )

        case .pcRaptorApogee:
            // Raptor: Call of the Shadows (1994, Apogee) — Hangar OPL2 metal theme (Matt Murphy)
            return Self.makeSteps(
                [64, 64, 67, 69, 71, nil, 69, 67, 66, nil, 64, 62, 64, nil, 59, nil,
                 64, 64, 67, 71, 74, nil, 71, 69, 67, 66, 64, 62, 64, nil, 64, nil],
                bass: [40, 40, 40, 40, 43, 43, 45, 45, 47, 47, 40, 38, 40, 40, 35, 35,
                       40, 40, 40, 40, 48, 48, 50, 50, 43, 42, 40, 38, 40, nil, 40, nil]
            )

        case .pcCosmoApogee:
            // Cosmo's Cosmic Adventure (1992, Apogee) — Bouncy AdLib platformer theme (Bobby Prince)
            return Self.makeSteps(
                [67, 71, 74, nil, 76, 74, 71, 67, 69, 72, 76, nil, 74, 72, 69, nil,
                 67, 71, 74, 79, 76, 74, 71, 69, 67, 69, 71, 74, 67, nil, 67, nil],
                bass: [43, nil, 50, nil, 43, nil, 50, nil, 48, nil, 55, nil, 50, nil, 57, nil,
                       43, nil, 50, nil, 48, nil, 55, nil, 50, nil, 45, nil, 43, nil, 43, nil]
            )

        case .pcCrystalCavesApogee:
            // Crystal Caves / Secret Agent (1991, Apogee) — Classic DOS retro platformer motif
            return Self.makeSteps(
                [60, 64, 67, 72, 71, 67, 64, nil, 62, 65, 69, 74, 72, 69, 65, nil,
                 64, 67, 72, 76, 74, 72, 69, 67, 65, 64, 62, 67, 60, nil, 60, nil],
                bass: [48, nil, 55, nil, 48, nil, 55, nil, 50, nil, 57, nil, 41, nil, 48, nil,
                       48, nil, 55, nil, 45, nil, 52, nil, 41, nil, 43, nil, 48, nil, 48, nil]
            )

        case .pcJazzJackrabbit:
            // Jazz Jackrabbit (1994, Epic MegaGames) — Diamondus DOS tracker lead (Robert Allen)
            return Self.makeSteps(
                [69, 72, 76, nil, 74, 72, 69, 67, 69, 72, 76, 79, 76, nil, 74, nil,
                 72, 74, 76, 79, 81, 79, 76, 74, 72, 69, 67, 64, 69, nil, 69, nil],
                bass: [45, 57, 45, 57, 43, 55, 43, 55, 41, 53, 41, 53, 43, 55, 43, 55,
                       45, 57, 45, 57, 48, 60, 50, 62, 43, 55, 40, 52, 45, nil, 45, nil]
            )

        case .pcMonkeyIsland:
            // The Secret of Monkey Island (1990, LucasArts) — Main Theme (Michael Land)
            return Self.makeSteps(
                [72, nil, 70, 68, 67, nil, 65, 63, 62, nil, 63, 67, 72, nil, nil, nil,
                 75, nil, 74, 72, 70, nil, 68, 67, 65, nil, 63, 62, 60, nil, nil, nil],
                bass: [48, nil, nil, 55, 48, nil, 55, nil, 43, nil, nil, 50, 48, nil, 55, nil,
                       44, nil, nil, 51, 46, nil, 53, nil, 41, nil, 43, nil, 48, nil, 48, nil]
            )

        case .pcLastNinja2C64:
            // Commodore 64 Last Ninja 2 (1988) — Central Park 64-step SID anthem (Matt Gray)
            return Self.makeSteps(
                [71, nil, 76, nil, 78, nil, 79, 78, 76, nil, 74, nil, 71, nil, nil, nil,
                 71, nil, 76, nil, 78, nil, 79, 81, 79, nil, 78, nil, 76, nil, nil, nil,
                 79, nil, 78, 76, 74, nil, 71, 74, 76, nil, 74, 71, 69, nil, 67, nil,
                 71, nil, 74, 76, 78, nil, 74, 71, 69, nil, 66, nil, 64, nil, nil, nil],
                bass: [40, 40, 43, 45, 47, 45, 43, 42, 40, 40, 43, 45, 47, 45, 43, 42,
                       48, 48, 50, 52, 55, 52, 50, 48, 47, 47, 50, 52, 47, 45, 43, 42,
                       43, 43, 47, 50, 45, 45, 48, 52, 40, 40, 43, 47, 45, 45, 43, 42,
                       48, 48, 50, 52, 47, 47, 45, 42, 40, 40, 47, 42, 40, nil, 40, nil]
            )

        case .pcCommandoC64:
            // Commodore 64 Commando (1985) — High Score / Main SID march (Rob Hubbard)
            return Self.makeSteps(
                [62, 62, 65, 69, 67, 65, 64, 65, 67, 69, 70, 69, 67, 65, 64, 62,
                 69, 69, 70, 74, 72, 70, 69, 67, 65, 67, 69, 65, 64, 61, 62, nil],
                bass: [38, 50, 38, 50, 38, 50, 38, 50, 43, 55, 43, 55, 45, 57, 45, 57,
                       46, 58, 46, 58, 48, 60, 48, 60, 41, 53, 45, 57, 38, nil, 38, nil]
            )

        case .pcMontyOnTheRunC64:
            // Commodore 64 Monty on the Run (1985) — Main SID lead (Rob Hubbard)
            return Self.makeSteps(
                [72, 75, 79, 77, 75, 74, 72, 70, 68, 67, 65, 63, 62, 67, 72, nil,
                 72, 75, 79, 82, 80, 79, 77, 75, 74, 72, 70, 67, 72, nil, 72, nil],
                bass: [36, 48, 36, 48, 36, 48, 34, 46, 32, 44, 34, 46, 31, 43, 36, 48,
                       36, 48, 36, 48, 41, 53, 41, 53, 43, 55, 43, 55, 36, nil, 36, nil]
            )

        case .pcGianaSistersC64:
            // Commodore 64 The Great Giana Sisters (1987) — Title SID theme (Chris Hülsbeck)
            return Self.makeSteps(
                [67, nil, 72, 76, 74, nil, 72, 71, 69, nil, 67, 65, 69, 72, 71, nil,
                 67, nil, 72, 76, 79, nil, 76, 74, 72, nil, 71, 69, 72, nil, 72, nil],
                bass: [48, 55, 48, 55, 43, 50, 43, 50, 45, 52, 41, 48, 43, 50, 43, 50,
                       48, 55, 48, 55, 41, 48, 41, 48, 43, 50, 43, 50, 48, nil, 48, nil]
            )

        case .pcTurrican2C64:
            // Commodore 64 / Amiga Turrican II (1991) — Main Theme (Chris Hülsbeck)
            return Self.makeSteps(
                [69, nil, 72, 74, 76, nil, 79, 76, 74, nil, 72, 71, 69, nil, 64, nil,
                 69, nil, 72, 76, 79, nil, 81, 79, 76, nil, 74, 71, 69, nil, 69, nil],
                bass: [45, 57, 45, 57, 45, 57, 45, 57, 43, 55, 43, 55, 41, 53, 40, 52,
                       45, 57, 45, 57, 48, 60, 48, 60, 43, 55, 40, 52, 45, nil, 45, nil]
            )

        case .pcIntlKarateC64:
            // Commodore 64 International Karate (1985) — Pentatonic SID groove (Rob Hubbard)
            return Self.makeSteps(
                [69, nil, 72, 74, 76, nil, 79, 76, 74, nil, 72, 69, 67, nil, 69, nil,
                 76, nil, 79, 76, 74, nil, 72, 74, 76, 74, 72, 69, 67, 64, 69, nil],
                bass: [45, nil, 45, 52, 45, nil, 55, 52, 43, nil, 43, 50, 45, nil, 52, nil,
                       45, nil, 45, 52, 43, nil, 43, 50, 41, nil, 43, nil, 45, nil, 45, nil]
            )

        // MARK: 9 Classic TV Show Melodies
        case .tvTwinPeaks:
            return Self.makeSteps(
                [65, nil, 69, nil, 72, nil, 74, nil, 76, nil, 77, nil, 76, nil, 72, nil,
                 69, nil, 72, nil, 74, nil, 72, nil, 69, nil, 67, nil, 65, nil, nil, nil],
                bass: [41, nil, 48, nil, 53, nil, 48, nil, 38, nil, 45, nil, 50, nil, 45, nil,
                       46, nil, 53, nil, 48, nil, 55, nil, 41, nil, 48, nil, 53, nil, 48, nil]
            )

        case .tvStrangerThings:
            return Self.makeSteps(
                [60, 64, 67, 71, 72, 71, 67, 64, 60, 64, 67, 71, 72, 71, 67, 64,
                 60, 64, 67, 71, 72, 71, 67, 64, 60, 64, 67, 71, 72, 71, 67, 64],
                bass: [36, nil, nil, nil, nil, nil, nil, nil, 36, nil, nil, nil, nil, nil, nil, nil,
                       35, nil, nil, nil, nil, nil, nil, nil, 33, nil, nil, nil, 31, nil, nil, nil]
            )

        case .tvXFiles:
            return Self.makeSteps(
                [69, nil, 76, nil, 74, nil, 76, nil, 79, nil, 76, nil, nil, nil, nil, nil,
                 69, nil, 76, nil, 74, nil, 76, nil, 81, nil, 76, nil, nil, nil, nil, nil],
                bass: [45, 52, 57, 52, 45, 52, 57, 52, 45, 52, 57, 52, 45, 52, 57, 52,
                       41, 48, 53, 48, 43, 50, 55, 50, 45, 52, 57, 52, 45, 52, 57, 52]
            )

        case .tvDoctorWho:
            return Self.makeSteps(
                [nil, nil, 71, nil, 76, nil, 79, nil, 78, nil, 74, nil, 71, nil, nil, nil,
                 nil, nil, 71, nil, 74, nil, 76, nil, 71, nil, 67, nil, 64, nil, nil, nil],
                bass: [40, 40, 40, nil, 40, 40, 40, nil, 43, 43, 43, nil, 47, 47, 47, nil,
                       40, 40, 40, nil, 43, 43, 43, nil, 45, 45, 45, nil, 40, 40, 40, nil]
            )

        case .tvSimpsons:
            return Self.makeSteps(
                [60, nil, nil, 64, nil, 66, nil, 69, 67, nil, nil, 64, nil, 60, nil, 57,
                 54, 54, 54, 55, nil, nil, 54, 54, 54, 55, 58, 60, nil, nil, nil, nil],
                bass: [48, nil, nil, 48, nil, 48, nil, 48, 48, nil, nil, 48, nil, 48, nil, 45,
                       42, 42, 42, 43, nil, nil, 42, 42, 42, 43, 46, 48, nil, nil, nil, nil]
            )

        case .tvSuccession:
            return Self.makeSteps(
                [72, 71, 67, 68, 67, 63, 62, 60, 72, 71, 67, 68, 74, 72, 71, 67,
                 75, 74, 72, 71, 72, 68, 67, 63, 62, 63, 65, 67, 68, 67, 62, 60],
                bass: [36, nil, nil, nil, 48, nil, nil, nil, 36, nil, nil, nil, 43, nil, nil, nil,
                       44, nil, nil, nil, 41, nil, nil, nil, 43, nil, nil, nil, 31, nil, 36, nil]
            )

        case .tvPinkPanther:
            return Self.makeSteps(
                [63, 64, nil, nil, 66, 67, nil, nil, 63, 64, nil, 66, 67, nil, 72, 71,
                 nil, 64, 67, nil, 71, nil, 70, nil, 69, 67, 64, 62, 64, nil, nil, nil],
                bass: [40, nil, nil, nil, 40, nil, nil, nil, 40, nil, nil, nil, 40, nil, 47, nil,
                       40, nil, 43, nil, 47, nil, 46, nil, 45, nil, 43, nil, 40, nil, nil, nil]
            )

        case .tvMissionImpossible:
            return Self.makeSteps(
                [70, nil, nil, 72, nil, nil, 74, nil, 70, nil, nil, 67, nil, nil, 65, nil,
                 70, nil, nil, 72, nil, nil, 74, nil, 75, nil, nil, 74, nil, 72, 70, nil],
                bass: [43, nil, nil, 43, nil, nil, 46, nil, 48, nil, 43, nil, nil, 43, nil, nil,
                       41, nil, 42, nil, 43, nil, nil, 43, nil, nil, 46, nil, 48, nil, 43, nil]
            )

        case .tvKnightRider:
            return Self.makeSteps(
                [66, 67, 66, 73, 66, 67, 66, 73, 66, 67, 66, 71, 69, 67, 66, nil,
                 66, 67, 66, 74, 73, 71, 69, 67, 66, 67, 66, 64, 66, nil, 66, nil],
                bass: [42, 42, 42, 42, 42, 42, 42, 42, 43, 43, 43, 43, 40, 40, 42, 42,
                       42, 42, 42, 42, 47, 47, 45, 45, 43, 43, 40, 40, 42, nil, 42, nil]
            )
        }
    }

    private static func makeSteps(
        _ melody: [Int?],
        bass: [Int?],
        morphSteps: Set<Int> = [],
        cutSteps: Set<Int> = []
    ) -> [KerfMelodyStep] {
        let count = max(melody.count, bass.count)
        return (0..<count).map { i in
            let m = i < melody.count ? melody[i] : nil
            let b = i < bass.count ? bass[i] : nil
            let vel: Float = (i % 4 == 0) ? 0.94 : ((i % 2 == 0) ? 0.86 : 0.78)
            return KerfMelodyStep(
                m,
                bass: b,
                vel: vel,
                morph: morphSteps.contains(i),
                cut: cutSteps.contains(i)
            )
        }
    }
}

// MARK: - 16 Open-Source Mutable Instruments Plaits Macro Engines ("Hair" Mode)

nonisolated enum KerfPlaitsEngine: Int, CaseIterable, Identifiable, Sendable {
    // Green Bank (Pitched / Harmonic)
    case virtualAnalog = 0
    case waveshaping = 1
    case twoOpFM = 2
    case grainFormant = 3
    case harmonicAdditive = 4
    case wavetable = 5
    case chord = 6
    case speech = 7
    // Red Bank (Physical Modeling, Swarm, Noise & Percussion)
    case swarm = 8
    case filteredNoise = 9
    case particle = 10
    case string = 11
    case modal = 12
    case bassDrum = 13
    case snareDrum = 14
    case hiHat = 15

    var id: Int { rawValue }

    var isRedBank: Bool { rawValue >= 8 }
    var bankLabel: String { isRedBank ? "RED" : "GRN" }

    var displayName: String {
        switch self {
        case .virtualAnalog:    return "01 · Virtual Analog"
        case .waveshaping:      return "02 · Waveshaper"
        case .twoOpFM:          return "03 · 2-Op FM"
        case .grainFormant:     return "04 · Grain Formant"
        case .harmonicAdditive: return "05 · Additive"
        case .wavetable:        return "06 · Wavetable"
        case .chord:            return "07 · Chord"
        case .speech:           return "08 · Speech Formant"
        case .swarm:            return "09 · Swarm Saw"
        case .filteredNoise:    return "10 · Filtered Noise"
        case .particle:         return "11 · Particle Dust"
        case .string:           return "12 · String"
        case .modal:            return "13 · Modal Bell"
        case .bassDrum:         return "14 · Analog Kick"
        case .snareDrum:        return "15 · Analog Snare"
        case .hiHat:            return "16 · Metallic Hat"
        }
    }

    var lcdCode: String {
        switch self {
        case .virtualAnalog:    return "UA"
        case .waveshaping:      return "SHP"
        case .twoOpFM:          return "Fn"
        case .grainFormant:     return "Frn"
        case .harmonicAdditive: return "Add"
        case .wavetable:        return "Utb"
        case .chord:            return "CHd"
        case .speech:           return "SPCH"
        case .swarm:            return "SUrn"
        case .filteredNoise:    return "nOIZ"
        case .particle:         return "dUSt"
        case .string:           return "StrG"
        case .modal:            return "nOdL"
        case .bassDrum:         return "bd"
        case .snareDrum:        return "Snr"
        case .hiHat:            return "HH"
        }
    }

    /// The 4 dynamic Braun rotary knob labels corresponding to (Harmonics, Timbre, Morph, Decay).
    var knobLabels: (String, String, String, String) {
        switch self {
        case .virtualAnalog:    return ("DETUNE", "PW", "SYNC", "DECAY")
        case .waveshaping:      return ("SHAPE", "FOLD", "ASYM", "DECAY")
        case .twoOpFM:          return ("RATIO", "INDEX", "FDBK", "DECAY")
        case .grainFormant:     return ("F-RAT", "FORMNT", "WIDTH", "DECAY")
        case .harmonicAdditive: return ("BUMP", "PEAK", "SHAPE", "DECAY")
        case .wavetable:        return ("BANK", "ROW", "COL", "DECAY")
        case .chord:            return ("CHORD", "INVERT", "SHAPE", "DECAY")
        case .speech:           return ("VOICE", "VOWEL", "FORMNT", "DECAY")
        case .swarm:            return ("SPREAD", "DENSE", "GAIN", "DECAY")
        case .filteredNoise:    return ("TYPE", "CLOCK", "RESO", "DECAY")
        case .particle:         return ("FREQ-R", "DENSE", "FILTER", "DECAY")
        case .string:           return ("INHARM", "BRIGHT", "DAMP", "DECAY")
        case .modal:            return ("INHARM", "BRIGHT", "DAMP", "DECAY")
        case .bassDrum:         return ("PUNCH", "TONE", "DRIVE", "DECAY")
        case .snareDrum:        return ("SNAP", "TONE", "NOISE", "DECAY")
        case .hiHat:            return ("METAL", "TONE", "HPF", "DECAY")
        }
    }

    func next() -> KerfPlaitsEngine {
        let all = Self.allCases
        return all[(rawValue + 1) % all.count]
    }

    func stepped(by delta: Int) -> KerfPlaitsEngine {
        let all = Self.allCases
        let idx = ((rawValue + delta) % all.count + all.count) % all.count
        return all[idx]
    }

    /// Generates a deterministic 128-sample waveform contour for the Braun LCD in Hair mode.
    func previewWaveform(harmonics h: Float, timbre t: Float, morph m: Float, count: Int = 128) -> [Float] {
        let hd = Double(min(max(h, 0), 1))
        let td = Double(min(max(t, 0), 1))
        let md = Double(min(max(m, 0), 1))
        let twoPi = 2.0 * Double.pi
        var out = [Float](repeating: 0, count: count)
        for i in 0..<count {
            let p = Double(i) / Double(max(1, count - 1))
            let val: Double
            switch self {
            case .virtualAnalog:
                let pw = 0.1 + td * 0.8
                let sq = p < pw ? 0.65 : -0.65
                let saw = (2.0 * ((p * (1.0 + hd * 0.5)).truncatingRemainder(dividingBy: 1.0)) - 1.0) * 0.7
                val = sq * (1.0 - md * 0.6) + saw * (0.4 + md * 0.6)
            case .waveshaping:
                let tri = 1.0 - 4.0 * abs(p - 0.5)
                val = sin((tri + (md - 0.5) * 0.55) * (1.0 + td * 4.5) * Double.pi * 0.5)
            case .twoOpFM:
                let ratios = [0.5, 1.0, 1.5, 2.0, 3.0, 4.0, 5.0, 7.0]
                let r = ratios[min(ratios.count - 1, Int(hd * Double(ratios.count)))]
                let mod = sin(p * twoPi * r + md * sin(p * twoPi * r)) * (td * 4.5)
                val = sin(p * twoPi + mod)
            case .grainFormant:
                let win = 0.5 * (1.0 - cos(p * twoPi))
                let env = pow(win, 0.5 + md * 2.5)
                val = sin(p * twoPi * (2.0 + td * 8.0)) * env * 0.95
            case .harmonicAdditive:
                var sum = 0.0
                let center = 1.0 + hd * 6.0
                for k in 1...8 {
                    let dist = abs(Double(k) - center)
                    let amp = exp(-dist * (0.25 + td * 1.1)) * (k % 2 == 0 ? (0.3 + md * 0.7) : 1.0)
                    sum += sin(p * twoPi * Double(k)) * amp
                }
                val = tanh(sum * 0.45)
            case .wavetable:
                let bank = sin(p * twoPi) * (1.0 - hd) + sin(p * twoPi * 3.0) * hd
                val = tanh((bank + sin(p * twoPi * (2.0 + td * 5.0)) * (0.25 + md * 0.65)) * 0.85)
            case .chord:
                val = (sin(p * twoPi) + sin(p * twoPi * (1.25 + hd * 0.25)) + sin(p * twoPi * 1.5) + sin(p * twoPi * (1.75 + td * 0.5))) * 0.24
            case .speech:
                let f1 = 2.0 + td * 3.0
                let f2 = 5.0 + hd * 6.0
                val = (sin(p * twoPi * f1) * 0.55 + sin(p * twoPi * f2) * 0.35) * (0.55 + 0.45 * sin(p * twoPi + md * 1.8))
            case .swarm:
                var s = 0.0
                for k in 0..<5 {
                    let det = 1.0 + (Double(k) - 2.0) * (0.04 + hd * 0.14)
                    let ph = (p * det).truncatingRemainder(dividingBy: 1.0)
                    s += (2.0 * ph - 1.0) * (0.4 + td * 0.6)
                }
                val = tanh(s * (0.24 + md * 0.3))
            case .filteredNoise:
                let qStep = max(4.0, 6.0 + td * 44.0)
                let q = floor(p * qStep) / qStep
                let hash = sin(q * 127.1 + hd * 19.3) * 43758.5453
                let n = (hash - floor(hash)) * 2.0 - 1.0
                val = n * (0.45 + md * 0.5) * sin(p * Double.pi)
            case .particle:
                let dense = 4.0 + td * 14.0
                let grain = sin(p * twoPi * dense)
                let env = pow(max(0.0, sin(p * Double.pi * (2.0 + hd * 5.0))), 3.0)
                val = grain * env * (0.65 + md * 0.35)
            case .string:
                let damp = exp(-p * (1.2 + md * 2.8))
                val = (sin(p * twoPi * 2.0) + sin(p * twoPi * (4.0 + hd * 0.7)) * (0.3 + td * 0.55) + sin(p * twoPi * (6.0 + hd * 1.6)) * td * 0.35) * damp * 0.62
            case .modal:
                let damp = exp(-p * (1.0 + md * 2.5))
                val = (sin(p * twoPi * 1.0) + sin(p * twoPi * (2.756 + hd * 0.6)) * (0.4 + td * 0.5) + sin(p * twoPi * 5.404) * td * 0.35) * damp * 0.62
            case .bassDrum:
                let sweep = exp(-p * (2.5 + hd * 5.0))
                let env = exp(-p * (1.2 + (1.0 - md) * 1.5))
                val = tanh(sin(p * twoPi * (1.2 + sweep * (2.5 + td * 3.0))) * (1.0 + md * 1.8)) * env
            case .snareDrum:
                let body = sin(p * twoPi * (2.0 + hd * 2.0)) * exp(-p * 3.5)
                let hVal = sin(Double(i) * 91.7 + td * 13.0) * 19381.1
                let noise = ((hVal - floor(hVal)) * 2.0 - 1.0) * exp(-p * 2.2) * (0.25 + md * 0.75)
                val = tanh((body * 0.75 + noise * 0.75))
            case .hiHat:
                let c = sin(p * twoPi * (7.0 + hd * 4.0)) * sin(p * twoPi * (11.3 + td * 6.0))
                val = c * exp(-p * (1.8 + (1.0 - md) * 2.5)) * 0.85
            }
            out[i] = Float(min(max(val, -1.0), 1.0))
        }
        return out
    }
}

// MARK: - 10 Classic 8-Bit Video Game Sound Generators (PWM, Triangle & HPF)

nonisolated enum KerfEightBitEngine: Int, CaseIterable, Identifiable, Sendable {
    case nesPulse = 0
    case sidPwm = 1
    case dualPwm = 2
    case nesTriangle = 3
    case gbWaveTri = 4
    case sidTriRing = 5
    case hpfPulse = 6
    case hpfTriangle = 7
    case atariPolyHpf = 8
    case chipArpPwm = 9

    var id: Int { rawValue }

    var bankLabel: String {
        switch self {
        case .nesPulse, .sidPwm, .dualPwm, .chipArpPwm: return "PWM"
        case .nesTriangle, .gbWaveTri, .sidTriRing:     return "TRI"
        case .hpfPulse, .hpfTriangle, .atariPolyHpf:    return "HPF"
        }
    }

    var displayName: String {
        switch self {
        case .nesPulse:     return "01 · NES Pulse"
        case .sidPwm:       return "02 · SID PWM"
        case .dualPwm:      return "03 · Dual PWM"
        case .nesTriangle:  return "04 · NES 4-Bit Tri"
        case .gbWaveTri:    return "05 · GB Wave Tri"
        case .sidTriRing:   return "06 · SID Tri Ring"
        case .hpfPulse:     return "07 · HPF Pulse"
        case .hpfTriangle:  return "08 · HPF Triangle"
        case .atariPolyHpf: return "09 · Atari Poly HPF"
        case .chipArpPwm:   return "10 · Chip Arp PWM"
        }
    }

    var lcdCode: String {
        switch self {
        case .nesPulse:     return "P25"
        case .sidPwm:       return "PUn"
        case .dualPwm:      return "dPU"
        case .nesTriangle:  return "trI"
        case .gbWaveTri:    return "GbU"
        case .sidTriRing:   return "rIn"
        case .hpfPulse:     return "HPF"
        case .hpfTriangle:  return "Htr"
        case .atariPolyHpf: return "AtA"
        case .chipArpPwm:   return "ArP"
        }
    }

    /// Dynamic Braun rotary knob labels for each 8-bit video game generator.
    var knobLabels: (String, String, String, String) {
        switch self {
        case .nesPulse:     return ("DUTY", "BIT", "HPF", "DECAY")
        case .sidPwm:       return ("WIDTH", "PWM", "HPF", "DECAY")
        case .dualPwm:      return ("WIDTH", "DETUNE", "HPF", "DECAY")
        case .nesTriangle:  return ("STEPS", "SUB", "HPF", "DECAY")
        case .gbWaveTri:    return ("MORPH", "CRUSH", "HPF", "DECAY")
        case .sidTriRing:   return ("RATIO", "RING", "HPF", "DECAY")
        case .hpfPulse:     return ("CUTOFF", "RESO", "DUTY", "DECAY")
        case .hpfTriangle:  return ("CUTOFF", "RESO", "FOLD", "DECAY")
        case .atariPolyHpf: return ("POLY", "HPF", "DUTY", "DECAY")
        case .chipArpPwm:   return ("CHORD", "WIDTH", "HPF", "DECAY")
        }
    }

    func next() -> KerfEightBitEngine {
        let all = Self.allCases
        return all[(rawValue + 1) % all.count]
    }

    func stepped(by delta: Int) -> KerfEightBitEngine {
        let all = Self.allCases
        let idx = ((rawValue + delta) % all.count + all.count) % all.count
        return all[idx]
    }

    /// Generates a deterministic 128-sample chiptune waveform contour for the Braun LCD in 8-bit mode.
    func previewWaveform(p1: Float, p2: Float, p3: Float, count: Int = 128) -> [Float] {
        let a = Double(min(max(p1, 0), 1))
        let b = Double(min(max(p2, 0), 1))
        let c = Double(min(max(p3, 0), 1))
        let twoPi = 2.0 * Double.pi
        var out = [Float](repeating: 0, count: count)
        var hpPrevIn = 0.0
        var hpPrevOut = 0.0

        for i in 0..<count {
            let p = Double(i) / Double(max(1, count - 1))
            let cyc = (p * 2.0).truncatingRemainder(dividingBy: 1.0)
            let raw: Double
            let hpfMix: Double
            switch self {
            case .nesPulse:
                let pw = 0.08 + a * 0.44
                let sq = cyc < pw ? 0.80 : -0.80
                let steps = max(2.0, 16.0 - b * 12.0)
                raw = floor(sq * steps + 0.5) / steps
                hpfMix = c * 0.65
            case .sidPwm:
                let pw = min(max(0.12 + a * 0.68 + sin(p * twoPi) * (0.06 + b * 0.30), 0.06), 0.94)
                raw = cyc < pw ? 0.80 : -0.80
                hpfMix = c * 0.65
            case .dualPwm:
                let pw = 0.12 + a * 0.68
                let c2 = (p * (2.05 + b * 0.45)).truncatingRemainder(dividingBy: 1.0)
                raw = ((cyc < pw ? 0.5 : -0.5) + (c2 < (1.0 - pw) ? 0.5 : -0.5)) * 0.85
                hpfMix = c * 0.65
            case .nesTriangle:
                let tri = 1.0 - 4.0 * abs(cyc - 0.5)
                let levels = max(3.0, 16.0 - a * 12.0)
                let q = floor(tri * levels + 0.5) / levels
                let sub = 1.0 - 4.0 * abs(p - 0.5)
                raw = (q + sub * b * 0.45) / (1.0 + b * 0.45)
                hpfMix = c * 0.55
            case .gbWaveTri:
                let knee = 0.12 + a * 0.76
                let wave = cyc < knee ? (2.0 * (cyc / knee) - 1.0) : (1.0 - 2.0 * ((cyc - knee) / (1.0 - knee)))
                let lv = max(2.0, 14.0 - b * 11.0)
                raw = floor(wave * lv + 0.5) / lv
                hpfMix = c * 0.60
            case .sidTriRing:
                let triA = 1.0 - 4.0 * abs(cyc - 0.5)
                let mult = 1.0 + floor(a * 5.0) * 0.5
                let c2 = (p * 2.0 * mult).truncatingRemainder(dividingBy: 1.0)
                let triB = 1.0 - 4.0 * abs(c2 - 0.5)
                raw = triA * (1.0 - b * 0.7) + (triA * triB) * (0.3 + b * 0.85)
                hpfMix = c * 0.60
            case .hpfPulse:
                let pw = 0.08 + c * 0.44
                raw = (cyc < pw ? 0.82 : -0.82) + sin(cyc * twoPi * (2.0 + a * 6.0)) * (b * 0.32)
                hpfMix = 0.30 + a * 0.62
            case .hpfTriangle:
                let tri = 1.0 - 4.0 * abs(cyc - 0.5)
                raw = sin(tri * (1.0 + c * 3.5) * Double.pi * 0.5) + sin(cyc * twoPi * (3.0 + a * 5.0)) * (b * 0.28)
                hpfMix = 0.30 + a * 0.62
            case .atariPolyHpf:
                let pw = 0.15 + c * 0.40
                let sq = cyc < pw ? 0.65 : -0.65
                let polyBit = ((i * Int(3 + a * 11)) ^ (i >> 1)) & 1
                let poly = polyBit == 0 ? 0.72 : -0.72
                raw = sq * (1.0 - a * 0.65) + poly * (0.25 + a * 0.65)
                hpfMix = 0.25 + b * 0.68
            case .chipArpPwm:
                let pw = 0.10 + b * 0.42
                let step = Int(p * 6.0) % 3
                let mult = step == 0 ? 2.0 : (step == 1 ? (2.4 + a * 0.4) : 3.0)
                let ac = (p * mult).truncatingRemainder(dividingBy: 1.0)
                raw = ac < pw ? 0.82 : -0.82
                hpfMix = c * 0.60
            }

            let alpha = 0.92 - hpfMix * 0.55
            let hp = alpha * (hpPrevOut + raw - hpPrevIn)
            hpPrevIn = raw
            hpPrevOut = hp
            let blended = raw * (1.0 - hpfMix * 0.78) + hp * (hpfMix * 0.95)
            out[i] = Float(min(max(blended, -1.0), 1.0))
        }
        return out
    }
}

// MARK: - 11 Reorderable FX Units (4 Knobs Each)

nonisolated enum KerfFXType: Int, CaseIterable, Identifiable, Codable, Sendable {
    case distortion = 0
    case reverb = 1
    case reverseBloom = 2
    case delay = 3
    case phaser = 4
    case flanger = 5
    case bitcrush = 6
    case chorus = 7
    case tape = 8
    case freeze = 9
    case harmonicTremolo = 10

    var id: Int { rawValue }

    var displayName: String {
        switch self {
        case .distortion:      return "Distortion"
        case .reverb:          return "Reverb"
        case .reverseBloom:    return "Reverse Bloom"
        case .delay:           return "Delay"
        case .phaser:          return "Phaser"
        case .flanger:         return "Flanger"
        case .bitcrush:        return "Bitcrush"
        case .chorus:          return "Chorus"
        case .tape:            return "Tape"
        case .freeze:          return "Granular Freeze"
        case .harmonicTremolo: return "Harmonic Tremolo"
        }
    }

    var shortCode: String {
        switch self {
        case .distortion:      return "DIST"
        case .reverb:          return "REVB"
        case .reverseBloom:    return "BLOM"
        case .delay:           return "DLAY"
        case .phaser:          return "PHSR"
        case .flanger:         return "FLNG"
        case .bitcrush:        return "CRSH"
        case .chorus:          return "CHOR"
        case .tape:            return "TAPE"
        case .freeze:          return "FREZ"
        case .harmonicTremolo: return "TREM"
        }
    }

    var knobLabels: (String, String, String, String) {
        switch self {
        case .distortion:      return ("DRIVE", "TONE", "ASYM", "MIX")
        case .reverb:          return ("DECAY", "DAMP", "PRE", "MIX")
        case .reverseBloom:    return ("SWELL", "SIZE", "DAMP", "MIX")
        case .delay:           return ("TIME", "FDBK", "TONE", "MIX")
        case .phaser:          return ("RATE", "DEPTH", "FDBK", "MIX")
        case .flanger:         return ("RATE", "DEPTH", "FDBK", "MIX")
        case .bitcrush:        return ("BITS", "RATE", "JITTER", "MIX")
        case .chorus:          return ("RATE", "DEPTH", "WIDTH", "MIX")
        case .tape:            return ("WOW", "DRIVE", "AGE", "MIX")
        case .freeze:          return ("FREEZE", "SIZE", "SHIMR", "MIX")
        case .harmonicTremolo: return ("RATE", "DEPTH", "XOVER", "MIX")
        }
    }

    var defaultEnabled: Bool {
        switch self {
        case .reverb: return true
        default:      return false
        }
    }

    var defaultParams: (Float, Float, Float, Float) {
        switch self {
        case .distortion:      return (0.45, 0.62, 0.35, 0.55)
        case .reverb:          return (0.52, 0.42, 0.25, 0.34)
        case .reverseBloom:    return (0.62, 0.58, 0.38, 0.64)
        case .delay:           return (0.44, 0.45, 0.52, 0.38)
        case .phaser:          return (0.34, 0.68, 0.46, 0.72)
        case .flanger:         return (0.28, 0.60, 0.42, 0.68)
        case .bitcrush:        return (0.42, 0.36, 0.22, 0.55)
        case .chorus:          return (0.36, 0.58, 0.65, 0.48)
        case .tape:            return (0.42, 0.48, 0.34, 0.72)
        case .freeze:          return (0.58, 0.52, 0.30, 0.65)
        case .harmonicTremolo: return (0.38, 0.68, 0.46, 0.78)
        }
    }
}

nonisolated struct KerfFXSlotState: Identifiable, Equatable, Sendable {
    var type: KerfFXType
    var isEnabled: Bool
    var p1: Float
    var p2: Float
    var p3: Float
    var p4: Float

    var id: KerfFXType { type }

    static func defaults() -> [KerfFXSlotState] {
        KerfFXType.allCases.map { fx in
            let p = fx.defaultParams
            return KerfFXSlotState(type: fx, isEnabled: fx.defaultEnabled, p1: p.0, p2: p.1, p3: p.2, p4: p.3)
        }
    }

    func knobValue(_ index: Int) -> Float {
        switch index {
        case 0: return p1
        case 1: return p2
        case 2: return p3
        default: return p4
        }
    }

    mutating func setKnobValue(_ index: Int, _ value: Float) {
        let clamped = min(max(value, 0), 1)
        switch index {
        case 0: p1 = clamped
        case 1: p2 = clamped
        case 2: p3 = clamped
        default: p4 = clamped
        }
    }
}

// MARK: - Complete Bluetooth MIDI CC Target Map (All Synth + 10 FX Parameters)

nonisolated enum KerfMidiTarget: String, CaseIterable, Identifiable, Sendable {
    // Core Synth (18 targets)
    case volume
    case strike
    case bore
    case drift
    case decay
    case bpm
    case waveFamily
    case scale
    case pattern
    case sequencerRun
    case blockSculptPos
    case blockSculptDepth
    case plaitsEngine
    case swing
    case turingMachine
    case eightBitEngine
    case arpMode
    case arpLatch

    // 10 FX x (Enable + 4 Knobs) = 50 targets
    case fxDistortionOn, fxDistortionP1, fxDistortionP2, fxDistortionP3, fxDistortionP4
    case fxReverbOn, fxReverbP1, fxReverbP2, fxReverbP3, fxReverbP4
    case fxReverseBloomOn, fxReverseBloomP1, fxReverseBloomP2, fxReverseBloomP3, fxReverseBloomP4
    case fxDelayOn, fxDelayP1, fxDelayP2, fxDelayP3, fxDelayP4
    case fxPhaserOn, fxPhaserP1, fxPhaserP2, fxPhaserP3, fxPhaserP4
    case fxFlangerOn, fxFlangerP1, fxFlangerP2, fxFlangerP3, fxFlangerP4
    case fxBitcrushOn, fxBitcrushP1, fxBitcrushP2, fxBitcrushP3, fxBitcrushP4
    case fxChorusOn, fxChorusP1, fxChorusP2, fxChorusP3, fxChorusP4
    case fxTapeOn, fxTapeP1, fxTapeP2, fxTapeP3, fxTapeP4
    case fxFreezeOn, fxFreezeP1, fxFreezeP2, fxFreezeP3, fxFreezeP4
    case fxHarmonicTremOn, fxHarmonicTremP1, fxHarmonicTremP2, fxHarmonicTremP3, fxHarmonicTremP4

    var id: String { rawValue }

    var defaultCC: Int {
        switch self {
        case .volume:           return 7
        case .strike:           return 74
        case .bore:             return 71
        case .drift:            return 1
        case .decay:            return 72
        case .bpm:              return 20
        case .waveFamily:       return 21
        case .scale:            return 22
        case .pattern:          return 23
        case .sequencerRun:     return 24
        case .blockSculptPos:   return 25
        case .blockSculptDepth: return 26
        case .plaitsEngine:     return 27
        case .swing:            return 28
        case .turingMachine:    return 29
        case .eightBitEngine:   return 62
        case .arpMode:          return 63
        case .arpLatch:         return 64
        case .fxDistortionOn:   return 30
        case .fxDistortionP1:   return 31
        case .fxDistortionP2:   return 32
        case .fxDistortionP3:   return 33
        case .fxDistortionP4:   return 75
        case .fxReverbOn:       return 34
        case .fxReverbP1:       return 35
        case .fxReverbP2:       return 36
        case .fxReverbP3:       return 37
        case .fxReverbP4:       return 76
        case .fxReverseBloomOn: return 38
        case .fxReverseBloomP1: return 39
        case .fxReverseBloomP2: return 40
        case .fxReverseBloomP3: return 41
        case .fxReverseBloomP4: return 77
        case .fxDelayOn:        return 42
        case .fxDelayP1:        return 43
        case .fxDelayP2:        return 44
        case .fxDelayP3:        return 45
        case .fxDelayP4:        return 78
        case .fxPhaserOn:       return 46
        case .fxPhaserP1:       return 47
        case .fxPhaserP2:       return 48
        case .fxPhaserP3:       return 49
        case .fxPhaserP4:       return 79
        case .fxFlangerOn:      return 50
        case .fxFlangerP1:      return 51
        case .fxFlangerP2:      return 52
        case .fxFlangerP3:      return 53
        case .fxFlangerP4:      return 80
        case .fxBitcrushOn:     return 54
        case .fxBitcrushP1:     return 55
        case .fxBitcrushP2:     return 56
        case .fxBitcrushP3:     return 57
        case .fxBitcrushP4:     return 81
        case .fxChorusOn:       return 58
        case .fxChorusP1:       return 59
        case .fxChorusP2:       return 60
        case .fxChorusP3:       return 61
        case .fxChorusP4:       return 82
        case .fxTapeOn:         return 83
        case .fxTapeP1:         return 84
        case .fxTapeP2:         return 85
        case .fxTapeP3:         return 86
        case .fxTapeP4:         return 87
        case .fxFreezeOn:       return 88
        case .fxFreezeP1:       return 89
        case .fxFreezeP2:       return 90
        case .fxFreezeP3:       return 91
        case .fxFreezeP4:       return 92
        case .fxHarmonicTremOn: return 93
        case .fxHarmonicTremP1: return 94
        case .fxHarmonicTremP2: return 95
        case .fxHarmonicTremP3: return 96
        case .fxHarmonicTremP4: return 97
        }
    }

    var displayName: String {
        switch self {
        case .volume:           return "Master Volume"
        case .strike:           return "Strike"
        case .bore:             return "Bore"
        case .drift:            return "Drift (Mod)"
        case .decay:            return "Note Decay"
        case .bpm:              return "Tempo (BPM)"
        case .waveFamily:       return "Wave Family"
        case .scale:            return "Scale"
        case .pattern:          return "Sequencer Pattern"
        case .sequencerRun:     return "Sequencer Run"
        case .blockSculptPos:   return "Carve Position X"
        case .blockSculptDepth: return "Carve Depth Y"
        case .plaitsEngine:     return "Plaits Engine (Hair)"
        case .swing:            return "Sequencer Swing"
        case .turingMachine:    return "Turing Machine"
        case .eightBitEngine:   return "8-Bit Chip Engine"
        case .arpMode:          return "Arpeggiator Mode"
        case .arpLatch:         return "Arpeggiator Latch"
        case .fxDistortionOn:   return "Distortion On/Off"
        case .fxDistortionP1:   return "Distortion Drive"
        case .fxDistortionP2:   return "Distortion Tone"
        case .fxDistortionP3:   return "Distortion Asym"
        case .fxDistortionP4:   return "Distortion Mix"
        case .fxReverbOn:       return "Reverb On/Off"
        case .fxReverbP1:       return "Reverb Decay"
        case .fxReverbP2:       return "Reverb Damp"
        case .fxReverbP3:       return "Reverb Pre-Delay"
        case .fxReverbP4:       return "Reverb Mix"
        case .fxReverseBloomOn: return "Reverse Bloom On/Off"
        case .fxReverseBloomP1: return "Reverse Bloom Swell"
        case .fxReverseBloomP2: return "Reverse Bloom Size"
        case .fxReverseBloomP3: return "Reverse Bloom Damp"
        case .fxReverseBloomP4: return "Reverse Bloom Mix"
        case .fxDelayOn:        return "Delay On/Off"
        case .fxDelayP1:        return "Delay Time"
        case .fxDelayP2:        return "Delay Feedback"
        case .fxDelayP3:        return "Delay Tone"
        case .fxDelayP4:        return "Delay Mix"
        case .fxPhaserOn:       return "Phaser On/Off"
        case .fxPhaserP1:       return "Phaser Rate"
        case .fxPhaserP2:       return "Phaser Depth"
        case .fxPhaserP3:       return "Phaser Feedback"
        case .fxPhaserP4:       return "Phaser Mix"
        case .fxFlangerOn:      return "Flanger On/Off"
        case .fxFlangerP1:      return "Flanger Rate"
        case .fxFlangerP2:      return "Flanger Depth"
        case .fxFlangerP3:      return "Flanger Feedback"
        case .fxFlangerP4:      return "Flanger Mix"
        case .fxBitcrushOn:     return "Bitcrush On/Off"
        case .fxBitcrushP1:     return "Bitcrush Bits"
        case .fxBitcrushP2:     return "Bitcrush Rate"
        case .fxBitcrushP3:     return "Bitcrush Jitter"
        case .fxBitcrushP4:     return "Bitcrush Mix"
        case .fxChorusOn:       return "Chorus On/Off"
        case .fxChorusP1:       return "Chorus Rate"
        case .fxChorusP2:       return "Chorus Depth"
        case .fxChorusP3:       return "Chorus Width"
        case .fxChorusP4:       return "Chorus Mix"
        case .fxTapeOn:         return "Tape On/Off"
        case .fxTapeP1:         return "Tape Wow"
        case .fxTapeP2:         return "Tape Drive"
        case .fxTapeP3:         return "Tape Age"
        case .fxTapeP4:         return "Tape Mix"
        case .fxFreezeOn:       return "Freeze On/Off"
        case .fxFreezeP1:       return "Freeze Hold"
        case .fxFreezeP2:       return "Freeze Size"
        case .fxFreezeP3:       return "Freeze Shimmer"
        case .fxFreezeP4:       return "Freeze Mix"
        case .fxHarmonicTremOn: return "Harmonic Trem On/Off"
        case .fxHarmonicTremP1: return "Harmonic Trem Rate"
        case .fxHarmonicTremP2: return "Harmonic Trem Depth"
        case .fxHarmonicTremP3: return "Harmonic Trem Xover"
        case .fxHarmonicTremP4: return "Harmonic Trem Mix"
        }
    }

    var isFX: Bool { rawValue.hasPrefix("fx") }
}

// MARK: - Lock-Free Real-Time 10-FX Stereo Chain Processor (4 Knobs Each)

nonisolated private struct FXCombFilter {
    private let buf: UnsafeMutablePointer<Double>
    let length: Int
    private var idx: Int = 0
    private var filterStore: Double = 0

    init(length: Int) {
        self.length = max(16, length)
        self.buf = .allocate(capacity: self.length)
        self.buf.initialize(repeating: 0, count: self.length)
    }

    func deallocate() {
        buf.deinitialize(count: length)
        buf.deallocate()
    }

    mutating func clear() {
        buf.update(repeating: 0, count: length)
        idx = 0
        filterStore = 0
    }

    @inline(__always)
    mutating func process(_ x: Double, feedback: Double, damp: Double) -> Double {
        let out = buf[idx]
        filterStore = out * (1.0 - damp) + filterStore * damp
        buf[idx] = x + filterStore * feedback
        idx += 1
        if idx >= length { idx = 0 }
        return out
    }
}

nonisolated private struct FXAllpassDelay {
    private let buf: UnsafeMutablePointer<Double>
    let length: Int
    private var idx: Int = 0

    init(length: Int) {
        self.length = max(8, length)
        self.buf = .allocate(capacity: self.length)
        self.buf.initialize(repeating: 0, count: self.length)
    }

    func deallocate() {
        buf.deinitialize(count: length)
        buf.deallocate()
    }

    mutating func clear() {
        buf.update(repeating: 0, count: length)
        idx = 0
    }

    @inline(__always)
    mutating func process(_ x: Double, coeff: Double = 0.5) -> Double {
        let delayed = buf[idx]
        let v = x + delayed * coeff
        buf[idx] = v
        idx += 1
        if idx >= length { idx = 0 }
        return delayed - v * coeff
    }
}

nonisolated private struct FXDelayLine {
    private let buf: UnsafeMutablePointer<Double>
    let mask: Int
    let size: Int
    private var writeIdx: Int = 0

    init(minSamples: Int) {
        var n = 64
        while n < minSamples { n <<= 1 }
        self.size = n
        self.mask = n - 1
        self.buf = .allocate(capacity: n)
        self.buf.initialize(repeating: 0, count: n)
    }

    func deallocate() {
        buf.deinitialize(count: size)
        buf.deallocate()
    }

    mutating func clear() {
        buf.update(repeating: 0, count: size)
        writeIdx = 0
    }

    @inline(__always)
    mutating func write(_ x: Double) {
        buf[writeIdx] = x
        writeIdx = (writeIdx + 1) & mask
    }

    @inline(__always)
    func read(delaySamples: Double) -> Double {
        let clamped = min(max(delaySamples, 1.0), Double(size - 2))
        let pos = Double(writeIdx) - clamped
        let i0 = Int(floor(pos)) & mask
        let i1 = (i0 + 1) & mask
        let frac = pos - floor(pos)
        return buf[i0] * (1.0 - frac) + buf[i1] * frac
    }
}

/// Lock-free 10-slot reorderable stereo FX rack (4 knobs each) processed directly on the real-time audio thread.
nonisolated final class KerfFXChain: @unchecked Sendable {
    static let fxCount = KerfFXType.allCases.count
    static let paramsPerFX = 4

    let sampleRate: Double

    private let orderAtoms: UnsafeMutablePointer<Atomic<Int>>
    private let enabledAtoms: UnsafeMutablePointer<Atomic<Bool>>
    private let paramAtoms: UnsafeMutablePointer<Atomic<UInt32>>
    private var smoothParams: [Double]

    private var distToneL: Double = 0
    private var distToneR: Double = 0

    private var revPreL: FXDelayLine
    private var revPreR: FXDelayLine
    private var revCombsL: [FXCombFilter]
    private var revCombsR: [FXCombFilter]
    private var revApL: [FXAllpassDelay]
    private var revApR: [FXAllpassDelay]

    private let bloomBufL: UnsafeMutablePointer<Double>
    private let bloomBufR: UnsafeMutablePointer<Double>
    private let bloomSize: Int
    private let bloomMask: Int
    private var bloomWriteIdx: Int = 0
    private var bloomGrainPhase: Double = 0
    private var bloomPreApL: [FXAllpassDelay]
    private var bloomPreApR: [FXAllpassDelay]
    private var bloomApL: [FXAllpassDelay]
    private var bloomApR: [FXAllpassDelay]
    private var bloomFbL: Double = 0
    private var bloomFbR: Double = 0
    private var bloomLpL: Double = 0
    private var bloomLpR: Double = 0
    private var bloomHpStateL: Double = 0
    private var bloomHpStateR: Double = 0

    private var delayLineL: FXDelayLine
    private var delayLineR: FXDelayLine
    private var delayLpL: Double = 0
    private var delayLpR: Double = 0

    private var phaserPhase: Double = 0
    private var phaserStateL: [Double] = [0, 0, 0, 0, 0, 0]
    private var phaserStateR: [Double] = [0, 0, 0, 0, 0, 0]
    private var phaserFbL: Double = 0
    private var phaserFbR: Double = 0

    private var flangerLineL: FXDelayLine
    private var flangerLineR: FXDelayLine
    private var flangerPhase: Double = 0

    private var crushCounter: Double = 0
    private var crushHoldL: Double = 0
    private var crushHoldR: Double = 0

    private var chorusLineL: FXDelayLine
    private var chorusLineR: FXDelayLine
    private var chorusPhase: Double = 0

    // Tape FX state (wow/flutter delay, saturation, warm head bump, oxide rolloff & subtle hiss)
    private var tapeLineL: FXDelayLine
    private var tapeLineR: FXDelayLine
    private var tapeWowPhase: Double = 0
    private var tapeFlutterPhase: Double = 0
    private var tapeLpL: Double = 0
    private var tapeLpR: Double = 0
    private var tapeBumpL: Double = 0
    private var tapeBumpR: Double = 0
    private var fxNoiseSeed: UInt64 = 0xD1B5_4A32_D192_ED03

    // Granular Freeze FX state (seamless stereo capture buffer + unison & +1 octave shimmer grains)
    private let freezeBufL: UnsafeMutablePointer<Double>
    private let freezeBufR: UnsafeMutablePointer<Double>
    private let freezeSize: Int
    private let freezeMask: Int
    private var freezeWriteIdx: Int = 0
    private var freezeGrainPhase: Double = 0
    private var freezeShimPhase: Double = 0
    private var freezeLpL: Double = 0
    private var freezeLpR: Double = 0

    // Harmonic Tremolo state (classic dual-band opposing-phase stereo tremolo)
    private var tremPhase: Double = 0
    private var tremLpL: Double = 0
    private var tremLpR: Double = 0

    init(sampleRate: Double = 48_000.0) {
        self.sampleRate = sampleRate
        self.orderAtoms = .allocate(capacity: Self.fxCount)
        self.enabledAtoms = .allocate(capacity: Self.fxCount)
        self.paramAtoms = .allocate(capacity: Self.fxCount * Self.paramsPerFX)
        self.smoothParams = [Double](repeating: 0.5, count: Self.fxCount * Self.paramsPerFX)

        for (idx, fx) in KerfFXType.allCases.enumerated() {
            orderAtoms.advanced(by: idx).initialize(to: Atomic<Int>(fx.rawValue))
            enabledAtoms.advanced(by: idx).initialize(to: Atomic<Bool>(fx.defaultEnabled))
            let p = fx.defaultParams
            let base = idx * Self.paramsPerFX
            paramAtoms.advanced(by: base + 0).initialize(to: Atomic<UInt32>(p.0.bitPattern))
            paramAtoms.advanced(by: base + 1).initialize(to: Atomic<UInt32>(p.1.bitPattern))
            paramAtoms.advanced(by: base + 2).initialize(to: Atomic<UInt32>(p.2.bitPattern))
            paramAtoms.advanced(by: base + 3).initialize(to: Atomic<UInt32>(p.3.bitPattern))
            smoothParams[base + 0] = Double(p.0)
            smoothParams[base + 1] = Double(p.1)
            smoothParams[base + 2] = Double(p.2)
            smoothParams[base + 3] = Double(p.3)
        }

        let srScale = sampleRate / 44_100.0
        self.revPreL = FXDelayLine(minSamples: Int(sampleRate * 0.12))
        self.revPreR = FXDelayLine(minSamples: Int(sampleRate * 0.12))
        self.revCombsL = [1116, 1188, 1277, 1356].map { FXCombFilter(length: Int(Double($0) * srScale)) }
        self.revCombsR = [1139, 1211, 1300, 1379].map { FXCombFilter(length: Int(Double($0) * srScale)) }
        self.revApL = [556, 441].map { FXAllpassDelay(length: Int(Double($0) * srScale)) }
        self.revApR = [579, 464].map { FXAllpassDelay(length: Int(Double($0) * srScale)) }

        var bSize = 1024
        while bSize < Int(sampleRate * 2.2) { bSize <<= 1 }
        self.bloomSize = bSize
        self.bloomMask = bSize - 1
        self.bloomBufL = .allocate(capacity: bSize)
        self.bloomBufR = .allocate(capacity: bSize)
        self.bloomBufL.initialize(repeating: 0, count: bSize)
        self.bloomBufR.initialize(repeating: 0, count: bSize)
        self.bloomPreApL = [193, 353, 521].map { FXAllpassDelay(length: Int(Double($0) * srScale)) }
        self.bloomPreApR = [211, 379, 547].map { FXAllpassDelay(length: Int(Double($0) * srScale)) }
        self.bloomApL = [419, 733, 1087].map { FXAllpassDelay(length: Int(Double($0) * srScale)) }
        self.bloomApR = [443, 761, 1123].map { FXAllpassDelay(length: Int(Double($0) * srScale)) }

        self.delayLineL = FXDelayLine(minSamples: Int(sampleRate * 1.1))
        self.delayLineR = FXDelayLine(minSamples: Int(sampleRate * 1.1))
        self.flangerLineL = FXDelayLine(minSamples: Int(sampleRate * 0.03))
        self.flangerLineR = FXDelayLine(minSamples: Int(sampleRate * 0.03))
        self.chorusLineL = FXDelayLine(minSamples: Int(sampleRate * 0.06))
        self.chorusLineR = FXDelayLine(minSamples: Int(sampleRate * 0.06))
        self.tapeLineL = FXDelayLine(minSamples: Int(sampleRate * 0.045))
        self.tapeLineR = FXDelayLine(minSamples: Int(sampleRate * 0.045))

        var fSize = 1024
        while fSize < Int(sampleRate * 1.6) { fSize <<= 1 }
        self.freezeSize = fSize
        self.freezeMask = fSize - 1
        self.freezeBufL = .allocate(capacity: fSize)
        self.freezeBufR = .allocate(capacity: fSize)
        self.freezeBufL.initialize(repeating: 0, count: fSize)
        self.freezeBufR.initialize(repeating: 0, count: fSize)
    }

    deinit {
        orderAtoms.deinitialize(count: Self.fxCount)
        orderAtoms.deallocate()
        enabledAtoms.deinitialize(count: Self.fxCount)
        enabledAtoms.deallocate()
        paramAtoms.deinitialize(count: Self.fxCount * Self.paramsPerFX)
        paramAtoms.deallocate()
        revPreL.deallocate()
        revPreR.deallocate()
        for c in revCombsL { c.deallocate() }
        for c in revCombsR { c.deallocate() }
        for a in revApL { a.deallocate() }
        for a in revApR { a.deallocate() }
        bloomBufL.deinitialize(count: bloomSize)
        bloomBufL.deallocate()
        bloomBufR.deinitialize(count: bloomSize)
        bloomBufR.deallocate()
        for a in bloomPreApL { a.deallocate() }
        for a in bloomPreApR { a.deallocate() }
        for a in bloomApL { a.deallocate() }
        for a in bloomApR { a.deallocate() }
        delayLineL.deallocate()
        delayLineR.deallocate()
        flangerLineL.deallocate()
        flangerLineR.deallocate()
        chorusLineL.deallocate()
        chorusLineR.deallocate()
        tapeLineL.deallocate()
        tapeLineR.deallocate()
        freezeBufL.deinitialize(count: freezeSize)
        freezeBufL.deallocate()
        freezeBufR.deinitialize(count: freezeSize)
        freezeBufR.deallocate()
    }

    func syncSlots(_ slots: [KerfFXSlotState]) {
        let count = min(slots.count, Self.fxCount)
        for i in 0..<count {
            let slot = slots[i]
            let idx = slot.type.rawValue
            let base = idx * Self.paramsPerFX
            orderAtoms[i].store(idx, ordering: .relaxed)
            enabledAtoms[idx].store(slot.isEnabled, ordering: .relaxed)
            paramAtoms[base + 0].store(min(max(slot.p1, 0), 1).bitPattern, ordering: .relaxed)
            paramAtoms[base + 1].store(min(max(slot.p2, 0), 1).bitPattern, ordering: .relaxed)
            paramAtoms[base + 2].store(min(max(slot.p3, 0), 1).bitPattern, ordering: .relaxed)
            paramAtoms[base + 3].store(min(max(slot.p4, 0), 1).bitPattern, ordering: .relaxed)
        }
    }

    func setOrder(_ types: [KerfFXType]) {
        let count = min(types.count, Self.fxCount)
        for i in 0..<count {
            orderAtoms[i].store(types[i].rawValue, ordering: .relaxed)
        }
    }

    func setEnabled(_ type: KerfFXType, _ enabled: Bool) {
        enabledAtoms[type.rawValue].store(enabled, ordering: .relaxed)
    }

    func setParam(_ type: KerfFXType, knob: Int, value: Float) {
        guard (0..<Self.paramsPerFX).contains(knob) else { return }
        paramAtoms[type.rawValue * Self.paramsPerFX + knob].store(min(max(value, 0), 1).bitPattern, ordering: .relaxed)
    }

    func clearAudioState() {
        distToneL = 0; distToneR = 0
        revPreL.clear(); revPreR.clear()
        for i in 0..<revCombsL.count { revCombsL[i].clear() }
        for i in 0..<revCombsR.count { revCombsR[i].clear() }
        for i in 0..<revApL.count { revApL[i].clear() }
        for i in 0..<revApR.count { revApR[i].clear() }
        bloomBufL.update(repeating: 0, count: bloomSize)
        bloomBufR.update(repeating: 0, count: bloomSize)
        bloomWriteIdx = 0; bloomGrainPhase = 0
        bloomFbL = 0; bloomFbR = 0; bloomLpL = 0; bloomLpR = 0
        bloomHpStateL = 0; bloomHpStateR = 0
        for i in 0..<bloomPreApL.count { bloomPreApL[i].clear() }
        for i in 0..<bloomPreApR.count { bloomPreApR[i].clear() }
        for i in 0..<bloomApL.count { bloomApL[i].clear() }
        for i in 0..<bloomApR.count { bloomApR[i].clear() }
        delayLineL.clear(); delayLineR.clear()
        delayLpL = 0; delayLpR = 0
        phaserStateL = [0, 0, 0, 0, 0, 0]
        phaserStateR = [0, 0, 0, 0, 0, 0]
        phaserFbL = 0; phaserFbR = 0
        flangerLineL.clear(); flangerLineR.clear()
        crushCounter = 0; crushHoldL = 0; crushHoldR = 0
        chorusLineL.clear(); chorusLineR.clear()
        tapeLineL.clear(); tapeLineR.clear()
        tapeWowPhase = 0; tapeFlutterPhase = 0
        tapeLpL = 0; tapeLpR = 0; tapeBumpL = 0; tapeBumpR = 0
        freezeBufL.update(repeating: 0, count: freezeSize)
        freezeBufR.update(repeating: 0, count: freezeSize)
        freezeWriteIdx = 0; freezeGrainPhase = 0; freezeShimPhase = 0
        freezeLpL = 0; freezeLpR = 0
        tremPhase = 0; tremLpL = 0; tremLpR = 0
    }

    @inline(__always)
    private func nextFXNoise() -> Double {
        fxNoiseSeed ^= fxNoiseSeed >> 12
        fxNoiseSeed ^= fxNoiseSeed << 25
        fxNoiseSeed ^= fxNoiseSeed >> 27
        let bits = (fxNoiseSeed &* 0x2545_F491_4F6C_DD1D) >> 40
        return (Double(bits) * (2.0 / 16_777_216.0)) - 1.0
    }

    @inline(__always)
    func process(left inL: Double, right inR: Double) -> (Double, Double) {
        var l = inL
        var r = inR

        for slot in 0..<Self.fxCount {
            let fxIdx = orderAtoms[slot].load(ordering: .relaxed)
            guard fxIdx >= 0 && fxIdx < Self.fxCount else { continue }
            guard enabledAtoms[fxIdx].load(ordering: .relaxed) else { continue }

            let base = fxIdx * Self.paramsPerFX
            let t0 = Double(Float(bitPattern: paramAtoms[base + 0].load(ordering: .relaxed)))
            let t1 = Double(Float(bitPattern: paramAtoms[base + 1].load(ordering: .relaxed)))
            let t2 = Double(Float(bitPattern: paramAtoms[base + 2].load(ordering: .relaxed)))
            let t3 = Double(Float(bitPattern: paramAtoms[base + 3].load(ordering: .relaxed)))
            smoothParams[base + 0] += (t0 - smoothParams[base + 0]) * 0.002
            smoothParams[base + 1] += (t1 - smoothParams[base + 1]) * 0.002
            smoothParams[base + 2] += (t2 - smoothParams[base + 2]) * 0.002
            smoothParams[base + 3] += (t3 - smoothParams[base + 3]) * 0.002
            let p1 = smoothParams[base + 0]
            let p2 = smoothParams[base + 1]
            let p3 = smoothParams[base + 2]
            let p4 = smoothParams[base + 3]

            switch fxIdx {
            case KerfFXType.distortion.rawValue:
                // Warm asymmetric overdrive: DRIVE (p1), TONE (p2), ASYM (p3), MIX (p4)
                let drive = 1.6 + p1 * 18.0
                let driveTrim = 0.15 + (0.46 / (1.0 + p1 * 7.5))
                let bias = p3 * 0.62
                let biasDC = tanh(bias)
                let shapedL = (tanh(l * drive + bias + 0.18 * p3 * l * l * drive) - biasDC) * driveTrim
                let shapedR = (tanh(r * drive + bias + 0.18 * p3 * r * r * drive) - biasDC) * driveTrim
                let lpCoeff = 0.08 + p2 * p2 * 0.86
                distToneL += (shapedL - distToneL) * lpCoeff
                distToneR += (shapedR - distToneR) * lpCoeff
                let toneMakeup = 1.0 + (1.0 - p2) * 0.45
                let wetL = distToneL * toneMakeup
                let wetR = distToneR * toneMakeup
                l = l * (1.0 - p4) + wetL * p4 * 1.06
                r = r * (1.0 - p4) + wetR * p4 * 1.06

            case KerfFXType.reverb.rawValue:
                // Stereo Schroeder/Freeverb: DECAY (p1), DAMP (p2), PRE-DELAY (p3), MIX (p4)
                let fb = 0.66 + p1 * 0.29
                let damp = 0.10 + p2 * 0.66
                let preSamples = 1.0 + p3 * 0.095 * sampleRate
                revPreL.write(l * 0.72 + r * 0.28)
                revPreR.write(r * 0.72 + l * 0.28)
                let inRevL = revPreL.read(delaySamples: preSamples)
                let inRevR = revPreR.read(delaySamples: preSamples)
                var sumL = 0.0
                var sumR = 0.0
                for c in 0..<4 {
                    sumL += revCombsL[c].process(inRevL, feedback: fb, damp: damp)
                    sumR += revCombsR[c].process(inRevR, feedback: fb, damp: damp)
                }
                sumL *= 0.44
                sumR *= 0.44
                for a in 0..<2 {
                    sumL = revApL[a].process(sumL, coeff: 0.54)
                    sumR = revApR[a].process(sumR, coeff: 0.54)
                }
                let dryG = cos(p4 * 0.44 * Double.pi)
                let wetG = sin(p4 * 0.50 * Double.pi) * 1.18
                l = l * dryG + sumL * wetG
                r = r * dryG + sumR * wetG

            case KerfFXType.reverseBloom.rawValue:
                // Tamed Alesis MidiVerb II Bloom / Reverse Gate: SWELL (p1), SIZE (p2), DAMP (p3), MIX (p4)
                // Energy-normalized tank + feedback HPF + bounded loop gain prevent runaway self-oscillation.
                let preDiffG = 0.50 + p2 * 0.14
                var preL = l
                var preR = r
                for a in 0..<3 {
                    preL = bloomPreApL[a].process(preL, coeff: preDiffG)
                    preR = bloomPreApR[a].process(preR, coeff: preDiffG)
                }

                // Smoothly curved, strictly bounded stereo cross-feedback (decays cleanly even at SIZE = 1.0)
                let fbGain = 0.10 + pow(p2, 1.40) * 0.54
                bloomBufL[bloomWriteIdx] = tanh(preL * 0.92 + bloomFbR * fbGain)
                bloomBufR[bloomWriteIdx] = tanh(preR * 0.92 + bloomFbL * fbGain)

                // 10-tap rising-amplitude MidiVerb II Bloom envelope (RMS-normalized so comb peaks stay < 1.0)
                let bloomSpan = sampleRate * (0.14 + p1 * 0.64)
                var tapSumL = 0.0
                var tapSumR = 0.0
                let t0 = Int(bloomSpan * 0.11); let t1 = Int(bloomSpan * 0.20)
                let t2 = Int(bloomSpan * 0.29); let t3 = Int(bloomSpan * 0.39)
                let t4 = Int(bloomSpan * 0.49); let t5 = Int(bloomSpan * 0.59)
                let t6 = Int(bloomSpan * 0.69); let t7 = Int(bloomSpan * 0.79)
                let t8 = Int(bloomSpan * 0.89); let t9 = Int(bloomSpan * 0.99)
                tapSumL += bloomBufL[(bloomWriteIdx - t0) & bloomMask] * 0.05
                tapSumL -= bloomBufL[(bloomWriteIdx - t1) & bloomMask] * 0.09
                tapSumL += bloomBufL[(bloomWriteIdx - t2) & bloomMask] * 0.14
                tapSumL -= bloomBufL[(bloomWriteIdx - t3) & bloomMask] * 0.21
                tapSumL += bloomBufL[(bloomWriteIdx - t4) & bloomMask] * 0.29
                tapSumL -= bloomBufL[(bloomWriteIdx - t5) & bloomMask] * 0.39
                tapSumL += bloomBufL[(bloomWriteIdx - t6) & bloomMask] * 0.51
                tapSumL -= bloomBufL[(bloomWriteIdx - t7) & bloomMask] * 0.65
                tapSumL += bloomBufL[(bloomWriteIdx - t8) & bloomMask] * 0.82
                tapSumL -= bloomBufL[(bloomWriteIdx - t9) & bloomMask] * 1.00

                tapSumR -= bloomBufR[(bloomWriteIdx - Int(bloomSpan * 0.13)) & bloomMask] * 0.05
                tapSumR += bloomBufR[(bloomWriteIdx - Int(bloomSpan * 0.22)) & bloomMask] * 0.09
                tapSumR -= bloomBufR[(bloomWriteIdx - Int(bloomSpan * 0.32)) & bloomMask] * 0.14
                tapSumR += bloomBufR[(bloomWriteIdx - Int(bloomSpan * 0.42)) & bloomMask] * 0.21
                tapSumR -= bloomBufR[(bloomWriteIdx - Int(bloomSpan * 0.52)) & bloomMask] * 0.29
                tapSumR += bloomBufR[(bloomWriteIdx - Int(bloomSpan * 0.62)) & bloomMask] * 0.39
                tapSumR -= bloomBufR[(bloomWriteIdx - Int(bloomSpan * 0.72)) & bloomMask] * 0.51
                tapSumR += bloomBufR[(bloomWriteIdx - Int(bloomSpan * 0.82)) & bloomMask] * 0.65
                tapSumR -= bloomBufR[(bloomWriteIdx - Int(bloomSpan * 0.92)) & bloomMask] * 0.82
                tapSumR += bloomBufR[(bloomWriteIdx - Int(bloomSpan * 1.00)) & bloomMask] * 1.00
                tapSumL *= 0.34
                tapSumR *= 0.34

                // True -1.0x reverse dual-overlap grain engine
                let grainSamples = sampleRate * (0.16 + p1 * 0.60)
                bloomGrainPhase += 1.0 / grainSamples
                if bloomGrainPhase >= 1.0 { bloomGrainPhase -= 1.0 }
                let phaseA = bloomGrainPhase
                let phaseB = phaseA >= 0.5 ? (phaseA - 0.5) : (phaseA + 0.5)
                let idxA = (bloomWriteIdx - Int(8.0 + 2.0 * phaseA * grainSamples)) & bloomMask
                let idxB = (bloomWriteIdx - Int(8.0 + 2.0 * phaseB * grainSamples)) & bloomMask
                let winA = sin(phaseA * Double.pi)
                let winB = sin(phaseB * Double.pi)
                let revGrainL = bloomBufL[idxA] * winA + bloomBufL[idxB] * winB
                let revGrainR = bloomBufR[idxA] * winA + bloomBufR[idxB] * winB

                // Post-diffusion, tunable HF damping (p3 = DAMP), and feedback HPF to prevent low-end buildup
                var bloomL = tapSumL * 0.72 + revGrainL * 0.44
                var bloomR = tapSumR * 0.72 + revGrainR * 0.44
                let postDiffG = 0.48 + p2 * 0.16
                for a in 0..<3 {
                    bloomL = bloomApL[a].process(bloomL, coeff: postDiffG)
                    bloomR = bloomApR[a].process(bloomR, coeff: postDiffG)
                }
                let bloomCut = 0.78 - p3 * 0.64
                bloomLpL += (bloomL - bloomLpL) * bloomCut
                bloomLpR += (bloomR - bloomLpR) * bloomCut

                let hpL = bloomLpL - bloomHpStateL
                bloomHpStateL += hpL * 0.014
                let hpR = bloomLpR - bloomHpStateR
                bloomHpStateR += hpR * 0.014

                bloomFbL = tanh(hpL * 0.74)
                bloomFbR = tanh(hpR * 0.74)
                bloomWriteIdx = (bloomWriteIdx + 1) & bloomMask

                // Post-feedback output makeup preserves big MidiVerb II bloom loudness without tank runaway
                let dryG = cos(p4 * 0.5 * Double.pi)
                let wetG = sin(p4 * 0.5 * Double.pi) * 1.88
                l = l * dryG + bloomLpL * wetG
                r = r * dryG + bloomLpR * wetG

            case KerfFXType.delay.rawValue:
                // Stereo ping-pong delay: TIME (p1), FDBK (p2), TONE (p3), MIX (p4)
                let delaySecL = 0.045 + p1 * 0.775
                let delaySecR = delaySecL * 0.75
                let tapL = delayLineL.read(delaySamples: delaySecL * sampleRate)
                let tapR = delayLineR.read(delaySamples: delaySecR * sampleRate)
                let toneCut = 0.08 + p3 * p3 * 0.84
                delayLpL += (tapL - delayLpL) * toneCut
                delayLpR += (tapR - delayLpR) * toneCut
                let fb = p2 * 0.80
                delayLineL.write(tanh(l + delayLpR * fb))
                delayLineR.write(tanh(r + delayLpL * fb))
                let dryG = cos(p4 * 0.36 * Double.pi)
                let wetG = sin(p4 * 0.50 * Double.pi) * 1.24
                l = l * dryG + delayLpL * wetG
                r = r * dryG + delayLpR * wetG

            case KerfFXType.phaser.rawValue:
                // 6-stage stereo allpass phaser: RATE (p1), DEPTH (p2), FDBK (p3), MIX (p4)
                let rateHz = 0.08 + p1 * p1 * 5.4
                phaserPhase += rateHz / sampleRate
                if phaserPhase >= 1.0 { phaserPhase -= 1.0 }
                let lfoL = 0.5 + 0.5 * sin(phaserPhase * 2.0 * Double.pi)
                let lfoR = 0.5 + 0.5 * cos(phaserPhase * 2.0 * Double.pi)
                let fL = 180.0 + lfoL * (2400.0 * p2 + 240.0)
                let fR = 180.0 + lfoR * (2400.0 * p2 + 240.0)
                let tL = tan(Double.pi * min(fL / sampleRate, 0.42))
                let tR = tan(Double.pi * min(fR / sampleRate, 0.42))
                let kL = (tL - 1.0) / (tL + 1.0)
                let kR = (tR - 1.0) / (tR + 1.0)
                let fb = p3 * 0.74
                var yL = tanh(l + phaserFbL * fb)
                var yR = tanh(r + phaserFbR * fb)
                for s in 0..<6 {
                    let nextL = kL * yL + phaserStateL[s]
                    phaserStateL[s] = yL - kL * nextL
                    yL = nextL

                    let nextR = kR * yR + phaserStateR[s]
                    phaserStateR[s] = yR - kR * nextR
                    yR = nextR
                }
                phaserFbL = yL
                phaserFbR = yR
                let makeup = 1.0 + p4 * 0.14
                l = (l * (1.0 - p4 * 0.30) + yL * p4 * 0.74) * makeup
                r = (r * (1.0 - p4 * 0.30) + yR * p4 * 0.74) * makeup

            case KerfFXType.flanger.rawValue:
                // Stereo quadrature jet flanger: RATE (p1), DEPTH (p2), FDBK (p3), MIX (p4)
                let rateHz = 0.06 + p1 * p1 * 4.2
                flangerPhase += rateHz / sampleRate
                if flangerPhase >= 1.0 { flangerPhase -= 1.0 }
                let lfoL = 0.5 + 0.5 * sin(flangerPhase * 2.0 * Double.pi)
                let lfoR = 0.5 + 0.5 * sin((flangerPhase + 0.25) * 2.0 * Double.pi)
                let tapL = flangerLineL.read(delaySamples: (0.0005 + lfoL * p2 * 0.0075) * sampleRate)
                let tapR = flangerLineR.read(delaySamples: (0.0005 + lfoR * p2 * 0.0075) * sampleRate)
                let fb = (p3 * 1.44) - 0.72
                flangerLineL.write(tanh(l + tapL * fb))
                flangerLineR.write(tanh(r + tapR * fb))
                let dryW = 1.0 - p4 * 0.32
                let wetW = p4 * 0.88
                l = (l * dryW + tapL * wetW) * 1.02
                r = (r * dryW + tapR * wetW) * 1.02

            case KerfFXType.bitcrush.rawValue:
                // DAC Bitcrush & clock jitter: BITS (p1), RATE (p2), JITTER (p3), MIX (p4)
                let basePeriod = 1.0 + p2 * p2 * 35.0
                let jitterAmt = p3 * basePeriod * 0.55
                let holdPeriod = max(1.0, basePeriod + nextFXNoise() * jitterAmt)
                crushCounter += 1.0
                if crushCounter >= holdPeriod {
                    crushCounter = 0
                    let bits = 16.0 - p1 * 13.5
                    let levels = pow(2.0, bits) * 0.5
                    let pre = 2.0
                    crushHoldL = floor(l * pre * levels + 0.5) / (levels * pre)
                    crushHoldR = floor(r * pre * levels + 0.5) / (levels * pre)
                }
                l = l * (1.0 - p4) + crushHoldL * p4 * 1.08
                r = r * (1.0 - p4) + crushHoldR * p4 * 1.08

            case KerfFXType.chorus.rawValue:
                // Stereo dimension chorus: RATE (p1), DEPTH (p2), WIDTH (p3), MIX (p4)
                let rateHz = 0.15 + p1 * 3.8
                chorusPhase += rateHz / sampleRate
                if chorusPhase >= 1.0 { chorusPhase -= 1.0 }
                let stereoOffset = p3 * 0.35 // 0 (mono) .. 126 deg (wide stereo)
                let lfoL = 0.5 + 0.5 * sin(chorusPhase * 2.0 * Double.pi)
                let lfoR = 0.5 + 0.5 * sin((chorusPhase + stereoOffset) * 2.0 * Double.pi)
                let tapL = chorusLineL.read(delaySamples: (0.008 + lfoL * p2 * 0.014) * sampleRate)
                let tapR = chorusLineR.read(delaySamples: (0.008 + p3 * 0.003 + lfoR * p2 * 0.014) * sampleRate)
                chorusLineL.write(l)
                chorusLineR.write(r)
                let mid = (tapL + tapR) * 0.5
                let side = (tapL - tapR) * 0.5 * (0.4 + p3 * 1.2)
                let wideL = mid + side
                let wideR = mid - side
                let dryG = cos(p4 * 0.40 * Double.pi)
                let wetG = sin(p4 * 0.50 * Double.pi) * 1.08
                l = l * dryG + wideL * wetG
                r = r * dryG + wideR * wetG

            case KerfFXType.tape.rawValue:
                // Analog Tape machine: WOW (p1), DRIVE (p2), AGE (p3), MIX (p4)
                let wowHz = 0.55 + p1 * 1.35
                let flutterHz = 5.4 + p1 * 3.6
                tapeWowPhase += wowHz / sampleRate
                if tapeWowPhase >= 1.0 { tapeWowPhase -= 1.0 }
                tapeFlutterPhase += flutterHz / sampleRate
                if tapeFlutterPhase >= 1.0 { tapeFlutterPhase -= 1.0 }
                let twoPi = 2.0 * Double.pi
                let wowL = sin(tapeWowPhase * twoPi) * 0.72 + sin(tapeFlutterPhase * twoPi) * 0.28
                let wowR = sin((tapeWowPhase + 0.14) * twoPi) * 0.72 + sin((tapeFlutterPhase + 0.22) * twoPi) * 0.28
                let modDepth = p1 * p1 * 0.0075
                let delayL = (0.009 + (wowL * 0.5 + 0.5) * modDepth) * sampleRate
                let delayR = (0.0095 + (wowR * 0.5 + 0.5) * modDepth) * sampleRate
                tapeLineL.write(l)
                tapeLineR.write(r)
                var tL = tapeLineL.read(delaySamples: delayL)
                var tR = tapeLineR.read(delaySamples: delayR)

                // Soft analog hysteresis saturation + warm low-mid head bump (unity calibrated)
                let tapeGain = 1.0 + p2 * 3.8
                let tapeTrim = 1.06 / (1.0 + p2 * 2.35)
                tL = tanh(tL * tapeGain + 0.06 * p2 * tL * tL * tapeGain) * tapeTrim
                tR = tanh(tR * tapeGain + 0.06 * p2 * tR * tR * tapeGain) * tapeTrim
                tapeBumpL += (tL - tapeBumpL) * 0.025
                tapeBumpR += (tR - tapeBumpR) * 0.025
                tL += tapeBumpL * (0.10 + p2 * 0.16)
                tR += tapeBumpR * (0.10 + p2 * 0.16)

                // Oxide HF rolloff & subtle cassette hiss controlled by AGE (p3)
                let ageCut = 0.88 - p3 * 0.74
                tapeLpL += (tL - tapeLpL) * ageCut
                tapeLpR += (tR - tapeLpR) * ageCut
                let hiss = p3 * p3 * 0.010
                let wetL = tapeLpL + nextFXNoise() * hiss
                let wetR = tapeLpR + nextFXNoise() * hiss

                let dryG = cos(p4 * 0.5 * Double.pi)
                let wetG = sin(p4 * 0.5 * Double.pi) * 1.06
                l = l * dryG + wetL * wetG
                r = r * dryG + wetR * wetG

            case KerfFXType.freeze.rawValue:
                // Granular Freeze pad: FREEZE (p1 >= 0.48 locks), SIZE (p2), SHIMR (p3), MIX (p4)
                let isFrozen = p1 >= 0.48
                if !isFrozen {
                    // Live granular smear capture (slower overwrite as p1 approaches 0.48)
                    let writeBlend = 1.0 - (p1 / 0.48) * 0.72
                    freezeBufL[freezeWriteIdx] = freezeBufL[freezeWriteIdx] * (1.0 - writeBlend) + l * writeBlend
                    freezeBufR[freezeWriteIdx] = freezeBufR[freezeWriteIdx] * (1.0 - writeBlend) + r * writeBlend
                    freezeWriteIdx = (freezeWriteIdx + 1) & freezeMask
                }

                // Dual constant-power Hann/sine overlapping grains for seamless zero-click infinite pad
                let grainLen = sampleRate * (0.032 + p2 * 0.288)
                freezeGrainPhase += 1.0 / grainLen
                if freezeGrainPhase >= 1.0 { freezeGrainPhase -= 1.0 }
                let gA = freezeGrainPhase
                let gB = gA >= 0.5 ? (gA - 0.5) : (gA + 0.5)
                let driftSpread = isFrozen ? (p1 - 0.48) * 0.55 * grainLen : 0.0

                let basePos = Double(freezeWriteIdx) - grainLen - 16.0 - driftSpread
                let readAL = basePos + gA * grainLen
                let readBL = basePos + gB * grainLen
                let readAR = basePos + gA * grainLen - grainLen * 0.17
                let readBR = basePos + gB * grainLen - grainLen * 0.17

                @inline(__always) func sampleFreeze(_ buf: UnsafeMutablePointer<Double>, _ pos: Double) -> Double {
                    let i0 = Int(floor(pos)) & freezeMask
                    let i1 = (i0 + 1) & freezeMask
                    let frac = pos - floor(pos)
                    return buf[i0] * (1.0 - frac) + buf[i1] * frac
                }

                let wA = sin(gA * Double.pi)
                let wB = sin(gB * Double.pi)
                var padL = sampleFreeze(freezeBufL, readAL) * wA + sampleFreeze(freezeBufL, readBL) * wB
                var padR = sampleFreeze(freezeBufR, readAR) * wA + sampleFreeze(freezeBufR, readBR) * wB

                // +1 octave (2.0x speed) crystal shimmer grain layer controlled by SHIMR (p3)
                if p3 > 0.01 {
                    freezeShimPhase += 2.0 / grainLen
                    if freezeShimPhase >= 1.0 { freezeShimPhase -= 1.0 }
                    let sA = freezeShimPhase
                    let sB = sA >= 0.5 ? (sA - 0.5) : (sA + 0.5)
                    let swA = sin(sA * Double.pi)
                    let swB = sin(sB * Double.pi)
                    let shimBase = Double(freezeWriteIdx) - grainLen - 16.0
                    let sL = sampleFreeze(freezeBufL, shimBase + sA * grainLen) * swA
                        + sampleFreeze(freezeBufL, shimBase + sB * grainLen) * swB
                    let sR = sampleFreeze(freezeBufR, shimBase + sA * grainLen - grainLen * 0.23) * swA
                        + sampleFreeze(freezeBufR, shimBase + sB * grainLen - grainLen * 0.23) * swB
                    padL = padL * (1.0 - p3 * 0.35) + sL * (p3 * 0.72)
                    padR = padR * (1.0 - p3 * 0.35) + sR * (p3 * 0.72)
                }

                // Gentle smoothing filter keeps frozen pads warm and silky
                let fCut = 0.22 + (1.0 - p2 * 0.45) * 0.55
                freezeLpL += (padL - freezeLpL) * fCut
                freezeLpR += (padR - freezeLpR) * fCut

                let dryG = cos(p4 * 0.5 * Double.pi)
                let wetG = sin(p4 * 0.5 * Double.pi) * 1.32
                l = l * dryG + freezeLpL * wetG
                r = r * dryG + freezeLpR * wetG

            case KerfFXType.harmonicTremolo.rawValue:
                // Classic dual-band opposing-phase Harmonic Tremolo: RATE (p1), DEPTH (p2), XOVER (p3), MIX (p4)
                let rateHz = 0.35 + p1 * p1 * 11.65
                tremPhase += rateHz / sampleRate
                if tremPhase >= 1.0 { tremPhase -= 1.0 }
                let twoPi = 2.0 * Double.pi
                let sL = sin(tremPhase * twoPi)
                let sR = sin((tremPhase + 0.25) * twoPi)

                let xoverHz = 180.0 * pow(16.0, p3) // 180 Hz .. 2880 Hz complementary crossover
                let alpha = 1.0 - exp(-twoPi * min(xoverHz, sampleRate * 0.35) / sampleRate)
                tremLpL += (l - tremLpL) * alpha
                tremLpR += (r - tremLpR) * alpha
                let lowL = tremLpL
                let highL = l - tremLpL
                let lowR = tremLpR
                let highR = r - tremLpR

                let gLowL = 1.0 - p2 * (0.5 - 0.5 * sL)
                let gHighL = 1.0 - p2 * (0.5 + 0.5 * sL)
                let gLowR = 1.0 - p2 * (0.5 - 0.5 * sR)
                let gHighR = 1.0 - p2 * (0.5 + 0.5 * sR)
                let makeup = 1.0 / (1.0 - 0.36 * p2)

                let wetL = (lowL * gLowL + highL * gHighL) * makeup
                let wetR = (lowR * gLowR + highR * gHighR) * makeup
                l = l * (1.0 - p4) + wetL * p4
                r = r * (1.0 - p4) + wetR * p4

            default:
                break
            }
        }

        if !l.isFinite { l = 0 }
        if !r.isFinite { r = 0 }
        // Transparent soft-knee mastering limiter so stacked FX stay punchy and never clip
        let knee = 0.80
        let head = 0.18
        let al = abs(l)
        if al > knee { l = (l >= 0 ? 1.0 : -1.0) * (knee + head * tanh((al - knee) / head)) }
        let ar = abs(r)
        if ar > knee { r = (r >= 0 ? 1.0 : -1.0) * (knee + head * tanh((ar - knee) / head)) }
        return (l, r)
    }
}
