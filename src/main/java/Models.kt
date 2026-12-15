package org.dpdns.openfan.amaster.nativepilot

import org.json.JSONArray
import org.json.JSONObject

data class User(
    val id: Long,
    val username: String,
    val credits: Long,
    val status: String = "active",
    val createdAt: String? = null,
    val qq: String? = null,
)

data class Summary(
    val credits: Long,
    val projectCount: Int,
    val activeAccountCount: Int,
    val expiringCount: Int,
)

data class FieldDef(val key: String, val label: String, val type: String, val required: Boolean)

data class ProjectInfo(
    val id: String,
    val name: String,
    val desc: String,
    val price: Long,
    val days: Int,
    val type: String,
    val fields: List<FieldDef>,
    val authMode: String,
    val qrLogin: String,
    val harDomains: List<String>,
    val cardLabels: List<String>,
    val resultLabels: List<String>,
)

data class ResultRow(val label: String, val value: String)

data class LastResult(val ok: Boolean, val message: String?, val at: String)

data class Account(
    val id: Long,
    val projectId: String,
    val remark: String,
    val status: String,
    val pausedAt: String?,
    val primaryValueMasked: String?,
    val fieldsMasked: Map<String, String>,
    val startedAt: String,
    val expiresAt: String?,
    val daysLeft: Int?,
    val lastRows: List<ResultRow>,
    val lastAt: String?,
    val lastResult: LastResult?,
)

data class LedgerEntry(
    val id: Long,
    val createdAt: String,
    val kind: String,
    val delta: Long,
    val balanceAfter: Long,
    val action: String,
    val detail: String?,
    val reason: String,
    val days: Int?,
)

data class LedgerPage(val items: List<LedgerEntry>, val hasMore: Boolean, val nextBeforeId: Long?)

data class Tutorial(val md: String?, val updatedAt: String?)

data class Overview(val user: User?, val projects: List<ProjectInfo>, val accounts: List<Account>)

data class QrStart(val id: String, val image: String, val expiresIn: Int)

data class QrPoll(
    val phase: String,
    val status: String,
    val fields: Map<String, String>,
    val uid: String?,
    val nickname: String?,
)

data class HarAccount(
    val deviceId: String,
    val tokenMasked: String,
    val uid: String?,
    val nickname: String?,
    val value: String,
)

data class HarImport(
    val field: String,
    val matched: Int,
    val accounts: List<HarAccount>,
    val elapsedMs: Long,
    val mode: String,
)

data class Tier(val id: String, val moneyFen: Long, val moneyYuan: String, val credits: Long, val test: Boolean)

data class PayCreate(val payUrl: String, val outTradeNo: String)

data class PaySync(val status: String, val credits: Long, val expired: Boolean)

data class QueryStart(
    val sync: Boolean,
    val rows: List<ResultRow>,
    val note: String?,
    val at: String?,
    val taskId: Long,
)

data class TaskOutcome(
    val status: String,
    val rows: List<ResultRow>,
    val text: String?,
    val errorCode: String?,
)

data class RenewResult(val expiresAt: String, val creditsNow: Long, val daysAdded: Int)

data class DeleteResult(val refundAmount: Long, val creditsNow: Long)

data class RedeemResult(val amount: Long, val creditsNow: Long)

data class SmsSendResult(val resendAfter: Int)

class ApiException(
    val status: Int,
    val code: String,
    override val message: String,
    val retryAfter: Int? = null,
    val body: JSONObject? = null,
) : java.io.IOException(message)

internal fun JSONObject.stringOrNull(name: String): String? {
    if (!has(name) || isNull(name)) return null
    return optString(name).takeIf { it.isNotEmpty() }
}

internal fun JSONObject.stringArray(name: String): List<String> {
    val array = optJSONArray(name) ?: return emptyList()
    return List(array.length()) { i -> array.optString(i) }.filter { it.isNotEmpty() }
}

