package me.matsumo.onenavi.core.navigation.routecache

import kotlinx.serialization.Serializable
import me.matsumo.onenavi.core.model.CongestionSegment
import me.matsumo.onenavi.core.model.HighwayInfo
import me.matsumo.onenavi.core.model.RoadClassSegment
import me.matsumo.onenavi.core.model.RoadSegmentDistance
import me.matsumo.onenavi.core.model.RouteDetail
import me.matsumo.onenavi.core.model.RouteIncidentMarker
import me.matsumo.onenavi.core.model.RouteItem
import me.matsumo.onenavi.core.model.RoutePoint
import me.matsumo.onenavi.core.model.RoutePointEvent
import me.matsumo.onenavi.core.model.RouteResult
import me.matsumo.onenavi.core.model.RouteStepInfo
import me.matsumo.onenavi.core.model.RouteWaypoint
import me.matsumo.onenavi.core.model.TollSegmentFee

/**
 * ルート検索 JSON キャッシュのルート要素。
 *
 * @param schemaVersion JSON スキーマのバージョン
 * @param requestedAtEpochMillis 検索結果を保存した wall-clock 時刻
 * @param source 実際に検索へ使われた route source 名
 * @param input ルート検索の入力
 * @param result ルート検索の結果
 */
@Serializable
internal data class RouteSearchJsonCacheEntryDto(
    val schemaVersion: Int,
    val requestedAtEpochMillis: Long,
    val source: String,
    val input: RouteSearchJsonCacheInputDto,
    val result: RouteSearchJsonCacheResultDto,
)

/**
 * RouteDataSource.searchRoutes に渡された入力。
 *
 * @param origin 出発地
 * @param destination 目的地
 * @param intermediateWaypoints 経由地
 * @param originDirectionDegrees 出発地点での進行方向
 */
@Serializable
internal data class RouteSearchJsonCacheInputDto(
    val origin: RouteSearchJsonCachePointDto,
    val destination: RouteSearchJsonCachePointDto,
    val intermediateWaypoints: List<RouteSearchJsonCachePointDto>,
    val originDirectionDegrees: Int?,
)

/**
 * ルート検索の成功または失敗結果。
 *
 * @param status 成功または失敗を表す文字列
 * @param routes 成功時のルート候補一覧
 * @param failure 失敗時の例外情報
 */
@Serializable
internal data class RouteSearchJsonCacheResultDto(
    val status: String,
    val routes: List<RouteSearchJsonCacheRouteResultDto> = emptyList(),
    val failure: RouteSearchJsonCacheFailureDto? = null,
)

/**
 * Result failure の例外情報。
 *
 * @param type 例外クラス名
 * @param message 例外メッセージ
 * @param cause 原因例外
 */
@Serializable
internal data class RouteSearchJsonCacheFailureDto(
    val type: String,
    val message: String?,
    val cause: RouteSearchJsonCacheFailureDto? = null,
)

/**
 * 保存専用の RouteResult。
 *
 * @param item UI 表示用ルート情報
 * @param detail 案内用ルート詳細
 */
@Serializable
internal data class RouteSearchJsonCacheRouteResultDto(
    val item: RouteSearchJsonCacheRouteItemDto,
    val detail: RouteSearchJsonCacheRouteDetailDto,
)

/**
 * 保存専用の RouteItem。
 *
 * @param durationSeconds 所要時間
 * @param distanceMeters 距離
 * @param geometry ルート形状
 * @param viaRoadNames 経由道路名
 * @param hasTolls 有料道路を含むか
 * @param tollFee 有料道路料金
 * @param congestionSegments 渋滞区間
 * @param priorityLabel 表示用ルート種別
 */
@Serializable
internal data class RouteSearchJsonCacheRouteItemDto(
    val durationSeconds: Double,
    val distanceMeters: Double,
    val geometry: List<RouteSearchJsonCachePointDto>,
    val viaRoadNames: List<String>,
    val hasTolls: Boolean,
    val tollFee: Int?,
    val congestionSegments: List<RouteSearchJsonCacheCongestionSegmentDto>,
    val priorityLabel: String?,
)

