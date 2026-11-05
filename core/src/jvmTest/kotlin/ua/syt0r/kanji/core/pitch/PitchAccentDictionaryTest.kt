package ua.syt0r.kanji.core.pitch

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class PitchAccentDictionaryTest {

    @Test
    fun lookupByFormAndReadingWithKanaFallback() = runBlocking {
        val text = "箸\tはし\t1\n橋\tはし\t2\n端\tはし\t0\nいぬ\t\t2\n"
        val dictionary = PitchAccentDictionary(loadText = { text })
        assertEquals(listOf(1), dictionary.lookup("箸", "はし"))
        assertEquals(listOf(2), dictionary.lookup("橋", "ハシ"))
        assertEquals(listOf(0), dictionary.lookup("端", "はし"))
        assertEquals(listOf(2), dictionary.lookup(null, "いぬ"))
        assertEquals(listOf(2), dictionary.lookup("いぬ", "いぬ"))
        assertEquals(emptyList(), dictionary.lookup(null, "はし"))
    }

}
