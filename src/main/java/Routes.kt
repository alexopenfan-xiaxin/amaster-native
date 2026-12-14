package org.dpdns.openfan.amaster.nativepilot

import okhttp3.*
import java.io.*
import java.net.*
import java.security.cert.*
import javax.net.ssl.*

internal fun compatibility() = transport(true)
    .protocols(listOf(Protocol.HTTP_1_1))
    .dns(object : Dns {
        override fun lookup(hostname: String) = Dns.SYSTEM.lookup(hostname).sortedBy { it is Inet6Address }
    })

private fun Throwable.chain() = generateSequence(this) { it.cause }.take(12).toList()

// Only fixed labels leave the network layer. Never show raw exceptions or user data.
internal fun explain(e: Throwable): String {
    val causes = e.chain()
    val text = causes.joinToString { it.message.orEmpty() }.lowercase()
    return when {
        causes.any { it is LinkageError || it is java.security.NoSuchAlgorithmException } ||
            "unknown authtype" in text -> "T09 · 兼容组件不可用"
        causes.any { it is SSLPeerUnverifiedException } -> "T01 · 服务器身份验证失败"
        causes.any { it is CertificateExpiredException || it is CertificateNotYetValidException } ||
            "certificate expired" in text || "not yet valid" in text -> "T02 · 证书不在有效期内，请核对日期"
        causes.any { it is CertificateException || it is CertPathValidatorException } ||
            "certificate" in text || "trust anchor" in text || "unknown ca" in text -> "T03 · 证书链校验失败"
        causes.any { it is UnknownHostException } -> "N01 · 域名解析失败"
        causes.any { it is InterruptedIOException } -> "N02 · 连接或读取超时"
        causes.any { it is ConnectException || it is NoRouteToHostException } -> "N03 · 无法建立网络连接"
        "reset" in text || "broken pipe" in text -> "N04 · 连接被重置"
        causes.any { it is EOFException } || "closed" in text || "eof" in text -> "N05 · 对端提前关闭连接"
        causes.any { it is UnknownServiceException } || "protocol_version" in text || "tls_version" in text ||
            "protocol version" in text -> "T04 · 无法协商 TLS 1.3"
        "unrecognized_name" in text || "unrecognized name" in text -> "T05 · 服务端未识别站点名称"
        causes.any { it is SSLProtocolException } -> "T06 · TLS 协议异常"
        causes.any { it is SSLHandshakeException } -> "T07 · TLS 握手中断"
        causes.any { it is SSLException } -> "T08 · TLS 数据传输失败"
        else -> "N09 · 请求失败，请重试"
    }
}

// The ViewModel permits one logical operation at a time. Keep the working route
// for authenticated traffic, never replay a login on a second transport.
internal class Routes(private val standard: OkHttpClient, createCompatible: () -> OkHttpClient) {
    private val compatibleClient by lazy(createCompatible)
    private var preferCompatible = true
    var info = ""
        private set

    fun execute(request: Request, probe: Boolean): Response {
        info = ""
        fun attempt(compatible: Boolean): Response {
            val label = if (compatible) "兼容" else "标准"
            var family = ""
            var stage = "连接"
            val observer = object : EventListener() {
                override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
                    family = if (inetSocketAddress.address is Inet6Address) " IPv6" else " IPv4"
                    stage = "连接"
                }
                override fun secureConnectStart(call: Call) { stage = "握手" }
                override fun connectionAcquired(call: Call, connection: Connection) {
                    family = if (connection.route().socketAddress.address is Inet6Address) " IPv6" else " IPv4"
                    stage = "收发"
                }
            }
            val switched = info.isNotEmpty()
            info += label
            try {
                val client = if (compatible) compatibleClient else standard
                val result = client.newBuilder().eventListener(observer)
                    .retryOnConnectionFailure(request.method == "GET").build().newCall(request).execute()
                info = (if (switched) "已切换至" else "") + label + family
                preferCompatible = compatible
                return result
            } catch (e: LinkageError) {
                throw IOException("TLS provider unavailable", e)
            } catch (e: java.security.GeneralSecurityException) {
                throw IOException("TLS provider initialization failed", e)
            } catch (e: IOException) {
                info += "$family · $stage"
                throw e
            }
        }
        val initial = preferCompatible
        try {
            return attempt(initial)
        } catch (e: IOException) {
            val issue = explain(e)
            if (!probe || request.method != "GET" || request.url.encodedPath != "/api/me" ||
                issue.take(3) in setOf("T01", "T02", "T03", "N01", "N09")) throw e
            info += " · $issue\n"
            return attempt(!initial)
        }
    }
}
