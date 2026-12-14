package org.dpdns.openfan.amaster.nativepilot

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caverock.androidsvg.SVG
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import java.net.URLDecoder
import kotlin.coroutines.resume

private data class HarImported(val field: String, val masked: String, val uid: String?, val nickname: String?, val matched: Int)
private data class PendingPick(val field: String, val account: HarAccount, val matched: Int)
private data class CreditShort(val need: Long, val have: Long, val short: Long)
private data class QrDone(val uid: String?, val nickname: String?)

@Composable
fun EnrollScreen(model: PilotModel, slug: String) {
    val c = LocalNativeColors.current
    val project = model.projects.find { it.id == slug }
    Box(Modifier.fillMaxSize()) {
        Atmosphere(AtmosphereKind.QUIET)
        if (project == null) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Box(Modifier.padding(start = 20.dp, top = 4.dp)) {
                    IconCircleButton(Icons.Outlined.ArrowBack, { model.back() }, "返回")
                }
                PageTitle("项目不存在", tight = true)
                Lede("这个项目可能已经下架，请返回项目中心重新选择。")
            }
        } else {
            EnrollForm(project, model)
        }
    }
}

@Composable
private fun EnrollForm(project: ProjectInfo, model: PilotModel) {
    val c = LocalNativeColors.current
    val isSms = project.authMode == "sms_mobile"
    val isQr = project.qrLogin == "netease" && !isSms
    val isOnce = project.type == "once"
    val qrFieldKey = remember(project) { project.fields.firstOrNull { it.type == "cookie" }?.key ?: "cookie" }

    var remark by rememberSaveable(project.id) { mutableStateOf("") }
    val values = remember(project.id) { mutableStateMapOf<String, String>() }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var creditShort by remember { mutableStateOf<CreditShort?>(null) }

    // SMS
    var phone by rememberSaveable(project.id) { mutableStateOf("") }
    var code by rememberSaveable(project.id) { mutableStateOf("") }
    var smsBusy by remember { mutableStateOf(false) }
    var cooldown by remember { mutableStateOf(0) }
    var smsHint by remember { mutableStateOf<String?>(null) }
    var smsEmptyConfirm by remember { mutableStateOf<String?>(null) }

    // QR
    var qrId by remember { mutableStateOf<String?>(null) }
    var qrImage by remember { mutableStateOf("") }
    var qrStatus by remember { mutableStateOf("") }
    var qrBusy by remember { mutableStateOf(false) }
    var qrDone by remember { mutableStateOf<QrDone?>(null) }

    // HAR
    var imported by remember { mutableStateOf<HarImported?>(null) }
    var choices by remember { mutableStateOf<HarImport?>(null) }
    var pending by remember { mutableStateOf<PendingPick?>(null) }
    var harBusy by remember { mutableStateOf(false) }
    var harError by remember { mutableStateOf<String?>(null) }
    var harPhase by remember { mutableStateOf<String?>(null) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val contentResolver = context.contentResolver

    fun applyPicked(picked: PendingPick) {
        values[picked.field] = picked.account.value
        imported = HarImported(picked.field, picked.account.tokenMasked, picked.account.uid, picked.account.nickname, picked.matched)
        choices = null
        pending = null
        harError = null
    }
    fun pickAccount(field: String, account: HarAccount, matched: Int) {
        val typed = values[field]?.trim().orEmpty()
        if (typed.isNotEmpty() && typed != account.value) {
            pending = PendingPick(field, account, matched)
        } else {
            applyPicked(PendingPick(field, account, matched))
        }
    }
    fun harErrorText(result: Result<HarImport>): String {
        val e = result.exceptionOrNull()
        if (e !is ApiException) return "导入失败，稍后再试"
        val body = e.body
        return when (e.code) {
            "invalid_har" -> "这个文件不是有效的 HAR（不是 JSON，或者不是抓包工具导出的）"
            "no_match" -> {
                val domains = body?.optJSONArray("domains")?.let { arr ->
                    List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
                } ?: emptyList()
                if (domains.isNotEmpty()) {
                    "这份 HAR 里没有找到登录请求。它里面有这些域名：${domains.take(4).joinToString("、")}${if (domains.size > 4) " 等" else ""}"
                } else "这份 HAR 里没有找到登录请求，换个时间点重新抓包"
            }
            "incomplete" -> {
                val missing = body?.optJSONArray("missing")?.let { arr ->
                    List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
                } ?: emptyList()
                "找到了登录请求，但缺少 ${missing.joinToString(" 和 ")}"
            }
            "file_too_large" -> "HAR 超过 100MB：在抓包工具里按域名过滤（只留目标站点）再导出，通常只剩几 MB"
            "unsupported_type" -> "只收 .har 文件"
            "har_not_supported" -> "这个项目不需要导入 HAR"
            else -> e.message.ifBlank { "导入失败，稍后再试" }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            harBusy = true
            harError = null
            choices = null
            harPhase = "正在读取文件…"
            val name = displayName(contentResolver, uri) ?: "capture.har"
            model.uploadHar(uri, name, project.id) { result ->
                harBusy = false
                harPhase = null
                val r = result.getOrNull()
                if (r == null) {
                    harError = harErrorText(result)
                } else if (r.accounts.isEmpty()) {
                    harError = "这份 HAR 里没有可用的账号"
                } else if (r.accounts.size == 1) {
                    pickAccount(r.field, r.accounts[0], r.matched)
                } else {
                    choices = r
                }
            }
        }
    }

    fun startQr() {
        if (qrBusy) return
        qrBusy = true
        qrDone = null
        qrStatus = "正在生成二维码…"
        model.startQr(project.id) { result ->
            qrBusy = false
            val r = result.getOrNull()
            if (r != null) {
                qrId = r.id
                qrImage = r.image
                qrStatus = "等待扫码"
            } else {
                qrStatus = model.errorText(result).ifBlank { "二维码没生成出来，再点一次" }
            }
        }
    }

    LaunchedEffect(qrId) {
        val id = qrId ?: return@LaunchedEffect
        while (isActive && qrId == id) {
            val result = suspendCancellableCoroutine<Result<QrPoll>> { cont ->
                model.pollQr(id) { if (cont.isActive) cont.resume(it) }
            }
            val r = result.getOrNull()
            if (r != null) {
                val cookie = r.fields["cookie"]
                if (r.phase == "done" && !cookie.isNullOrBlank()) {
                    values[qrFieldKey] = cookie
                    qrDone = QrDone(r.uid, r.nickname)
                    qrStatus = "已确认登录，凭证已自动填入"
                    qrId = null
                    qrImage = ""
                    break
                }
                if (r.status.isNotBlank()) qrStatus = r.status
                if (r.phase == "expired" || r.phase == "blocked" || r.phase == "failed") {
                    qrId = null
                    break
                }
            }
            delay(2000)
        }
    }

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown = maxOf(0, cooldown - 1)
        }
    }

    fun onSendSms() {
        if (smsBusy || cooldown > 0) return
        if (!Regex("^1\\d{10}$").matches(phone)) {
            error = "手机号填完整 11 位"
            return
        }
        error = null
        smsHint = null
        smsBusy = true
        model.sendSms(project.id, phone) { result ->
            smsBusy = false
            val r = result.getOrNull()
            if (r != null) {
                cooldown = r.resendAfter
                smsHint = "验证码已发送，注意查收短信"
            } else {
                val e = result.exceptionOrNull() as? ApiException
                if (e?.status == 429) cooldown = e.retryAfter ?: 60
                error = when {
                    e?.status == 429 -> e.message
                    e?.code == "invalid_phone" -> "手机号格式不对"
                    else -> e?.message ?: "验证码没发出去，稍后再试"
                }
            }
        }
    }

    fun showCreditShort() {
        model.fetchSummary { result ->
            val have = result.getOrNull()?.credits ?: 0L
            val need = project.price
            creditShort = CreditShort(need, have, maxOf(0L, need - have))
        }
    }

    fun submit() {
        if (busy) return
        if (isSms) {
            if (!Regex("^1\\d{10}$").matches(phone)) {
                error = "手机号填完整 11 位"
                return
            }
            if (!Regex("^\\d{4}$").matches(code)) {
                error = "验证码是 4 位数字"
                return
            }
            error = null
            busy = true
            model.verifySms(project.id, phone, code, remark.trim().ifBlank { null }, false) { result ->
                busy = false
                if (result.isSuccess) {
                    model.finishEnroll()
                } else {
                    val e = result.exceptionOrNull() as? ApiException
                    when (e?.code) {
                        "invalid_code" -> error = "验证码不对或已过期，重新获取一个"
                        "sms_code_locked" -> error = "验证码错误次数过多，请 10 分钟后再试"
                        "insufficient_credits" -> showCreditShort()
                        "account_empty" -> smsEmptyConfirm = e.message ?: "这个手机号在追书名下是 0 金币的新号，确认要开号吗？"
                        else -> error = if (e?.status == 429) e.message else (e?.message ?: "上车失败，请稍后再试")
                    }
                }
            }
            return
        }
        val missing = mutableListOf<String>()
        if (remark.isBlank()) missing.add("备注名")
        project.fields.filter { it.required && values[it.key].isNullOrBlank() }.forEach { f ->
            missing.add(f.label.ifBlank { defaultFieldLabel(f.type) })
        }
        if (missing.isNotEmpty()) {
            error = "请填写：${missing.joinToString("、")}"
            return
        }
        error = null
        busy = true
        model.enroll(project.id, remark.trim(), values.toMap()) { err ->
            busy = false
            when {
                err == null -> model.finishEnroll()
                err == "insufficient_credits" -> showCreditShort()
                err == "invalid_fields" -> error = "有必填项没填"
                else -> error = err
            }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        ) {
            Box(Modifier.padding(start = 20.dp, top = 4.dp)) {
                IconCircleButton(Icons.Outlined.ArrowBack, { model.back() }, "返回")
            }
            PageTitle(project.name, tight = true)
            if (project.desc.isNotBlank()) Lede(project.desc)

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                GlassPanel(radius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    if (isQr) {
                        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 16.dp)) {
                            Text("扫码登录，自动填凭证", color = c.ink, fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text("手机网易云 App → 右上角「扫一扫」", color = c.ink2, fontSize = 13.sp)
                            Spacer(Modifier.height(12.dp))
                            if (qrId != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    QrImageView(qrImage)
                                    Spacer(Modifier.width(16.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(qrStatus, color = c.ink2, fontSize = 13.sp, lineHeight = 19.sp)
                                        PillButton("刷新二维码", { startQr() }, loading = qrBusy, height = 40.dp)
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    PillButton("生成二维码", { startQr() }, primary = true, loading = qrBusy, height = 46.dp, fontSize = 17.sp)
                                    Text(
                                        if (qrDone != null) "扫码成功" else qrStatus.ifBlank { "点一下出码，扫完自动填好登录凭证" },
                                        color = c.ink2, fontSize = 13.sp, lineHeight = 19.sp,
                                    )
                                }
                            }
                            if (qrDone != null) {
                                Note(
                                    "已识别 ${qrDone?.nickname ?: "账号"}${qrDone?.uid?.let { " · uid=$it" } ?: ""}，凭证已填进下面的「登录凭证」，直接提交上车即可。",
                                    modifier = Modifier.padding(top = 12.dp), color = c.ink,
                                )
                            }
                        }
                        NativeDivider()
                    }

                    FormField(
                        "备注名", remark, { remark = it; error = null },
                        placeholder = if (isSms) "留空就用对方昵称" else "例如 主号",
                        imeAction = androidx.compose.ui.text.input.ImeAction.Next,
                    )

                    if (isSms) {
                        NativeDivider(18.dp)
                        FormField(
                            "手机号", phone,
                            { phone = it.filter { ch -> ch.isDigit() }.take(11); error = null },
                            placeholder = "11 位手机号", keyboardType = KeyboardType.Number,
                        )
                        NativeDivider(18.dp)
                        FormField(
                            "验证码", code,
                            { code = it.filter { ch -> ch.isDigit() }.take(4); error = null },
                            placeholder = "4 位数字", keyboardType = KeyboardType.Number,
                            imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                            trailing = {
                                TextBtn(
                                    when {
                                        cooldown > 0 -> "${cooldown}s 后重发"
                                        smsBusy -> "发送中…"
                                        else -> "发送验证码"
                                    },
                                    { onSendSms() },
                                    enabled = !smsBusy && cooldown == 0 && Regex("^1\\d{10}$").matches(phone),
                                    fontSize = 13.sp, color = c.amberText,
                                )
                            },
                        )
                        if (smsHint != null) {
                            Box(Modifier.padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 10.dp)) { Note(smsHint.orEmpty()) }
                        }
                    } else {
                        project.fields.forEach { field ->
                            NativeDivider(18.dp)
                            val label = field.label.ifBlank { defaultFieldLabel(field.type) }
                            if (field.type == "cookie") {
                                FormFieldBlock(label, values[field.key].orEmpty(), { values[field.key] = it })
                            } else {
                                FormField(
                                    label, values[field.key].orEmpty(),
                                    { values[field.key] = it; if (imported?.field == field.key) imported = null },
                                    password = field.type == "password",
                                )
                            }
                            val hit = imported
                            if (hit != null && hit.field == field.key) {
                                Note(
                                    "已从 HAR 识别：${hit.uid?.let { "uid=$it " } ?: ""}${hit.nickname?.let { "昵称 $it · " } ?: ""}${hit.masked}",
                                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 8.dp),
                                )
                            }
                        }
                    }
                }

                if (project.harDomains.isNotEmpty()) {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !harBusy) { picker.launch("*/*") },
                        radius = 24.dp,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.InsertDriveFile, null, Modifier.size(22.dp), tint = c.ink2)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (harBusy) harPhase ?: "正在识别…" else if (imported != null) "已导入 HAR" else "导入 HAR 文件",
                                    color = c.ink, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    when {
                                        harBusy -> "解析中，别关页面"
                                        imported != null -> "${imported?.uid?.let { "uid=$it " } ?: ""}${imported?.masked} · 点击可重新导入"
                                        else -> "上传后自动填好账号凭证"
                                    },
                                    color = c.ink2, fontSize = 15.sp, maxLines = 1,
                                )
                            }
                            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = c.ink3)
                        }
                    }

                    val choicesValue = choices
                    if (choicesValue != null) {
                        GlassPanel(radius = 24.dp, padding = PaddingValues(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Note("这份 HAR 里有 ${choicesValue.accounts.size} 个账号，选一个要上车的：")
                            Spacer(Modifier.height(8.dp))
                            choicesValue.accounts.forEachIndexed { index, a ->
                                if (index > 0) NativeDivider()
                                Row(
                                    Modifier.fillMaxWidth().clickable { pickAccount(choicesValue.field, a, choicesValue.matched) }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "${a.nickname ?: "未命名"}${a.uid?.let { " · uid=$it" } ?: ""}",
                                            color = c.ink, fontSize = 16.sp, maxLines = 1,
                                        )
                                        Text(a.tokenMasked, color = c.ink2, fontSize = 13.sp)
                                    }
                                    Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = c.ink3)
                                }
                            }
                        }
                    }

                    val pendingValue = pending
                    if (pendingValue != null) {
                        GlassPanel(radius = 24.dp, padding = PaddingValues(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Note("输入框里已经有内容，导入会覆盖它（${pendingValue.account.uid?.let { "uid=$it " } ?: ""}${pendingValue.account.tokenMasked}）。")
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PillButton("覆盖", { applyPicked(pendingValue) }, height = 40.dp)
                                PillButton("保留原样", { pending = null }, height = 40.dp)
                            }
                        }
                    }

                    if (harError != null) {
                        Text(harError.orEmpty(), color = c.ink2, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(horizontal = 2.dp))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("本次消耗", color = c.ink2, fontSize = 13.sp)
                    Spacer(Modifier.height(2.dp))
                    Text("${project.price} 积分", color = c.ink, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
                Column(Modifier.weight(1f)) {
                    Text("有效期", color = c.ink2, fontSize = 13.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(if (isOnce) "一次性" else "${project.days} 天", color = c.ink, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
            }
            PrimaryCta(
                if (project.price > 0) "提交并扣除 ${project.price} 积分" else "免费上车",
                { submit() }, loading = busy,
            )
            if (error != null) {
                Text(error.orEmpty(), color = c.danger, fontSize = 15.sp, lineHeight = 22.sp)
            }
        }
    }

    val creditShortValue = creditShort
    if (creditShortValue != null) {
        DialogCard(
            title = "积分不足",
            onDismiss = { creditShort = null },
            actions = {
                PillButton("知道了", { creditShort = null }, Modifier.weight(1f), height = 46.dp)
                PillButton("去兑换积分", { creditShort = null; model.goRedeem() }, Modifier.weight(1f), primary = true, height = 46.dp)
            },
        ) {
            FactRowSimple("需要", "${creditShortValue.need} 积分")
            FactRowSimple("你现在有", "${creditShortValue.have} 积分")
            FactRowSimple("还差", "${creditShortValue.short} 积分")
        }
    }

    val smsEmpty = smsEmptyConfirm
    if (smsEmpty != null) {
        DialogCard(
            title = "确认用这个手机号开号？",
            onDismiss = { smsEmptyConfirm = null },
            actions = {
                PillButton("取消", { smsEmptyConfirm = null; error = "已取消：这个手机号对应的是追书新号，不是你原来的账号，没有扣分。" }, Modifier.weight(1f), height = 46.dp)
                PillButton("确认开号", {
                    smsEmptyConfirm = null
                    busy = true
                    model.verifySms(project.id, phone, code, remark.trim().ifBlank { null }, true) { result ->
                        busy = false
                        if (result.isSuccess) model.finishEnroll()
                        else {
                            val e = result.exceptionOrNull() as? ApiException
                            if (e?.code == "insufficient_credits") showCreditShort()
                            else error = e?.message ?: "上车失败，请稍后再试"
                        }
                    }
                }, Modifier.weight(1f), primary = true, height = 46.dp)
            },
        ) {
            Note(smsEmpty)
            Note("如果你要的是手机上原来那个号，请改用「登录凭证」方式上车。")
        }
    }
}

@Composable
private fun FactRowSimple(label: String, value: String) {
    val c = LocalNativeColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.ink2, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(value, color = c.ink, fontSize = 15.sp)
    }
}

