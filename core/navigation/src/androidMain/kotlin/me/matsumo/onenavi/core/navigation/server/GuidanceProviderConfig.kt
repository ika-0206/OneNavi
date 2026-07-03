package me.matsumo.onenavi.core.navigation.server

import io.github.aakira.napier.Napier
import me.matsumo.onenavi.core.datasource.RouteDataSource
import me.matsumo.onenavi.core.model.RouteResult
import me.matsumo.onenavi.core.navigation.routecache.RouteSearchJsonCacheSearchInput
import me.matsumo.onenavi.core.navigation.routecache.RouteSearchJsonCacheSource
import me.matsumo.onenavi.core.navigation.routecache.RouteSearchJsonCacheWriter

/**
 * route source の移行段階。
 */
internal enum class GuidanceMigrationStage {
    /** server route API を shadow / rollback 可能な経路として接続する段階。 */
    S1,
}

/**
 * route source 選択の設定。
 *
 * @param stage route source の移行段階
 */
internal data class GuidanceProviderConfig(
    val stage: GuidanceMigrationStage = GuidanceMigrationStage.S1,
)

/**
 * 選択済みの route source。
 *
 * @param cacheSource JSON キャッシュへ保存する source 名
 * @param dataSource 実際に検索へ使う data source
 */
private data class SelectedRouteSource(
    val cacheSource: RouteSearchJsonCacheSource,
    val dataSource: RouteDataSource,
)

/**
 * 移行設定と runtime トグルに従って既存 source と server source を切り替える [RouteDataSource]。
 *
 * @param serverRouteEnabledProvider 開発者設定の server route トグルが ON かを毎回の探索時に返す
 * @param routeSearchJsonCacheEnabledProvider 開発者設定の route search JSON cache トグルが ON かを返す
 */
internal class GuidanceRouteDataSourceSelector(
    private val existingSource: RouteDataSource,
    private val serverSource: RouteDataSource,
    private val providerConfig: GuidanceProviderConfig,
    private val apiConfig: GuidanceApiConfig,
    private val serverRouteEnabledProvider: () -> Boolean,
    private val routeSearchJsonCacheWriter: RouteSearchJsonCacheWriter? = null,
    private val routeSearchJsonCacheEnabledProvider: () -> Boolean = { false },
) : RouteDataSource {

    override suspend fun searchRoutes(
        originLatitude: Double,
        originLongitude: Double,
        destinationLatitude: Double,
        destinationLongitude: Double,
        intermediateWaypoints: List<Pair<Double, Double>>,
        originDirectionDegrees: Int?,
    ): Result<List<RouteResult>> {
        val selectedSource = selectedSource()
        val result = selectedSource.dataSource.searchRoutes(
            originLatitude = originLatitude,
            originLongitude = originLongitude,
            destinationLatitude = destinationLatitude,
            destinationLongitude = destinationLongitude,
            intermediateWaypoints = intermediateWaypoints,
            originDirectionDegrees = originDirectionDegrees,
        )
        val input = RouteSearchJsonCacheSearchInput(
            originLatitude = originLatitude,
            originLongitude = originLongitude,
            destinationLatitude = destinationLatitude,
            destinationLongitude = destinationLongitude,
            intermediateWaypoints = intermediateWaypoints,
            originDirectionDegrees = originDirectionDegrees,
        )

        writeRouteSearchJsonCache(
            input = input,
            source = selectedSource.cacheSource,
            result = result,
        )

        return result
    }

    /**
     * 現在の設定で利用する source を返す。
     */
    private fun selectedSource(): SelectedRouteSource {
        val canUseServerSource = providerConfig.stage == GuidanceMigrationStage.S1
        val hasServerEndpoint = apiConfig.baseUrl.isNotBlank()
        val isEnabledByUser = serverRouteEnabledProvider()
        val shouldUseServerSource = canUseServerSource && hasServerEndpoint && isEnabledByUser

        return if (shouldUseServerSource) {
            SelectedRouteSource(
                cacheSource = RouteSearchJsonCacheSource.SERVER,
                dataSource = serverSource,
            )
        } else {
            SelectedRouteSource(
                cacheSource = RouteSearchJsonCacheSource.EXISTING,
                dataSource = existingSource,
            )
        }
    }

    /**
     * 有効化されている場合だけ route search JSON cache を保存する。
     */
    private suspend fun writeRouteSearchJsonCache(
        input: RouteSearchJsonCacheSearchInput,
        source: RouteSearchJsonCacheSource,
        result: Result<List<RouteResult>>,
    ) {
        val writer = routeSearchJsonCacheWriter ?: return

        runCatching {
            if (!routeSearchJsonCacheEnabledProvider()) return@runCatching

            writer.write(
                input = input,
                source = source,
                result = result,
            )
        }.onFailure { error ->
            Napier.w(tag = TAG, throwable = error) { "Failed to write route search JSON cache" }
        }
    }

    /** ログ出力で使う tag。 */
    private companion object {

        /** Napier の tag。 */
        const val TAG = "GuidanceRouteDataSourceSelector"
    }
}
