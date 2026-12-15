package org.dpdns.openfan.amaster.nativepilot

import okhttp3.mockwebserver.*
import okhttp3.tls.*
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*

class ApiTest {
    private val server = MockWebServer()
    private val cert = HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
    private val client = HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate).build()
    private lateinit var api: Api
    private val me = """{"username":"demo","credits":12,"qq":"bound"}"""
    private val signedOut = """{"code":"unauthenticated"}"""

    @Before fun start() {
        val tls = HandshakeCertificates.Builder().heldCertificate(cert).build()
        server.useHttps(tls.sslSocketFactory(), false)
        server.start()
        fun local() = transport(false).sslSocketFactory(client.sslSocketFactory(), client.trustManager)
        api = Api(local(), server.url("/api/")) { local().protocols(listOf(okhttp3.Protocol.HTTP_1_1)) }
    }
    @After fun stop() = server.shutdown()
    private fun reply(body: String, status: Int = 200) = server.enqueue(MockResponse().setResponseCode(status).setBody(body))

    @Test fun loginAndLogout() {
        reply(signedOut, 401)
        val first = api.load(null)
        assertEquals("", first.error)
        assertTrue(first.trace.startsWith("TLS 1.3 已连接"))
        assertTrue(first.trace.contains("兼容"))
        assertTrue(first.trace.contains("http/1.1"))
        server.enqueue(MockResponse().setHeader("Set-Cookie", "amaster_session=fixture; Secure; HttpOnly; Path=/").setBody(me))
        reply(me)
        reply("""[{"type":"once","name":"试听","price":4}]""")
        val loaded = api.load(null, JSONObject().put("username", "demo").put("password", "sample"))
        assertTrue(loaded.trace.contains("兼容"))
        assertEquals("4 积分 / 次", loaded.home?.projects?.single()?.cost)
        assertEquals("/api/me", server.takeRequest().path)
        assertEquals("/api/auth/login", server.takeRequest().path)
        repeat(2) { assertEquals("amaster_session=fixture", server.takeRequest().getHeader("Cookie")) }
        api.logout()
        reply(signedOut, 401)
        assertNull(api.load(null).home)
        assertNull(server.takeRequest().getHeader("Cookie"))
    }
    @Test fun bindingGate() {
        reply("""{"username":"demo","credits":0,"qq":null}""")
        assertTrue(api.load(null).home!!.bind)
        assertEquals(1, server.requestCount)
    }
    @Test fun expiry() {
        reply(me)
        reply(signedOut, 401)
        val state = api.load(Home("demo", 1))
        assertNull(state.home)
        assertTrue(state.error.contains("过期"))
    }
    @Test fun invalidResponse() {
        reply("<html>")
        assertTrue(api.load(null).error.contains("格式"))
    }
    @Test fun onlyTls13() {
        assertEquals(listOf(okhttp3.TlsVersion.TLS_1_3), transport(false).build().connectionSpecs.single().tlsVersions)
    }
}