internal fun parseRows(array: JSONArray?): List<ResultRow> {
    if (array == null) return emptyList()
    return buildList {
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val label = o.optString("label")
            val value = o.optString("value")
            if (label.isNotEmpty() || value.isNotEmpty()) add(ResultRow(label, value))
        }
    }
}

internal fun parseUser(o: JSONObject) = User(
    id = o.optLong("id"),
    username = o.optString("username"),
    credits = o.optLong("credits"),
    status = o.optString("status", "active"),
    createdAt = o.stringOrNull("created_at"),
    qq = o.stringOrNull("qq")?.takeIf { it.isNotBlank() },
)

internal fun parseProject(o: JSONObject): ProjectInfo {
    val fieldsArr = o.optJSONArray("fields")
    val fields = if (fieldsArr == null) emptyList() else buildList {
        for (i in 0 until fieldsArr.length()) {
            val f = fieldsArr.optJSONObject(i) ?: continue
            add(
                FieldDef(
                    key = f.optString("key"),
                    label = f.optString("label"),
                    type = f.optString("type", "text"),
                    required = f.optBoolean("required", false),
                )
            )
        }
    }
    return ProjectInfo(
        id = o.optString("id"),
        name = o.optString("name"),
        desc = o.optString("desc"),
        price = o.optLong("price"),
        days = o.optInt("days"),
        type = o.optString("type", "periodic"),
        fields = fields,
        authMode = o.optString("auth_mode", "fields"),
        qrLogin = o.optString("qr_login"),
        harDomains = o.stringArray("har_domains"),
        cardLabels = o.stringArray("card_labels"),
        resultLabels = o.stringArray("result_labels"),
    )
}

internal fun parseProjectList(text: String): List<ProjectInfo> {
    val arr = JSONArray(text)
    return List(arr.length()) { i -> parseProject(arr.getJSONObject(i)) }
}

internal fun parseAccount(o: JSONObject): Account {
    val masked = linkedMapOf<String, String>()
    o.optJSONObject("fields_masked")?.let { m ->
        for (key in m.keys()) masked[key] = m.optString(key)
    }
    val lastResult = o.optJSONObject("last_result")?.let {
        LastResult(it.optBoolean("ok", false), it.stringOrNull("message"), it.optString("at"))
    }
    return Account(
        id = o.optLong("id"),
        projectId = o.optString("project_id"),
        remark = o.optString("remark"),
        status = o.optString("status", "active"),
        pausedAt = o.stringOrNull("paused_at"),
        primaryValueMasked = o.stringOrNull("primary_value_masked"),
        fieldsMasked = masked,
        startedAt = o.optString("started_at"),
        expiresAt = o.stringOrNull("expires_at"),
        daysLeft = if (o.isNull("days_left") || !o.has("days_left")) null else o.optInt("days_left"),
        lastRows = parseRows(o.optJSONArray("last_rows")),
        lastAt = o.stringOrNull("last_at"),
        lastResult = lastResult,
    )
}

internal fun parseAccountList(arr: JSONArray): List<Account> =
    List(arr.length()) { i -> parseAccount(arr.getJSONObject(i)) }

internal fun parseLedgerEntry(o: JSONObject): LedgerEntry {
    val action = o.optString("action").ifBlank { o.optString("reason") }
    return LedgerEntry(
        id = o.optLong("id"),
        createdAt = o.optString("created_at"),
        kind = o.optString("kind"),
        delta = o.optLong("delta"),
        balanceAfter = o.optLong("balance_after"),
        action = action,
        detail = o.stringOrNull("detail"),
        reason = o.optString("reason"),
        days = if (o.isNull("days") || !o.has("days")) null else o.optInt("days"),
    )
}

