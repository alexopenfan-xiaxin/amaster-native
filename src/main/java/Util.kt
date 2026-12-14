package org.dpdns.openfan.amaster.nativepilot

import java.text.NumberFormat
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val utcStamp = DateTimeFormatter.ofPattern("MM-dd", Locale.CHINA)
private val localDate = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.CHINA)
private val localClock = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
private val localClockSec = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.CHINA)
private val ledgerStamp = DateTimeFormatter.ofPattern("M 月 d 日 HH:mm", Locale.CHINA)

fun parseIso(iso: String?): Instant? {
    if (iso.isNullOrBlank()) return null
    return runCatching { Instant.parse(iso) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull()
}

fun stamp(iso: String?): String {
    val instant = parseIso(iso) ?: return "—"
    return utcStamp.format(instant.atOffset(ZoneOffset.UTC))
}

fun calendarDate(iso: String?): String {
    val instant = parseIso(iso) ?: return "—"
    return localDate.format(instant.atZone(ZoneId.systemDefault()))
}

fun clock(iso: String?): String {
    val instant = parseIso(iso) ?: return "—"
    return localClock.format(instant.atZone(ZoneId.systemDefault()))
}

fun clockSec(iso: String?): String {
    val instant = parseIso(iso) ?: return "—"
    return localClockSec.format(instant.atZone(ZoneId.systemDefault()))
}

fun ledgerWhen(iso: String?): String {
    val instant = parseIso(iso) ?: return "—"
    return ledgerStamp.format(instant.atZone(ZoneId.systemDefault()))
}

fun nowIso(): String = Instant.now().toString()

fun formatNumber(value: Long): String = NumberFormat.getIntegerInstance(Locale.CHINA).format(value)

fun formatNumber(value: Int): String = formatNumber(value.toLong())

fun expiresWithinWeek(account: Account): Boolean =
    account.status == "active" && account.daysLeft != null && account.daysLeft <= 7

fun toneClass(account: Account): String {
    if (account.status != "active") return ""
    val left = account.daysLeft ?: return ""
    return when {
        left <= 1 -> "urgent"
        left <= 3 -> "warn"
        else -> ""
    }
}

fun expiryCell(account: Account, project: ProjectInfo?): String {
    if (project?.type == "once") return "一次性"
    if (account.status != "active") return "已失效"
    return account.daysLeft?.let { "$it 天" } ?: "—"
}

fun previewExpires(iso: String?, days: Int): String {
    val now = System.currentTimeMillis()
    val current = parseIso(iso)?.toEpochMilli() ?: now
    val base = maxOf(now, current)
    return Instant.ofEpochMilli(base + days * 86_400_000L).toString()
}

fun defaultFieldLabel(type: String): String = when (type) {
    "password" -> "密码"
    "cookie" -> "Cookie"
    "text" -> "账号"
    else -> "字段"
}
