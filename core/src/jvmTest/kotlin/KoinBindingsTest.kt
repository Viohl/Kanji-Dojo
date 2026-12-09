import org.koin.core.annotation.KoinInternalApi
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import ua.syt0r.kanji.di.appModules
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.MixedReviewScreenContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeScreenContract
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Koin keys a binding by its erased class, so `PracticeQueue<A, B>` and `PracticeQueue<C, D>` are one
 * key. Phase 9 bound the mixed review's queue without a qualifier, replacing the vocab queue's and
 * crashing every ordinary vocab practice. No two modules may bind the same key.
 */
@OptIn(KoinInternalApi::class)
class KoinBindingsTest {

    private fun Module.keys(): Set<String> = mappings.keys.toSet()

    @Test
    fun noTwoModulesBindTheSameKey() {
        val owners = mutableMapOf<String, Int>()
        val clashes = mutableListOf<String>()
        appModules.forEachIndexed { index, module ->
            module.keys().forEach { key ->
                val previous = owners.put(key, index)
                if (previous != null && previous != index) clashes += key
            }
        }
        assertEquals(emptyList(), clashes, "Bindings overridden by another module")
    }

    @Test
    fun eachPracticeQueueHasItsOwnQualifier() {
        val queueKeys = appModules.flatMap { it.keys() }.filter { it.contains("PracticeQueue") }
        assertTrue(
            queueKeys.any { it.contains(named<VocabPracticeScreenContract>().value) } &&
                    queueKeys.any { it.contains(named<MixedReviewScreenContract>().value) },
            "Queue keys: $queueKeys"
        )
    }
}
