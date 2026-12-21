package proto.media.hyflex.media.control

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PageDisplay
import proto.media.hyflex.api.PageMediaMetadata
import proto.media.hyflex.media.nowplaying.MediaChannel
import proto.media.hyflex.media.playback.MediaElementEvent

class MediaCommandsTest {

    private var now = 0L
    private val timers = mutableListOf<Pair<Long, () -> Unit>>()
    private val sent = mutableListOf<String>()
    private var result = ApplyResult.APPLIED
    private val ended = mutableListOf<Pair<String, CommandOutcome>>()
    private val states = mutableListOf<MediaState>()
    private val events = mutableListOf<Double>()

    private val listener = object : MediaListener {
        override fun onMediaStateChanged(media: MediaState) { states.add(media) }
        override fun onMediaElementEvent(event: MediaElementEvent, positionSeconds: Double, documentId: String) { events.add(positionSeconds) }
        override fun onMediaCommandEnded(commandId: String, command: String, outcome: CommandOutcome) { ended.add(commandId to outcome) }
    }
    private var ids = 0
    private val channel = MediaChannel(listOf(listener), 10_000L, { "hyflex:${++ids}" }, { now })
    private val runtime = CommandRuntime(
        applier = { command, _, onResult -> sent.add(command.commandId); onResult(result) },
        scheduler = { delay, action -> timers.add(now + delay to action) },
        clock = { now },
        retry = RetryPolicy(intervalMillis = 3_000L, limitMillis = 15_000L)
    )
    private val commands = MediaCommands(runtime, channel)

    private fun advanceTo(millis: Long) {
        now = millis
        while (true) {
            val due = timers.filter { it.first <= now }
            if (due.isEmpty()) return
            timers.removeAll(due)
            due.forEach { it.second() }
        }
    }

    private fun reading(playback: MediaPlayback, seconds: Double, title: String = "a") = MediaState(
        MediaPresence.VIDEO, playback, seconds, 600.0, PageMediaMetadata(title, "", "", null), emptySet(), "doc"
    )

    private fun read(state: MediaState) {
        channel.onReading(state)
        commands.onReading(state)
    }

    @Test
    fun aPauseOfPausedMediaIsConfirmedAtOnceAndFreesTheQueue() {
        read(reading(MediaPlayback.PAUSED, 5.6))
        commands.enqueue(Pause("app:1"))
        commands.enqueue(Play("app:2"))

        assertEquals("app:1" to CommandOutcome.CONFIRMED, ended.first())
        assertEquals(listOf("app:1", "app:2"), sent)
    }

    @Test
    fun aPlayOfPlayingMediaIsConfirmedAtOnce() {
        read(reading(MediaPlayback.PLAYING, 12.0))
        commands.enqueue(Play("app:1"))

        assertEquals(listOf("app:1" to CommandOutcome.CONFIRMED), ended)
    }

    @Test
    fun aSeekIsResentEachIntervalUntilThePositionReachesTheTarget() {
        commands.enqueue(SeekTo.to("app:1", 300))
        read(reading(MediaPlayback.PLAYING, 10.0))
        advanceTo(2_999L)
        assertEquals(1, sent.size)
        advanceTo(3_000L)
        assertEquals(2, sent.size)

        read(reading(MediaPlayback.PLAYING, 300.0))

        assertEquals(listOf("app:1" to CommandOutcome.CONFIRMED), ended)
        assertEquals(listOf(300.0), states.map { it.positionSeconds })
        assertEquals("app:1", states.single().commandId)
    }

