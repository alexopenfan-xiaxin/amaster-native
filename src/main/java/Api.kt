package org.dpdns.openfan.amaster.nativepilot

import android.content.ContentResolver
import android.content.SharedPreferences
import android.net.Uri
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.conscrypt.Conscrypt
import org.json.*
import java.io.*
import java.net.*
import java.util.concurrent.TimeUnit
import javax.net.ssl.*

data class Project(val name: String, val desc: String, val cost: String)
data class Home(val user: String, val credits: Long, val projects: List<Project>? = null, val bind: Boolean = false)
data class Screen(val home: Home? = null, val trace: String = "", val error: String = "", val busy: Boolean = false)

private class Session(private val prefs: SharedPreferences? = null) : CookieJar {
    private val cookies = mutableMapOf<String, Cookie>()
    init {
        load("session_cookie", "amaster_session")
        load("admin_session_cookie", "amaster_admin_session")
    }
    private fun load(key: String, name: String) {
        val saved = prefs?.getString(key, null)
        if (!saved.isNullOrBlank()) {
            runCatching { Cookie.parse("https://amaster.openfan.dpdns.org/".toHttpUrl(), saved) }.getOrNull()
                ?.let { if (it.name == name) cookies[name] = it }
        }
    }
    private fun persist(name: String) {
        val key = if (name == "amaster_admin_session") "admin_session_cookie" else "session_cookie"
        val value = cookies[name]
        prefs?.edit()?.apply {
            if (value == null) remove(key) else putString(key, value.toString())
        }?.apply()
    }
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.filter {
            (it.name == "amaster_session" || it.name == "amaster_admin_session") &&
                it.secure && it.httpOnly && it.matches(url)
        }.forEach { saved ->
            if (saved.expiresAt <= System.currentTimeMillis()) this.cookies.remove(saved.name)
            else this.cookies[saved.name] = saved
            persist(saved.name)
        }
    }
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        return cookies.values.filter { it.matches(url) && it.expiresAt > now }
    }
    fun clearAll() {
        cookies.clear()
        prefs?.edit()?.remove("session_cookie")?.remove("admin_session_cookie")?.apply()
    }
    fun clearUser() {
        cookies.remove("amaster_session")
        persist("amaster_session")
    }
    fun clearAdmin() {
        cookies.remove("amaster_admin_session")
        persist("amaster_admin_session")
    }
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
          private val prefs: SharedPreferences? = null,
          compatibleBuilder: () -> OkHttpClient.Builder = ::compatibility) {
    private val session = Session(prefs)
    private val first = builder.cookieJar(session).build()
    private val routes = Routes(first) { compatibleBuilder().cookieJar(session).build() }
    private val jsonType = "application/json".toMediaType()
    fun logout() { session.clearAll() }
    fun clearUserSession() { session.clearUser() }
    fun clearAdminSession() { session.clearAdmin() }

    // ------------------------------------------------------------------ transport helpers

    private fun send(
        path: String,
        method: String = "GET",
        data: JSONObject? = null,
        body: RequestBody? = null,
        probe: Boolean = false,
    ): String {
        val builder = Request.Builder().url(base.resolve(path)!!).header("Accept", "application/json")
        when {
            body != null -> builder.method(method, body)
            method == "GET" -> {}
            method == "DELETE" -> if (data != null) builder.delete(data.toString().toRequestBody(jsonType)) else builder.delete()
            data != null -> builder.method(method, data.toString().toRequestBody(jsonType))
            method == "POST" -> builder.post("{}".toRequestBody(jsonType))
            method == "PATCH" -> builder.patch("{}".toRequestBody(jsonType))
            else -> builder.method(method, "{}".toRequestBody(jsonType))
        }
        return routes.execute(builder.build(), probe).use { response ->
            val text = response.body?.string().orEmpty()
            if (response.handshake?.tlsVersion != TlsVersion.TLS_1_3) throw SSLException("TLS")
            if (!response.isSuccessful) {
                val parsed = runCatching { JSONObject(text) }.getOrNull()
                val code = parsed?.optString("code")?.takeIf { it.isNotBlank() } ?: "http_${response.code}"
                val message = parsed?.optString("message")?.takeIf { it.isNotBlank() } ?: when {
                    response.code == 401 -> "登录已过期，请重新登录"
                    response.code == 403 && code == "qq_required" -> "请先绑定 QQ"
                    response.code == 429 -> "请求过于频繁，请稍后再试"
                    response.code == 404 -> "内容不存在或已下架"
                    response.code >= 500 -> "服务暂时不可用，请稍后再试"
                    else -> "服务响应异常 · HTTP ${response.code}"
                }
                val retry = parsed?.optInt("retry_after_seconds", 0)?.takeIf { it > 0 }
                throw ApiException(response.code, code, message, retry, parsed)
            }
            text
        }
    }

    private fun get(path: String, probe: Boolean = false) = send(path, probe = probe)
    private fun post(path: String, data: JSONObject = JSONObject()) = send(path, "POST", data)
    private fun patch(path: String, data: JSONObject) = send(path, "PATCH", data)

    // ------------------------------------------------------------------ auth

    fun me(probe: Boolean = false): User = parseUser(JSONObject(get("me", probe)))

    fun login(username: String, password: String): User {
        val body = JSONObject().put("username", username).put("password", password)
        return parseUser(JSONObject(post("auth/login", body)))
    }

    fun register(username: String, password: String, qq: String, invite: String): User {
        val body = JSONObject()
            .put("username", username).put("password", password)
            .put("qq", qq).put("invite_code", invite)
        val o = JSONObject(post("auth/register", body))
        return parseUser(o.optJSONObject("user") ?: o)
    }

    fun logoutRemote() {
        runCatching { post("auth/logout") }
        session.clearUser()
    }

    fun bindQq(qq: String): User {
        val o = JSONObject(post("me/qq", JSONObject().put("qq", qq)))
        return parseUser(o.optJSONObject("user") ?: o)
    }

    // ------------------------------------------------------------------ data

    fun summary(): Summary = parseSummary(JSONObject(get("me/summary")))

    fun projects(): List<ProjectInfo> = parseProjectList(get("projects"))

    fun overview(): Overview = parseOverview(get("bootstrap?view=overview"))

    fun tutorial(projectId: String): Tutorial =
        parseTutorial(get("projects/${Uri.encode(projectId)}/tutorial"))

    fun ledger(limit: Int = 20, beforeId: Long? = null): LedgerPage {
        val query = if (beforeId != null) "me/ledger?limit=$limit&before_id=$beforeId" else "me/ledger?limit=$limit"
        return parseLedgerPage(get(query))
    }

    // ------------------------------------------------------------------ account actions

    fun query(accountId: Long): QueryStart = parseQueryStart(post("accounts/$accountId/query"))

    fun task(taskId: Long): TaskOutcome = parseTask(get("tasks/$taskId"))

    fun pauseAccount(id: Long) { post("accounts/$id/pause") }

    fun resumeAccount(id: Long) { post("accounts/$id/resume") }

    fun updateAccount(id: Long, remark: String, fields: JSONObject) {
        val body = JSONObject().put("remark", remark).put("fields", fields)
        patch("accounts/$id", body)
    }

    fun deleteAccount(id: Long): DeleteResult {
        val o = JSONObject(send("accounts/$id", "DELETE"))
        return DeleteResult(o.optLong("refund_amount"), o.optLong("credits_now"))
    }

    fun renewAccount(id: Long, expectedExpiresAt: String?): RenewResult {
        val body = JSONObject()
        if (expectedExpiresAt == null) body.put("expected_expires_at", JSONObject.NULL)
        else body.put("expected_expires_at", expectedExpiresAt)
        val o = JSONObject(post("accounts/$id/renew", body))
        return RenewResult(o.optString("expires_at"), o.optLong("credits_now"), o.optInt("days_added"))
    }

    // ------------------------------------------------------------------ enroll

    fun enroll(project: String, remark: String, fields: JSONObject) {
        val body = JSONObject().put("project", project).put("remark", remark).put("fields", fields)
        post("enroll", body)
    }

    fun sendSms(project: String, phone: String): SmsSendResult {
        val o = JSONObject(post("enroll/sms/send", JSONObject().put("project", project).put("phone", phone)))
        return SmsSendResult(o.optInt("resend_after", 60))
    }

    fun verifySms(project: String, phone: String, code: String, remark: String?, allowEmpty: Boolean = false) {
        val body = JSONObject().put("project", project).put("phone", phone).put("code", code)
        if (!remark.isNullOrBlank()) body.put("remark", remark)
        if (allowEmpty) body.put("allow_empty", true)
        post("enroll/sms/verify", body)
    }

    fun startQr(project: String): QrStart =
        parseQrStart(post("enroll/qr", JSONObject().put("project", project)))

    fun pollQr(id: String): QrPoll = parseQrPoll(get("enroll/qr/${Uri.encode(id)}"))

    fun uploadHar(resolver: ContentResolver, uri: Uri, fileName: String, project: String): HarImport {
        val part = object : RequestBody() {
            override fun contentType(): MediaType? = jsonType
            override fun writeTo(sink: BufferedSink) {
                val input = resolver.openInputStream(uri) ?: throw IOException("文件读取失败")
                input.use { stream -> stream.source().use { source -> sink.writeAll(source) } }
            }
        }
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("project", project)
            .addFormDataPart("file", fileName.ifBlank { "capture.har" }, part)
            .build()
        return parseHarImport(send("har", "POST", body = body))
    }

    // ------------------------------------------------------------------ credits / account

    fun redeem(code: String): RedeemResult {
        val o = JSONObject(post("credits/redeem", JSONObject().put("code", code)))
        return RedeemResult(o.optLong("amount"), o.optLong("credits_now"))
    }

    fun changePassword(old: String, new: String) {
        post("me/password", JSONObject().put("old_password", old).put("new_password", new))
    }

    fun tiers(): List<Tier> = parseTiers(get("pay/tiers"))

    fun createPay(tier: String, payType: String): PayCreate {
        val o = JSONObject(post("pay/create", JSONObject().put("tier", tier).put("pay_type", payType)))
        val url = o.optString("pay_url")
        if (url.isBlank()) throw ApiException(502, "pay_unavailable", "支付通道暂时不可用，稍后再试", body = o)
        return PayCreate(url, o.optString("out_trade_no"))
    }

    fun syncPay(outTradeNo: String): PaySync {
        val o = JSONObject(post("pay/sync", JSONObject().put("out_trade_no", outTradeNo)))
        return PaySync(o.optString("status"), o.optLong("credits"), o.optBoolean("expired", false))
    }

    fun fetchBytes(path: String): ByteArray? {
        val request = Request.Builder().url(base.resolve(path)!!).build()
        return routes.execute(request, false).use { response ->
            if (response.handshake?.tlsVersion != TlsVersion.TLS_1_3) throw SSLException("TLS")
            if (!response.isSuccessful) null else response.body?.bytes()
        }
    }

    // ------------------------------------------------------------------ admin console

    fun adminMe(): String = JSONObject(get("admin/me")).optString("username")

    fun adminLogin(username: String, password: String) {
        post("admin/auth/login", JSONObject().put("username", username).put("password", password))
    }

    fun adminLogout() {
        runCatching { post("admin/auth/logout") }
        session.clearAdmin()
    }

    fun adminUsers(): List<AdminUser> = parseAdminUsers(get("admin/users"))

    fun adminCreateUser(username: String, password: String, credits: Long) {
        post("admin/users", JSONObject().put("username", username).put("password", password).put("credits", credits))
    }

    fun adminUpdateUser(id: Long, creditsDelta: Int?, reason: String?, status: String?) {
        val body = JSONObject()
        if (creditsDelta != null) body.put("credits_delta", creditsDelta)
        if (reason != null) body.put("reason", reason)
        if (status != null) body.put("status", status)
        patch("admin/users/$id", body)
    }

    fun adminResetPassword(id: Long, password: String) {
        post("admin/users/$id/reset-password", JSONObject().put("password", password))
    }

    fun adminProjects(): List<AdminProject> = parseAdminProjects(get("admin/projects"))

    fun adminCreateProject(body: JSONObject) {
        post("admin/projects", body)
    }

    fun adminUpdateProject(id: Long, body: JSONObject) {
        patch("admin/projects/$id", body)
    }

    fun adminBatches(): List<AdminBatch> = parseAdminBatches(get("admin/cards"))

    fun adminGenerateCards(amount: Long, count: Int): AdminCardsGenerated {
        val o = JSONObject(post("admin/cards", JSONObject().put("amount", amount).put("count", count)))
        val arr = o.optJSONArray("codes") ?: JSONArray()
        return AdminCardsGenerated(
            o.optString("issue_batch"), o.optLong("amount"),
            List(arr.length()) { i -> arr.optString(i) },
        )
    }

    fun adminVoidCards(batch: String) {
        post("admin/cards/void", JSONObject().put("issue_batch", batch).put("reason", "整批作废"))
    }

    fun adminTokens(): List<AdminToken> = parseAdminTokens(get("admin/tokens"))

    fun adminCreateToken(project: String, label: String): AdminCreatedToken =
        parseCreatedToken(post("admin/tokens", JSONObject().put("project", project).put("label", label)))

    fun adminRevokeToken(id: Long) {
        post("admin/tokens/$id/revoke")
    }

    fun adminInvites(): List<AdminInvite> = parseAdminInvites(get("admin/invites"))

    fun adminCreateInvites(count: Int, note: String?, expiresDays: Int?): AdminCreatedInvites {
        val body = JSONObject().put("count", count)
        if (note != null) body.put("note", note) else body.put("note", JSONObject.NULL)
        if (expiresDays != null) body.put("expires_days", expiresDays)
        return parseCreatedInvites(post("admin/invites", body))
    }

    fun adminRevokeInvite(id: Long) {
        send("admin/invites/$id", "DELETE")
    }

    fun adminAudit(limit: Int = 100): List<AdminAudit> = parseAdminAudit(get("admin/audit?limit=$limit"))

    fun adminUploadImage(resolver: ContentResolver, uri: Uri, fileName: String): String {
        val part = object : RequestBody() {
            override fun contentType(): MediaType? = "image/*".toMediaType()
            override fun writeTo(sink: BufferedSink) {
                val input = resolver.openInputStream(uri) ?: throw IOException("文件读取失败")
                input.use { stream -> stream.source().use { source -> sink.writeAll(source) } }
            }
        }
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", fileName.ifBlank { "image.png" }, part)
            .build()
        val o = JSONObject(send("admin/tutorial/image", "POST", body = body))
        val url = o.optString("url")
        if (url.isBlank()) throw IOException("上传失败")
        return url
    }

    // ------------------------------------------------------------------ legacy pilot surface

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
