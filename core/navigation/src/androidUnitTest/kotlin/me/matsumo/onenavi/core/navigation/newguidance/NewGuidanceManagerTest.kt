package me.matsumo.onenavi.core.navigation.newguidance

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import me.matsumo.drive.supporter.api.guidance.domain.DsrRouteSummary
import me.matsumo.drive.supporter.api.guidance.domain.RouteGuidance
import me.matsumo.onenavi.core.datasource.location.UserLocation
import me.matsumo.onenavi.core.model.RoadClass
import me.matsumo.onenavi.core.model.RoadClassSegment
import me.matsumo.onenavi.core.model.RouteDetail
import me.matsumo.onenavi.core.model.RoutePoint
import me.matsumo.onenavi.core.navigation.extnav.ExtNavGuidanceTracker
import me.matsumo.onenavi.core.navigation.extnav.ExtNavRoutePayload
import me.matsumo.onenavi.core.navigation.extnav.ExtNavRouteRegistry
import me.matsumo.onenavi.core.navigation.newguidance.model.GuidanceEvent
import me.matsumo.onenavi.core.navigation.newguidance.model.GuidanceState
import me.matsumo.onenavi.core.navigation.newguidance.model.VehiclePositionSource
import me.matsumo.onenavi.core.navigation.tts.MilestoneAnnouncementProvider
import me.matsumo.onenavi.core.navigation.tts.OpeningAnnouncementProvider
import me.matsumo.onenavi.core.navigation.voice.VoiceAnnouncementOutputMode
import me.matsumo.onenavi.core.navigation.voice.VoiceAnnouncementOutputModeStore
import me.matsumo.onenavi.core.navigation.voice.config.VoiceAnnouncementCategoryGate
import me.matsumo.onenavi.core.navigation.voice.config.VoiceAnnouncementConfig
import me.matsumo.onenavi.core.navigation.voice.dispatch.VoiceAnnouncementContent
import me.matsumo.onenavi.core.navigation.voice.dispatch.VoiceAnnouncementContentRenderer
import me.matsumo.onenavi.core.navigation.voice.dispatch.VoiceAnnouncementDispatcher
import me.matsumo.onenavi.core.navigation.voice.plan.VoiceAnnouncementPlanBuilder
import me.matsumo.onenavi.core.navigation.voice.scheduler.VoiceAnnouncementController
import me.matsumo.onenavi.core.navigation.voice.scheduler.VoiceAnnouncementPrefetcher
import me.matsumo.onenavi.core.navigation.voice.scheduler.VoiceAnnouncementScheduler
import me.matsumo.onenavi.core.navigation.voice.scheduler.VoiceAnnouncementSpeechRunner
import me.matsumo.onenavi.core.navigation.voice.scheduler.VoiceTickFactory
import me.matsumo.onenavi.core.navigation.voice.selector.VoiceAnnouncementSelector
import me.matsumo.onenavi.core.navigation.voice.suppression.VoiceAnnouncementSelectionPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * [NewGuidanceManager] の state machine テスト。
 */
class NewGuidanceManagerTest {

