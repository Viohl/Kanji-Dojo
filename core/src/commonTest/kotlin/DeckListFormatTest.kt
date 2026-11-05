import ua.syt0r.kanji.core.deck_lists.DeckListFormat
import ua.syt0r.kanji.core.deck_lists.WordListLine
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import kotlin.test.Test
import kotlin.test.assertEquals

class DeckListFormatTest {

    @Test
    fun parsesTabsCommasAndPlainLines() {
        val lines = DeckListFormat.parseWordList(
            "﻿飲む\tのむ\n\n見る,みる\nごはん\n飲む\tのむ\n  御飯 , ごはん  \n"
        )
        assertEquals(
            listOf(
                WordListLine("飲む\tのむ", "飲む", "のむ"),
                WordListLine("見る,みる", "見る", "みる"),
                WordListLine("ごはん", "ごはん", null),
                WordListLine("御飯 , ごはん", "御飯", "ごはん")
            ),
            lines
        )
    }

    @Test
    fun ignoresExtraColumnsAndHandlesQuotedCsv() {
        val lines = DeckListFormat.parseWordList("見る\tみる\tto see, to look\n\"見る\",\"みる\",\"to see, look\"")
        assertEquals(listOf("見る" to "みる", "見る" to "みる"), lines.map { it.written to it.kana })
    }

    @Test
    fun exportFormatRoundTripsThroughImport() {
        val cards = listOf(
            SavedVocabCard(1, 1, VocabCardData("飲む", "のむ", "to drink,\tto swallow\n(liquid)", 1)),
            SavedVocabCard(2, 1, VocabCardData(null, "ごはん", null, null))
        )
        val text = DeckListFormat.formatWordList(cards)
        assertEquals("飲む\tのむ\tto drink, to swallow (liquid)\nごはん\tごはん\t", text)
        assertEquals(
            listOf("飲む" to "のむ", "ごはん" to "ごはん"),
            DeckListFormat.parseWordList(text).map { it.written to it.kana }
        )
    }

    @Test
    fun lettersOnePerLine() {
        assertEquals("後\n味", DeckListFormat.formatLetterList(listOf("後", "味")))
        assertEquals(listOf("後", "味", "あ"), DeckListFormat.parseLetterList("後\r\n味\n\nあ\n後, "))
    }
}
