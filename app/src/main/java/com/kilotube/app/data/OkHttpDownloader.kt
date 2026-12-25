package com.kilotube.app.data

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class OkHttpDownloader private constructor(
    val client: OkHttpClient
) : Downloader() {

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val requestBody = when {
            dataToSend != null -> dataToSend.toRequestBody()
            httpMethod.equals("POST", ignoreCase = true) ||
                httpMethod.equals("PUT", ignoreCase = true) ||
                httpMethod.equals("PATCH", ignoreCase = true) -> ByteArray(0).toRequestBody()
            else -> null
        }
        val requestBuilder = okhttp3.Request.Builder()
            .method(httpMethod, requestBody)
            .url(url)
            .header("User-Agent", USER_AGENT)

        for ((headerName, headerValues) in headers) {
            if (headerValues.size > 1) {
                requestBuilder.removeHeader(headerName)
                for (value in headerValues) {
                    requestBuilder.addHeader(headerName, value)
                }
            } else if (headerValues.size == 1) {
                requestBuilder.header(headerName, headerValues[0])
            }
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            if (response.code == 429) {
                throw ReCaptchaException("reCaptcha Challenge requested", url)
            }
            val bodyString = response.body?.string()
            val latestUrl = response.request.url.toString()
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                bodyString,
                latestUrl
            )
        }
    }

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

        private const val YOUTUBE_BASE_URL = "https://www.youtube.com"
        private val YOUTUBE_POST_BODY = byteArrayOf(0x78, 0x00)
        private val requestCounter = AtomicLong(0L)

        /**
         * Matches NewPipe's YoutubeHttpDataSource contract for /videoplayback URLs
         * to prevent HTTP 403 errors from googlevideo.com on regular VOD streams.
         */
        private val youtubePlaybackInterceptor = Interceptor { chain ->
            val original = chain.request()
            val url = original.url

            // Only rewrite query-param progressive VOD URLs ("/videoplayback?..."), NOT HLS path segments ("/videoplayback/id/...")
            if (url.encodedPath != "/videoplayback") {
                return@Interceptor chain.proceed(original)
            }

            val urlBuilder = url.newBuilder()
            if (url.queryParameter("rn") == null) {
                urlBuilder.addQueryParameter("rn", requestCounter.getAndIncrement().toString())
            }

            // Move HTTP Range header ("bytes=start-end") into YouTube's "&range=start-end" query param
            val rangeHeader = original.header("Range")
            var moveRangeToQuery = false
            if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=")) {
                val rangeValue = rangeHeader.removePrefix("bytes=").trim()
                if (rangeValue.isNotEmpty() && url.queryParameter("range") == null) {
                    urlBuilder.addQueryParameter("range", rangeValue)
                    moveRangeToQuery = true
                }
            }

            val newUrl = urlBuilder.build()
            val newUrlString = newUrl.toString()

            val builder = original.newBuilder()
                .url(newUrl)
                .header("TE", "trailers")
                .header("Accept-Encoding", "identity")

            if (moveRangeToQuery) {
                builder.removeHeader("Range")
            }

            if (YoutubeParsingHelper.isWebStreamingUrl(newUrlString)) {
                builder
                    .header("Origin", YOUTUBE_BASE_URL)
                    .header("Referer", YOUTUBE_BASE_URL)
                    .header("Sec-Fetch-Dest", "empty")
                    .header("Sec-Fetch-Mode", "cors")
                    .header("Sec-Fetch-Site", "cross-site")
            }

            if (YoutubeParsingHelper.isVisionOsStreamingUrl(newUrlString)) {
                builder.header("User-Agent", YoutubeParsingHelper.getVisionOsUserAgent(null))
            } else {
                builder.header("User-Agent", USER_AGENT)
            }

            // Modern YouTube videoplayback clients expect POST with the 2-byte sentinel body
            builder.post(YOUTUBE_POST_BODY.toRequestBody(contentType = null))

            val response = chain.proceed(builder.build())
            if (!response.isSuccessful) {
                val clientTag = newUrl.queryParameter("c") ?: "unknown"
                val itag = newUrl.queryParameter("itag") ?: "unknown"
                android.util.Log.w(
                    "KiloTubePlayer",
                    "videoplayback HTTP ${response.code} (c=$clientTag, itag=$itag, visionOs=${YoutubeParsingHelper.isVisionOsStreamingUrl(newUrlString)}, web=${YoutubeParsingHelper.isWebStreamingUrl(newUrlString)})"
                )
            }
            response
        }

        val sharedClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .readTimeout(30, TimeUnit.SECONDS)
                .connectTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }

        val playbackClient: OkHttpClient by lazy {
            sharedClient.newBuilder()
                .addInterceptor(youtubePlaybackInterceptor)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
        }

        val instance: OkHttpDownloader by lazy {
            OkHttpDownloader(sharedClient)
        }
    }
}
