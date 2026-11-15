import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.core.app_data.data.ReadingType
import ua.syt0r.kanji.core.japanese.CachingReadingClassifier
import ua.syt0r.kanji.core.japanese.ReadingOrigin
import ua.syt0r.kanji.core.japanese.ReadingOrigin.KUN
import ua.syt0r.kanji.core.japanese.ReadingOrigin.ON
import ua.syt0r.kanji.core.japanese.ReadingOrigin.UNKNOWN
import ua.syt0r.kanji.core.japanese.alignReading
import ua.syt0r.kanji.core.japanese.classifyReadingParts
import kotlin.test.Test
import kotlin.test.assertEquals

class ReadingOriginTest {

    // As in the bundled kanji data: on readings in katakana, kun readings in hiragana with markers
    private val readings: Map<String, List<String>> = mapOf(
        "授" to listOf("さず.かる", "さず.ける", "ジュ"),
        "業" to listOf("わざ", "ギョウ", "ゴウ"),
        "学" to listOf("まな.ぶ", "ガク"),
        "校" to listOf("キョウ", "コウ"),
        "一" to listOf("ひと-", "ひと.つ", "イチ", "イツ"),
        "月" to listOf("つき", "ガツ", "ゲツ"),
        "毎" to listOf("-ごと.に", "ごと", "マイ"),
        "日" to listOf("-か", "-び", "ひ", "ジツ", "ニチ"),
        "手" to listOf("-て", "た-", "て", "て-", "シュ", "ズ"),
        "紙" to listOf("かみ", "シ"),
        "重" to listOf("え", "おも", "おも.い", "おも.なう", "おも.り", "かさ.なる", "かさ.ねる", "ジュウ", "チョウ"),
        "箱" to listOf("はこ", "ソウ"),
        "湯" to listOf("ゆ", "トウ"),
        "桶" to listOf("おけ", "トウ", "ヨウ"),
        "人" to listOf("-と", "-り", "ひと", "ジン", "ニン"),
        "今" to listOf("いま", "キン", "コン"),
        "大" to listOf("-おお.いに", "おお-", "おお.きい", "タイ", "ダイ"),
        "食" to listOf("く.う", "く.らう", "た.べる", "は.む", "ショク", "ジキ"),
        "本" to listOf("もと", "ホン"),
        "茶" to listOf("サ", "チャ"),
        // Made up, to have a part that is both an on and a kun reading
        "甲" to listOf("か", "カ"),
        "乙" to listOf("ガク"),
    )

    private fun typedReadings(kanji: String): Map<String, ReadingType> =
        readings[kanji].orEmpty().associateWith { reading ->
            if (reading.any { it in 'ァ'..'ヺ' }) ReadingType.ON else ReadingType.KUN
        }

    /** "授=じゅ・業=ぎょう" into compounds; a part without "=" is kana. */
    private fun parts(text: String): List<FuriganaStringCompound> = text.split("・").map {
        val (written, reading) = (it.split("=") + listOf("")).let { p -> p[0] to p[1] }
        FuriganaStringCompound(written, reading.ifEmpty { null })
    }

    private fun classify(text: String): List<ReadingOrigin?> =
        classifyReadingParts(parts(text), ::typedReadings)

    @Test
    fun jugyou() = assertEquals(listOf(ON, ON), classify("授=じゅ・業=ぎょう"))

    @Test
    fun gakkouWithSmallTsu() = assertEquals(listOf(ON, ON), classify("学=がっ・校=こう"))

    @Test
    fun ichigatsu() = assertEquals(listOf(ON, ON), classify("一=いち・月=がつ"))

    @Test
    fun mainichi() = assertEquals(listOf(ON, ON), classify("毎=まい・日=にち"))

    @Test
    fun tegamiWithVoicing() = assertEquals(listOf(KUN, KUN), classify("手=て・紙=がみ"))

    @Test
    fun juubakoIsOnThenKun() = assertEquals(listOf(ON, KUN), classify("重=じゅう・箱=ばこ"))

    @Test
    fun yutouIsKunThenOn() = assertEquals(listOf(KUN, ON), classify("湯=ゆ・桶=とう"))

    @Test
    fun yutouThroughTheAligner() {
        val aligned = alignReading("湯桶", "ゆとう") { kanji -> readings[kanji].orEmpty() }
        assertEquals(listOf(KUN, ON), classifyReadingParts(aligned.compounds, ::typedReadings))
    }

    @Test
    fun repeatMarkTakesTheLabelOfItsKanji() =
        assertEquals(listOf(KUN, KUN), classify("人=ひと・々=びと"))

    @Test
    fun jukujikunIsOneUnknownPart() {
        assertEquals(listOf(UNKNOWN), classify("今日=きょう"))
        assertEquals(listOf(UNKNOWN), classify("大人=おとな"))
    }

    @Test
    fun okuriganaIsNotLabelled() = assertEquals(listOf(KUN, null), classify("食=た・べる"))

    @Test
    fun singleKanjiWords() {
        assertEquals(listOf(ON), classify("本=ほん"))
        assertEquals(listOf(ON), classify("茶=ちゃ"))
    }

    @Test
    fun katakanaFuriganaIsMatchedToo() = assertEquals(listOf(ON, ON), classify("授=ジュ・業=ギョウ"))

    @Test
    fun matchingNeitherIsUnknown() = assertEquals(listOf(UNKNOWN), classify("本=ぱん"))

    @Test
    fun bothIsOnBesideAnOnPart() = assertEquals(listOf(ON, ON), classify("甲=か・乙=がく"))

    @Test
    fun bothIsKunOtherwise() {
        assertEquals(listOf(KUN), classify("甲=か"))
        assertEquals(listOf(KUN, KUN), classify("甲=か・紙=がみ"))
    }

    @Test
    fun cachingClassifierLooksUpOnce() {
        var lookups = 0
        val classifier = CachingReadingClassifier { lookups++; typedReadings(it) }
        val first = classifier.classify(parts("授=じゅ・業=ぎょう"))
        val second = classifier.classify(parts("授=じゅ・業=ぎょう"))
        assertEquals(listOf(ON, ON), second)
        assertEquals(first, second)
        assertEquals(2, lookups)
    }

}
