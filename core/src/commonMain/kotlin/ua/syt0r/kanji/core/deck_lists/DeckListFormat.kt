package ua.syt0r.kanji.core.deck_lists

import ua.syt0r.kanji.core.user_data.database.SavedVocabCard

/** One line of a word list: the written form, and the kana reading if the line has one. */
data class WordListLine(
    val text: String,
    val written: String,
    val kana: String?
)

object DeckListFormat {

    /**
     * One word per line: the written form, optionally followed by a tab or a comma and the kana
     * reading. Further columns (such as the meaning in an export) are ignored. A line with a tab is
     * split on tabs, otherwise on commas, which may be quoted as in CSV. Blank lines and repeats
     * are dropped.
     */
    fun parseWordList(content: String): List<WordListLine> {
        return content.removePrefix("﻿")
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .mapNotNull { line ->
                val fields = if ('\t' in line) line.split('\t') else splitCsv(line)
                val written = fields.getOrNull(0)?.trim().orEmpty()
                if (written.isEmpty()) return@mapNotNull null
                WordListLine(
                    text = line,
                    written = written,
                    kana = fields.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
                )
            }
            .toList()
    }

    /** Splits a CSV line; a quoted field may hold commas and doubled quotes. */
    internal fun splitCsv(line: String): List<String> {
        val fields = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                quoted && char == '"' && line.getOrNull(index + 1) == '"' -> {
                    field.append('"')
                    index++
                }

                char == '"' -> quoted = !quoted
                char == ',' && !quoted -> {
                    fields.add(field.toString())
                    field.clear()
                }

                else -> field.append(char)
            }
            index++
        }
        fields.add(field.toString())
        return fields
    }

    /** Written form, kana reading and meaning, separated by tabs, one word per line. */
    fun formatWordList(cards: List<SavedVocabCard>): String {
        return cards.joinToString("\n") { card ->
            val data = card.data
            listOf(
                data.kanjiReading ?: data.kanaReading,
                data.kanaReading,
                data.meaning.orEmpty()
            ).joinToString("\t") { it.replace(Regex("[\\t\\r\\n]+"), " ").trim() }
        }
    }

    /** One character per line. */
    fun formatLetterList(letters: List<String>): String = letters.joinToString("\n")

    /**
     * The characters of a letter list, in order and without repeats. A line may hold several
     * characters; spaces, commas and other separators are not characters.
     */
    fun parseLetterList(content: String): List<String> {
        return content.removePrefix("﻿")
            .filterNot { it.isWhitespace() || it == ',' || it == '、' || it == '"' }
            .let { text ->
                // Whole characters, so one outside the BMP isn't split into two surrogates
                val letters = mutableListOf<String>()
                var index = 0
                while (index < text.length) {
                    val length = if (text[index].isHighSurrogate() && index + 1 < text.length) 2 else 1
                    letters.add(text.substring(index, index + length))
                    index += length
                }
                letters
            }
            .distinct()
    }

}