    @Test
    fun nothingBehindTheSeekIsPublished() {
        commands.enqueue(SeekTo.to("app:1", 300))
        read(reading(MediaPlayback.PLAYING, 11.0))
        channel.onMediaElementEvent(MediaElementEvent.SEEKED, 11.0, "doc")

        assertTrue(states.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun aCommandThatNeverConfirmsExpiresAndPublishesTheRealState() {
        commands.enqueue(SeekTo.to("app:1", 300))
        read(reading(MediaPlayback.PLAYING, 40.0))

        advanceTo(15_000L)

        assertEquals(listOf("app:1" to CommandOutcome.EXPIRED), ended)
        assertEquals(40.0, states.single().positionSeconds, 0.0)
    }

    @Test
    fun theQueueRunsOneCommandAtATimeInOrder() {
        commands.enqueue(Play("app:1"))
        commands.enqueue(Pause("app:2"))
        assertEquals(listOf("app:1"), sent)

        read(reading(MediaPlayback.PLAYING, 1.0))
        assertEquals(listOf("app:1", "app:2"), sent)

        read(reading(MediaPlayback.PAUSED, 1.0))
        assertEquals(listOf("app:1" to CommandOutcome.CONFIRMED, "app:2" to CommandOutcome.CONFIRMED), ended)
    }

    @Test
    fun aSeekWaitingForMediaIsSentOnlyWhenMediaAppears() {
        commands.enqueue(SeekTo.to("app:1", 134, waitsForMedia = true))
        assertTrue(sent.isEmpty())

        read(reading(MediaPlayback.PLAYING, 0.0))

        assertEquals(listOf("app:1"), sent)
    }

    @Test
    fun aSkipIsNotResentOnceThePageTookIt() {
        read(reading(MediaPlayback.PLAYING, 5.0, title = "a"))
        commands.enqueue(SkipTrack.next("app:1"))
        advanceTo(6_000L)
        assertEquals(1, sent.size)

        read(reading(MediaPlayback.PLAYING, 0.0, title = "b"))

        assertEquals(listOf("app:1" to CommandOutcome.CONFIRMED), ended)
    }

    @Test
    fun aPendingSkipIsResent() {
        result = ApplyResult.PENDING
        commands.enqueue(SkipTrack.next("app:1"))

        advanceTo(3_000L)

        assertEquals(2, sent.size)
    }

    @Test
    fun aSeekByTargetsFromThePositionWhenItStarts() {
        read(reading(MediaPlayback.PLAYING, 100.0))
        commands.enqueue(SeekTo.by("app:1", 30))

        read(reading(MediaPlayback.PLAYING, 129.0))
        assertTrue(ended.isEmpty())
        read(reading(MediaPlayback.PLAYING, 130.0))

        assertEquals(listOf("app:1" to CommandOutcome.CONFIRMED), ended)
    }

    @Test
    fun clearingTheQueueEndsEveryCommand() {
        commands.enqueue(Play("app:1"))
        commands.enqueue(Pause("app:2"))

        commands.clear("test")

        assertEquals(setOf("app:1" to CommandOutcome.CANCELLED, "app:2" to CommandOutcome.CANCELLED), ended.toSet())
        advanceTo(15_000L)
        assertEquals(listOf("app:1"), sent)
    }

    @Test
    fun withoutCommandsTheStateIsPublishedOnceAndAttributedToTheRecentCommand() {
        channel.command("app:7")
        read(reading(MediaPlayback.PAUSED, 1.0))
        read(reading(MediaPlayback.PAUSED, 1.0))

        assertEquals(listOf("app:7"), states.map { it.commandId })
    }

    @Test
    fun anOldStateIsAttributedToANewId() {
        channel.command("app:7")
        now = 10_000L
        read(reading(MediaPlayback.PAUSED, 1.0))

        assertEquals("hyflex:1", states.single().commandId)
    }

    @Test
    fun noMediaIsNotPublishedUntilThereWasMedia() {
        read(MediaState.none("doc"))

        assertTrue(states.isEmpty())
    }

    @Test
    fun enterFullscreenIsResentUntilThePageReportsFullscreen() {
        commands.enqueue(Fullscreen.enter("car:1"))
        advanceTo(3_000L)
        assertEquals(2, sent.size)

        commands.onDisplay(PageDisplay.FULLSCREEN)

        assertEquals(listOf("car:1" to CommandOutcome.CONFIRMED), ended)
    }

    @Test
    fun enterFullscreenExpiresWhenThePageNeverGoesFullscreen() {
        commands.enqueue(Fullscreen.enter("car:1"))
        advanceTo(15_000L)

        assertEquals(listOf("car:1" to CommandOutcome.EXPIRED), ended)
    }

    @Test
    fun fullscreenWaitsInTheQueueBehindTheSeek() {
        commands.enqueue(SeekTo.to("app:1", 300))
        commands.enqueue(Fullscreen.enter("car:1"))
        read(reading(MediaPlayback.PLAYING, 10.0))
        assertEquals(listOf("app:1"), sent.distinct())

        read(reading(MediaPlayback.PLAYING, 300.0))

        assertEquals(listOf("app:1", "car:1"), sent.distinct())
    }

    @Test
    fun enterFullscreenOnAFullscreenPageEndsAtOnce() {
        commands.onDisplay(PageDisplay.FULLSCREEN)

        commands.enqueue(Fullscreen.enter("car:1"))

        assertEquals(listOf("car:1" to CommandOutcome.CONFIRMED), ended)
    }

    @Test
    fun onlyEnterFullscreenNeedsUserActivation() {
        assertTrue(Fullscreen.enter("car:1").needsUserActivation)
        assertEquals(false, Fullscreen.exit("car:2").needsUserActivation)
    }
}
