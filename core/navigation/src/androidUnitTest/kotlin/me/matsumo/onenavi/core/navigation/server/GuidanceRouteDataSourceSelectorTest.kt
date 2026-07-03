package me.matsumo.onenavi.core.navigation.server

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import me.matsumo.onenavi.core.datasource.RouteDataSource
import me.matsumo.onenavi.core.model.RouteDetail
import me.matsumo.onenavi.core.model.RouteItem
import me.matsumo.onenavi.core.model.RoutePoint
import me.matsumo.onenavi.core.model.RouteResult
import me.matsumo.onenavi.core.navigation.routecache.RouteSearchJsonCacheSearchInput
import me.matsumo.onenavi.core.navigation.routecache.RouteSearchJsonCacheSource
import me.matsumo.onenavi.core.navigation.routecache.RouteSearchJsonCacheWriter
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [GuidanceRouteDataSourceSelector] の rollback 選択テスト。
 */
class GuidanceRouteDataSourceSelectorTest {

    @Test
    fun `runtime トグルが OFF なら既存 source を使う`() = runTest {
        val existingSource = FakeRouteDataSource(routeId = "existing-route")
        val serverSource = FakeRouteDataSource(routeId = "server-route")
        val selector = GuidanceRouteDataSourceSelector(
            existingSource = existingSource,
            serverSource = serverSource,
            providerConfig = GuidanceProviderConfig(),
            apiConfig = GuidanceApiConfig(baseUrl = "https://route.example.test"),
            serverRouteEnabledProvider = { false },
        )

        val routes = selector.searchRoutes(
            originLatitude = 35.0,
            originLongitude = 139.0,
            destinationLatitude = 35.01,
            destinationLongitude = 139.01,
            intermediateWaypoints = emptyList(),
            originDirectionDegrees = null,
        ).getOrThrow()

        assertEquals("existing-route", routes.single().detail.id)
        assertEquals(1, existingSource.callCount)
        assertEquals(0, serverSource.callCount)
    }

    @Test
    fun `JSON cache 有効時は選択 source 名と result を writer に渡す`() = runTest {
        val existingSource = FakeRouteDataSource(routeId = "existing-route")
        val serverSource = FakeRouteDataSource(routeId = "server-route")
        val writer = FakeRouteSearchJsonCacheWriter()
        val selector = GuidanceRouteDataSourceSelector(
            existingSource = existingSource,
            serverSource = serverSource,
            providerConfig = GuidanceProviderConfig(stage = GuidanceMigrationStage.S1),
            apiConfig = GuidanceApiConfig(baseUrl = "https://route.example.test"),
            serverRouteEnabledProvider = { true },
            routeSearchJsonCacheWriter = writer,
            routeSearchJsonCacheEnabledProvider = { true },
        )

        val routes = selector.searchRoutes(
            originLatitude = 35.0,
            originLongitude = 139.0,
            destinationLatitude = 35.01,
            destinationLongitude = 139.01,
            intermediateWaypoints = listOf(35.005 to 139.005),
            originDirectionDegrees = 90,
        ).getOrThrow()

        assertEquals("server-route", routes.single().detail.id)
        assertEquals(1, writer.callCount)
        assertEquals(RouteSearchJsonCacheSource.SERVER, writer.source)
        assertEquals(35.0, writer.input?.originLatitude)
        assertEquals(90, writer.input?.originDirectionDegrees)
        assertEquals("server-route", writer.result?.getOrThrow()?.single()?.detail?.id)
    }

    @Test
    fun `JSON cache 有効時に server source が使えないなら existing source 名を writer に渡す`() = runTest {
        val existingSource = FakeRouteDataSource(routeId = "existing-route")
        val serverSource = FakeRouteDataSource(routeId = "server-route")
        val writer = FakeRouteSearchJsonCacheWriter()
        val selector = GuidanceRouteDataSourceSelector(
            existingSource = existingSource,
            serverSource = serverSource,
            providerConfig = GuidanceProviderConfig(stage = GuidanceMigrationStage.S1),
            apiConfig = GuidanceApiConfig(baseUrl = ""),
            serverRouteEnabledProvider = { true },
            routeSearchJsonCacheWriter = writer,
            routeSearchJsonCacheEnabledProvider = { true },
        )

        val routes = selector.searchRoutes(
            originLatitude = 35.0,
            originLongitude = 139.0,
            destinationLatitude = 35.01,
            destinationLongitude = 139.01,
            intermediateWaypoints = emptyList(),
            originDirectionDegrees = null,
        ).getOrThrow()

        assertEquals("existing-route", routes.single().detail.id)
        assertEquals(1, writer.callCount)
        assertEquals(RouteSearchJsonCacheSource.EXISTING, writer.source)
        assertEquals(1, existingSource.callCount)
        assertEquals(0, serverSource.callCount)
    }

    @Test
    fun `JSON cache 無効時は writer を呼ばない`() = runTest {
        val existingSource = FakeRouteDataSource(routeId = "existing-route")
        val serverSource = FakeRouteDataSource(routeId = "server-route")
        val writer = FakeRouteSearchJsonCacheWriter()
        val selector = GuidanceRouteDataSourceSelector(
            existingSource = existingSource,
            serverSource = serverSource,
            providerConfig = GuidanceProviderConfig(stage = GuidanceMigrationStage.S1),
            apiConfig = GuidanceApiConfig(baseUrl = "https://route.example.test"),
            serverRouteEnabledProvider = { true },
            routeSearchJsonCacheWriter = writer,
            routeSearchJsonCacheEnabledProvider = { false },
        )

        selector.searchRoutes(
            originLatitude = 35.0,
            originLongitude = 139.0,
            destinationLatitude = 35.01,
            destinationLongitude = 139.01,
            intermediateWaypoints = emptyList(),
            originDirectionDegrees = null,
        ).getOrThrow()

        assertEquals(0, writer.callCount)
    }

