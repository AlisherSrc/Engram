package com.example.engram.data.local

import com.example.engram.model.ConstantCategory
import com.example.engram.model.ConstantItem
import com.example.engram.model.LexiconItem
import com.example.engram.model.NodeType
import com.example.engram.model.PalaceIcon
import com.example.engram.model.PalaceNodeLink
import com.example.engram.model.PalaceRoom
import com.example.engram.model.RecallMode
import com.example.engram.model.RecallSessionRecord

/**
 * Initial sample dataset seeded once on first app launch so evaluators and new users
 * immediately experience populated Vital Constants, Wordsmith Lexicon, Memory Palace Rooms,
 * relational node links, and Recall History.
 */
object InitialSeedData {

    fun constants(now: Long = System.currentTimeMillis()): List<ConstantItem> = listOf(
        ConstantItem(
            id = "c-1",
            title = "Mom's Primary Cell Phone",
            dateAdded = now - 86_400_000L * 14,
            masteryLevel = 4,
            secretValue = "+7 (701) 555-0142",
            category = ConstantCategory.CONTACT,
            hint = "Kcell operator prefix (701), finishes with the cosmic 42"
        ),
        ConstantItem(
            id = "c-2",
            title = "Home Gate & Intercom Code",
            dateAdded = now - 86_400_000L * 30,
            masteryLevel = 5,
            secretValue = "#4829*B",
            category = ConstantCategory.ADDRESS,
            hint = "Floor 4, Apartment 82, gate entrance code ending in B"
        ),
        ConstantItem(
            id = "c-3",
            title = "National ID / IIN Number",
            dateAdded = now - 86_400_000L * 60,
            masteryLevel = 3,
            secretValue = "021114501982",
            category = ConstantCategory.ID_NUMBER,
            hint = "Year 02, Month 11, Day 14, Century indicator 5"
        ),
        ConstantItem(
            id = "c-4",
            title = "Best Friend's Birthday",
            dateAdded = now - 86_400_000L * 45,
            masteryLevel = 2,
            secretValue = "November 14, 2002",
            category = ConstantCategory.DATE,
            hint = "Mid-November Scorpio season celebration"
        ),
        ConstantItem(
            id = "c-5",
            title = "Personal Physician Direct Line",
            dateAdded = now - 86_400_000L * 5,
            masteryLevel = 1,
            secretValue = "+7 (777) 839-2041",
            category = ConstantCategory.CONTACT,
            hint = "Dr. Aliyev at MedCenter, extension 4"
        )
    )

    fun lexicon(now: Long = System.currentTimeMillis()): List<LexiconItem> = listOf(
        LexiconItem(
            id = "l-1",
            title = "Tannhäuser Gate Vision",
            dateAdded = now - 86_400_000L * 25,
            masteryLevel = 4,
            phrase = "C-beams glitter in the dark near the Tannhäuser Gate",
            meaningOrContext = "A transcendent vision of fleeting cosmic beauty disappearing like tears in rain.",
            language = "EN",
            tag = "#Sci-Fi",
            sourceBook = "Do Androids Dream of Electric Sheep? (Blade Runner)",
            practiceHistory = listOf(
                "As the midnight train crossed the viaduct, lights flickered like C-beams near the Tannhäuser Gate."
            )
        ),
        LexiconItem(
            id = "l-2",
            title = "Dead Channel Horizon",
            dateAdded = now - 86_400_000L * 40,
            masteryLevel = 5,
            phrase = "The sky above the port was the color of television, tuned to a dead channel",
            meaningOrContext = "An iconic cyberpunk opening establishing an oppressive, electric, technological atmosphere.",
            language = "EN",
            tag = "#Atmosphere",
            sourceBook = "Neuromancer (William Gibson)",
            practiceHistory = listOf(
                "Stepping onto the industrial rooftop, the static sky felt tuned to a dead channel."
            )
        ),
        LexiconItem(
            id = "l-3",
            title = "Крик души у Золотого Шара",
            dateAdded = now - 86_400_000L * 18,
            masteryLevel = 3,
            phrase = "Счастье для всех, даром, и пусть никто не уйдет обиженным!",
            meaningOrContext = "Предельное выражение бескорыстной человеческой надежды перед лицом непостижимой Зоны.",
            language = "RU",
            tag = "#Sci-Fi",
            sourceBook = "Пикник на обочине (А. и Б. Стругацкие)",
            practiceHistory = emptyList()
        ),
        LexiconItem(
            id = "l-4",
            title = "Шабыт тұлпары",
            dateAdded = now - 86_400_000L * 10,
            masteryLevel = 4,
            phrase = "Көңіл көк дөнендей алып ұшып тұр",
            meaningOrContext = "Жас әрі қажырлы тұлпардай тыным таппай, еркіндікке ұмтылған шабыт пен көтеріңкі рухты сипаттау.",
            language = "KZ",
            tag = "#Atmosphere",
            sourceBook = "Қазақ классикалық әдебиеті",
            practiceHistory = emptyList()
        ),
        LexiconItem(
            id = "l-5",
            title = "Ғарыштық тыныс",
            dateAdded = now - 86_400_000L * 7,
            masteryLevel = 2,
            phrase = "Жұлдыздар арасындағы тылсым үнсіздік — мәңгілік пен болмыстың тынысы",
            meaningOrContext = "Шексіз ғарыш кеңістігіндегі тыныштық пен адам баласының ғаламдағы орны туралы философиялық ой толғау.",
            language = "KZ",
            tag = "#Sci-Fi",
            sourceBook = "Ғарыштық хикаялар жинағы",
            practiceHistory = emptyList()
        ),
        LexiconItem(
            id = "l-6",
            title = "Вечный круговорот",
            dateAdded = now - 86_400_000L * 12,
            masteryLevel = 1,
            phrase = "Ничто не ново под луной, но каждое мгновение неповторимо",
            meaningOrContext = "Осознание вечности универсальных истин сквозь призму личного сиюминутного опыта.",
            language = "RU",
            tag = "#Idiom",
            sourceBook = "Философские размышления",
            practiceHistory = emptyList()
        )
    )

