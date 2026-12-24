package ua.syt0r.kanji.presentation.common.resources.string

import ua.syt0r.kanji.core.kanji_parts.KanjiPartSound

/** Strings for the parts of kanji. */
interface KanjiPartStrings {
    val title: String
    /** Marks the part that gives the kanji its on reading. */
    val sound: (KanjiPartSound) -> String
}

object EnglishKanjiPartStrings : KanjiPartStrings {
    override val title: String = "Parts"
    override val sound: (KanjiPartSound) -> String = {
        if (it.partReading == it.kanjiReading) "Sound: ${it.kanjiReading}"
        else "Sound: ${it.partReading}, here ${it.kanjiReading}"
    }
}

object JapaneseKanjiPartStrings : KanjiPartStrings {
    override val title: String = "部品"
    override val sound: (KanjiPartSound) -> String = {
        if (it.partReading == it.kanjiReading) "音：${it.kanjiReading}"
        else "音：${it.partReading}（ここでは${it.kanjiReading}）"
    }
}