/**
 * 保存専用の RouteDetail。
 *
 * @param id アプリ内で使うルート ID
 * @param origin 出発地
 * @param destination 目的地
 * @param intermediateWaypoints 経由地
 * @param geometry ルート形状
 * @param distanceMeters ルート全体の距離
 * @param durationSeconds ルート全体の所要時間
 * @param steps 案内ステップ
 * @param roadClassSegments 道路種別区間
 * @param congestionSegments 渋滞区間
 * @param pointEvents 地点イベント
 * @param priority ルート種別
 * @param priorityLabel 表示用ルート種別
 * @param tollFee 有料道路料金
 * @param tollDetails 有料道路料金内訳
 * @param roadSegments 道路別距離
 * @param routeWaypoints 表示用地点列
 * @param routeIncidents ルート上インシデント
 */
@Serializable
internal data class RouteSearchJsonCacheRouteDetailDto(
    val id: String,
    val origin: RouteSearchJsonCachePointDto,
    val destination: RouteSearchJsonCachePointDto,
    val intermediateWaypoints: List<RouteSearchJsonCachePointDto>,
    val geometry: List<RouteSearchJsonCachePointDto>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val steps: List<RouteSearchJsonCacheStepInfoDto>,
    val roadClassSegments: List<RouteSearchJsonCacheRoadClassSegmentDto>,
    val congestionSegments: List<RouteSearchJsonCacheCongestionSegmentDto>,
    val pointEvents: List<RouteSearchJsonCachePointEventDto>,
    val priority: String?,
    val priorityLabel: String?,
    val tollFee: Int?,
    val tollDetails: List<RouteSearchJsonCacheTollSegmentFeeDto>,
    val roadSegments: List<RouteSearchJsonCacheRoadSegmentDistanceDto>,
    val routeWaypoints: List<RouteSearchJsonCacheRouteWaypointDto>,
    val routeIncidents: List<RouteSearchJsonCacheIncidentMarkerDto>,
)

/**
 * 保存専用の緯度経度。
 *
 * @param latitude 緯度
 * @param longitude 経度
 */
@Serializable
internal data class RouteSearchJsonCachePointDto(
    val latitude: Double,
    val longitude: Double,
)

/**
 * 保存専用の案内ステップ。
 *
 * @param maneuverType マニューバ種別
 * @param modifier 方向修飾子
 * @param distanceFromPreviousMeters 前ステップからの距離
 * @param cumulativeDistanceMeters ルート開始からの累積距離
 * @param maneuverLocation マニューバ点
 * @param instruction 案内テキスト
 * @param roadName 道路名
 * @param roadRef 道路番号
 * @param highwayInfo 高速道路関連情報
 */
@Serializable
internal data class RouteSearchJsonCacheStepInfoDto(
    val maneuverType: String,
    val modifier: String?,
    val distanceFromPreviousMeters: Double,
    val cumulativeDistanceMeters: Double,
    val maneuverLocation: RouteSearchJsonCachePointDto?,
    val instruction: String,
    val roadName: String,
    val roadRef: String?,
    val highwayInfo: RouteSearchJsonCacheHighwayInfoDto?,
)

/**
 * 保存専用の高速道路関連情報。
 *
 * @param type 高速道路ポイント種別
 * @param name 地点名
 */
@Serializable
internal data class RouteSearchJsonCacheHighwayInfoDto(
    val type: String,
    val name: String,
)

/**
 * 保存専用の道路種別区間。
 *
 * @param startPointIndex 区間開始点の geometry index
 * @param endPointIndex 区間終了点の geometry index
 * @param roadClass 道路種別
 * @param entryInterchangeName 入口 IC / JCT 名
 * @param exitInterchangeName 出口 IC / JCT 名
 */
@Serializable
internal data class RouteSearchJsonCacheRoadClassSegmentDto(
    val startPointIndex: Int,
    val endPointIndex: Int,
    val roadClass: String,
    val entryInterchangeName: String?,
    val exitInterchangeName: String?,
)

