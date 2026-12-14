package org.dpdns.openfan.amaster.nativepilot

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private val ABg = Color(0xFFF6F6F4)
private val AInk = Color(0xFF17171A)
private val AMuted = Color(0xFF6E6E73)
private val ABorder = Color(0xFFE6E6E2)
private val ALine = Color(0xFFEFEFEC)
private val ADanger = Color(0xFFC2452D)
private val AWell = Color(0xFFECECE9)

@Composable
fun AdminRoot(model: PilotModel) {
    val page = model.adminPage ?: return
    var drawer by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(ABg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Surface(color = ABg, border = BorderStroke(0.dp, Color.Transparent), modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { drawer = true }, shape = CircleShape, color = Color.Transparent,
                        contentColor = AInk, modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Menu, "菜单", Modifier.size(22.dp), tint = AInk)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("a 大师 · 管理端", color = AInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(ABorder))
            Box(Modifier.weight(1f)) {
                if (page == AdminPage.Login) AdminLoginScreen(model)
                else when (page) {
                    AdminPage.Users -> AdminUsersScreen(model)
                    AdminPage.Projects -> AdminProjectsScreen(model)
                    AdminPage.Cards -> AdminCardsScreen(model)
                    AdminPage.Tokens -> AdminTokensScreen(model)
                    AdminPage.Invites -> AdminInvitesScreen(model)
                    AdminPage.Audit -> AdminAuditScreen(model)
                    else -> AdminUsersScreen(model)
                }
            }
        }
        if (drawer) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.28f))
                        .clickable { drawer = false }
                )
                Surface(
                    modifier = Modifier.fillMaxHeight().width(280.dp),
                    color = Color.White,
                    contentColor = AInk,
                    shadowElevation = 10.dp,
                ) {
                    Column(Modifier.statusBarsPadding().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
                        Text("a 大师 · 管理端", color = AInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                        val items = listOf(
                            AdminPage.Users to "用户", AdminPage.Projects to "项目", AdminPage.Cards to "卡密",
                            AdminPage.Tokens to "令牌", AdminPage.Invites to "邀请码", AdminPage.Audit to "审计",
                            AdminPage.Login to "登录",
                        )
                        items.forEach { (target, label) ->
                            val active = target == page
                            Row(
                                Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 8.dp)
                                    .background(if (active) AWell else Color.Transparent, RoundedCornerShape(8.dp))
                                    .clickable { drawer = false; if (target == AdminPage.Login) model.adminLogout() else model.adminNavigate(target) }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label, color = if (active) Color(0xFFB4791F) else AInk, fontSize = 14.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            AdminButton("返回 App", { drawer = false; model.closeAdmin() })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminLoginScreen(model: PilotModel) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), contentAlignment = Alignment.TopCenter) {
        AdminCard(title = "管理端登录", modifier = Modifier.widthIn(max = 420.dp)) {
            AdminField("用户名") { AdminInput(username, { username = it; error = null }, placeholder = "用户名") }
            Spacer(Modifier.height(10.dp))
            AdminField("密码") { AdminInput(password, { password = it; error = null }, placeholder = "密码", password = true, imeAction = ImeAction.Done) }
            Spacer(Modifier.height(14.dp))
            AdminButton("登录", {
                if (!busy) {
                    if (username.isBlank() || password.isEmpty()) {
                        error = "请填写用户名和密码"
                    } else {
                        busy = true
                        error = null
                        model.adminLogin(username.trim(), password) { err ->
                            busy = false
                            if (err != null) { error = err; password = "" }
                        }
                    }
                }
            }, primary = true, enabled = !busy, loading = busy)
            if (error != null) AdminWarn(error.orEmpty())
            if (!model.adminUser.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                AdminNote("当前已登录：${model.adminUser}")
                Spacer(Modifier.height(8.dp))
                AdminButton("退出管理端", { model.adminLogout() }, danger = true)
            }
        }
    }
}

@Composable
private fun AdminUsersScreen(model: PilotModel) {
    val context = LocalContext.current
    var users by remember { mutableStateOf<List<AdminUser>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var newCredits by remember { mutableStateOf("0") }
    val deltas = remember { mutableStateMapOf<Long, String>() }
    val confirms = remember { mutableStateMapOf<Long, String>() }
    val reasons = remember { mutableStateMapOf<Long, String>() }
    val passwords = remember { mutableStateMapOf<Long, String>() }
    var confirmUser by remember { mutableStateOf<AdminUser?>(null) }
    var resetUser by remember { mutableStateOf<AdminUser?>(null) }

    fun load() {
        model.adminLoadUsers { r ->
            val list = r.getOrNull()
            if (list != null) { users = list; error = null } else error = model.adminError(r)
        }
    }
    LaunchedEffect(Unit) { load() }

    fun run(block: ((Result<Unit>) -> Unit) -> Unit) {
        busy = true
        error = null
        block { r ->
            busy = false
            val err = model.adminError(r)
            if (err != null) error = err else load()
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (error != null) AdminWarn(error.orEmpty())
        AdminCard(title = "建号") {
            AdminField("用户名") { AdminInput(newName, { newName = it }, placeholder = "用户名") }
            Spacer(Modifier.height(8.dp))
            AdminField("初始密码") { AdminInput(newPassword, { newPassword = it }, placeholder = "初始密码（≥8 位）", password = true) }
            Spacer(Modifier.height(8.dp))
            AdminField("初始积分") { AdminInput(newCredits, { newCredits = it.filter { c -> c.isDigit() } }, placeholder = "0", keyboardType = KeyboardType.Number) }
            Spacer(Modifier.height(10.dp))
            AdminButton("创建", {
                if (!busy) run { done ->
                    model.adminCreateUser(newName.trim(), newPassword, newCredits.toLongOrNull() ?: 0L) { r ->
                        if (r.isSuccess) { newName = ""; newPassword = ""; newCredits = "0" }
                        done(r)
                    }
                }
            }, primary = true, enabled = !busy, loading = busy)
        }
        AdminCard(title = "用户列表") {
            if (users == null) AdminNote("加载中…")
            else users!!.forEachIndexed { index, u ->
                if (index > 0) Spacer(Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(), color = Color.White, contentColor = AInk,
                    shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, ABorder),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(u.username, color = AInk, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Spacer(Modifier.height(6.dp))
                        AdminKV("ID", "${u.id}")
                        AdminKV("QQ", u.qq ?: "未绑定", bad = u.qq == null)
                        AdminKV("积分", "${u.credits}")
                        AdminStatePill(if (u.status == "active") "正常" else "已停用", ok = u.status == "active")
                        AdminKV("账号数", "${u.accounts}")
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(ALine))
                        Spacer(Modifier.height(8.dp))
                        AdminInput(deltas[u.id].orEmpty(), { deltas[u.id] = it }, placeholder = "变动值，如 -50", keyboardType = KeyboardType.Number)
                        Spacer(Modifier.height(6.dp))
                        AdminInput(confirms[u.id].orEmpty(), { confirms[u.id] = it }, placeholder = "再输一遍确认", keyboardType = KeyboardType.Number)
                        Spacer(Modifier.height(6.dp))
                        AdminInput(reasons[u.id].orEmpty(), { reasons[u.id] = it }, placeholder = "原因（进流水备注）")
                        Spacer(Modifier.height(8.dp))
                        val deltaText = deltas[u.id].orEmpty().trim()
                        AdminButton("调分", {
                            val delta = deltaText.toIntOrNull()
                            if (delta == null || delta == 0) { error = "请填写非零整数变动值"; return@AdminButton }
                            if (!busy) run { done ->
                                model.adminUpdateUser(u.id, delta, reasons[u.id]?.ifBlank { null }, null) { r ->
                                    if (r.isSuccess) { deltas.remove(u.id); confirms.remove(u.id); reasons.remove(u.id) }
                                    done(r)
                                }
                            }
                        }, enabled = !busy && deltaText.isNotEmpty() && deltaText == confirms[u.id].orEmpty().trim(), loading = busy)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdminButton(if (u.status == "active") "停用" else "启用", { if (!busy) confirmUser = u }, enabled = !busy)
                        }
                        Spacer(Modifier.height(8.dp))
                        AdminInput(passwords[u.id].orEmpty(), { passwords[u.id] = it }, placeholder = "新密码（≥8 位）", password = true)
                        Spacer(Modifier.height(8.dp))
                        AdminButton("重置密码", { if (!busy && passwords[u.id].orEmpty().length >= 8) resetUser = u }, danger = true, enabled = !busy && passwords[u.id].orEmpty().length >= 8)
                    }
                }
            }
        }
    }

    val cUser = confirmUser
    if (cUser != null) {
        DialogCard(
            title = "确认把 ${cUser.username} ${if (cUser.status == "active") "停用" else "启用"}？",
            onDismiss = { confirmUser = null },
            actions = {
                PillButton("取消", { confirmUser = null }, Modifier.weight(1f), height = 44.dp)
                PillButton("确认", {
                    confirmUser = null
                    if (!busy) run { done ->
                        model.adminUpdateUser(cUser.id, null, null, if (cUser.status == "active") "banned" else "active", done)
                    }
                }, Modifier.weight(1f), primary = true, height = 44.dp)
            },
        ) { Note("停用后该用户无法登录；启用后恢复。") }
    }
    val rUser = resetUser
    if (rUser != null) {
        DialogCard(
            title = "确认重置 ${rUser.username} 的密码？该用户会被强制下线。",
            onDismiss = { resetUser = null },
            actions = {
                PillButton("取消", { resetUser = null }, Modifier.weight(1f), height = 44.dp)
                PillButton("确认重置", {
                    val pwd = passwords[rUser.id].orEmpty()
                    resetUser = null
                    if (!busy) run { done ->
                        model.adminResetPassword(rUser.id, pwd) { r -> if (r.isSuccess) passwords.remove(rUser.id); done(r) }
                    }
                }, Modifier.weight(1f), primary = true, height = 44.dp)
            },
        ) { Note("重置后该用户的旧会话立即失效，请把新密码交给用户。") }
    }
}