    fun palaceRooms(now: Long = System.currentTimeMillis()): List<PalaceRoom> = listOf(
        PalaceRoom(
            id = "r-1",
            name = "Emergency & Entry Hall",
            locusDescription = "Brass key rack beside the front door holding vital contacts, codes, and identity plates.",
            iconKey = PalaceIcon.SHIELD.key,
            targetMastery = 4,
            passedTrialCount = 0,
            lastTrialPassedAt = null,
            createdAt = now - 86_400_000L * 12
        ),
        PalaceRoom(
            id = "r-2",
            name = "Neon Sci-Fi Study",
            locusDescription = "Rain-streaked glass alcove with holographic bookshelves of cyberpunk and cosmic prose.",
            iconKey = PalaceIcon.LIBRARY.key,
            targetMastery = 4,
            passedTrialCount = 1,
            lastTrialPassedAt = now - 86_400_000L * 2,
            createdAt = now - 86_400_000L * 20
        ),
        PalaceRoom(
            id = "r-3",
            name = "Steppe Starlight Observatory",
            locusDescription = "Open marble dome overlooking the night sky for Kazakh & Russian poetic reflections.",
            iconKey = PalaceIcon.COMPASS.key,
            targetMastery = 4,
            passedTrialCount = 0,
            lastTrialPassedAt = null,
            createdAt = now - 86_400_000L * 6
        )
    )

    fun palaceLinks(now: Long = System.currentTimeMillis()): List<PalaceNodeLink> = listOf(
        PalaceNodeLink("r-1", "c-1", NodeType.CONSTANT, "Engraved on the brass telephone hook", now - 86_400_000L * 11),
        PalaceNodeLink("r-1", "c-2", NodeType.CONSTANT, "Glowing keypad above the coat stand", now - 86_400_000L * 11),
        PalaceNodeLink("r-1", "c-3", NodeType.CONSTANT, "Stamped on the silver tray by the mirror", now - 86_400_000L * 10),
        PalaceNodeLink("r-2", "l-1", NodeType.LEXICON, "Projected onto the rain-soaked windowpane", now - 86_400_000L * 19),
        PalaceNodeLink("r-2", "l-2", NodeType.LEXICON, "CRT monitor humming on the corner desk", now - 86_400_000L * 19),
        PalaceNodeLink("r-2", "l-3", NodeType.LEXICON, "Golden sphere resting on the upper shelf", now - 86_400_000L * 15),
        PalaceNodeLink("r-3", "l-4", NodeType.LEXICON, "Bronze horse sculpture by the telescope", now - 86_400_000L * 5),
        PalaceNodeLink("r-3", "l-5", NodeType.LEXICON, "Star chart spread across the cedar table", now - 86_400_000L * 5),
        PalaceNodeLink("r-3", "c-4", NodeType.CONSTANT, "Marked on the astronomical calendar dial", now - 86_400_000L * 4)
    )

    fun recallSessions(now: Long = System.currentTimeMillis()): List<RecallSessionRecord> = listOf(
        RecallSessionRecord(
            id = "s-1",
            timestamp = now - 86_400_000L * 2,
            mode = RecallMode.ROOM_TRIAL,
            roomId = "r-2",
            roomName = "Neon Sci-Fi Study",
            totalCards = 3,
            correctCount = 3,
            sentencesWritten = 2,
            durationSeconds = 38
        ),
        RecallSessionRecord(
            id = "s-2",
            timestamp = now - 86_400_000L * 1,
            mode = RecallMode.TIMED,
            roomId = null,
            roomName = null,
            totalCards = 6,
            correctCount = 5,
            sentencesWritten = 2,
            durationSeconds = 64
        )
    )
}