/**
 * 保存専用の渋滞区間。
 *
 * @param startPolylinePointIndex 区間開始の geometry index
 * @param endPolylinePointIndex 区間終了の geometry index
 * @param severity 渋滞度合い
 * @param startDistanceMeters ルート始点から渋滞先頭までの距離
 * @param endDistanceMeters ルート始点から渋滞末尾までの距離
 * @param congestionDistanceMeters 渋滞区間長
 * @param transitMinutes 通過予想所要時間
 * @param trend 渋滞傾向
 * @param isIntermittent 断続渋滞を含むか
 * @param headPointName 渋滞先頭の地点名
 * @param headPointKana 渋滞先頭の読み
 * @param headRoadNumbering 渋滞先頭の路線番号
 * @param tailPointName 渋滞末尾の地点名
 * @param tailPointKana 渋滞末尾の読み
 * @param tailRoadNumbering 渋滞末尾の路線番号
 * @param source 渋滞区間の供給元
 */
@Serializable
internal data class RouteSearchJsonCacheCongestionSegmentDto(
    val startPolylinePointIndex: Int,
    val endPolylinePointIndex: Int,
    val severity: String,
    val startDistanceMeters: Double,
    val endDistanceMeters: Double,
    val congestionDistanceMeters: Double,
    val transitMinutes: Int?,
    val trend: String,
    val isIntermittent: Boolean,
    val headPointName: String?,
    val headPointKana: String?,
    val headRoadNumbering: String?,
    val tailPointName: String?,
    val tailPointKana: String?,
    val tailRoadNumbering: String?,
    val source: String,
)

/**
 * 保存専用の地点イベント。
 *
 * @param kind 地点イベント種別
 * @param location 地点座標
 * @param distanceFromStartMeters ルート始点からの累積距離
 * @param polylinePointIndex 対応する geometry index
 * @param sourceGuidancePointIndex 紐付く案内地点 index
 */
@Serializable
internal data class RouteSearchJsonCachePointEventDto(
    val kind: String,
    val location: RouteSearchJsonCachePointDto,
    val distanceFromStartMeters: Double,
    val polylinePointIndex: Int,
    val sourceGuidancePointIndex: Int?,
)

/**
 * 保存専用の有料道路料金内訳。
 *
 * @param roadName 道路名
 * @param amount 料金
 */
@Serializable
internal data class RouteSearchJsonCacheTollSegmentFeeDto(
    val roadName: String,
    val amount: Int,
)

/**
 * 保存専用の道路別距離。
 *
 * @param roadName 道路名
 * @param distanceMeters 距離
 */
@Serializable
internal data class RouteSearchJsonCacheRoadSegmentDistanceDto(
    val roadName: String,
    val distanceMeters: Int,
)

/**
 * 保存専用の表示用地点。
 *
 * @param kind 地点種別
 * @param name 地点名
 * @param latitude 緯度
 * @param longitude 経度
 */
@Serializable
internal data class RouteSearchJsonCacheRouteWaypointDto(
    val kind: String,
    val name: String?,
    val latitude: Double,
    val longitude: Double,
)

/**
 * 保存専用のルート上インシデント。
 *
 * @param category インシデント種別
 * @param coord 地点座標
 * @param displayText 表示用テキスト
 * @param distanceFromStartMeters ルート始点からの累積距離
 * @param polylinePointIndex 対応する geometry index
 * @param placeName 地点名
 * @param roadNumbering 路線番号
 */
@Serializable
internal data class RouteSearchJsonCacheIncidentMarkerDto(
    val category: String,
    val coord: RouteSearchJsonCachePointDto,
    val displayText: String,
    val distanceFromStartMeters: Double,
    val polylinePointIndex: Int,
    val placeName: String?,
    val roadNumbering: String?,
)

internal fun RouteSearchJsonCacheSearchInput.toDto(): RouteSearchJsonCacheInputDto {
    val origin = RouteSearchJsonCachePointDto(
        latitude = originLatitude,
        longitude = originLongitude,
    )
    val destination = RouteSearchJsonCachePointDto(
        latitude = destinationLatitude,
        longitude = destinationLongitude,
    )
    val intermediateWaypoints = intermediateWaypoints
        .map { waypoint -> waypoint.toDto() }

    return RouteSearchJsonCacheInputDto(
        origin = origin,
        destination = destination,
        intermediateWaypoints = intermediateWaypoints,
        originDirectionDegrees = originDirectionDegrees,
    )
}

