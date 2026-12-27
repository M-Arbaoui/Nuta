package com.music.bitchord.playback.cast

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import com.music.bitchord.data.Http
import com.music.bitchord.data.innertube.PlayerClient
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondOutputStream
import io.ktor.server.routing.get
import io.ktor.server.routing.head
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import java.io.OutputStream
import java.net.Inet4Address
import java.security.SecureRandom
import java.util.Collections
import java.util.LinkedHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * This phone as the byte server for a Cast receiver.
 *
 * A googlevideo link cannot be handed to a receiver. It is minted for one
 * client and 403s a fetch that does not look like that client (see
 * [PlayerClient.mediaHeaders]); a continuous GET of it is paced down to
 * roughly playback speed; and it is tied to the connection context of the
 * request that produced it. The receiver has none of that: it is a stock
 * player on another machine, and all it can do is open a URL.
 *
 * So the phone opens it instead, with everything the app already knows how to
 * do, and re-serves the bytes on the LAN: a plain HTTP URL, `Range` support,
 * and a content type a receiver plays. Each track gets its own ticket, good
 * for as long as the cast session lasts, and a link that goes stale is
 * re-resolved rather than served.
 *
 * Nothing on this network can pull a stream without the token in the path,
 * and the socket is bound to the LAN address itself rather than every
 * interface. The server exists only while a cast session does: see
 * [CastProxyService].
 */
object CastProxy {
    private const val TAG = "BitChordCast"

    /** Where the tickets are served from, under the token. */
    private const val PATH = "cast"

    /** Tickets kept at once: the receiver holds four tracks and replays a few. */
    private const val KEEP = 16

    /** Ports tried in order, the first free one winning; 0 lets the system pick. */
    private val PORTS = intArrayOf(8477, 8478, 8479)

    private const val BUFFER_BYTES = 64 * 1024

    /** A stream the receiver can be handed: a URL and what it holds. */
    class Remote(val url: String, val headers: Map<String, String>, val mimeType: String)

    /**
     * One track the receiver may ask for, by [key].
     *
     * [local] is a file on this phone; [remote] mints a fresh link, called
     * again when the one in [link] stops being accepted. One of them is
     * always there.
     */
    class Ticket internal constructor(
        val key: String,
        val mediaId: String,
        internal val local: Uri?,
        internal val remote: (suspend () -> Remote?)?,
        mimeType: String,
    ) {
        @Volatile
        internal var mimeType: String = mimeType

        @Volatile
        internal var link: Remote? = null

        /** Total length once known; -1 until then, and for an unstated one. */
        @Volatile
        internal var length: Long = -1L
    }

    private var server: EmbeddedServer<*, *>? = null
    private var port = 0
    private var host: String? = null
    private var token: String? = null
    private var app: Context? = null

    private val random = SecureRandom()

    /** Held while the server is brought up, so two tracks cannot start two of them. */
    private val starting = Mutex()