    @Test
    fun `初期状態は Idle`() {
        val manager = NewGuidanceManager()

        assertEquals(GuidanceState.Idle, manager.state.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `startGuidance で Guiding になる`() = runTest {
        val manager = NewGuidanceManager(scope = this)
        val route = buildRoute()
        manager.startGuidance(route = route)
        runCurrent()

        val state = assertIs<GuidanceState.Guiding>(manager.state.value)
        assertEquals(route, state.route)
        assertEquals(route.distanceMeters.toInt(), state.progress.distanceRemainingMeters)
        assertEquals(route.durationSeconds.toInt(), state.progress.durationRemainingSeconds)
        assertEquals(route.origin, state.progress.snappedLocation)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `stopGuidance で Idle に戻る`() = runTest {
        val manager = NewGuidanceManager(scope = this)
        manager.startGuidance(route = buildRoute())
        runCurrent()
        manager.stopGuidance()

        assertEquals(GuidanceState.Idle, manager.state.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `stopGuidance で停止イベントを通知する`() = runTest {
        val manager = NewGuidanceManager(scope = this)
        val events = mutableListOf<GuidanceEvent>()
        val collectJob = launch {
            manager.events
                .take(1)
                .toList(events)
        }
        runCurrent()

        manager.startGuidance(route = buildRoute())
        manager.stopGuidance()
        collectJob.join()

        assertEquals(listOf<GuidanceEvent>(GuidanceEvent.Stopped), events)
    }

    @Test
    fun `release は二重呼び出しでも例外にならない`() {
        val manager = NewGuidanceManager()

        manager.release()
        manager.release()

        assertEquals(GuidanceState.Idle, manager.state.value)
    }

    @Test
    fun `voice output mode は通常 効果音のみ ミュートの順で循環する`() {
        val manager = NewGuidanceManager()

        manager.cycleVoiceOutputMode()
        assertEquals(VoiceAnnouncementOutputMode.CHIME_ONLY, manager.voiceOutputMode.value)

        manager.cycleVoiceOutputMode()
        assertEquals(VoiceAnnouncementOutputMode.MUTED, manager.voiceOutputMode.value)

        manager.cycleVoiceOutputMode()
        assertEquals(VoiceAnnouncementOutputMode.NORMAL, manager.voiceOutputMode.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `voice controller がある場合も output mode を委譲し通常へ戻す`() = runTest {
        val dispatcher = RecordingVoiceAnnouncementDispatcher()
        val voiceController = voiceControllerOf(dispatcher, this)
        val manager = NewGuidanceManager(
            voiceController = voiceController,
            scope = this,
        )

        manager.cycleVoiceOutputMode()

        assertEquals(VoiceAnnouncementOutputMode.CHIME_ONLY, manager.voiceOutputMode.value)
        assertEquals(1, dispatcher.clearPrefetchCount)

        manager.cycleVoiceOutputMode()

        assertEquals(VoiceAnnouncementOutputMode.MUTED, manager.voiceOutputMode.value)
        assertEquals(2, dispatcher.clearPrefetchCount)

        manager.startGuidance(route = buildRoute())
        runCurrent()

        assertEquals(VoiceAnnouncementOutputMode.NORMAL, manager.voiceOutputMode.value)
        assertEquals(3, dispatcher.clearPrefetchCount)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `startGuidance は voice output mode を通常に戻す`() = runTest {
        val manager = NewGuidanceManager(scope = this)
        manager.cycleVoiceOutputMode()

        manager.startGuidance(route = buildRoute())
        runCurrent()

        assertEquals(VoiceAnnouncementOutputMode.NORMAL, manager.voiceOutputMode.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `stopGuidance は voice output mode を通常に戻す`() = runTest {
        val manager = NewGuidanceManager(scope = this)
        manager.startGuidance(route = buildRoute())
        runCurrent()
        manager.cycleVoiceOutputMode()

        manager.stopGuidance()

        assertEquals(VoiceAnnouncementOutputMode.NORMAL, manager.voiceOutputMode.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `DR snapshot だけでは目的地到着と経由地通過を確定しない`() = runTest {
        val route = buildShortRouteWithWaypoint()
        val routeRegistry = ExtNavRouteRegistry()
        val tracker = ExtNavGuidanceTracker()
        routeRegistry.put(
            ExtNavRoutePayload(
                id = route.id,
                routeGuidance = buildRouteGuidance(),
            ),
        )
        val manager = NewGuidanceManager(
            routeRegistry = routeRegistry,
            guidanceTracker = tracker,
            scope = this,
        )
        val events = mutableListOf<GuidanceEvent>()
        val eventJob = launch {
            manager.events
                .take(1)
                .toList(events)
        }

        manager.startGuidance(route = route)
        runCurrent()
        tracker.onLocation(locationAt(route.origin, speedMps = 30f))
        runCurrent()
        tracker.advanceDeadReckoning(
            nowElapsedRealtimeNanos = 10L * NANOS_PER_SECOND,
            nowWallClockMillis = 10L * MILLIS_PER_SECOND,
        )
        runCurrent()

        val state = assertIs<GuidanceState.Guiding>(manager.state.value)
        assertEquals(route.intermediateWaypoints, state.route.intermediateWaypoints)
        assertEquals(VehiclePositionSource.DEAD_RECKONING, state.progress.positionSource)
        assertEquals(emptyList(), events)

        eventJob.cancel()
        manager.stopGuidance()
        runCurrent()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `初期進捗の currentRoadClass は route geometry の先頭 roadClassSegments から決まる`() = runTest {
        val route = buildHighwayRoute()
        val manager = NewGuidanceManager(scope = this)

        manager.startGuidance(route = route)
        runCurrent()

        val state = assertIs<GuidanceState.Guiding>(manager.state.value)
        assertEquals(RoadClass.HIGHWAY, state.progress.currentRoadClass)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `案内中に位置 tick を投入しても currentRoadClass は route geometry 由来のまま維持される`() = runTest {
        val route = buildHighwayRoute()
        val routeRegistry = ExtNavRouteRegistry()
        val tracker = ExtNavGuidanceTracker()
        routeRegistry.put(
            ExtNavRoutePayload(
                id = route.id,
                routeGuidance = buildRouteGuidance(),
            ),
        )
        val manager = NewGuidanceManager(
            routeRegistry = routeRegistry,
            guidanceTracker = tracker,
            scope = this,
        )

        manager.startGuidance(route = route)
        runCurrent()
        tracker.onLocation(locationAt(route.origin, speedMps = 30f))
        runCurrent()

        val state = assertIs<GuidanceState.Guiding>(manager.state.value)
        // 道路種別 API polling が行われていないため、route geometry 由来の HIGHWAY がそのまま維持される。
        assertEquals(RoadClass.HIGHWAY, state.progress.currentRoadClass)

        manager.stopGuidance()
        runCurrent()
    }

    private fun buildRoute(): RouteDetail {
        val origin = RoutePoint(latitude = 35.0, longitude = 139.0)
        val destination = RoutePoint(latitude = 35.5, longitude = 139.5)
        return RouteDetail(
            id = "route-0",
            origin = origin,
            destination = destination,
            intermediateWaypoints = persistentListOf(),
            geometry = persistentListOf(origin, destination),
            distanceMeters = 5_000.0,
            durationSeconds = 600.0,
            steps = persistentListOf(),
        )
    }

    private fun buildHighwayRoute(): RouteDetail {
        val origin = RoutePoint(latitude = 35.0, longitude = 139.0)
        val destination = RoutePoint(latitude = 35.5, longitude = 139.5)
        val geometry = persistentListOf(origin, destination)
        return RouteDetail(
            id = "route-highway",
            origin = origin,
            destination = destination,
            intermediateWaypoints = persistentListOf(),
            geometry = geometry,
            distanceMeters = 5_000.0,
            durationSeconds = 600.0,
            steps = persistentListOf(),
            roadClassSegments = persistentListOf(
                RoadClassSegment(
                    startPointIndex = 0,
                    endPointIndex = geometry.lastIndex,
                    roadClass = RoadClass.HIGHWAY,
                ),
            ),
        )
    }

    private fun buildShortRouteWithWaypoint(): RouteDetail {
        val origin = RoutePoint(latitude = 35.0, longitude = 139.0)
        val waypoint = RoutePoint(latitude = 35.0, longitude = 139.0005)
        val destination = RoutePoint(latitude = 35.0, longitude = 139.001)
        return RouteDetail(
            id = "route-short",
            origin = origin,
            destination = destination,
            intermediateWaypoints = persistentListOf(waypoint),
            geometry = listOf(origin, waypoint, destination).toImmutableList(),
            distanceMeters = 100.0,
            durationSeconds = 30.0,
            steps = persistentListOf(),
        )
    }

    private fun buildRouteGuidance(): RouteGuidance = RouteGuidance(
        index = 1,
        priority = null,
        summary = DsrRouteSummary(
            depth = 0,
            distanceMetres = 100,
            timeSeconds = 30,
            fuelLitres = 0f,
            tollYen = 0,
            tollDetails = persistentListOf(),
            streets = persistentListOf(),
            priority = 0,
            trafficCongestionAvoidanceRate = 0f,
        ),
        guidancePoints = persistentListOf(),
        intersections = persistentListOf(),
        imageIds = persistentListOf(),
        polyline = persistentListOf(),
        speedLimitSegments = persistentListOf(),
    )

    private fun locationAt(point: RoutePoint, speedMps: Float): UserLocation = UserLocation(
        latitude = point.latitude,
        longitude = point.longitude,
        bearingDegrees = null,
        speedMps = speedMps,
        accuracyMeters = 3f,
        timestampMillis = 0L,
        elapsedRealtimeNanos = 0L,
    )

    private fun voiceControllerOf(dispatcher: RecordingVoiceAnnouncementDispatcher, scope: CoroutineScope): VoiceAnnouncementController {
        val outputModeStore = VoiceAnnouncementOutputModeStore()
        val config = VoiceAnnouncementConfig()
        val contentRenderer = VoiceAnnouncementContentRenderer(
            categoryGateProvider = { VoiceAnnouncementCategoryGate.AllOn },
            outputModeProvider = { outputModeStore.mode.value },
        )
        val scheduler = VoiceAnnouncementScheduler(
            selector = VoiceAnnouncementSelector(config),
            policy = VoiceAnnouncementSelectionPolicy(),
            contentRenderer = contentRenderer,
            config = config,
        )
        val speechRunner = VoiceAnnouncementSpeechRunner(
            scheduler = scheduler,
            dispatcher = dispatcher,
            openingAnnouncementProvider = OpeningAnnouncementProvider {
                VoiceAnnouncementContent(ssml = "<speak>start</speak>", cue = null)
            },
            milestoneAnnouncementProvider = TestMilestoneAnnouncementProvider,
            outputModeProvider = { outputModeStore.mode.value },
            scope = scope,
        )
        val prefetcher = VoiceAnnouncementPrefetcher(
            contentRenderer = contentRenderer,
            dispatcher = dispatcher,
        )

        return VoiceAnnouncementController(
            planBuilder = VoiceAnnouncementPlanBuilder(),
            tickFactory = VoiceTickFactory(),
            speechRunner = speechRunner,
            prefetcher = prefetcher,
            config = config,
            outputModeStore = outputModeStore,
        )
    }

    /** テスト用の固定マイルストーン発話 provider。 */
    private object TestMilestoneAnnouncementProvider : MilestoneAnnouncementProvider {

        override suspend fun waypointApproach(): VoiceAnnouncementContent =
            VoiceAnnouncementContent(ssml = "<speak>waypoint</speak>", cue = null)

        override suspend fun destinationReached(): VoiceAnnouncementContent =
            VoiceAnnouncementContent(ssml = "<speak>destination</speak>", cue = null)
    }

    /** 先読み clear 呼び出しだけを観測するテスト用 dispatcher。 */
    private class RecordingVoiceAnnouncementDispatcher : VoiceAnnouncementDispatcher {

        var clearPrefetchCount = 0
            private set

        override suspend fun speak(content: VoiceAnnouncementContent) = Unit

        override fun clearPrefetch() {
            clearPrefetchCount += 1
        }
    }

    private companion object {

        /** 1 秒をミリ秒へ変換する係数。 */
        private const val MILLIS_PER_SECOND = 1_000L

        /** 1 秒をナノ秒へ変換する係数。 */
        private const val NANOS_PER_SECOND = 1_000_000_000L
    }
}
