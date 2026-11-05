package ua.syt0r.kanji.core.japanese.analysis

import com.atilika.kuromoji.ipadic.Tokenizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Kuromoji with the IPADIC dictionary (Apache-2.0). The dictionary, packaged as Java resources,
 * is loaded on the first call, on a background thread, and kept for the life of the process.
 * (The same file is in androidMain and jvmMain: there is no source set shared by just those two.)
 */
class KuromojiTokenizer : JapaneseTokenizer {

    private val loadLock = Mutex()
    private var tokenizer: Tokenizer? = null

    override val isAvailable: Boolean = true

    private suspend fun loaded(): Tokenizer = loadLock.withLock {
        tokenizer ?: Tokenizer().also { tokenizer = it }
    }

    override suspend fun tokenize(text: String): List<TokenizerToken> {
        if (text.isEmpty()) return emptyList()
        return withContext(Dispatchers.Default) {
            // Kuromoji's tokenizer is thread safe once built
            val tokens = loaded().tokenize(text).map { token ->
                token.position to TokenizerToken(
                    surface = token.surface,
                    baseForm = token.baseForm.takeUnless { it.isNullOrEmpty() || it == "*" },
                    reading = token.reading.takeUnless { it.isNullOrEmpty() || it == "*" },
                    partOfSpeech = listOf(
                        token.partOfSpeechLevel1,
                        token.partOfSpeechLevel2,
                        token.partOfSpeechLevel3,
                        token.partOfSpeechLevel4
                    ).filter { !it.isNullOrEmpty() && it != "*" }
                )
            }
            fillTokenGaps(text, tokens)
        }
    }

}
