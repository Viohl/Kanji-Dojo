import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ua.syt0r.kanji.core.folder_sync.DefaultPracticeSessionExporter
import ua.syt0r.kanji.core.folder_sync.PendingSessionExport
import ua.syt0r.kanji.core.folder_sync.PendingSessionExports
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The export driven by the real queue on a real database; only the folder is local. */
class PracticeSessionExporterTest {

    private val startTime = Instant.parse("2027-01-15T08:00:00Z")
    private val root = Files.createTempDirectory("kd-folder").toFile()
    private val folder = TestNotesFolder(root)
    private val pending = InMemoryProperty<PendingSessionExports?>(null)
    private val folderUri = InMemoryProperty<String?>("content://folder")
    private val exporterScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private lateinit var fixture: PracticeQueueFixture
    private lateinit var exporter: DefaultPracticeSessionExporter

    private fun newExporter(now: Instant = startTime) = DefaultPracticeSessionExporter(
        folderUri = folderUri,
        pending = pending,
        folderAccess = folder,
        reviewHistoryRepository = fixture.reviewHistoryRepository,
        fsrsCardRepository = fixture.fsrsCardRepository,
        vocabPracticeRepository = fixture.vocabPracticeRepository,
        clock = object : Clock {
            override fun now() = now
        },
        coroutineScope = exporterScope
    )

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
        fixture = PracticeQueueFixture(startTime)
        exporter = newExporter()
        fixture.queueSessionRecorder.delegate = exporter
    }

    @AfterTest
    fun tearDown() {
        exporterScope.cancel()
        fixture.scope.cancel()
        root.deleteRecursively()
    }

    private fun sessionFiles() = root.resolve("sessions").listFiles().orEmpty().map { it.name }.sorted()

    private fun reviewKeys(fileName: String) = root.resolve("sessions/$fileName").readLines()
        .map { Json.parseToJsonElement(it).jsonObject }
        .filter { it.getValue("kind").jsonPrimitive.content == "review" }
        .map { it.getValue("key").jsonPrimitive.content }

    private suspend fun waitForFiles(count: Int) = withTimeout(5_000) {
        while (sessionFiles().size != count) delay(5)
    }

    private suspend fun gradeAll(vararg keys: String) = fixture.run {
        queue.initialize(keys.toList())
        keys.forEach { _ ->
            timeUtils.instant += 10.seconds
            grade { easy }
        }
    }

    @Test
    fun summaryWritesTheFileIncludingTheLastGrade() = runBlocking {
        gradeAll("a", "b")
        waitForFiles(1)
        assertEquals(listOf("a", "b"), reviewKeys(sessionFiles().single()))
        assertTrue(folder.temporaryNamesSeen.single().endsWith(".jsonl.tmp"))
        exporter.awaitIdle()
        assertEquals(emptyList(), pending.value!!.sessions)
    }

    @Test
    fun undoneReviewIsNotExported() = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b", "c"))
            timeUtils.instant += 10.seconds
            grade { easy }
            timeUtils.instant += 10.seconds
            grade { easy }
            queue.undo()
            waitUntil { historyCount() == 1L }
            queue.immediateFinish()
        }
        waitForFiles(1)
        assertEquals(listOf("a"), reviewKeys(sessionFiles().single()))
    }

    @Test
    fun undoOnTheSummaryWithdrawsTheFileAndAnotherIsWrittenLater() = runBlocking {
        gradeAll("a", "b")
        waitForFiles(1)
        exporter.awaitIdle()

        fixture.queue.undo()
        fixture.waitUntil { fixture.historyCount() == 1L }
        waitForFiles(0)

        fixture.scope.cancel() // Leaves practice
        waitForFiles(1)
        val second = sessionFiles().single()
        assertEquals(listOf("a"), reviewKeys(second))
    }

    @Test
    fun undoStillReopensTheSessionWhenTheFileCantBeDeleted() = runBlocking {
        gradeAll("a", "b")
        waitForFiles(1)
        exporter.awaitIdle()
        val stale = sessionFiles().single()

        folder.failDeletes = true
        fixture.queue.undo()
        fixture.waitUntil { fixture.historyCount() == 1L }
        exporter.awaitIdle()
        assertEquals(listOf(stale), sessionFiles())

        folder.failDeletes = false
        fixture.scope.cancel() // Leaves practice
        delay(50)
        exporter.awaitIdle()
        val file = sessionFiles().single()
        assertEquals(listOf("a"), reviewKeys(file))
    }

    @Test
    fun leavingPracticeWritesOnceAndSummaryThenLeavingDoesNotWriteAgain() = runBlocking {
        gradeAll("a")
        waitForFiles(1)
        exporter.awaitIdle()
        val before = sessionFiles()

        fixture.scope.cancel()
        delay(50)
        exporter.awaitIdle()
        assertEquals(before, sessionFiles())
    }

    @Test
    fun leavingWithoutReviewsWritesNothing() = runBlocking {
        fixture.queue.initialize(listOf("a"))
        fixture.currentReview()
        fixture.scope.cancel()
        delay(50)
        exporter.awaitIdle()
        assertEquals(emptyList(), sessionFiles())
    }

    @Test
    fun noFolderMeansNoFileAndNothingPending() = runBlocking {
        folderUri.value = null
        gradeAll("a")
        delay(50)
        exporter.awaitIdle()
        assertEquals(emptyList(), sessionFiles())
        assertEquals(emptyList(), pending.value!!.sessions)
    }

    @Test
    fun failedWriteIsRetriedOnceAtNextStartUnderTheSameName() = runBlocking {
        folder.failWrites = true
        gradeAll("a")
        delay(50)
        exporter.awaitIdle()
        val saved = pending.value!!.sessions.single()
        assertTrue(saved.fileName != null)

        // Next start, still failing: tried once and dropped
        newExporter(startTime + 1.minutes).run {
            onAppStart()
            awaitIdle()
        }
        assertEquals(emptyList(), pending.value!!.sessions)
        assertEquals(emptyList(), sessionFiles())

        // Next start, working: written under the name chosen when the session ended
        pending.value = PendingSessionExports(listOf(saved))
        folder.failWrites = false
        newExporter(startTime + 2.minutes).run {
            onAppStart()
            awaitIdle()
        }
        assertEquals(listOf(saved.fileName!!), sessionFiles())
        assertEquals(emptyList(), pending.value!!.sessions)
    }

    @Test
    fun sessionTheAppDiedInIsWrittenAtNextStart() = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            timeUtils.instant += 10.seconds
            grade { easy }
        }
        exporter.awaitIdle()
        val saved = pending.value!!.sessions.single()
        assertEquals(PendingSessionExport(startTime.toEpochMilliseconds()), saved)

        newExporter(startTime + 5.minutes).run {
            onAppStart()
            awaitIdle()
        }
        assertEquals(listOf("a"), reviewKeys(sessionFiles().single()))
        assertEquals(emptyList(), pending.value!!.sessions)
    }

    @Test
    fun retryDoesNotWriteAFileThatAlreadyArrived() = runBlocking {
        gradeAll("a")
        waitForFiles(1)
        exporter.awaitIdle()
        val name = sessionFiles().single()
        val modified = root.resolve("sessions/$name").apply { writeText("original") }

        pending.value = PendingSessionExports(
            listOf(PendingSessionExport(startTime.toEpochMilliseconds(), startTime.toEpochMilliseconds() + 60_000, name))
        )
        newExporter().run {
            onAppStart()
            awaitIdle()
        }
        assertEquals("original", modified.readText())
    }

    @Test
    fun oldOwnFilesAreDeletedAtStart() = runBlocking {
        val sessions = root.resolve("sessions").apply { mkdirs() }
        sessions.resolve("20261101-000000-aaaa.jsonl").writeText("old")
        sessions.resolve("20270110-000000-bbbb.jsonl").writeText("recent")
        sessions.resolve("keep-me.txt").writeText("not ours")

        exporter.onAppStart()
        exporter.awaitIdle()
        assertEquals(listOf("20270110-000000-bbbb.jsonl", "keep-me.txt"), sessionFiles())
    }

}
