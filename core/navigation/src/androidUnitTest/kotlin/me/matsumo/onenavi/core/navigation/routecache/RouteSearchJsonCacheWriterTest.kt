package me.matsumo.onenavi.core.navigation.routecache

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.matsumo.onenavi.core.common.formatter
import me.matsumo.onenavi.core.model.RouteDetail
import me.matsumo.onenavi.core.model.RouteItem
import me.matsumo.onenavi.core.model.RoutePoint
import me.matsumo.onenavi.core.model.RouteResult
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [FileRouteSearchJsonCacheWriter] の JSON 出力テスト。
 */
class RouteSearchJsonCacheWriterTest {

    /** JSON assertion 用 parser。 */
    private val json = Json {
        ignoreUnknownKeys = true
    }

    @Test
    fun `成功 result を pretty JSON として保存する`() = runTest {
        withWriter { writer, directory ->
            writer.write(
                input = searchInput(),
                source = RouteSearchJsonCacheSource.SERVER,
                result = Result.success(listOf(routeResult(routeId = "server-route"))),
            )

            val file = directory.listFiles().orEmpty().single()
            val content = file.readText()
            val entry = json.parseToJsonElement(content).jsonObject
            val input = entry.getValue("input").jsonObject
            val result = entry.getValue("result").jsonObject
            val route = result.getValue("routes").jsonArray.single().jsonObject

            assertTrue(content.contains("\n    \"schemaVersion\""))
            assertEquals("route-search-19700101T000001.234Z.json", file.name)
            assertEquals(1, entry.getValue("schemaVersion").jsonPrimitive.int)
            assertEquals("server", entry.getValue("source").jsonPrimitive.content)
            assertEquals(
                35.0,
                input.getValue("origin").jsonObject.getValue("latitude").jsonPrimitive.content.toDouble(),
            )
            assertEquals(90, input.getValue("originDirectionDegrees").jsonPrimitive.int)
            assertEquals("success", result.getValue("status").jsonPrimitive.content)
            assertEquals("server-route", route.getValue("detail").jsonObject.getValue("id").jsonPrimitive.content)
        }
    }

    @Test
    fun `失敗 result は例外情報を保存する`() = runTest {
        withWriter { writer, directory ->
            val error = IllegalStateException("outer", IllegalArgumentException("inner"))

            writer.write(
                input = searchInput(),
                source = RouteSearchJsonCacheSource.EXISTING,
                result = Result.failure(error),
            )

            val content = directory.listFiles().orEmpty().single().readText()
            val result = json.parseToJsonElement(content).jsonObject.getValue("result").jsonObject
            val failure = result.getValue("failure").jsonObject
            val cause = failure.getValue("cause").jsonObject

            assertEquals("failure", result.getValue("status").jsonPrimitive.content)
            assertEquals(0, result.getValue("routes").jsonArray.size)
            assertEquals("java.lang.IllegalStateException", failure.getValue("type").jsonPrimitive.content)
            assertEquals("outer", failure.getValue("message").jsonPrimitive.content)
            assertEquals("java.lang.IllegalArgumentException", cause.getValue("type").jsonPrimitive.content)
            assertEquals("inner", cause.getValue("message").jsonPrimitive.content)
        }
    }

    @Test
    fun `同じ日時キーでも一意なファイル名で保存する`() = runTest {
        withWriter { writer, directory ->
            val input = searchInput()
            val result = Result.success(listOf(routeResult(routeId = "route")))

            writer.write(
                input = input,
                source = RouteSearchJsonCacheSource.EXISTING,
                result = result,
            )
            writer.write(
                input = input,
                source = RouteSearchJsonCacheSource.EXISTING,
                result = result,
            )

            val fileNames = directory.listFiles().orEmpty()
                .map { file -> file.name }
                .sorted()

            assertEquals(
                listOf(
                    "route-search-19700101T000001.234Z-001.json",
                    "route-search-19700101T000001.234Z.json",
                ),
                fileNames,
            )
        }
    }

    private suspend fun withWriter(
        block: suspend (FileRouteSearchJsonCacheWriter, File) -> Unit,
    ) {
        val directory = Files.createTempDirectory("route-search-json-cache-test").toFile()
        val writer = FileRouteSearchJsonCacheWriter(
            directory = directory,
            formatter = formatter,
            ioDispatcher = Dispatchers.Unconfined,
            currentTimeMillisProvider = { FIXED_TIME_MILLIS },
        )

        try {
            block(writer, directory)
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun searchInput(): RouteSearchJsonCacheSearchInput {
        return RouteSearchJsonCacheSearchInput(
            originLatitude = 35.0,
            originLongitude = 139.0,
            destinationLatitude = 35.01,
            destinationLongitude = 139.01,
            intermediateWaypoints = listOf(35.005 to 139.005),
            originDirectionDegrees = 90,
        )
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

    /** 固定テスト時刻。 */
    private companion object {

        /** 1970-01-01T00:00:01.234Z。 */
        const val FIXED_TIME_MILLIS = 1_234L
    }
}
