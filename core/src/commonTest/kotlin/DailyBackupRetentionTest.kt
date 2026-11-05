import kotlinx.datetime.LocalDate
import ua.syt0r.kanji.core.folder_sync.dailyBackupFileName
import ua.syt0r.kanji.core.folder_sync.dailyBackupsToDelete
import kotlin.test.Test
import kotlin.test.assertEquals

class DailyBackupRetentionTest {

    @Test
    fun fileNameIsTheStudyDate() {
        assertEquals("kanji-dojo-2026-11-05.zip", dailyBackupFileName(LocalDate(2026, 11, 5)))
    }

    @Test
    fun keepsTheNewestSevenByDate() {
        val names = (1..9).map { "kanji-dojo-2026-11-0$it.zip" }.shuffled()
        assertEquals(
            listOf("kanji-dojo-2026-11-02.zip", "kanji-dojo-2026-11-01.zip"),
            dailyBackupsToDelete(names)
        )
    }

    @Test
    fun otherFilesAreLeftAlone() {
        val backups = (1..7).map { "kanji-dojo-2026-11-0$it.zip" }
        val others = listOf("kanji-dojo-backup-2020-1-1-10-30.zip", "kanji-dojo-2020-01-01.zip.bak", "other.zip")
        assertEquals(emptyList(), dailyBackupsToDelete(backups + others))
    }

    @Test
    fun leftoverTemporaryFilesAreCleanedUp() {
        assertEquals(
            listOf("kanji-dojo-2026-11-01.zip.tmp"),
            dailyBackupsToDelete(listOf("kanji-dojo-2026-11-01.zip.tmp", "kanji-dojo-2026-11-02.zip", "x.tmp"))
        )
    }

}
