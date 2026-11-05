import ua.syt0r.kanji.core.user_data.preferences.DailyReviewTarget
import kotlin.test.Test
import kotlin.test.assertEquals

class DailyReviewTargetTest {

    @Test
    fun normaliseKeepsValueInRange() {
        assertEquals(10, DailyReviewTarget.normalise(-5))
        assertEquals(100, DailyReviewTarget.normalise(100))
        assertEquals(500, DailyReviewTarget.normalise(9999))
    }

    @Test
    fun progressIsCappedAndSafe() {
        assertEquals(0.5f, DailyReviewTarget.progress(50, 100))
        assertEquals(1f, DailyReviewTarget.progress(250, 100))
        assertEquals(0f, DailyReviewTarget.progress(5, 0))
    }
}