internal fun Result<List<RouteResult>>.toRouteSearchJsonCacheResultDto(): RouteSearchJsonCacheResultDto {
    return fold(
        onSuccess = { routes -> routes.toSuccessResultDto() },
        onFailure = { error -> error.toFailureResultDto() },
    )
}

private fun List<RouteResult>.toSuccessResultDto(): RouteSearchJsonCacheResultDto {
    val routes = map { routeResult -> routeResult.toDto() }

    return RouteSearchJsonCacheResultDto(
        status = STATUS_SUCCESS,
        routes = routes,
    )
}

private fun Throwable.toFailureResultDto(): RouteSearchJsonCacheResultDto {
    return RouteSearchJsonCacheResultDto(
        status = STATUS_FAILURE,
        failure = toDto(),
    )
}

private fun Pair<Double, Double>.toDto(): RouteSearchJsonCachePointDto {
    return RouteSearchJsonCachePointDto(
        latitude = first,
        longitude = second,
    )
}

private fun RouteResult.toDto(): RouteSearchJsonCacheRouteResultDto {
    return RouteSearchJsonCacheRouteResultDto(
        item = item.toDto(),
        detail = detail.toDto(),
    )
}

private fun RouteItem.toDto(): RouteSearchJsonCacheRouteItemDto {
    return RouteSearchJsonCacheRouteItemDto(
        durationSeconds = durationSeconds,
        distanceMeters = distanceMeters,
        geometry = geometry.map { point -> point.toDto() },
        viaRoadNames = viaRoadNames.toList(),
        hasTolls = hasTolls,
        tollFee = tollFee,
        congestionSegments = congestionSegments.map { segment -> segment.toDto() },
        priorityLabel = priorityLabel,
    )
}

private fun RouteDetail.toDto(): RouteSearchJsonCacheRouteDetailDto {
    return RouteSearchJsonCacheRouteDetailDto(
        id = id,
        origin = origin.toDto(),
        destination = destination.toDto(),
        intermediateWaypoints = intermediateWaypoints.map { point -> point.toDto() },
        geometry = geometry.map { point -> point.toDto() },
        distanceMeters = distanceMeters,
        durationSeconds = durationSeconds,
        steps = steps.map { step -> step.toDto() },
        roadClassSegments = roadClassSegments.map { segment -> segment.toDto() },
        congestionSegments = congestionSegments.map { segment -> segment.toDto() },
        pointEvents = pointEvents.map { event -> event.toDto() },
        priority = priority?.name,
        priorityLabel = priority?.label,
        tollFee = tollFee,
        tollDetails = tollDetails.map { tollDetail -> tollDetail.toDto() },
        roadSegments = roadSegments.map { roadSegment -> roadSegment.toDto() },
        routeWaypoints = routeWaypoints.map { waypoint -> waypoint.toDto() },
        routeIncidents = routeIncidents.map { incident -> incident.toDto() },
    )
}

private fun RoutePoint.toDto(): RouteSearchJsonCachePointDto {
    return RouteSearchJsonCachePointDto(
        latitude = latitude,
        longitude = longitude,
    )
}

private fun RouteStepInfo.toDto(): RouteSearchJsonCacheStepInfoDto {
    return RouteSearchJsonCacheStepInfoDto(
        maneuverType = maneuverType.name,
        modifier = modifier?.name,
        distanceFromPreviousMeters = distanceFromPreviousMeters,
        cumulativeDistanceMeters = cumulativeDistanceMeters,
        maneuverLocation = maneuverLocation?.toDto(),
        instruction = instruction,
        roadName = roadName,
        roadRef = roadRef,
        highwayInfo = highwayInfo?.toDto(),
    )
}

