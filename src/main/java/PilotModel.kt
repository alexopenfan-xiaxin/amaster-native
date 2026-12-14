package org.dpdns.openfan.amaster.nativepilot

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

sealed interface Route {
    data object Dashboard : Route
    data object Projects : Route
    data object Mine : Route
    data object Me : Route
    data object Ledger : Route
    data class Enroll(val slug: String) : Route
    data object Login : Route
    data object Register : Route
}

enum class AdminPage { Login, Users, Projects, Cards, Tokens, Invites, Audit }

data class QueryUi(
    val pending: Boolean = false,
    val state: String? = null,
    val rows: List<ResultRow>? = null,
    val at: String? = null,
    val receipt: String? = null,
    val unchanged: Boolean = false,
    val note: String? = null,
    val error: String? = null,
)

private const val QUERY_ERROR_TEXT_KEYS = "E_LOGIN_EXPIRED,E_ACCOUNT_BANNED,E_PLATFORM_MAINTENANCE,E_SCRIPT_FAILED,E_TIMEOUT"

class PilotModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("amaster_native_pilot", android.content.Context.MODE_PRIVATE)
    private val api by lazy { Api(transport(Build.VERSION.SDK_INT < 29), prefs = prefs) }

    var route by mutableStateOf<Route>(Route.Dashboard)
        private set
    private val stack = mutableStateListOf<Route>()
    val canGoBack: Boolean get() = stack.isNotEmpty()

    var user by mutableStateOf<User?>(null)
        private set
    var booted by mutableStateOf(false)
        private set
    var bootError by mutableStateOf("")
        private set
    var loadingData by mutableStateOf(false)
        private set
    var dataLoaded by mutableStateOf(false)
        private set
    var loadError by mutableStateOf("")
        private set

    var summary by mutableStateOf<Summary?>(null)
        private set
    var projects by mutableStateOf<List<ProjectInfo>>(emptyList())
        private set
    var accounts by mutableStateOf<List<Account>>(emptyList())
        private set

    var themeMode by mutableStateOf(
        runCatching { ThemeMode.valueOf(prefs.getString("theme", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    )
        private set

    var ledger by mutableStateOf<LedgerPage?>(null)
        private set
    var ledgerLoading by mutableStateOf(false)
        private set
    var ledgerError by mutableStateOf("")
        private set

    val queryStates = mutableStateMapOf<Long, QueryUi>()
    var adminPage by mutableStateOf<AdminPage?>(null)
        private set
    var adminUser by mutableStateOf<String?>(null)
        private set
    var openRedeem by mutableStateOf(false)
        private set
    var mineExpiringOnly by mutableStateOf(false)
        private set
    var toast by mutableStateOf<String?>(null)
        private set
    private var toastJob: Job? = null
    private var refreshJob: Job? = null

    init {
        boot()
    }

    fun setTheme(mode: ThemeMode) {
        themeMode = mode
        prefs.edit().putString("theme", mode.name).apply()
    }

    fun showToast(message: String) {
        toast = message
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2600)
            if (toast == message) toast = null
        }
    }

    fun friendly(e: Throwable): String = when (e) {
        is ApiException -> e.message.ifBlank { "请求失败，请重试" }
        is org.json.JSONException -> "服务器返回的数据格式异常"
        else -> {
            val detail = explain(e)
            if (detail.startsWith("N09") && !e.message.isNullOrBlank()) e.message!! else detail
        }
    }

    private fun rateLimitText(e: ApiException): String {
        val n = e.retryAfter
        return when {
            e.code == "redeem_locked" -> if (n != null) "卡密输错次数过多，请 $n 秒后再试" else "卡密输错次数过多，请稍后再试"
            e.code == "query_rate_limited" || e.status == 429 -> if (n != null) "查询太频繁，请 $n 秒后再试" else "查询太频繁，请稍后再试"
            else -> e.message.ifBlank { "请求过于频繁，请稍后再试" }
        }
    }

    private fun sessionExpired() {
        api.clearUserSession()
        user = null
        summary = null
        projects = emptyList()
        accounts = emptyList()
        dataLoaded = false
        loadError = ""
        ledger = null
        queryStates.clear()
        openRedeem = false
        stack.clear()
        route = Route.Login
    }

    fun boot() {
        viewModelScope.launch {
            booted = false
            bootError = ""
            dataLoaded = false
            loadError = ""
            try {
                val me = withContext(Dispatchers.IO) { api.me(probe = true) }
                user = me
                if (!me.qq.isNullOrBlank()) {
                    loadDataInternal()
                    stack.clear()
                    route = Route.Dashboard
                }
                booted = true
            } catch (e: ApiException) {
                booted = true
                if (e.status == 401) {
                    user = null
                    stack.clear()
                    route = Route.Login
                } else {
                    bootError = friendly(e)
                }
            } catch (e: Exception) {
                booted = true
                bootError = friendly(e)
            } catch (e: LinkageError) {
                booted = true
                bootError = explain(e)
            }
        }
    }

    private suspend fun fetchOverviewAndSummary(): Pair<Summary, Overview> = withContext(Dispatchers.IO) {
        val s = api.summary()
        val ov = api.overview()
        s to ov
    }

    private suspend fun loadDataInternal() {
        loadingData = true
        try {
            val (s, ov) = fetchOverviewAndSummary()
            summary = s
            projects = ov.projects
            accounts = ov.accounts
            ov.user?.let { user = it }
            dataLoaded = true
            loadError = ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.status == 401) {
                sessionExpired()
            } else {
                loadError = friendly(e)
            }
        } catch (e: Exception) {
            loadError = friendly(e)
        } catch (e: LinkageError) {
            loadError = explain(e)
        } finally {
            loadingData = false
        }
    }

    fun refreshAll(silent: Boolean = true) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (!silent && !dataLoaded) loadingData = true
            loadDataInternal()
        }
    }

    fun clearRefreshError() {
        loadError = ""
    }

    // ------------------------------------------------------------------ navigation

    fun switchTab(target: Route) {
        stack.clear()
        route = target
        if (target == Route.Mine) mineExpiringOnly = false
        if (target == Route.Ledger) loadLedger()
        if (target == Route.Dashboard || target == Route.Projects || target == Route.Mine || target == Route.Me) {
            refreshAll(true)
        }
    }

    fun navigate(target: Route) {
        if (target == route) return
        stack.add(route)
        route = target
        if (target == Route.Ledger) loadLedger()
    }

    fun back() {
        if (stack.isNotEmpty()) {
            route = stack.removeAt(stack.lastIndex)
        }
    }

    fun openExpiring() {
        stack.clear()
        route = Route.Mine
        mineExpiringOnly = true
    }

    fun clearExpiringFilter() {
        mineExpiringOnly = false
    }

    fun setExpiringFilter(value: Boolean) {
        mineExpiringOnly = value
    }

    fun openEnroll(slug: String) {
        stack.add(route)
        route = Route.Enroll(slug)
    }

    fun finishEnroll() {
        queryStates.clear()
        stack.clear()
        mineExpiringOnly = false
        route = Route.Mine
        refreshAll(true)
    }

    fun goRedeem() {
        stack.clear()
        route = Route.Me
        openRedeem = true
        refreshAll(true)
    }

    fun consumeRedeem() {
        openRedeem = false
    }

    // ------------------------------------------------------------------ auth

    fun login(username: String, password: String, done: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                val u = withContext(Dispatchers.IO) { api.login(username, password) }
                user = u
                if (!u.qq.isNullOrBlank()) {
                    loadDataInternal()
                    stack.clear()
                    route = Route.Dashboard
                }
                done(null)
            } catch (e: ApiException) {
                done(e.message.ifBlank { if (e.status == 429) "登录失败次数过多，请稍后再试" else "用户名或密码不正确" })
            } catch (e: Exception) {
                done(friendly(e))
            }
        }
    }

    fun register(username: String, password: String, qq: String, invite: String, done: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                val u = withContext(Dispatchers.IO) { api.register(username, password, qq, invite) }
                user = u
                if (!u.qq.isNullOrBlank()) {
                    loadDataInternal()
                    stack.clear()
                    route = Route.Dashboard
                }
                done(null)
            } catch (e: Exception) {
                done(friendly(e))
            }
        }
    }

    fun bindQq(qq: String, done: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                val u = withContext(Dispatchers.IO) { api.bindQq(qq) }
                user = u
                loadDataInternal()
                stack.clear()
                route = Route.Dashboard
                done(null)
            } catch (e: ApiException) {
                if (e.code == "qq_already_bound") {
                    try {
                        val fresh = withContext(Dispatchers.IO) { api.me() }
                        user = fresh
                        loadDataInternal()
                        stack.clear()
                        route = Route.Dashboard
                        done(null)
                    } catch (e2: Exception) {
                        done(friendly(e2))
                    }
                } else done(e.message.ifBlank { "绑定失败，请稍后再试" })
            } catch (e: Exception) {
                done(friendly(e))
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { api.logoutRemote() }
            sessionExpired()
        }
    }

    fun goLogin() {
        stack.clear()
        route = Route.Login
    }

    fun goRegister() {
        stack.clear()
        route = Route.Register
    }

    // ------------------------------------------------------------------ generic runner

    fun <T> call(work: suspend () -> T, done: (Result<T>) -> Unit) {
        viewModelScope.launch {
            val result: Result<T> = try {
                Result.success(withContext(Dispatchers.IO) { work() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.status == 401) sessionExpired()
                Result.failure(e)
            } catch (e: LinkageError) {
                Result.failure(IOException(explain(e)))
            } catch (e: Exception) {
                Result.failure(e)
            }
            done(result)
        }
    }

    fun errorText(result: Result<*>): String {
        val e = result.exceptionOrNull() ?: return ""
        return if (e is ApiException) rateLimitText(e) else friendly(e)
    }

    // ------------------------------------------------------------------ accounts

    fun queryAccount(accountId: Long) {
        val current = queryStates[accountId]
        if (current?.pending == true) return
        queryStates[accountId] = (current ?: QueryUi()).copy(
            pending = true, state = "查询中…", receipt = null, error = null, note = null,
        )
        viewModelScope.launch {
            try {
                val res = withContext(Dispatchers.IO) { api.query(accountId) }
                if (res.sync) {
                    if (res.rows.isEmpty()) {
                        queryStates[accountId] = QueryUi(pending = false, state = "查询完成，但没返回可展示的内容")
                    } else {
                        finishRows(accountId, res.rows, res.at ?: nowIso(), res.note)
                    }
                } else {
                    pollQuery(accountId, res.taskId)
                }
            } catch (e: ApiException) {
                if (e.status == 401) {
                    sessionExpired()
                    return@launch
                }
                val message = when {
                    e.status == 429 -> rateLimitText(e)
                    e.code == "account_not_found" -> "账号不存在"
                    else -> e.body?.optString("message")?.ifBlank { null } ?: e.message
                }
                val old = queryStates[accountId] ?: QueryUi()
                queryStates[accountId] = old.copy(pending = false, state = null, error = message)
            } catch (e: Exception) {
                val old = queryStates[accountId] ?: QueryUi()
                queryStates[accountId] = old.copy(pending = false, state = null, error = friendly(e))
            }
        }
    }

    private fun finishRows(accountId: Long, rows: List<ResultRow>, at: String, note: String?) {
        val old = queryStates[accountId]
        val account = accounts.find { it.id == accountId }
        val shown = old?.rows ?: account?.lastRows ?: emptyList()
        queryStates[accountId] = QueryUi(
            pending = false,
            rows = rows,
            at = at,
            receipt = "已刷新 ${clockSec(at)}",
            unchanged = shown == rows,
            note = note,
        )
    }

    private fun queryErrorText(code: String): String = when (code) {
        "E_LOGIN_EXPIRED" -> "登录已失效，需要重新上车"
        "E_ACCOUNT_BANNED" -> "账号已被封禁"
        "E_PLATFORM_MAINTENANCE" -> "平台维护中，稍后再试"
        "E_SCRIPT_FAILED" -> "脚本执行失败"
        "E_TIMEOUT" -> "查询超时，稍后再试"
        else -> code
    }

    private suspend fun pollQuery(accountId: Long, taskId: Long) {
        val started = System.currentTimeMillis()
        val deadline = started + 40_000
        var nudged = false
        while (System.currentTimeMillis() < deadline) {
            delay(1500)
            val t = try {
                withContext(Dispatchers.IO) { api.task(taskId) }
            } catch (e: Exception) {
                val old = queryStates[accountId] ?: QueryUi()
                queryStates[accountId] = old.copy(pending = false, state = null, error = friendly(e))
                return
            }
            if (!t.errorCode.isNullOrBlank()) {
                val old = queryStates[accountId] ?: QueryUi()
                queryStates[accountId] = old.copy(pending = false, state = "查询失败：${queryErrorText(t.errorCode)}")
                return
            }
            if (t.status == "done") {
                if (t.rows.isNotEmpty()) {
                    finishRows(accountId, t.rows, nowIso(), null)
                } else {
                    val old = queryStates[accountId] ?: QueryUi()
                    queryStates[accountId] = old.copy(
                        pending = false,
                        state = t.text ?: "查询完成，但这个项目没有返回可展示的内容",
                    )
                }
                return
            }
            if (t.status == "timeout") {
                val old = queryStates[accountId] ?: QueryUi()
                queryStates[accountId] = old.copy(pending = false, state = "查询超时，脚本没在预期时间内执行")
                return
            }
            if (!nudged && System.currentTimeMillis() - started > 8000) {
                nudged = true
                val old = queryStates[accountId] ?: QueryUi()
                queryStates[accountId] = old.copy(state = "已提交，等脚本执行…")
            }
        }
        val old = queryStates[accountId] ?: QueryUi()
        queryStates[accountId] = old.copy(pending = false, state = "脚本还没回结果（它下次来取任务时才会跑），过一会儿再点一次")
    }

    fun pauseAccount(id: Long, done: (String?) -> Unit) = call({ api.pauseAccount(id) }) { r ->
        if (r.isSuccess) refreshAll(true)
        done(r.exceptionOrNull()?.let { friendly(it) })
    }

    fun resumeAccount(id: Long, done: (String?) -> Unit) = call({ api.resumeAccount(id) }) { r ->
        if (r.isSuccess) refreshAll(true)
        done(r.exceptionOrNull()?.let { friendly(it) })
    }

    fun updateAccount(id: Long, remark: String, fields: Map<String, String>, done: (String?) -> Unit) {
        call({
            val obj = JSONObject()
            for ((k, v) in fields) obj.put(k, v)
            api.updateAccount(id, remark, obj)
        }) { r ->
            if (r.isSuccess) refreshAll(true)
            done(r.exceptionOrNull()?.let { friendly(it) })
        }
    }

    fun deleteAccount(id: Long, done: (DeleteResult?, String?) -> Unit) = call({ api.deleteAccount(id) }) { r ->
        if (r.isSuccess) refreshAll(true)
        done(r.getOrNull(), r.exceptionOrNull()?.let { friendly(it) })
    }

    fun renewAccount(id: Long, expectedExpiresAt: String?, done: (RenewResult?, String?) -> Unit) {
        call({ api.renewAccount(id, expectedExpiresAt) }) { r ->
            if (r.isSuccess) refreshAll(true)
            val error = r.exceptionOrNull()?.let { e ->
                if (e is ApiException) when (e.code) {
                    "insufficient_credits" -> "积分不足，续费没扣分"
                    "renew_conflict" -> "这个号刚续过（或到期时间变了），刷新后再试"
                    "renew_not_supported" -> "一次性项目不能续费"
                    else -> e.message
                } else friendly(e)
            }
            done(r.getOrNull(), error)
        }
    }

    // ------------------------------------------------------------------ enroll / tutorial

    fun tutorial(projectId: String, done: (Result<Tutorial>) -> Unit) = call({ api.tutorial(projectId) }, done)

    fun sendSms(project: String, phone: String, done: (Result<SmsSendResult>) -> Unit) =
        call({ api.sendSms(project, phone) }, done)

    fun verifySms(project: String, phone: String, code: String, remark: String?, allowEmpty: Boolean, done: (Result<Unit>) -> Unit) {
        call({ api.verifySms(project, phone, code, remark, allowEmpty) }) { r ->
            if (r.isSuccess) refreshAll(true)
            done(r)
        }
    }

    fun startQr(project: String, done: (Result<QrStart>) -> Unit) = call({ api.startQr(project) }, done)

    fun pollQr(id: String, done: (Result<QrPoll>) -> Unit) = call({ api.pollQr(id) }, done)

    fun uploadHar(uri: Uri, name: String, project: String, done: (Result<HarImport>) -> Unit) = call({
        api.uploadHar(getApplication<Application>().contentResolver, uri, name, project)
    }, done)

    fun enroll(project: String, remark: String, fields: Map<String, String>, done: (String?) -> Unit) {
        call({
            val obj = JSONObject()
            for ((k, v) in fields) obj.put(k, v)
            api.enroll(project, remark, obj)
        }) { r ->
            if (r.isSuccess) {
                refreshAll(true)
                done(null)
            } else {
                val e = r.exceptionOrNull()
                done(
                    when {
                        e is ApiException && e.code == "invalid_fields" -> "有必填项没填"
                        e is ApiException && e.code == "insufficient_credits" -> "insufficient_credits"
                        else -> e?.let { friendly(it) } ?: "提交失败，请稍后再试"
                    }
                )
            }
        }
    }

    // ------------------------------------------------------------------ credits / account / pay

    fun redeem(code: String, done: (RedeemResult?, String?) -> Unit) = call({ api.redeem(code) }) { r ->
        if (r.isSuccess) refreshAll(true)
        done(r.getOrNull(), r.exceptionOrNull()?.let { e ->
            if (e is ApiException) when {
                e.code == "invalid_code" -> "卡密无效或已使用"
                e.status == 401 -> "登录已过期，请重新登录"
                e.status == 429 -> rateLimitText(e)
                else -> e.message.ifBlank { "兑换暂时不可用，请稍后再试" }
            } else friendly(e)
        })
    }

    fun changePassword(old: String, new: String, done: (String?) -> Unit) = call({ api.changePassword(old, new) }) { r ->
        val error = r.exceptionOrNull()?.let { e ->
            if (e is ApiException) when (e.code) {
                "invalid_old_password" -> "旧密码不正确"
                "weak_password" -> "新密码至少 8 位"
                "same_password" -> "新密码不能和旧密码相同"
                else -> e.message
            } else friendly(e)
        }
        done(error)
    }

    fun tiers(done: (Result<List<Tier>>) -> Unit) = call({ api.tiers() }, done)

    fun fetchSummary(done: (Result<Summary>) -> Unit) = call({ api.summary() }, done)

    fun createPay(tier: String, payType: String, done: (Result<PayCreate>) -> Unit) = call({ api.createPay(tier, payType) }, done)

    fun syncPay(order: String, done: (Result<PaySync>) -> Unit) = call({ api.syncPay(order) }) { r ->
        if (r.isSuccess && r.getOrNull()?.status == "paid") refreshAll(true)
        done(r)
    }

    suspend fun syncPayWait(order: String): Result<PaySync> {
        return try {
            val r = withContext(Dispatchers.IO) { api.syncPay(order) }
            if (r.status == "paid") refreshAll(true)
            Result.success(r)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.status == 401) sessionExpired()
            Result.failure(e)
        } catch (e: LinkageError) {
            Result.failure(IOException(explain(e)))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------ ledger / images

    fun loadLedger() {
        if (ledgerLoading) return
        viewModelScope.launch {
            ledgerLoading = true
            ledgerError = ""
            try {
                val (s, page) = withContext(Dispatchers.IO) { api.summary() to api.ledger(100) }
                summary = s
                ledger = page
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.status == 401) sessionExpired() else ledgerError = friendly(e)
            } catch (e: Exception) {
                ledgerError = friendly(e)
            } finally {
                ledgerLoading = false
            }
        }
    }

    fun loadTutorialImage(path: String, done: (ByteArray?) -> Unit) {
        call({ api.fetchBytes(path) }, { done(it.getOrNull()) })
    }

    // ------------------------------------------------------------------ admin console

    fun openAdmin() {
        if (adminPage != null) return
        if (!adminUser.isNullOrBlank()) adminPage = AdminPage.Users
        else {
            adminPage = AdminPage.Login
            adminCall({ api.adminMe() }) { r ->
                val name = r.getOrNull()
                if (!name.isNullOrBlank()) {
                    adminUser = name
                    adminPage = AdminPage.Users
                } else {
                    adminUser = null
                    adminPage = AdminPage.Login
                }
            }
        }
    }

    fun adminNavigate(page: AdminPage) { adminPage = page }

    fun closeAdmin() { adminPage = null }

    fun adminLogin(username: String, password: String, done: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { api.adminLogin(username, password) }
                adminUser = username
                adminPage = AdminPage.Users
                done(null)
            } catch (e: ApiException) {
                done(e.message.ifBlank { if (e.status == 429) "登录失败次数过多，请稍后再试" else "用户名或密码不正确" })
            } catch (e: Exception) {
                done(friendly(e))
            }
        }
    }

    fun adminLogout() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { api.adminLogout() } }
            adminUser = null
            adminPage = AdminPage.Login
        }
    }

    fun <T> adminCall(work: suspend () -> T, done: (Result<T>) -> Unit) {
        viewModelScope.launch {
            val result: Result<T> = try {
                Result.success(withContext(Dispatchers.IO) { work() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.status == 401) {
                    api.clearAdminSession()
                    adminUser = null
                    adminPage = AdminPage.Login
                }
                Result.failure(e)
            } catch (e: LinkageError) {
                Result.failure(IOException(explain(e)))
            } catch (e: Exception) {
                Result.failure(e)
            }
            done(result)
        }
    }

    fun adminError(result: Result<*>): String? {
        val e = result.exceptionOrNull() ?: return null
        if (e is ApiException) {
            if (e.status == 401) return null
            return "${e.code}：${e.message}"
        }
        return friendly(e)
    }

    fun adminLoadUsers(done: (Result<List<AdminUser>>) -> Unit) = adminCall({ api.adminUsers() }, done)
    fun adminCreateUser(username: String, password: String, credits: Long, done: (Result<Unit>) -> Unit) =
        adminCall({ api.adminCreateUser(username, password, credits) }, done)
    fun adminUpdateUser(id: Long, delta: Int?, reason: String?, status: String?, done: (Result<Unit>) -> Unit) =
        adminCall({ api.adminUpdateUser(id, delta, reason, status) }, done)
    fun adminResetPassword(id: Long, password: String, done: (Result<Unit>) -> Unit) =
        adminCall({ api.adminResetPassword(id, password) }, done)

    fun adminLoadProjects(done: (Result<List<AdminProject>>) -> Unit) = adminCall({ api.adminProjects() }, done)
    fun adminCreateProject(body: JSONObject, done: (Result<Unit>) -> Unit) =
        adminCall({ api.adminCreateProject(body) }, done)
    fun adminUpdateProject(id: Long, body: JSONObject, done: (Result<Unit>) -> Unit) =
        adminCall({ api.adminUpdateProject(id, body) }, done)
    fun adminUploadImage(uri: Uri, name: String, done: (Result<String>) -> Unit) =
        adminCall({ api.adminUploadImage(getApplication<Application>().contentResolver, uri, name) }, done)

    fun adminLoadBatches(done: (Result<List<AdminBatch>>) -> Unit) = adminCall({ api.adminBatches() }, done)
    fun adminGenerateCards(amount: Long, count: Int, done: (Result<AdminCardsGenerated>) -> Unit) =
        adminCall({ api.adminGenerateCards(amount, count) }, done)
    fun adminVoidCards(batch: String, done: (Result<Unit>) -> Unit) =
        adminCall({ api.adminVoidCards(batch) }, done)

    fun adminLoadTokens(done: (Result<List<AdminToken>>) -> Unit) = adminCall({ api.adminTokens() }, done)
    fun adminCreateToken(project: String, label: String, done: (Result<AdminCreatedToken>) -> Unit) =
        adminCall({ api.adminCreateToken(project, label) }, done)
    fun adminRevokeToken(id: Long, done: (Result<Unit>) -> Unit) =
        adminCall({ api.adminRevokeToken(id) }, done)

    fun adminLoadInvites(done: (Result<List<AdminInvite>>) -> Unit) = adminCall({ api.adminInvites() }, done)
    fun adminCreateInvites(count: Int, note: String?, days: Int?, done: (Result<AdminCreatedInvites>) -> Unit) =
        adminCall({ api.adminCreateInvites(count, note, days) }, done)
    fun adminRevokeInvite(id: Long, done: (Result<Unit>) -> Unit) =
        adminCall({ api.adminRevokeInvite(id) }, done)

    fun adminLoadAudit(done: (Result<List<AdminAudit>>) -> Unit) =
        adminCall({ api.adminAudit(100) }, done)
}
