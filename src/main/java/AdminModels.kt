package org.dpdns.openfan.amaster.nativepilot

import org.json.JSONArray
import org.json.JSONObject

data class AdminUser(
    val id: Long, val username: String, val credits: Long, val status: String,
    val createdAt: String?, val qq: String?, val accounts: Int,
)

data class AdminField(val key: String, val label: String, val type: String, val required: Boolean)

data class AdminProject(
    val id: Long, val slug: String, val name: String, val description: String,
    val creditPrice: Long, val validityDays: Int?, val type: String, val status: String,
    val invalidErrorCodes: List<String>, val harDomains: List<String>,
    val cardLabels: List<String>, val resultLabels: List<String>,
    val tutorialMd: String?, val fields: List<AdminField>,
)

data class AdminBatch(
    val issueBatch: String, val amount: Long, val total: Int, val unused: Int, val used: Int,
    val void: Int, val createdAt: String, val operator: String?,
)

data class AdminToken(
    val id: Long, val project: String, val projectName: String, val prefix: String, val label: String,
    val state: String, val createdAt: String, val lastUsedAt: String?, val revokedAt: String?,
)

data class AdminInvite(
    val id: Long, val prefix: String, val note: String?, val status: String,
    val createdAt: String, val expiresAt: String?, val usedByName: String?,
    val usedAt: String?, val revokedAt: String?,
)

data class AdminAudit(
    val id: Long, val adminUsername: String?, val action: String, val targetType: String,
    val targetId: String?, val detail: String?, val ip: String?, val createdAt: String,
)

data class AdminCreatedToken(val token: String, val project: String, val prefix: String)

data class AdminCreatedInvites(val codes: List<Pair<Long, String>>, val expiresAt: String?)

data class AdminCardsGenerated(val batch: String, val amount: Long, val codes: List<String>)

data class AdminErrorCode(val code: String, val kind: String, val label: String)

val ADMIN_ERROR_CODES = listOf(
    AdminErrorCode("E_ACCOUNT_BANNED", "platform", "平台封禁账号"),
    AdminErrorCode("E_PLATFORM_MAINTENANCE", "platform", "平台维护中"),
    AdminErrorCode("E_LOGIN_EXPIRED", "user", "凭证过期"),
    AdminErrorCode("E_WRONG_PASSWORD", "user", "密码错误"),
    AdminErrorCode("E_RATE_LIMITED", "transient", "被目标平台限频"),
    AdminErrorCode("E_NETWORK", "transient", "网络错误"),
    AdminErrorCode("E_UNKNOWN", "unknown", "未知错误"),
)

private fun JSONObject.strList(name: String): List<String> {
    val arr = optJSONArray(name) ?: return emptyList()
    return List(arr.length()) { i -> arr.optString(i) }
}

internal fun parseAdminUser(o: JSONObject) = AdminUser(
    o.optLong("id"), o.optString("username"), o.optLong("credits"), o.optString("status"),
    o.stringOrNull("created_at"), o.stringOrNull("qq"), o.optInt("accounts"),
)

internal fun parseAdminUsers(text: String): List<AdminUser> {
    val arr = JSONArray(text)
    return List(arr.length()) { i -> parseAdminUser(arr.getJSONObject(i)) }
}

internal fun parseAdminProject(o: JSONObject): AdminProject {
    val fieldsArr = o.optJSONArray("fields") ?: JSONArray()
    val fields = List(fieldsArr.length()) { i ->
        val f = fieldsArr.getJSONObject(i)
        val req = when (val v = f.opt("required")) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            is String -> v == "1" || v.equals("true", true)
            else -> false
        }
        AdminField(f.optString("key"), f.optString("label"), f.optString("type"), req)
    }
    return AdminProject(
        id = o.optLong("id"), slug = o.optString("slug"), name = o.optString("name"),
        description = o.optString("description"), creditPrice = o.optLong("credit_price"),
        validityDays = if (o.isNull("validity_days")) null else o.optInt("validity_days"),
        type = o.optString("type"), status = o.optString("status"),
        invalidErrorCodes = o.strList("invalid_error_codes"), harDomains = o.strList("har_domains"),
        cardLabels = o.strList("card_labels"), resultLabels = o.strList("result_labels"),
        tutorialMd = o.stringOrNull("tutorial_md"), fields = fields,
    )
}

internal fun parseAdminProjects(text: String): List<AdminProject> {
    val arr = JSONArray(text)
    return List(arr.length()) { i -> parseAdminProject(arr.getJSONObject(i)) }
}

internal fun parseAdminBatches(text: String): List<AdminBatch> {
    val arr = JSONObject(text).optJSONArray("batches") ?: JSONArray()
    return List(arr.length()) { i ->
        val o = arr.getJSONObject(i)
        AdminBatch(
            o.optString("issue_batch"), o.optLong("amount"), o.optInt("total"), o.optInt("unused"),
            o.optInt("used"), o.optInt("void"), o.optString("created_at"), o.stringOrNull("operator"),
        )
    }
}

internal fun parseAdminTokens(text: String): List<AdminToken> {
    val arr = JSONArray(text)
    return List(arr.length()) { i ->
        val o = arr.getJSONObject(i)
        AdminToken(
            o.optLong("id"), o.optString("project"), o.optString("project_name"), o.optString("prefix"),
            o.optString("label"), o.optString("state"), o.optString("created_at"),
            o.stringOrNull("last_used_at"), o.stringOrNull("revoked_at"),
        )
    }
}

internal fun parseAdminInvites(text: String): List<AdminInvite> {
    val arr = JSONArray(text)
    return List(arr.length()) { i ->
        val o = arr.getJSONObject(i)
        AdminInvite(
            o.optLong("id"), o.optString("prefix"), o.stringOrNull("note"), o.optString("status"),
            o.optString("created_at"), o.stringOrNull("expires_at"), o.stringOrNull("used_by_name"),
            o.stringOrNull("used_at"), o.stringOrNull("revoked_at"),
        )
    }
}

internal fun parseAdminAudit(text: String): List<AdminAudit> {
    val arr = JSONArray(text)
    return List(arr.length()) { i ->
        val o = arr.getJSONObject(i)
        AdminAudit(
            o.optLong("id"), o.stringOrNull("admin_username"), o.optString("action"),
            o.optString("target_type"), o.stringOrNull("target_id"), o.stringOrNull("detail"),
            o.stringOrNull("ip"), o.optString("created_at"),
        )
    }
}

internal fun parseCreatedToken(text: String): AdminCreatedToken {
    val o = JSONObject(text)
    return AdminCreatedToken(o.optString("token"), o.optString("project"), o.optString("prefix"))
}

internal fun parseCreatedInvites(text: String): AdminCreatedInvites {
    val o = JSONObject(text)
    val arr = o.optJSONArray("codes") ?: JSONArray()
    val codes = List(arr.length()) { i ->
        val c = arr.getJSONObject(i)
        c.optLong("id") to c.optString("code")
    }
    return AdminCreatedInvites(codes, o.stringOrNull("expires_at"))
}
