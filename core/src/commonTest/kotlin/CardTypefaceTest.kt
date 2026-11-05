import ua.syt0r.kanji.presentation.common.ui.CardTypeface
import ua.syt0r.kanji.presentation.common.ui.pickCardTypeface
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class CardTypefaceTest {

    @Test
    fun everyTypefaceCanBePicked() {
        val random = Random(1)
        val picked = (1..100).map { pickCardTypeface(random) }.toSet()
        assertEquals(CardTypeface.entries.toSet(), picked)
    }

}
