package com.glyphdraft.engine.online

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch

/** A local stand-in for an online service: gives the queued answers in order and records what was asked. */
internal class FakeServer : AutoCloseable {
    class Answer(val status: Int, val body: String, val headers: Map<String, String> = emptyMap(), val stalls: Boolean = false)

    /** [bytes] is the body as it arrived, [body] the same read as text (a file in it does not survive that). */
    class Request(val method: String, val path: String, val headers: Map<String, String>, val bytes: ByteArray) {
        val body: String get() = bytes.toString(Charsets.UTF_8)
    }

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val answers = ConcurrentLinkedQueue<Answer>()
    private val release = CountDownLatch(1)

    val requests = CopyOnWriteArrayList<Request>()

    /** Counted down when a request that stalls has arrived. */
    val stalled = CountDownLatch(1)

    init {
        server.createContext("/") { exchange -> handle(exchange) }
        server.start()
    }

    val url: String get() = "http://127.0.0.1:${server.address.port}"

    fun answer(vararg next: Answer) {
        answers.addAll(next)
    }

    private fun handle(exchange: HttpExchange) {
        val headers = exchange.requestHeaders.entries.associate { it.key.lowercase() to it.value.joinToString() }
        val received = exchange.requestBody.readBytes()
        requests.add(Request(exchange.requestMethod, exchange.requestURI.path, headers, received))
        // A request beyond the queued answers fails the test that made it.
        val answer = answers.poll() ?: Answer(418, "")
        if (answer.stalls) {
            stalled.countDown()
            release.await()
        }

        val bytes = answer.body.toByteArray(Charsets.UTF_8)
        answer.headers.forEach { (name, value) -> exchange.responseHeaders.add(name, value) }
        exchange.sendResponseHeaders(answer.status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
        if (bytes.isNotEmpty()) {
            exchange.responseBody.write(bytes)
        }
        exchange.close()
    }

    override fun close() {
        release.countDown()
        server.stop(0)
    }
}