internal fun parseLedgerPage(text: String): LedgerPage {
    val o = JSONObject(text)
    val arr = o.optJSONArray("items") ?: JSONArray()
    return LedgerPage(
        items = List(arr.length()) { i -> parseLedgerEntry(arr.getJSONObject(i)) },
        hasMore = o.optBoolean("has_more", false),
        nextBeforeId = if (o.isNull("next_before_id") || !o.has("next_before_id")) null else o.optLong("next_before_id"),
    )
}

internal fun parseSummary(o: JSONObject) = Summary(
    credits = o.optLong("credits"),
    projectCount = o.optInt("project_count"),
    activeAccountCount = o.optInt("active_account_count"),
    expiringCount = o.optInt("expiring_count"),
)

internal fun parseOverview(text: String): Overview {
    val o = JSONObject(text)
    val user = o.optJSONObject("user")?.let { parseUser(it) }
    val projectsArr = o.optJSONArray("projects") ?: JSONArray()
    val accountsArr = o.optJSONArray("accounts") ?: JSONArray()
    return Overview(
        user = user,
        projects = List(projectsArr.length()) { i -> parseProject(projectsArr.getJSONObject(i)) },
        accounts = parseAccountList(accountsArr),
    )
}

internal fun parseTutorial(text: String): Tutorial {
    val o = JSONObject(text)
    return Tutorial(o.stringOrNull("tutorial_md"), o.stringOrNull("updated_at"))
}

internal fun parseQrStart(text: String): QrStart {
    val o = JSONObject(text)
    return QrStart(o.optString("id"), o.optString("image"), o.optInt("expires_in", 180))
}

internal fun parseQrPoll(text: String): QrPoll {
    val o = JSONObject(text)
    val fields = linkedMapOf<String, String>()
    o.optJSONObject("fields")?.let { f ->
        for (key in f.keys()) fields[key] = f.optString(key)
    }
    return QrPoll(
        phase = o.optString("phase"),
        status = o.optString("status"),
        fields = fields,
        uid = o.stringOrNull("uid"),
        nickname = o.stringOrNull("nickname"),
    )
}

internal fun parseHarImport(text: String): HarImport {
    val o = JSONObject(text)
    val arr = o.optJSONArray("accounts") ?: JSONArray()
    val accounts = List(arr.length()) { i ->
        val a = arr.getJSONObject(i)
        HarAccount(
            deviceId = a.optString("device_id"),
            tokenMasked = a.optString("token_masked"),
            uid = a.stringOrNull("uid"),
            nickname = a.stringOrNull("nickname"),
            value = a.optString("value"),
        )
    }
    return HarImport(
        field = o.optString("field"),
        matched = o.optInt("matched"),
        accounts = accounts,
        elapsedMs = o.optLong("elapsed_ms"),
        mode = o.optString("mode"),
    )
}

internal fun parseTiers(text: String): List<Tier> {
    val arr = JSONObject(text).optJSONArray("tiers") ?: JSONArray()
    return List(arr.length()) { i ->
        val o = arr.getJSONObject(i)
        Tier(
            id = o.optString("id"),
            moneyFen = o.optLong("money_fen"),
            moneyYuan = o.optString("money_yuan"),
            credits = o.optLong("credits"),
            test = o.optBoolean("test", false),
        )
    }
}

internal fun parseQueryStart(text: String): QueryStart {
    val o = JSONObject(text)
    if (o.optString("mode") == "sync") {
        return QueryStart(
            sync = true,
            rows = parseRows(o.optJSONArray("rows")),
            note = o.stringOrNull("note"),
            at = o.stringOrNull("at"),
            taskId = 0,
        )
    }
    return QueryStart(false, emptyList(), null, null, o.optLong("task_id"))
}

internal fun parseTask(text: String): TaskOutcome {
    val o = JSONObject(text)
    val result = o.optJSONObject("result")
    return TaskOutcome(
        status = o.optString("status"),
        rows = parseRows(result?.optJSONArray("rows")),
        text = result?.stringOrNull("text"),
        errorCode = o.stringOrNull("error_code"),
    )
}

internal fun parseTierList(text: String) = parseTiers(text)