private fun displayName(resolver: ContentResolver, uri: Uri): String? {
    val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
    return runCatching {
        resolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}

@Composable
private fun QrImageView(dataUrl: String) {
    val c = LocalNativeColors.current
    val bitmap = remember(dataUrl) { decodeQrSvg(dataUrl) }
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(150.dp).background(Color.White, shape).border(1.dp, c.hairline, shape).padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = "网易云登录二维码", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            Text("二维码解析失败", color = Color(0xFF6E6E73), fontSize = 12.sp)
        }
    }
}

private fun decodeQrSvg(dataUrl: String): androidx.compose.ui.graphics.ImageBitmap? {
    return runCatching {
        val comma = dataUrl.indexOf(',')
        if (comma < 0) return null
        val meta = dataUrl.substring(0, comma)
        val payload = dataUrl.substring(comma + 1)
        val svgText = if (meta.contains("base64")) {
            String(Base64.decode(payload, Base64.DEFAULT))
        } else {
            URLDecoder.decode(payload, "UTF-8")
        }
        val svg = SVG.getFromString(svgText)
        runCatching {
            svg.setDocumentWidth("600")
            svg.setDocumentHeight("600")
        }
        val picture = svg.renderToPicture()
        if (picture.width <= 0 || picture.height <= 0) return null
        val bitmap = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        val scale = 600f / maxOf(picture.width, picture.height).toFloat()
        canvas.scale(scale, scale)
        val dx = (600f / scale - picture.width) / 2f
        val dy = (600f / scale - picture.height) / 2f
        canvas.translate(dx, dy)
        picture.draw(canvas)
        bitmap.asImageBitmap()
    }.getOrNull()
}