private fun HighwayInfo.toDto(): RouteSearchJsonCacheHighwayInfoDto {
    return RouteSearchJsonCacheHighwayInfoDto(
        type = type.name,
        name = name,
    )
}

private fun RoadClassSegment.toDto(): RouteSearchJsonCacheRoadClassSegmentDto {
    return RouteSearchJsonCacheRoadClassSegmentDto(
        startPointIndex = startPointIndex,
        endPointIndex = endPointIndex,
        roadClass = roadClass.name,
        entryInterchangeName = entryInterchangeName,
        exitInterchangeName = exitInterchangeName,
    )
}

private fun CongestionSegment.toDto(): RouteSearchJsonCacheCongestionSegmentDto {
    return RouteSearchJsonCacheCongestionSegmentDto(
        startPolylinePointIndex = startPolylinePointIndex,
        endPolylinePointIndex = endPolylinePointIndex,
        severity = severity.name,
        startDistanceMeters = startDistanceMeters,
        endDistanceMeters = endDistanceMeters,
        congestionDistanceMeters = congestionDistanceMeters,
        transitMinutes = transitMinutes,
        trend = trend.name,
        isIntermittent = isIntermittent,
        headPointName = headPointName,
        headPointKana = headPointKana,
        headRoadNumbering = headRoadNumbering,
        tailPointName = tailPointName,
        tailPointKana = tailPointKana,
        tailRoadNumbering = tailRoadNumbering,
        source = source.name,
    )
}

private fun RoutePointEvent.toDto(): RouteSearchJsonCachePointEventDto {
    return RouteSearchJsonCachePointEventDto(
        kind = kind.name,
        location = location.toDto(),
        distanceFromStartMeters = distanceFromStartMeters,
        polylinePointIndex = polylinePointIndex,
        sourceGuidancePointIndex = sourceGuidancePointIndex,
    )
}

private fun TollSegmentFee.toDto(): RouteSearchJsonCacheTollSegmentFeeDto {
    return RouteSearchJsonCacheTollSegmentFeeDto(
        roadName = roadName,
        amount = amount,
    )
}

private fun RoadSegmentDistance.toDto(): RouteSearchJsonCacheRoadSegmentDistanceDto {
    return RouteSearchJsonCacheRoadSegmentDistanceDto(
        roadName = roadName,
        distanceMeters = distanceMeters,
    )
}

private fun RouteWaypoint.toDto(): RouteSearchJsonCacheRouteWaypointDto {
    return when (this) {
        is RouteWaypoint.CurrentLocation -> RouteSearchJsonCacheRouteWaypointDto(
            kind = ROUTE_WAYPOINT_KIND_CURRENT_LOCATION,
            name = null,
            latitude = latitude,
            longitude = longitude,
        )

        is RouteWaypoint.Place -> RouteSearchJsonCacheRouteWaypointDto(
            kind = ROUTE_WAYPOINT_KIND_PLACE,
            name = name,
            latitude = latitude,
            longitude = longitude,
        )
    }
}

private fun RouteIncidentMarker.toDto(): RouteSearchJsonCacheIncidentMarkerDto {
    return RouteSearchJsonCacheIncidentMarkerDto(
        category = category.name,
        coord = coord.toDto(),
        displayText = displayText,
        distanceFromStartMeters = distanceFromStartMeters,
        polylinePointIndex = polylinePointIndex,
        placeName = placeName,
        roadNumbering = roadNumbering,
    )
}

private fun Throwable.toDto(): RouteSearchJsonCacheFailureDto {
    return RouteSearchJsonCacheFailureDto(
        type = javaClass.name,
        message = message,
        cause = cause?.toDto(),
    )
}

/** 成功時 status の文字列。 */
private const val STATUS_SUCCESS = "success"

/** 失敗時 status の文字列。 */
private const val STATUS_FAILURE = "failure"

/** 現在地 waypoint を表す文字列。 */
private const val ROUTE_WAYPOINT_KIND_CURRENT_LOCATION = "current_location"

/** 任意地点 waypoint を表す文字列。 */
private const val ROUTE_WAYPOINT_KIND_PLACE = "place"
