package me.matsumo.onenavi.core.navigation.server

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * server route response DTO の wire decode 契約テスト。
 */
class RouteApiDtosTest {

    /** JSON decode 用設定。 */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun `route enrichment fields を additive に decode する`() {
        val response = json.decodeFromString<RoutePlanResponseDto>(
            """
            {
              "candidates": [
                {
                  "routePackageId": "route-1",
                  "priority": "RECOMMENDED",
                  "mergedFromPriorities": ["RECOMMENDED"],
                  "geometry": [
                    {"latitude": 35.0, "longitude": 139.0},
                    {"latitude": 35.01, "longitude": 139.01}
                  ],
                  "polyline": "encoded",
                  "summary": {"durationSeconds": 600, "lengthMetres": 1000},
                  "roadSegments": [
                    {
                      "id": "road-1",
                      "startMeasureMetres": 0.0,
                      "endMeasureMetres": 1000.0,
                      "roadName": "テスト道路",
                      "routeNumber": "T1",
                      "source": "SERVER_ROUTE"
                    }
                  ],
                  "roadClassSegments": [
                    {
                      "id": "road-class-1",
                      "startMeasureMetres": 0.0,
                      "endMeasureMetres": 1000.0,
                      "roadClass": "HIGHWAY",
                      "hasToll": true,
                      "boundaryNames": ["テスト IC"],
                      "source": "SERVER_ROUTE"
                    },
                    {
                      "id": "road-class-2",
                      "startMeasureMetres": 1000.0,
                      "endMeasureMetres": 1200.0,
                      "roadClass": "ELEVATED",
                      "source": "SERVER_ROUTE"
                    }
                  ],
                  "lanes": [
                    {
                      "id": "lane-1",
                      "routeMeasureMetres": 500.0,
                      "lanes": [
                        {
                          "indications": ["straight"],
                          "valid": true,
                          "active": true,
                          "validIndication": "straight"
                        }
                      ],
                      "source": "SERVER_ROUTE"
                    }
                  ],
                  "destinations": [
                    {
                      "id": "destination-1",
                      "startMeasureMetres": 400.0,
                      "endMeasureMetres": 600.0,
                      "text": "テスト方面",
                      "source": "SERVER_ROUTE"
                    }
                  ],
                  "exits": [
                    {
                      "id": "exit-1",
                      "startMeasureMetres": 400.0,
                      "endMeasureMetres": 600.0,
                      "text": "1",
                      "source": "SERVER_ROUTE"
                    }
                  ],
                  "congestionSegments": [
                    {
                      "id": "congestion-1",
                      "startMeasureMetres": 0.0,
                      "endMeasureMetres": 1000.0,
                      "level": "CROWDED",
                      "source": "SERVER_ROUTE",
                      "transitDurationSeconds": 125
                    }
                  ],
                  "maneuvers": [
                    {
                      "id": "maneuver-1",
                      "type": "TURN",
                      "rawAction": "turn",
                      "routeMeasureMetres": 500.0
                    }
                  ]
                }
              ]
            }
            """.trimIndent(),
        )

        val candidate = response.candidates.single()
        val roadSegment = candidate.roadSegments.single()
        val roadClassSegments = candidate.roadClassSegments
        val laneGuidance = candidate.lanes.single()
        val destination = candidate.destinations.single()
        val exit = candidate.exits.single()
        val congestionSegment = candidate.congestionSegments.single()

        assertEquals("テスト道路", roadSegment.roadName)
        assertEquals("T1", roadSegment.routeNumber)
        assertEquals(RouteRoadClassDto.HIGHWAY, roadClassSegments.first().roadClass)
        assertEquals(true, roadClassSegments.first().hasToll)
        assertEquals(RouteRoadClassDto.UNKNOWN, roadClassSegments.last().roadClass)
        assertEquals("straight", laneGuidance.lanes.single().validIndication)
        assertEquals("テスト方面", destination.text)
        assertEquals("1", exit.text)
        assertEquals(125, congestionSegment.transitDurationSeconds)
    }

    @Test
    fun `route enrichment fields 欠損時は既定値で後方互換 decode する`() {
        val response = json.decodeFromString<RoutePlanResponseDto>(
            """
            {
              "candidates": [
                {
                  "routePackageId": "route-1",
                  "priority": "RECOMMENDED",
                  "mergedFromPriorities": ["RECOMMENDED"],
                  "geometry": [
                    {"latitude": 35.0, "longitude": 139.0},
                    {"latitude": 35.01, "longitude": 139.01}
                  ],
                  "polyline": "encoded",
                  "summary": {"durationSeconds": 600, "lengthMetres": 1000},
                  "congestionSegments": [
                    {
                      "id": "congestion-1",
                      "startMeasureMetres": 0.0,
                      "endMeasureMetres": 1000.0,
                      "level": "CROWDED",
                      "source": "SERVER_ROUTE"
                    }
                  ],
                  "maneuvers": [
                    {
                      "id": "maneuver-1",
                      "type": "TURN",
                      "rawAction": "turn",
                      "routeMeasureMetres": 500.0
                    }
                  ]
                }
              ]
            }
            """.trimIndent(),
        )

        val candidate = response.candidates.single()

        assertTrue(candidate.roadSegments.isEmpty())
        assertTrue(candidate.roadClassSegments.isEmpty())
        assertTrue(candidate.lanes.isEmpty())
        assertTrue(candidate.destinations.isEmpty())
        assertTrue(candidate.exits.isEmpty())
        assertNull(candidate.congestionSegments.single().transitDurationSeconds)
    }
}