@Composable
private fun AdminProjectsScreen(model: PilotModel) {
    var projects by remember { mutableStateOf<List<AdminProject>?>(null) }
    var activeId by remember { mutableStateOf<Long?>(null) }
    var draft by remember { mutableStateOf<AdminProject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var ok by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var newSlug by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newPrice by remember { mutableStateOf("0") }
    var newDays by remember { mutableStateOf("30") }
    var newType by remember { mutableStateOf(0) } // 0 periodic 1 once
    var newStatus by remember { mutableStateOf(0) } // 0 published 1 draft 2 archived
    var priceText by remember { mutableStateOf("0") }
    var daysText by remember { mutableStateOf("30") }
    var fieldImageError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    fun load() {
        model.adminLoadProjects { r ->
            val list = r.getOrNull()
            if (list != null) {
                projects = list
                if (activeId == null) activeId = list.firstOrNull()?.id
                error = null
            } else error = model.adminError(r)
        }
    }
    LaunchedEffect(Unit) { load() }
    LaunchedEffect(projects, activeId) {
        val current = projects?.find { it.id == activeId }
        draft = current
        if (current != null) {
            priceText = current.creditPrice.toString()
            daysText = current.validityDays?.toString() ?: "30"
            fieldImageError = null
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && draft != null) {
            val resolver = context.contentResolver
            val name = runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: "image.png"
            model.adminUploadImage(uri, name) { r ->
                val url = r.getOrNull()
                if (url != null && draft != null) {
                    draft = draft?.copy(tutorialMd = (draft?.tutorialMd ?: "") + "\n![]($url)\n")
                    fieldImageError = null
                } else {
                    val e = r.exceptionOrNull()
                    fieldImageError = when ((e as? ApiException)?.code) {
                        "file_too_large" -> "单张图不能超过 5MB"
                        "unsupported_type" -> "只收 jpg / png / webp"
                        else -> "上传失败：${model.adminError(r) ?: ""}"
                    }
                }
            }
        }
    }

    val statusLabels = listOf("已发布", "草稿", "已归档")
    val statusValues = listOf("published", "draft", "archived")

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (error != null) AdminWarn(error.orEmpty())
        if (ok != null) AdminNote(ok.orEmpty())
        AdminCard(title = "项目") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminButton(if (creating) "收起" else "新建项目", { creating = !creating }, primary = true)
            }
            Spacer(Modifier.height(6.dp))
            AdminNote("slug 建好后不建议改；文件字段、卡片/查询标签在下面编辑页里配。")
            if (creating) {
                Spacer(Modifier.height(10.dp))
                AdminField("slug") { AdminInput(newSlug, { newSlug = it }, placeholder = "goudong") }
                Spacer(Modifier.height(8.dp))
                AdminField("名称") { AdminInput(newName, { newName = it }, placeholder = "狗东") }
                Spacer(Modifier.height(8.dp))
                AdminField("积分价") { AdminInput(newPrice, { newPrice = it.filter { c -> c.isDigit() } }, placeholder = "0", keyboardType = KeyboardType.Number) }
                Spacer(Modifier.height(8.dp))
                AdminField("类型") { SegmentedControl(listOf("周期", "一次性"), newType, { newType = it }) }
                Spacer(Modifier.height(8.dp))
                AdminField("有效期（天）") { AdminInput(newDays, { newDays = it.filter { c -> c.isDigit() } }, placeholder = "30", keyboardType = KeyboardType.Number, enabled = newType == 0) }
                Spacer(Modifier.height(8.dp))
                AdminField("状态") { SegmentedControl(statusLabels, newStatus, { newStatus = it }) }
                Spacer(Modifier.height(10.dp))
                AdminButton("创建", {
                    if (!busy) {
                        val type = if (newType == 1) "once" else "periodic"
                        val body = JSONObject()
                            .put("slug", newSlug.trim().lowercase())
                            .put("name", newName.trim())
                            .put("credit_price", newPrice.toLongOrNull() ?: 0L)
                            .put("type", type)
                            .put("status", statusValues[newStatus])
                        if (type == "once") body.put("validity_days", JSONObject.NULL)
                        else body.put("validity_days", newDays.toIntOrNull() ?: 30)
                        busy = true; error = null; ok = null
                        model.adminCreateProject(body) { r ->
                            busy = false
                            val err = model.adminError(r)
                            if (err != null) error = err else {
                                ok = "已创建 ${newSlug.trim().lowercase()}"
                                creating = false; newSlug = ""; newName = ""; newPrice = "0"; newDays = "30"
                                load()
                            }
                        }
                    }
                }, primary = true, enabled = !busy, loading = busy)
            }
        }
        AdminCard(title = "项目列表") {
            if (projects == null) AdminNote("加载中…")
            else if (projects!!.isEmpty()) AdminNote("还没有项目。")
            else projects!!.forEachIndexed { index, p ->
                if (index > 0) Spacer(Modifier.height(12.dp))
                Surface(Modifier.fillMaxWidth(), color = Color.White, contentColor = AInk, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, ABorder)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(p.name, color = AInk, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        AdminKV("ID", "${p.id}")
                        AdminKV("slug", p.slug)
                        AdminStatePill(when (p.status) { "published" -> "已发布"; "draft" -> "草稿"; else -> "已归档" }, ok = p.status == "published")
                        AdminKV("积分", "${p.creditPrice}")
                        AdminKV("类型", if (p.type == "once") "一次性" else "${p.validityDays ?: 0} 天")
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(ALine))
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            AdminButton("编辑", { activeId = p.id })
                        }
                    }
                }
            }
        }
        draft?.let { d ->
            AdminCard(title = "编辑：${d.slug}") {
                AdminField("状态") { SegmentedControl(statusLabels, statusLabels.indexOf(when (d.status) { "published" -> "已发布"; "draft" -> "草稿"; else -> "已归档" }).coerceAtLeast(0), { draft = d.copy(status = statusValues[it]) }) }
                Spacer(Modifier.height(8.dp))
                AdminField("类型") { SegmentedControl(listOf("周期", "一次性"), if (d.type == "once") 1 else 0, { idx ->
                    draft = if (idx == 1) d.copy(type = "once", validityDays = null) else d.copy(type = "periodic", validityDays = d.validityDays ?: 30)
                }) }
                Spacer(Modifier.height(8.dp))
                AdminField("有效期（天）") { AdminInput(daysText, { daysText = it.filter { c -> c.isDigit() } }, placeholder = if (d.type == "once") "一次性不设有效期" else "30", keyboardType = KeyboardType.Number, enabled = d.type != "once") }
                Spacer(Modifier.height(8.dp))
                AdminField("积分价") { AdminInput(priceText, { priceText = it.filter { c -> c.isDigit() } }, keyboardType = KeyboardType.Number) }
                Spacer(Modifier.height(8.dp))
                AdminField("名称") { AdminInput(d.name, { draft = d.copy(name = it) }) }
                Spacer(Modifier.height(8.dp))
                AdminField("简介") { AdminInput(d.description, { draft = d.copy(description = it) }) }

                Spacer(Modifier.height(14.dp))
                Text("模板字段", color = AInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                d.fields.forEachIndexed { idx, f ->
                    Spacer(Modifier.height(8.dp))
                    Surface(Modifier.fillMaxWidth(), color = Color(0xFFFAFAF8), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ALine)) {
                        Column(Modifier.padding(10.dp)) {
                            AdminField("key") { AdminInput(f.key, { v -> draft = d.copy(fields = d.fields.mapIndexed { i, x -> if (i == idx) x.copy(key = v) else x }) }, placeholder = "key") }
                            Spacer(Modifier.height(6.dp))
                            AdminField("标签") { AdminInput(f.label, { v -> draft = d.copy(fields = d.fields.mapIndexed { i, x -> if (i == idx) x.copy(label = v) else x }) }, placeholder = defaultFieldLabel(f.type)) }
                            Spacer(Modifier.height(6.dp))
                            AdminField("类型") { SegmentedControl(listOf("text", "password", "cookie", "other"), listOf("text", "password", "cookie", "other").indexOf(f.type).coerceAtLeast(0), { v -> draft = d.copy(fields = d.fields.mapIndexed { i, x -> if (i == idx) x.copy(type = listOf("text", "password", "cookie", "other")[v]) else x }) }) }
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminButton(if (f.required) "☑ 必填" else "☐ 必填", { draft = d.copy(fields = d.fields.mapIndexed { i, x -> if (i == idx) x.copy(required = !x.required) else x }) })
                                AdminButton("删除", { draft = d.copy(fields = d.fields.filterIndexed { i, _ -> i != idx }) }, danger = true)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                AdminButton("加一个字段", { draft = d.copy(fields = d.fields + AdminField("", "", "text", true)) })

                Spacer(Modifier.height(14.dp))
                AdminField("卡片标签") {
                    AdminInput(d.cardLabels.joinToString(", "), { v -> draft = d.copy(cardLabels = splitCsv(v)) }, placeholder = "现金毛, 手动提现")
                }
                AdminNote("逗号分隔；留空 = 卡片上不显示 chips。与查询结果标签是两套独立配置。")
                Spacer(Modifier.height(8.dp))
                AdminField("查询结果标签") {
                    AdminInput(d.resultLabels.joinToString(", "), { v -> draft = d.copy(resultLabels = splitCsv(v)) }, placeholder = "总收益, 待提现")
                }
                AdminNote("顺序必须和脚本返回值的顺序一致；逗号分隔。")

                Spacer(Modifier.height(14.dp))
                Text("失效错误码白名单", color = AInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                AdminNote("只允许勾平台类；写进用户类等于平台替用户承担成本。")
                ADMIN_ERROR_CODES.forEach { code ->
                    val allowed = code.kind == "platform"
                    val checked = code.code in d.invalidErrorCodes
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            .clickable(enabled = allowed) {
                                draft = if (checked) d.copy(invalidErrorCodes = d.invalidErrorCodes - code.code)
                                else d.copy(invalidErrorCodes = d.invalidErrorCodes + code.code)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (checked) "☑" else "☐", color = if (!allowed) AInk.copy(alpha = 0.4f) else AInk, fontSize = 15.sp)
                        Spacer(Modifier.width(6.dp))
                        Text("${code.code}（${code.label} · ${code.kind}）", color = if (!allowed) AInk.copy(alpha = 0.4f) else AInk, fontSize = 13.sp)
                    }
                }

                Spacer(Modifier.height(10.dp))
                AdminField("HAR 解析域名") {
                    AdminInput(d.harDomains.joinToString(", "), { v -> draft = d.copy(harDomains = splitCsv(v)) }, placeholder = "留空 = 不需要导入 HAR")
                }
                AdminNote("逗号分隔；留空 = 该项目不需要导入 HAR，用户端上车页会隐藏上传区。")

                Spacer(Modifier.height(14.dp))
                Text("教程（Markdown）", color = AInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                AdminNote("支持标题、列表、粗体、链接、图片、行内代码与代码块。留空 = 该项目没有教程。")
                Spacer(Modifier.height(6.dp))
                AdminInput(
                    d.tutorialMd.orEmpty(),
                    { v -> draft = d.copy(tutorialMd = v) },
                    placeholder = "## 三步上车\n1. 在目标 App 登录账号\n2. 导出 Cookie 或 HAR\n3. 回到这里提交",
                    minLines = 8,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminButton("插入图片", { picker.launch("image/*") })
                    if (fieldImageError != null) AdminWarn(fieldImageError.orEmpty())
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminButton("保存", {
                        if (!busy) {
                            val type = if (d.type == "once") "once" else "periodic"
                            val body = JSONObject()
                                .put("status", d.status).put("name", d.name.trim()).put("description", d.description)
                                .put("credit_price", priceText.toLongOrNull() ?: 0L)
                                .put("type", type)
                                .put("invalid_error_codes", JSONArray(d.invalidErrorCodes))
                                .put("har_domains", JSONArray(d.harDomains))
                                .put("card_labels", JSONArray(d.cardLabels))
                                .put("result_labels", JSONArray(d.resultLabels))
                                .put("tutorial_md", d.tutorialMd.orEmpty())
                            if (type == "once") body.put("validity_days", JSONObject.NULL)
                            else body.put("validity_days", daysText.toIntOrNull() ?: 30)
                            val fieldsArr = JSONArray()
                            d.fields.forEach { f ->
                                fieldsArr.put(JSONObject().put("key", f.key).put("label", f.label).put("type", f.type).put("required", f.required))
                            }
                            body.put("fields", fieldsArr)
                            busy = true; error = null; ok = null
                            model.adminUpdateProject(d.id, body) { r ->
                                busy = false
                                val err = model.adminError(r)
                                if (err != null) error = err else { ok = "已保存"; load() }
                            }
                        }
                    }, primary = true, enabled = !busy, loading = busy)
                    AdminButton("取消", { draft = null })
                }
            }
        }
    }
}

@Composable
private fun AdminCardsScreen(model: PilotModel) {
    val context = LocalContext.current
    var batches by remember { mutableStateOf<List<AdminBatch>?>(null) }
    var amount by remember { mutableStateOf("500") }
    var count by remember { mutableStateOf("50") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var generated by remember { mutableStateOf<AdminCardsGenerated?>(null) }
    var voidBatch by remember { mutableStateOf<AdminBatch?>(null) }

    fun load() {
        model.adminLoadBatches { r ->
            val list = r.getOrNull()
            if (list != null) { batches = list; error = null } else error = model.adminError(r)
        }
    }
    LaunchedEffect(Unit) { load() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (error != null) AdminWarn(error.orEmpty())
        generated?.let { g ->
            AdminCard(title = null, modifier = Modifier) {
                Text("这是唯一一次能看到明文 —— 关掉本页就再也取不回（库里只存哈希）", color = ADanger, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                AdminNote("批次 ${g.batch} · 面额 ${g.amount} · 共 ${g.codes.size} 张。请立刻复制保存。")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminButton("复制全部", { copyText(context, g.codes.joinToString("\n")) }, primary = true)
                    AdminButton("我保存好了，关闭", { generated = null })
                }
                Spacer(Modifier.height(10.dp))
                Column(Modifier.fillMaxWidth().background(Color(0xFFFAFAF8), RoundedCornerShape(8.dp)).padding(10.dp)) {
                    g.codes.forEach { code -> Text(code, color = AInk, fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
                }
            }
        }
        AdminCard(title = "生成卡密") {
            AdminField("面额（积分）") { AdminInput(amount, { amount = it.filter { c -> c.isDigit() } }, keyboardType = KeyboardType.Number) }
            Spacer(Modifier.height(8.dp))
            AdminField("数量（≤500）") { AdminInput(count, { count = it.filter { c -> c.isDigit() } }, keyboardType = KeyboardType.Number) }
            Spacer(Modifier.height(10.dp))
            AdminButton("生成", {
                if (!busy) {
                    busy = true; error = null
                    model.adminGenerateCards(amount.toLongOrNull() ?: 0L, count.toIntOrNull() ?: 0) { r ->
                        busy = false
                        val res = r.getOrNull()
                        if (res != null) { generated = res; load() } else error = model.adminError(r)
                    }
                }
            }, primary = true, enabled = !busy, loading = busy)
            Spacer(Modifier.height(6.dp))
            AdminNote("整批在一个事务里：任何一张失败就整体回滚，一张都不会入库。")
        }
        AdminCard(title = "批次") {
            if (batches == null) AdminNote("加载中…")
            else if (batches!!.isEmpty()) AdminNote("还没有生成过卡密。")
            else batches!!.forEachIndexed { index, b ->
                if (index > 0) Spacer(Modifier.height(12.dp))
                Surface(Modifier.fillMaxWidth(), color = Color.White, contentColor = AInk, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, ABorder)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(b.issueBatch, color = AInk, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        AdminKV("面额", "${b.amount}")
                        AdminKV("总数", "${b.total}")
                        AdminKV("未用", "${b.unused}")
                        AdminKV("已用", "${b.used}")
                        AdminKV("已作废", "${b.void}")
                        AdminKV("生成时间", b.createdAt.replace("T", " ").take(19))
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            AdminButton("作废未用", { voidBatch = b }, danger = true, enabled = !busy && b.unused > 0)
                        }
                    }
                }
            }
        }
    }
    val target = voidBatch
    if (target != null) {
        DialogCard(
            title = "作废批次 ${target.issueBatch} 里未使用的 ${target.unused} 张？已使用的 ${target.used} 张不受影响。",
            onDismiss = { voidBatch = null },
            actions = {
                PillButton("取消", { voidBatch = null }, Modifier.weight(1f), height = 44.dp)
                PillButton("确认作废", {
                    voidBatch = null
                    if (!busy) {
                        busy = true; error = null
                        model.adminVoidCards(target.issueBatch) { r ->
                            busy = false
                            val err = model.adminError(r)
                            if (err != null) error = err else load()
                        }
                    }
                }, Modifier.weight(1f), primary = true, height = 44.dp)
            },
        ) { Note("作废只影响未使用的卡密，已使用的不会回滚。") }
    }
}

@Composable
private fun AdminTokensScreen(model: PilotModel) {
    val context = LocalContext.current
    var rows by remember { mutableStateOf<List<AdminToken>?>(null) }
    var projects by remember { mutableStateOf<List<AdminProject>>(emptyList()) }
    var project by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var created by remember { mutableStateOf<AdminCreatedToken?>(null) }

    fun load() {
        model.adminLoadTokens { r ->
            val list = r.getOrNull()
            if (list != null) { rows = list; error = null } else error = model.adminError(r)
        }
    }
    LaunchedEffect(Unit) {
        load()
        model.adminLoadProjects { r ->
            r.getOrNull()?.let { list ->
                projects = list
                if (project.isBlank()) project = list.firstOrNull()?.slug.orEmpty()
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("脚本令牌", color = AInk, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        AdminNote("脚本用 Authorization: Bearer <token> 调用 /api/agent/*。token 绑定单个项目；吊销后立即失效。")
        if (error != null) AdminWarn(error.orEmpty())
        AdminCard(title = "新建") {
            AdminField("项目") {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (projects.isEmpty()) AdminNote("（没有已发布项目）")
                    projects.forEach { p ->
                        val on = p.slug == project
                        Surface(
                            onClick = { project = p.slug }, shape = RoundedCornerShape(8.dp),
                            color = if (on) AInk else Color.White, contentColor = if (on) Color.White else AInk,
                            border = BorderStroke(1.dp, if (on) AInk else ABorder),
                        ) {
                            Text("${p.name} · ${p.slug}", Modifier.padding(horizontal = 10.dp, vertical = 8.dp), fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            AdminField("备注") { AdminInput(label, { label = it }, placeholder = "备注（可选，例如 主脚本-北京机）") }
            Spacer(Modifier.height(10.dp))
            AdminButton("生成 token", {
                if (!busy && project.isNotBlank()) {
                    busy = true; error = null
                    model.adminCreateToken(project, label) { r ->
                        busy = false
                        val c = r.getOrNull()
                        if (c != null) { created = c; label = ""; load() } else error = model.adminError(r)
                    }
                }
            }, primary = true, enabled = !busy && project.isNotBlank(), loading = busy)
            created?.let { c ->
                Spacer(Modifier.height(12.dp))
                AdminWarn("明文只显示这一次，关掉就看不到了。库里只有 sha256，没有任何办法找回。")
                AdminNote("项目 ${c.project} · 前缀 ${c.prefix}")
                Spacer(Modifier.height(6.dp))
                AdminInput(c.token, {}, placeholder = "", minLines = 2)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminButton("复制 token", { copyText(context, c.token) })
                    AdminButton("我已经保存好了", { created = null })
                }
            }
        }
        AdminCard(title = "全部 token") {
            if (rows == null) AdminNote("加载中…")
            else if (rows!!.isEmpty()) AdminNote("还没有任何 token。")
            else rows!!.forEachIndexed { index, r ->
                if (index > 0) Spacer(Modifier.height(12.dp))
                Surface(Modifier.fillMaxWidth(), color = Color.White, contentColor = AInk, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, ABorder)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("${r.prefix}… · ${r.projectName}", color = AInk, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        AdminKV("项目", "${r.projectName} · ${r.project}")
                        AdminKV("备注", r.label.ifBlank { "—" })
                        AdminStatePill(if (r.state == "active") "有效" else "已吊销", ok = r.state == "active")
                        AdminKV("创建", adminTime(r.createdAt))
                        AdminKV("最后使用", adminTime(r.lastUsedAt))
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            if (r.state == "active") {
                                AdminButton("吊销", {
                                    if (!busy) {
                                        busy = true; error = null
                                        model.adminRevokeToken(r.id) { res ->
                                            busy = false
                                            val err = model.adminError(res)
                                            if (err != null) error = if ((res.exceptionOrNull() as? ApiException)?.code == "already_revoked") "这个 token 已经吊销过了" else err
                                            else load()
                                        }
                                    }
                                }, danger = true, enabled = !busy)
                            } else AdminNote(adminTime(r.revokedAt))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminInvitesScreen(model: PilotModel) {
    val context = LocalContext.current
    var rows by remember { mutableStateOf<List<AdminInvite>?>(null) }
    var count by remember { mutableStateOf("1") }
    var note by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var created by remember { mutableStateOf<AdminCreatedInvites?>(null) }

    fun load() {
        model.adminLoadInvites { r ->
            val list = r.getOrNull()
            if (list != null) { rows = list; error = null } else error = model.adminError(r)
        }
    }
    LaunchedEffect(Unit) { load() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("邀请码", color = AInk, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        AdminNote("注册需要邀请码，一码一用。邀请码只有管理端能生成，生成时明文只显示一次（库里只有 sha256）；用过即失效，未使用的可以吊销。")
        if (error != null) AdminWarn(error.orEmpty())
        AdminCard(title = "生成") {
            AdminField("数量（1-20）") { AdminInput(count, { count = it.filter { c -> c.isDigit() } }, keyboardType = KeyboardType.Number) }
            Spacer(Modifier.height(8.dp))
            AdminField("备注") { AdminInput(note, { note = it }, placeholder = "备注（可选，例如 朋友圈第 1 批）") }
            Spacer(Modifier.height(8.dp))
            AdminField("有效期天数") { AdminInput(days, { days = it.filter { c -> c.isDigit() } }, placeholder = "留空 = 不限期", keyboardType = KeyboardType.Number) }
            Spacer(Modifier.height(10.dp))
            AdminButton("生成邀请码", {
                if (!busy) {
                    busy = true; error = null
                    val expiresDays = days.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                    if (days.trim().isNotEmpty() && expiresDays == null) {
                        busy = false; error = "有效期天数不合法"
                    } else {
                        model.adminCreateInvites(count.toIntOrNull() ?: 1, note.trim().ifBlank { null }, expiresDays) { r ->
                            busy = false
                            val res = r.getOrNull()
                            if (res != null) { created = res; note = ""; days = ""; load() } else error = model.adminError(r)
                        }
                    }
                }
            }, primary = true, enabled = !busy, loading = busy)
            created?.let { c ->
                Spacer(Modifier.height(12.dp))
                AdminNote("刚生成 ${c.codes.size} 个 · 未使用")
                Column(Modifier.fillMaxWidth().background(Color(0xFFFAFAF8), RoundedCornerShape(8.dp)).padding(10.dp)) {
                    c.codes.forEach { pair -> Text(pair.second, color = AInk, fontSize = 13.sp, fontFamily = FontFamily.Monospace) }
                }
                Spacer(Modifier.height(6.dp))
                AdminWarn("关掉这个页面就再也看不到了，请现在复制")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminButton("复制全部", { copyText(context, c.codes.joinToString("\n") { it.second }) }, primary = true)
                    AdminButton("我已经保存好了", { created = null })
                }
            }
        }
        AdminCard(title = "列表") {
            if (rows == null) AdminNote("读取中…")
            else if (rows!!.isEmpty()) AdminNote("还没有邀请码。")
            else rows!!.forEachIndexed { index, r ->
                if (index > 0) Spacer(Modifier.height(12.dp))
                Surface(Modifier.fillMaxWidth(), color = Color.White, contentColor = AInk, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, ABorder)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("${r.prefix}…", color = AInk, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                        AdminKV("备注", r.note ?: "—")
                        AdminStatePill(
                            when (r.status) { "unused" -> "未使用"; "used" -> "已使用"; "revoked" -> "已吊销"; else -> "已过期" },
                            ok = r.status != "revoked",
                        )
                        AdminKV("创建", adminTime(r.createdAt))
                        AdminKV("到期", if (r.expiresAt == null) "不限期" else adminTime(r.expiresAt))
                        AdminKV("使用者", if (r.usedByName != null) "${r.usedByName} · ${adminTime(r.usedAt)}" else "—")
                        if (r.status == "unused") {
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                AdminButton("吊销", {
                                    if (!busy) {
                                        busy = true; error = null
                                        model.adminRevokeInvite(r.id) { res ->
                                            busy = false
                                            val err = model.adminError(res)
                                            if (err != null) error = if ((res.exceptionOrNull() as? ApiException)?.code == "invite_not_revocable") "这个码已经用过或吊销过，不能吊销" else err
                                            else load()
                                        }
                                    }
                                }, danger = true, enabled = !busy)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminAuditScreen(model: PilotModel) {
    var rows by remember { mutableStateOf<List<AdminAudit>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        model.adminLoadAudit { r ->
            val list = r.getOrNull()
            if (list != null) { rows = list; error = null } else error = model.adminError(r)
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (error != null) AdminWarn(error.orEmpty())
        AdminCard(title = "管理动作审计（最近 100 条）") {
            AdminNote("只记写操作。一条 = 一次操作，批量操作拆成 N 条。凭证原文、卡密明文、密码、token、恢复码一律不记。")
            Spacer(Modifier.height(10.dp))
            if (rows == null) AdminNote("加载中…")
            else if (rows!!.isEmpty()) AdminNote("还没有记录。")
            else rows!!.forEachIndexed { index, r ->
                if (index > 0) { Spacer(Modifier.height(8.dp)); Box(Modifier.fillMaxWidth().height(1.dp).background(ALine)); Spacer(Modifier.height(8.dp)) }
                Text(r.createdAt.replace("T", " ").take(19), color = AMuted, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text("${r.action} · ${r.adminUsername ?: "—"}", color = AInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                AdminKV("目标", "${r.targetType}#${r.targetId ?: "—"}")
                AdminKV("IP", r.ip ?: "—")
                if (!r.detail.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(r.detail, color = AInk, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxWidth().background(Color(0xFFFAFAF8), RoundedCornerShape(6.dp)).padding(8.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ admin UI helpers

@Composable
private fun AdminCard(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), color = Color.White, contentColor = AInk, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, ABorder)) {
        Column(Modifier.padding(14.dp)) {
            if (title != null) {
                Text(title, color = AInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
private fun AdminButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    primary: Boolean = false, danger: Boolean = false, enabled: Boolean = true, loading: Boolean = false,
) {
    val fg = when {
        !enabled -> AInk.copy(alpha = 0.45f)
        primary -> Color.White
        danger -> ADanger
        else -> AInk
    }
    val bg = if (primary) AInk else Color.White
    val border = if (danger) Color(0xFFE8C9C2) else ABorder
    Surface(
        onClick = onClick, enabled = enabled && !loading, modifier = modifier.heightIn(min = 38.dp),
        color = bg, contentColor = fg, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, border),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(13.dp), color = fg, strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
            }
            Text(text, color = fg, fontSize = 14.sp, fontWeight = if (primary) FontWeight.Medium else FontWeight.Normal, maxLines = 1)
        }
    }
}

@Composable
private fun AdminField(label: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = AMuted, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        content()
    }
}

@Composable
private fun AdminInput(
    value: String, onValueChange: (String) -> Unit, placeholder: String = "",
    password: Boolean = false, keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next, enabled: Boolean = true,
    modifier: Modifier = Modifier, minLines: Int = 1,
) {
    val shape = RoundedCornerShape(8.dp)
    val base = modifier.fillMaxWidth()
        .background(if (enabled) Color.White else Color(0xFFF4F4F1), shape)
        .border(1.dp, Color(0xFFDCDCD8), shape)
        .padding(horizontal = 10.dp, vertical = 9.dp)
    if (minLines > 1) {
        BasicTextField(
            value = value, onValueChange = onValueChange, enabled = enabled,
            textStyle = TextStyle(color = AInk, fontSize = 13.sp, lineHeight = 20.sp, fontFamily = FontFamily.Monospace),
            cursorBrush = SolidColor(AInk),
            modifier = base.heightIn(min = (minLines * 20 + 8).dp),
        )
    } else {
        BasicTextField(
            value = value, onValueChange = onValueChange, enabled = enabled, singleLine = true,
            textStyle = TextStyle(color = AInk, fontSize = 14.sp),
            cursorBrush = SolidColor(AInk),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            modifier = base.heightIn(min = 40.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, color = AMuted, fontSize = 14.sp)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun AdminKV(label: String, value: String, bad: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(label, color = AMuted, fontSize = 13.sp, modifier = Modifier.width(72.dp))
        Text(value, color = if (bad) ADanger else AInk, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun AdminStatePill(text: String, ok: Boolean) {
    if (ok) {
        Box(Modifier.padding(vertical = 4.dp).background(AWell, CircleShape).padding(horizontal = 10.dp, vertical = 2.dp)) {
            Text(text, color = AInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    } else {
        Text(text, color = ADanger, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
    }
}

@Composable
private fun AdminNote(text: String) {
    Text(text, color = AMuted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun AdminWarn(text: String) {
    Text(text, color = ADanger, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
}

private fun adminTime(iso: String?): String {
    if (iso.isNullOrBlank()) return "—"
    return iso.replace("T", " ").take(19)
}

private fun splitCsv(value: String): List<String> =
    value.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("a大师", text))
}
