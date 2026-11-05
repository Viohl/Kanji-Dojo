package ua.syt0r.kanji.presentation.common.resources.string

/** Strings of the meaning quiz and the reverse quiz, and of the settings that go with them. */
interface VocabQuizStrings {
    val meaningQuizTitle: String
    val reverseQuizTitle: String
}

object EnglishVocabQuizStrings : VocabQuizStrings {
    override val meaningQuizTitle: String = "Meaning quiz"
    override val reverseQuizTitle: String = "Reverse quiz"
}

object JapaneseVocabQuizStrings : VocabQuizStrings {
    override val meaningQuizTitle: String = "意味クイズ"
    override val reverseQuizTitle: String = "逆引きクイズ"
}