    @Test
    fun `JSON cache 保存失敗は searchRoutes の result に影響しない`() = runTest {
        val existingSource = FakeRouteDataSource(routeId = "existing-route")
        val serverSource = FakeRouteDataSource(routeId = "server-route")
        val writer = FakeRouteSearchJsonCacheWriter(error = IllegalStateException("write failed"))
        val selector = GuidanceRouteDataSourceSelector(
            existingSource = existingSource,
            serverSource = serverSource,
            providerConfig = GuidanceProviderConfig(stage = GuidanceMigrationStage.S1),
            apiConfig = GuidanceApiConfig(baseUrl = ""),
            serverRouteEnabledProvider = { true },
            routeSearchJsonCacheWriter = writer,
            routeSearchJsonCacheEnabledProvider = { true },
        )

        val routes = selector.searchRoutes(
            originLatitude = 35.0,
            originLongitude = 139.0,
            destinationLatitude = 35.01,
            destinationLongitude = 139.01,
            intermediateWaypoints = emptyList(),
            originDirectionDegrees = null,
        ).getOrThrow()

        assertEquals("existing-route", routes.single().detail.id)
        assertEquals(1, writer.callCount)
    }

    @Test
    fun `S1 かつ base URL nonblank かつ runtime トグル ON のときだけ server source を使う`() = runTest {
        val existingSource = FakeRouteDataSource(routeId = "existing-route")
        val serverSource = FakeRouteDataSource(routeId = "server-route")
        val selector = GuidanceRouteDataSourceSelector(
            existingSource = existingSource,
            serverSource = serverSource,
            providerConfig = GuidanceProviderConfig(stage = GuidanceMigrationStage.S1),
            apiConfig = GuidanceApiConfig(baseUrl = "https://route.example.test"),
            serverRouteEnabledProvider = { true },
        )

        val routes = selector.searchRoutes(
            originLatitude = 35.0,
            originLongitude = 139.0,
            destinationLatitude = 35.01,
            destinationLongitude = 139.01,
            intermediateWaypoints = emptyList(),
            originDirectionDegrees = null,
        ).getOrThrow()

        assertEquals("server-route", routes.single().detail.id)
        assertEquals(0, existingSource.callCount)
        assertEquals(1, serverSource.callCount)
    }

    @Test
    fun `base URL が空なら runtime トグル ON でも既存 source を使う`() = runTest {
        val existingSource = FakeRouteDataSource(routeId = "existing-route")
        val serverSource = FakeRouteDataSource(routeId = "server-route")
        val selector = GuidanceRouteDataSourceSelector(
            existingSource = existingSource,
            serverSource = serverSource,
            providerConfig = GuidanceProviderConfig(stage = GuidanceMigrationStage.S1),
            apiConfig = GuidanceApiConfig(baseUrl = ""),
            serverRouteEnabledProvider = { true },
        )

        val routes = selector.searchRoutes(
            originLatitude = 35.0,
            originLongitude = 139.0,
            destinationLatitude = 35.01,
            destinationLongitude = 139.01,
            intermediateWaypoints = emptyList(),
            originDirectionDegrees = null,
        ).getOrThrow()

        assertEquals("existing-route", routes.single().detail.id)
        assertEquals(1, existingSource.callCount)
        assertEquals(0, serverSource.callCount)
    }

    /**
     * 呼び出し回数を記録する route data source fake。
     */
    private class FakeRouteDataSource(
        private val routeId: String,
    ) : RouteDataSource {

        var callCount: Int = 0
            private set

        override suspend fun searchRoutes(
            originLatitude: Double,
            originLongitude: Double,
            destinationLatitude: Double,
            destinationLongitude: Double,
            intermediateWaypoints: List<Pair<Double, Double>>,
            originDirectionDegrees: Int?,
        ): Result<List<RouteResult>> {
            callCount += 1
            return Result.success(listOf(routeResult(routeId)))
        }

        private fun routeResult(routeId: String): RouteResult {
            val origin = RoutePoint(
                latitude = 35.0,
                longitude = 139.0,
            )
            val destination = RoutePoint(
                latitude = 35.01,
                longitude = 139.01,
            )
            val geometry = persistentListOf(origin, destination)
            val item = RouteItem(
                durationSeconds = 900.0,
                distanceMeters = 12_345.0,
                geometry = geometry,
                viaRoadNames = persistentListOf(),
                hasTolls = false,
            )
            val detail = RouteDetail(
                id = routeId,
                origin = origin,
                destination = destination,
                intermediateWaypoints = persistentListOf(),
                geometry = geometry,
                distanceMeters = 12_345.0,
                durationSeconds = 900.0,
                steps = persistentListOf(),
            )

            return RouteResult(
                item = item,
                detail = detail,
            )
        }
    }

    /**
     * 呼び出し内容を記録する route search JSON cache writer fake。
     */
    private class FakeRouteSearchJsonCacheWriter(
        private val error: Throwable? = null,
    ) : RouteSearchJsonCacheWriter {

        var callCount: Int = 0
            private set

        var input: RouteSearchJsonCacheSearchInput? = null
            private set

        var source: RouteSearchJsonCacheSource? = null
            private set

        var result: Result<List<RouteResult>>? = null
            private set

        override suspend fun write(
            input: RouteSearchJsonCacheSearchInput,
            source: RouteSearchJsonCacheSource,
            result: Result<List<RouteResult>>,
        ) {
            callCount += 1
            error?.let { currentError -> throw currentError }

            this.input = input
            this.source = source
            this.result = result
        }
    }
}
