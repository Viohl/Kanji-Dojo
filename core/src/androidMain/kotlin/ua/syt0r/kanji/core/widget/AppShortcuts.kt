package ua.syt0r.kanji.core.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import ua.syt0r.kanji.presentation.common.resources.string.getStrings
import ua.syt0r.kanji.presentation.screen.main.features.PracticeLink
import ua.syt0r.kanji.presentation.screen.main.features.PracticeLinks

/**
 * Long-pressing the app icon offers "Review due" and the three most-used decks. Also pins a
 * deck's shortcut to the home screen.
 */
class AppShortcuts(
    private val context: Context,
    private val provider: DueSummaryProvider
) : DeckShortcutPinner {

    suspend fun update() {
        val strings = getStrings().widget
        val shortcuts = buildList {
            add(
                shortcut(
                    id = ReviewDueId,
                    label = strings.reviewDueShortcut,
                    link = PracticeLink.Due(null)
                )
            )
            provider.mostUsedDecks(MostUsedDecksCount).forEach {
                add(shortcut(deckShortcutId(it.isLetterDeck, it.deckId), it.title, it.toLink()))
            }
        }
        ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
    }

    override fun isSupported(): Boolean = ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    override fun pin(isLetterDeck: Boolean, deckId: Long, title: String): Boolean {
        if (!isSupported()) return false
        val info = shortcut(
            id = deckShortcutId(isLetterDeck, deckId),
            label = getStrings().widget.pinnedShortcutLabel(title),
            link = PracticeLink.Deck(isLetterDeck, deckId)
        )
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }

    private fun shortcut(id: String, label: String, link: PracticeLink): ShortcutInfoCompat {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PracticeLinks.toUri(link)))
            .setPackage(context.packageName)
        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(IconCompat.createWithResource(context, context.applicationInfo.icon))
            .setIntent(intent)
            .build()
    }

    private fun ShortcutDeck.toLink() = PracticeLink.Deck(isLetterDeck, deckId)

    private fun deckShortcutId(isLetterDeck: Boolean, deckId: Long): String {
        return "deck_${if (isLetterDeck) "letter" else "vocab"}_$deckId"
    }

    companion object {
        private const val ReviewDueId = "review_due"
        private const val MostUsedDecksCount = 3
    }

}
