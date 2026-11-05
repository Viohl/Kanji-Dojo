package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis

interface TextAnalysisContract {

    companion object {
        /** Analysis runs on the device, so the limit only keeps the screen responsive. */
        const val INPUT_LIMIT = 2000

        /** How many past analyses are kept to reopen. */
        const val HISTORY_LIMIT = 20
    }

}
