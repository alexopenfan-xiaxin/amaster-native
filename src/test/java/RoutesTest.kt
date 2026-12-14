package org.dpdns.openfan.amaster.nativepilot

import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.security.cert.CertificateExpiredException
import javax.net.ssl.*

class RoutesTest {
    private val read = Request.Builder().url("https://example.invalid/api/me").build()
    private fun broken(error: SSLException) = transport(false).addInterceptor { throw error }.build()

    private fun ok() = transport(false).addInterceptor {
        Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1)
            .code(401).message("Signed out").body("".toResponseBody()).build()
    }.build()

    @Test fun compatibleFirst() {
        val routes = Routes(transport(false).addInterceptor { error("Unexpected standard request") }.build()) { ok() }
        routes.execute(read, true).use { assertEquals(401, it.code) }
        assertEquals("兼容", routes.info)
    }

    @Test fun providerUnavailable() {
        val routes = Routes(ok()) { throw UnsatisfiedLinkError("fixture") }
        routes.execute(read, true).use { assertEquals(401, it.code) }
        assertEquals("已切换至标准", routes.info)
    }

    @Test fun bothFailuresVisible() {
        val routes = Routes(broken(SSLHandshakeException("reset"))) { broken(SSLHandshakeException("EOF")) }
        val failure = assertThrows(SSLHandshakeException::class.java) { routes.execute(read, true) }
        assertTrue(routes.info.contains("N05"))
        assertTrue(routes.info.contains("标准"))
        assertTrue(explain(failure).startsWith("N04"))
    }

    @Test fun fallbackOnceAndRemember() {
        var attempts = 0
        val primary = transport(false).addInterceptor {
            attempts++
            throw SSLHandshakeException("connection reset")
        }.build()
        val routes = Routes(ok()) { primary }
        routes.execute(read, true).use { assertEquals(401, it.code) }
        assertEquals("已切换至标准", routes.info)
        routes.execute(read, false).use { assertEquals(401, it.code) }
        assertEquals("标准", routes.info)
        assertEquals(1, attempts)
    }

    @Test fun neverRetryCertificateError() {
        val failure = SSLHandshakeException("private example").apply { initCause(CertificateExpiredException()) }
        val routes = Routes(ok()) { broken(failure) }
        assertThrows(SSLHandshakeException::class.java) { routes.execute(read, true) }
        assertTrue(explain(failure).startsWith("T02"))
        assertFalse(explain(failure).contains("private"))
    }

    @Test fun neverReplayPostOrAuthenticatedRead() {
        val routes = Routes(ok()) { broken(SSLHandshakeException("closed")) }
        val post = read.newBuilder().post("{}".toRequestBody()).build()
        assertThrows(SSLHandshakeException::class.java) { routes.execute(post, true) }
        assertThrows(SSLHandshakeException::class.java) { routes.execute(read, false) }
    }

    @Test fun distinguishFailures() {
        assertTrue(explain(SSLHandshakeException("protocol_version")).startsWith("T04"))
        assertTrue(explain(SSLHandshakeException("EOF")).startsWith("N05"))
        assertTrue(explain(SSLPeerUnverifiedException("hostname")).startsWith("T01"))
        assertTrue(explain(SSLHandshakeException("trust anchor")).startsWith("T03"))
    }
}