    private val tickets = Collections.synchronizedMap(
        object : LinkedHashMap<String, Ticket>() {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Ticket>?) = size > KEEP
        },
    )

    /**
     * A [CastStream] the receiver can play for [mediaId], or null when this
     * phone has no way to serve it — no LAN to serve on, or nothing to serve.
     *
     * [local] is a file already on this phone; otherwise [remote] is asked
     * for the bytes, once now so that a track nothing can serve is refused
     * before the receiver is asked to play it, and again whenever the link it
     * holds is refused.
     */
    suspend fun serve(
        context: Context,
        mediaId: String,
        local: Uri?,
        mimeType: String,
        remote: (suspend () -> Remote?)?,
        first: Remote? = null,
    ): CastStream? {
        app = context.applicationContext
        if (server == null) {
            val listening = starting.withLock { server != null || start() }
            if (!listening) return null
        }
        val address = host ?: return null
        val live = port
        val secret = token ?: return null
        if (live == 0) return null

        val link = if (local != null) null else (first ?: remote?.invoke() ?: return null)
        val key = newKey()
        val ticket = Ticket(key, mediaId, local, remote, link?.mimeType ?: mimeType)
        ticket.link = link
        tickets[key] = ticket
        Log.d(TAG, "serving ${ticket.mediaId} for cast at $address:$live")
        return CastStream("http://$address:$live/$PATH/$secret/$key", ticket.mimeType)
    }

    /** Closes the server and forgets every ticket. */
    fun end() {
        tickets.clear()
        val stopping = server
        server = null
        port = 0
        host = null
        token = null
        runCatching { stopping?.stop(500, 1_500) }
    }

    // ---- server -------------------------------------------------------------

    private suspend fun start(): Boolean {
        val context = app ?: return false
        val address = lanAddress(context) ?: run {
            Log.i(TAG, "no LAN address to serve a cast receiver from")
            return false
        }
        val secret = newKey()
        val candidates = PORTS.filter(::portFree) + 0
        val started = candidates.firstNotNullOfOrNull { candidate ->
            runCatching {
                embeddedServer(CIO, port = candidate, host = address) {
                    routing {
                        route("/$PATH/{token}/{key}") {
                            get { call.answer(head = false) }
                            head { call.answer(head = true) }
                        }
                    }
                }.also { it.start(wait = false) }
            }.onFailure { Log.w(TAG, "cast proxy on port $candidate: ${it.message}") }.getOrNull()
        }
        if (started == null) {
            Log.w(TAG, "cast proxy could not listen on any port")
            return false
        }
        val resolved = started.engine.resolvedConnectors().firstOrNull()?.port ?: 0
        server = started
        host = address
        port = resolved
        token = secret
        Log.i(TAG, "cast proxy listening on $address:$resolved")
        return resolved != 0
    }

    /**
     * The phone's own address on the network a receiver could be reached on,
     * or null when there is no such network — a mobile connection alone
     * cannot serve a television.
     */
    private fun lanAddress(context: Context): String? {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = manager.activeNetwork ?: return null
        val caps = manager.getNetworkCapabilities(network) ?: return null
        val wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val wired = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        if (!wifi && !wired) return null
        val link = manager.getLinkProperties(network) ?: return null
        return link.linkAddresses
            .map { it.address }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress
    }

    /** Whether [port] can be listened on right now. */
    private fun portFree(port: Int): Boolean = runCatching {
        java.net.ServerSocket().use { it.bind(java.net.InetSocketAddress(port)) }
    }.isSuccess

    private fun newKey(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    // ---- the request --------------------------------------------------------

    private suspend fun ApplicationCall.answer(head: Boolean) {
        val secret = token
        val asked = parameters["token"]
        val key = parameters["key"]
        if (secret == null || asked != secret || key == null) {
            respond(HttpStatusCode.NotFound, null)
            return
        }
        val ticket = tickets[key] ?: run {
            respond(HttpStatusCode.NotFound, null)
            return
        }

        val total = lengthOf(ticket)
        // A range is only answered when the length is known: without it there
        // is no Content-Range to state, and an unmeasured file is served whole.
        val wanted = parseRange(request.headers[HttpHeaders.Range], total).takeIf { total > 0 }
        val start = wanted?.first ?: 0L
        val end = wanted?.last ?: if (total > 0) total - 1 else Long.MAX_VALUE
        if (total > 0 && start > end) {
            response.header(HttpHeaders.ContentRange, "bytes */$total")
            respond(HttpStatusCode.RequestedRangeNotSatisfiable, null)
            return
        }

        val length = if (total > 0) end - start + 1 else null
        response.header(HttpHeaders.AcceptRanges, "bytes")
        if (wanted != null) {
            response.header(HttpHeaders.ContentRange, "bytes $start-$end/$total")
        }
        val status = if (wanted != null) HttpStatusCode.PartialContent else HttpStatusCode.OK

        if (head) {
            // The length and the type, and nothing written: a player asking
            // what is there gets the same answer a read would have begun with.
            respondOutputStream(
                contentType = ContentType.parse(ticket.mimeType),
                status = status,
                contentLength = length,
            ) { }
            return
        }

        respondOutputStream(
            contentType = ContentType.parse(ticket.mimeType),
            status = status,
            contentLength = length,
        ) {
            val out = this
            withContext(Dispatchers.IO) { pump(out, ticket, start, end) }
        }
    }

    /** `bytes=start-end`, `bytes=start-`, or null when the whole thing was asked for. */
    private fun parseRange(header: String?, total: Long): LongRange? {
        if (header == null) return null
        val spec = header.removePrefix("bytes=").substringBefore(',').trim()
        if (spec.isEmpty()) return null
        val from = spec.substringBefore('-').trim().toLongOrNull()
        val to = spec.substringAfter('-', "").trim()
        // A suffix range ("bytes=-5000") is the last bytes; nothing here asks
        // for one, and a receiver that did would be answered from the whole
        // file's tail.
        if (from == null) {
            val tail = to.toLongOrNull() ?: return null
            if (total <= 0 || tail <= 0) return null
            return (total - tail).coerceAtLeast(0L)..(total - 1)
        }
        val last = to.toLongOrNull()?.takeIf { it >= from } ?: if (total > 0) total - 1 else Long.MAX_VALUE
        return from..(if (total > 0) minOf(last, total - 1) else last)
    }

    /**
     * Writes [start]..[endInclusive] of [ticket] to [out].
     *
     * A local file is copied. A remote one is fetched in bounded ranges — the
     * same reason [ChunkedDataSource][com.music.bitchord.playback.ChunkedDataSource]
     * exists: googlevideo paces a continuous response to about playback speed
     * and serves the same bytes at line rate when asked for as ranges. A
     * refusal on the first range is taken as a dead link and replaced once.
     */
    private suspend fun pump(out: OutputStream, ticket: Ticket, start: Long, endInclusive: Long) {
        val local = ticket.local
        if (local != null) {
            copyLocal(out, local, start, endInclusive)
            return
        }
        var at = start
        var link = ticket.link ?: refresh(ticket) ?: return
        var replaced = false
        while (endInclusive == Long.MAX_VALUE || at <= endInclusive) {
            val span = if (endInclusive == Long.MAX_VALUE) {
                Long.MAX_VALUE
            } else {
                minOf(endInclusive - at + 1, PlayerClient.rangeBytesFor(link.url))
            }
            val chunkEnd = if (span == Long.MAX_VALUE) null else at + span - 1
            val response = openRange(link, at, chunkEnd)
            if (response == null) {
                if (replaced) return
                replaced = true
                link = refresh(ticket) ?: return
                continue
            }
            var wrote = 0L
            response.use { r ->
                val body = r.body
                if (body != null) {
                    val input = body.byteStream()
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        val room = if (endInclusive == Long.MAX_VALUE) {
                            read
                        } else {
                            (endInclusive - at - wrote + 1).coerceAtMost(read.toLong()).toInt()
                        }
                        if (room <= 0) break
                        out.write(buffer, 0, room)
                        wrote += room
                        if (endInclusive != Long.MAX_VALUE && at + wrote - 1 >= endInclusive) break
                    }
                }
            }
            out.flush()
            if (wrote == 0L) return
            at += wrote
            if (span == Long.MAX_VALUE) return
        }
    }

    private fun copyLocal(out: OutputStream, uri: Uri, start: Long, endInclusive: Long) {
        val resolver = app?.contentResolver ?: return
        val input = runCatching { resolver.openInputStream(uri) }.getOrNull() ?: return
        input.use { source ->
            var skipped = 0L
            while (skipped < start) {
                val moved = source.skip(start - skipped)
                if (moved <= 0) return
                skipped += moved
            }
            val buffer = ByteArray(BUFFER_BYTES)
            var written = 0L
            while (true) {
                val read = source.read(buffer)
                if (read == -1) break
                val room = if (endInclusive == Long.MAX_VALUE) {
                    read
                } else {
                    (endInclusive - start - written + 1).coerceAtMost(read.toLong()).toInt()
                }
                if (room <= 0) break
                out.write(buffer, 0, room)
                written += room
                if (endInclusive != Long.MAX_VALUE && start + written - 1 >= endInclusive) break
            }
            out.flush()
        }
    }

    private fun openRange(link: Remote, start: Long, endInclusive: Long?): okhttp3.Response? {
        val request = Request.Builder()
            .url(link.url)
            .apply { link.headers.forEach { (name, value) -> header(name, value) } }
            .header("Range", "bytes=$start-${endInclusive ?: ""}")
            .build()
        val response = runCatching { Http.client.newCall(request).execute() }.getOrNull() ?: return null
        if (!response.isSuccessful) {
            Log.w(TAG, "cast fetch refused: ${response.code}")
            response.close()
            return null
        }
        return response
    }

    private suspend fun refresh(ticket: Ticket): Remote? {
        val mint = ticket.remote ?: return null
        val next = mint() ?: return null
        ticket.link = next
        ticket.mimeType = next.mimeType
        return next
    }

    // ---- length -------------------------------------------------------------

    private suspend fun lengthOf(ticket: Ticket): Long {
        ticket.length.takeIf { it >= 0 }?.let { return it }
        val local = ticket.local
        val total = if (local != null) localLength(local) else remoteLength(ticket)
        ticket.length = total
        return total
    }

    private fun localLength(uri: Uri): Long = runCatching {
        app?.contentResolver?.openAssetFileDescriptor(uri, "r")?.use { it.length }
    }.getOrNull()?.takeIf { it >= 0 } ?: -1L

    /**
     * How long the file is, from a one-byte range: `Content-Range` states the
     * whole length, and costs nothing. A server that answers without one is
     * left unmeasured, and its file is served open-ended.
     */
    private suspend fun remoteLength(ticket: Ticket): Long = withContext(Dispatchers.IO) {
        val link = ticket.link ?: refresh(ticket) ?: return@withContext -1L
        val request = Request.Builder()
            .url(link.url)
            .apply { link.headers.forEach { (name, value) -> header(name, value) } }
            .header("Range", "bytes=0-0")
            .build()
        runCatching {
            Http.client.newCall(request).execute().use { response ->
                response.header(HttpHeaders.ContentRange)
                    ?.substringAfterLast('/')
                    ?.toLongOrNull()
            }
        }.getOrNull() ?: -1L
    }
}
