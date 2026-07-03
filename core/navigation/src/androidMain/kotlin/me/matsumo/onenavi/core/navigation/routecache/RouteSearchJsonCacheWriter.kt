package me.matsumo.onenavi.core.navigation.routecache

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import me.matsumo.onenavi.core.model.RouteResult
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * ルート検索結果 JSON キャッシュの保存処理。
 */
internal interface RouteSearchJsonCacheWriter {

    /**
     * ルート検索の入力と結果を JSON として保存する。
     *
     * @param input ルート検索の入力
     * @param source 実際に検索へ使われた route source
     * @param result ルート検索の結果
     */
    suspend fun write(
        input: RouteSearchJsonCacheSearchInput,
        source: RouteSearchJsonCacheSource,
        result: Result<List<RouteResult>>,
    )
}

/**
 * cacheDir 配下の専用ディレクトリへ JSON ファイルを書き出す [RouteSearchJsonCacheWriter]。
 *
 * @param directory JSON を保存するディレクトリ
 * @param formatter JSON の encoder
 * @param ioDispatcher ファイル I/O に使う dispatcher
 * @param currentTimeMillisProvider 現在時刻を返す provider
 */
internal class FileRouteSearchJsonCacheWriter(
    private val directory: File,
    private val formatter: Json,
    private val ioDispatcher: CoroutineDispatcher,
    private val currentTimeMillisProvider: () -> Long = System::currentTimeMillis,
) : RouteSearchJsonCacheWriter {

    override suspend fun write(
        input: RouteSearchJsonCacheSearchInput,
        source: RouteSearchJsonCacheSource,
        result: Result<List<RouteResult>>,
    ) = withContext(ioDispatcher) {
        val requestedAtEpochMillis = currentTimeMillisProvider()
        val entry = RouteSearchJsonCacheEntryDto(
            schemaVersion = SCHEMA_VERSION,
            requestedAtEpochMillis = requestedAtEpochMillis,
            source = source.serializedName,
            input = input.toDto(),
            result = result.toRouteSearchJsonCacheResultDto(),
        )
        val content = formatter.encodeToString(entry)

        if (!directory.exists()) directory.mkdirs()
        if (!directory.isDirectory) return@withContext

        val fileKey = fileKeyOf(requestedAtEpochMillis)
        val targetFile = createUniqueFile(fileKey)
        targetFile.writeText(content, Charsets.UTF_8)
    }

    /**
     * 同一 millisecond に複数保存された場合も衝突しない JSON ファイルを作る。
     */
    private fun createUniqueFile(fileKey: String): File {
        repeat(MAX_FILE_NAME_ATTEMPTS) { attemptIndex ->
            val suffix = if (attemptIndex == 0) "" else "-${attemptIndex.toString().padStart(3, '0')}"
            val file = directory.resolve("$fileKey$suffix$FILE_EXTENSION")

            if (file.createNewFile()) return file
        }

        return File.createTempFile("$fileKey-", FILE_EXTENSION, directory)
    }

    /** epoch millis をファイル名用の日付キーへ変換する。 */
    private fun fileKeyOf(epochMillis: Long): String {
        val formatter = SimpleDateFormat(FILE_KEY_PATTERN, Locale.US)
        formatter.timeZone = TimeZone.getTimeZone(FILE_KEY_TIME_ZONE)

        return "$FILE_KEY_PREFIX${formatter.format(Date(epochMillis))}"
    }

    /** ファイルキャッシュで使う定数定義。 */
    companion object {

        /** Android cacheDir 配下の保存ディレクトリ名。 */
        const val DIRECTORY_NAME = "route-search-json-cache"

        /** JSON スキーマのバージョン。 */
        private const val SCHEMA_VERSION = 1

        /** ファイル名の prefix。 */
        private const val FILE_KEY_PREFIX = "route-search-"

        /** ファイル名に使う UTC 日付形式。 */
        private const val FILE_KEY_PATTERN = "yyyyMMdd'T'HHmmss.SSS'Z'"

        /** ファイル名に使う timezone。 */
        private const val FILE_KEY_TIME_ZONE = "UTC"

        /** JSON ファイル拡張子。 */
        private const val FILE_EXTENSION = ".json"

        /** 同一時刻キーで試行するファイル名の最大数。 */
        private const val MAX_FILE_NAME_ATTEMPTS = 1_000
    }
}

/**
 * ルート検索 JSON キャッシュに保存する検索入力。
 *
 * @param originLatitude 出発地の緯度
 * @param originLongitude 出発地の経度
 * @param destinationLatitude 目的地の緯度
 * @param destinationLongitude 目的地の経度
 * @param intermediateWaypoints 経由地
 * @param originDirectionDegrees 出発地点での進行方向
 */
internal data class RouteSearchJsonCacheSearchInput(
    val originLatitude: Double,
    val originLongitude: Double,
    val destinationLatitude: Double,
    val destinationLongitude: Double,
    val intermediateWaypoints: List<Pair<Double, Double>>,
    val originDirectionDegrees: Int?,
)

/**
 * ルート検索 JSON キャッシュへ保存する中立な route source 名。
 *
 * @param serializedName JSON へ保存する source 名
 */
internal enum class RouteSearchJsonCacheSource(
    val serializedName: String,
) {
    /** 既存 route source。 */
    EXISTING("existing"),

    /** server route source。 */
    SERVER("server"),
}
