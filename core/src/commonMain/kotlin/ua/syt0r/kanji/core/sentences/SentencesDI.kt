package ua.syt0r.kanji.core.sentences

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import org.koin.core.module.Module

fun Module.applySentenceDefinitions() {

    single<SentenceAnalyzer> {
        TokenizerSentenceAnalyzer(tokenizer = get(), appDataRepository = get())
    }

    single {
        SentenceCandidateProvider(
            appDataRepository = get(),
            analyzer = get(),
            srsCardRepository = get(),
            vocabPracticeRepository = get(),
            suspendedSentenceRepository = get(),
            reviewHistoryRepository = get(),
            timeUtils = get(),
            coroutineScope = CoroutineScope(Dispatchers.IO)
        )
    }

}
