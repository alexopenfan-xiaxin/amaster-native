package org.dpdns.openfan.amaster.nativepilot

import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.conscrypt.Conscrypt
import org.json.*
import java.io.*
import java.net.*
import java.util.concurrent.TimeUnit
import javax.net.ssl.*

data class Project(val name: String, val desc: String, val cost: String)
data class Home(val user: String, val credits: Long, val projects: List<Project>? = null, val bind: Boolean = false)
data class Screen(val home: Home? = null, val trace: String = "", val error: String = "", val busy: Boolean = false)

private class Session : CookieJar {
    private var cookie: Cookie? = null
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.lastOrNull { it.name == "amaster_session" && it.secure && it.httpOnly && it.matches(url) }?.let { cookie = it }
    }
    override fun loadForRequest(url: HttpUrl) = listOfNotNull(cookie?.takeIf {
        it.matches(url) && it.expiresAt > System.currentTimeMillis()
    })
    fun clear() { cookie = null }
}

fun transport(legacy: Boolean): OkHttpClient.Builder {
    val spec = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS).tlsVersions(TlsVersion.TLS_1_3).build()
    val builder = OkHttpClient.Builder().connectionSpecs(listOf(spec))
        .followRedirects(false).callTimeout(15, TimeUnit.SECONDS)
        .addNetworkInterceptor { chain ->
            if (chain.connection()?.handshake()?.tlsVersion != TlsVersion.TLS_1_3)
                throw SSLProtocolException("TLS_VERSION")
            chain.proceed(chain.request())
        }
    if (legacy) {
        val trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply {
            init(null as java.security.KeyStore?)
        }.trustManagers.filterIsInstance<X509TrustManager>().first()
        val context = SSLContext.getInstance("TLS", Conscrypt.newProvider())
        context.init(null, arrayOf(trust), null)
        builder.sslSocketFactory(context.socketFactory, trust)
    }
    return builder
}

class Api(builder: OkHttpClient.Builder, private val base: HttpUrl = "https://amaster.openfan.dpdns.org/api/".toHttpUrl(),
          compatibleBuilder: () -> OkHttpClient.Builder = ::compatibility) {
    private val session = Session()
    private val first = builder.cookieJar(session).build()
    private val routes = Routes(first) { compatibleBuilder().cookieJar(session).build() }
    fun logout() { session.clear() }

    // Calls are serialized by the ViewModel. Only the latest request is timed.
    fun load(previous: Home?, login: JSONObject? = null): Screen {
        var home = previous
        var trace = ""
        var started = System.nanoTime()
        fun request(path: String, data: JSONObject? = null): String {
            val req = Request.Builder().url(base.resolve(path)!!).header("Accept", "application/json")
            if (data != null) req.post(data.toString().toRequestBody("application/json".toMediaType()))
            started = System.nanoTime()
            trace = ""
            return routes.execute(req.build(), previous == null && login == null && path == "me").use { response ->
                val text = response.body!!.string()
                val tls = response.handshake?.tlsVersion
                if (tls != TlsVersion.TLS_1_3) throw SSLException("TLS")
                trace = "TLS 1.3 已连接 · ${(System.nanoTime()-started)/1000000} ms\n${routes.info} · ${response.protocol} · $path"
                if (!response.isSuccessful) {
                    val code = runCatching { JSONObject(text).optString("code") }.getOrNull()
                    when {
                        response.code == 401 && code == "unauthenticated" -> {
                            logout()
                            home = null
                            throw IOException(if (previous == null && login == null) "" else "登录已过期，请重新登录")
                        }
                        response.code == 403 && code == "qq_required" -> {
                            home = home?.copy(bind = true, projects = null)
                            throw IOException("")
                        }
                        code == "invalid_credentials" -> throw IOException("用户名或密码不正确")
                        response.code == 429 -> throw IOException("请求过于频繁，请稍后再试")
                        else -> throw IOException("服务响应异常 · HTTP ${response.code}")
                    }
                }
                text
            }
        }
        return try {
            if (login != null) {
                logout()
                val signedIn = JSONObject(request("auth/login", login))
                home = Home(signedIn.getString("username"), signedIn.getLong("credits"))
            }
            val me = JSONObject(request("me"))
            val user = Home(me.getString("username"), me.getLong("credits"), bind = me.isNull("qq") || me.optString("qq").isBlank())
            home = user
            if (!user.bind) {
                val rows = JSONArray(request("projects"))
                home = user.copy(projects = List(rows.length()) { i ->
                    val row = rows.getJSONObject(i)
                    val period = if (row.getString("type") == "once") "次" else "${row.getInt("days")} 天"
                    Project(row.getString("name"), row.optString("desc", ""), "${row.getLong("price")} 积分 / $period")
                })
            }
            Screen(home, trace)
        } catch (e: Exception) {
            val issue = when (e) {
                is JSONException -> "服务器返回的数据格式异常"
                else -> if (e.javaClass == IOException::class.java && trace.isNotEmpty()) e.message.orEmpty() else explain(e)
            }
            Screen(home, trace.ifEmpty { "连接失败 · ${(System.nanoTime()-started)/1000000} ms · API ${android.os.Build.VERSION.SDK_INT}\n${routes.info}" }, issue)
        }
    }
}
