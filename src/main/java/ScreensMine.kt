package org.dpdns.openfan.amaster.nativepilot

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType

private data class MineGroup(val project: ProjectInfo, val items: List<Account>, val expiring: Int)

@Composable
fun MineScreen(model: PilotModel) {
    val c = LocalNativeColors.current
    val expiringOnly = model.mineExpiringOnly
    var search by rememberSaveable { mutableStateOf("") }
    val groups = remember(model.accounts, model.projects, expiringOnly, search) {
        val byProject = model.accounts.groupBy { it.projectId }
        val term = search.trim().lowercase()
        model.projects.mapNotNull { p ->
            val all = byProject[p.id] ?: return@mapNotNull null
            val items = all.filter {
                (!expiringOnly || expiresWithinWeek(it)) &&
                    (term.isEmpty() || it.remark.lowercase().contains(term))
            }
            if (items.isEmpty()) null else MineGroup(p, items, items.count { expiresWithinWeek(it) })
        }
    }
    val openGroups = remember { mutableStateMapOf<String, Boolean>() }
    val backdrop = LocalLiquidGlassBackdrop.current

    Box(Modifier.fillMaxSize()) {
        Atmosphere(AtmosphereKind.QUIET)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(bottom = 112.dp),
        ) {
            TopBar()
            PageTitle("我的项目")
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.weight(1f).height(44.dp).liquidGlass(
                        backdrop = backdrop,
                        shape = CircleShape,
                        tint = c.fieldGlass,
                        rimShine = c.fieldRimShine,
                        shadow = if (c.dark) null else LiquidGlassTokens.ControlShadow,
                        refraction = true,
                        saturation = c.fieldSaturation,
                    ),
                    shape = CircleShape,
                    color = Color.Transparent,
                    contentColor = c.ink,
                ) {
                    Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Search, null, Modifier.size(18.dp), tint = c.ink2)
                        Spacer(Modifier.width(8.dp))
                        BasicTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            textStyle = TextStyle(color = c.ink, fontSize = 17.sp),
                            cursorBrush = SolidColor(c.amber),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (search.isEmpty()) Text("搜索账号备注名", color = c.ink3, fontSize = 17.sp)
                                    inner()
                                }
                            },
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Surface(
                    onClick = { model.setExpiringFilter(!expiringOnly) },
                    modifier = Modifier.height(40.dp).liquidGlass(
                        backdrop = backdrop,
                        shape = CircleShape,
                        tint = if (expiringOnly) c.glow else c.fieldGlass,
                        rimShine = c.fieldRimShine,
                        shadow = if (c.dark) null else LiquidGlassTokens.ControlShadow,
                        refraction = !expiringOnly,
                        blurRadius = if (expiringOnly) 0.dp else LiquidGlassTokens.Blur,
                        saturation = c.fieldSaturation,
                    ),
                    shape = CircleShape,
                    color = Color.Transparent,
                    contentColor = c.ink,
                ) {
                    Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text("7 天内到期", color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Text(
                "${groups.sumOf { it.items.size }} 个账号",
                color = c.ink2, fontSize = 15.sp,
                modifier = Modifier.padding(start = 20.dp, bottom = 12.dp),
            )
            if (groups.isEmpty()) {
                EmptyState(
                    if (expiringOnly || search.isNotBlank()) "没有符合条件的账号" else "还没有账号",
                    actionText = if (expiringOnly || search.isNotBlank()) "清空筛选" else "前往项目中心",
                    onAction = {
                        if (expiringOnly || search.isNotBlank()) {
                            search = ""
                            model.clearExpiringFilter()
                        } else model.switchTab(Route.Projects)
                    },
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                groups.forEach { group ->
                    val open = openGroups[group.project.id] == true
                    GlassPanel(radius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                                .clickable { openGroups[group.project.id] = !open }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(group.project.name, color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    buildString {
                                        append("${group.items.size} 个账号")
                                        if (group.expiring > 0) append(" · ${group.expiring} 个 7 天内到期")
                                    },
                                    color = c.ink2, fontSize = 15.sp,
                                )
                            }
                            Icon(
                                Icons.Outlined.ChevronRight, null,
                                Modifier.size(18.dp).rotate(if (open) 90f else 0f), tint = c.ink3,
                            )
                        }
                        if (open) {
                            NativeDivider(18.dp)
                            group.items.forEach { account ->
                                AccountCard(account, group.project, model)
                                NativeDivider(18.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountCard(account: Account, project: ProjectInfo, model: PilotModel) {
    val c = LocalNativeColors.current
    var expanded by rememberSaveable(account.id) { mutableStateOf(false) }
    var pauseConfirm by remember { mutableStateOf(false) }
    var editOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var renewOpen by remember { mutableStateOf(false) }
    var pauseBusy by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var renewHint by remember { mutableStateOf<String?>(null) }
    val queryState = model.queryStates[account.id]
    val shownRows = queryState?.rows ?: account.lastRows
    val shownAt = queryState?.at ?: account.lastAt
    val queryPending = queryState?.pending == true
    val tone = toneClass(account)
    val canPause = account.status != "expired" && project.type != "once"

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 58.dp).clickable { expanded = !expanded }
                .padding(horizontal = 18.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(account.remark, color = c.ink, fontSize = 17.sp, lineHeight = 22.sp)
                if (!account.primaryValueMasked.isNullOrBlank()) {
                    Text(account.primaryValueMasked, color = c.ink2, fontSize = 15.sp, maxLines = 1)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    account.status == "paused" -> {
                        Text("已暂停", color = c.ink2, fontSize = 15.sp)
                        Spacer(Modifier.width(6.dp))
                        Text("剩 ${account.daysLeft ?: 0} 天", color = c.ink3, fontSize = 13.sp)
                    }
                    account.status != "active" -> Text("已失效", color = c.ink3, fontSize = 15.sp)
                    else -> Text(
                        expiryCell(account, project),
                        color = when (tone) {
                            "urgent" -> c.danger
                            "warn" -> c.amberText
                            else -> c.ink2
                        },
                        fontSize = 17.sp,
                        fontWeight = if (tone.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Outlined.ChevronRight, null,
                    Modifier.size(18.dp).rotate(if (expanded) 90f else 0f), tint = c.ink3,
                )
            }
        }

        if (expanded) {
            Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("上车时间", color = c.ink2, fontSize = 13.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(stamp(account.startedAt), color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("到期时间", color = c.ink2, fontSize = 13.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(stamp(account.expiresAt), color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (renewHint != null) ResultLine(renewHint.orEmpty())

                if (shownRows.isNotEmpty()) {
                    Column(Modifier.padding(top = 6.dp)) {
                        shownRows.forEach { row ->
                            Text("${row.label}：${row.value}", color = c.ink, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(bottom = 2.dp))
                        }
                    }
                }

                val receipt = queryState?.receipt
                if (receipt != null) {
                    Text(
                        receipt + if (queryState?.unchanged == true) " · 数据没有变化" else "",
                        color = c.ink3, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                    )
                } else if (shownAt != null) {
                    Text("更新于 ${clock(shownAt)}", color = c.ink3, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }

                val queryNote = queryState?.note
                if (!queryNote.isNullOrBlank()) Note(queryNote)
                if (!actionError.isNullOrBlank()) {
                    Text(actionError.orEmpty(), color = c.danger, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 3.dp))
                }
                val queryError = queryState?.error
                if (!queryError.isNullOrBlank()) Note("查询失败：$queryError")
                val stateText = queryState?.state
                if (!stateText.isNullOrBlank()) ResultLine(stateText)

                val lastResult = account.lastResult
                if (queryPending.not() && stateText.isNullOrBlank() && queryError.isNullOrBlank() && shownRows.isEmpty()) {
                    if (lastResult != null) {
                        ResultLine(
                            "${lastResult.message.orEmpty()} · ${stamp(lastResult.at)} ${clock(lastResult.at)}",
                            ok = lastResult.ok,
                        )
                    } else {
                        ResultLine("尚未执行")
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton(
                        "查询", { model.queryAccount(account.id) },
                        enabled = !queryPending, loading = queryPending,
                        icon = Icons.Outlined.Search, height = 38.dp,
                    )
                    if (project.type == "periodic") {
                        PillButton("续费", { renewOpen = true }, height = 38.dp, enabled = !queryPending)
                    }
                    if (canPause) {
                        TextBtn(
                            if (account.status == "paused") "启用" else "暂停",
                            onClick = {
                                if (account.status == "paused") {
                                    if (!pauseBusy) {
                                        pauseBusy = true
                                        actionError = null
                                        model.resumeAccount(account.id) { err ->
                                            pauseBusy = false
                                            if (err != null) actionError = "启用失败：$err"
                                        }
                                    }
                                } else {
                                    actionError = null
                                    pauseConfirm = true
                                }
                            },
                            fontSize = 13.sp, enabled = !pauseBusy,
                        )
                    }
                    TextBtn("编辑", { editOpen = true }, fontSize = 13.sp, enabled = !queryPending)
                    TextBtn("删除", { deleteOpen = true }, fontSize = 13.sp, color = c.danger, enabled = !queryPending)
                }
            }
        }
    }

    if (pauseConfirm) {
        PauseConfirmDialog(
            account = account,
            onDismiss = { pauseConfirm = false },
            onConfirm = {
                if (!pauseBusy) {
                    pauseBusy = true
                    actionError = null
                    model.pauseAccount(account.id) { err ->
                        pauseBusy = false
                        pauseConfirm = false
                        if (err != null) actionError = "暂停失败：$err"
                    }
                }
            },
        )
    }
    if (editOpen) {
        EditAccountDialog(account, project, model, onDismiss = { editOpen = false })
    }
    if (deleteOpen) {
        DeleteAccountDialog(account, model, onDismiss = { deleteOpen = false })
    }
    if (renewOpen) {
        RenewDialog(
            account, project, model,
            onDismiss = { renewOpen = false },
            onSuccess = { message ->
                renewHint = message
                renewOpen = false
            },
        )
    }
}

@Composable
private fun PauseConfirmDialog(account: Account, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    DialogCard(
        title = "暂停「${account.remark}」？",
        onDismiss = onDismiss,
        actions = {
            PillButton("取消", onDismiss, Modifier.weight(1f), height = 46.dp)
            PillButton("确认暂停", onConfirm, Modifier.weight(1f), primary = true, height = 46.dp)
        },
    ) {
        Note("账号库不再领到这个号")
        Note("剩余 ${account.daysLeft ?: 0} 天冻结，暂停期间不消耗")
        Note("启用后到期时间按暂停时长顺延")
    }
}

@Composable
private fun EditAccountDialog(account: Account, project: ProjectInfo, model: PilotModel, onDismiss: () -> Unit) {
    val c = LocalNativeColors.current
    var remark by remember(account.id) { mutableStateOf(account.remark) }
    val values = remember(account.id) { mutableStateMapOf<String, String>() }
    val unlocked = remember(account.id) { mutableStateMapOf<String, Boolean>() }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    DialogCard(
        title = "编辑「${account.remark}」",
        onDismiss = onDismiss,
        actions = {
            Spacer(Modifier.weight(1f))
            TextBtn("取消", onDismiss)
            PillButton("保存", {
                if (!busy) {
                    busy = true
                    error = null
                    val fields = mutableMapOf<String, String>()
                    for ((k, on) in unlocked) {
                        if (on != true) continue
                        val v = values[k]?.trim().orEmpty()
                        if (v.isNotEmpty()) fields[k] = v
                    }
                    model.updateAccount(account.id, remark.trim(), fields) { err ->
                        busy = false
                        if (err != null) error = err else onDismiss()
                    }
                }
            }, primary = true, enabled = !busy, loading = busy, height = 40.dp, fontSize = 15.sp)
        },
    ) {
        Text("备注名", color = c.ink2, fontSize = 15.sp)
        DialogInput(remark, { remark = it }, placeholder = "例如 主号")
        project.fields.forEach { field ->
            val label = field.label.ifBlank { defaultFieldLabel(field.type) }
            Text(label, color = c.ink2, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
            if (unlocked[field.key] == true) {
                DialogInput(
                    values[field.key].orEmpty(),
                    { values[field.key] = it },
                    placeholder = "新的$label",
                    password = field.type == "password",
                )
            } else {
                Row(
                    Modifier.fillMaxWidth().height(40.dp).background(c.well, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("••••••••", color = c.ink3, fontSize = 15.sp, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                    TextBtn("修改", { unlocked[field.key] = true; values[field.key] = "" }, color = c.amberText, fontSize = 13.sp)
                }
            }
        }
        Text("凭证默认锁着：点「修改」才能改，没解锁的字段不会被提交。", color = c.ink3, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
        if (error != null) Text(error.orEmpty(), color = c.danger, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun DeleteAccountDialog(account: Account, model: PilotModel, onDismiss: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    DialogCard(
        title = "删除这个账号？",
        onDismiss = { if (!busy) onDismiss() },
        actions = {
            PillButton("取消", { if (!busy) onDismiss() }, Modifier.weight(1f), height = 46.dp)
            PillButton("删除", {
                if (!busy) {
                    busy = true
                    model.deleteAccount(account.id) { res, err ->
                        busy = false
                        if (res != null) {
                            val message = if (res.refundAmount > 0) "已删除，退回 ${res.refundAmount} 积分" else "已删除，本次不退还积分"
                            model.showToast(message)
                            onDismiss()
                        } else {
                            hint = "删除失败：${err.orEmpty()}"
                        }
                    }
                }
            }, Modifier.weight(1f), primary = true, enabled = !busy, loading = busy, height = 46.dp)
        },
    ) {
        Note("删除后退还剩余积分，凭证同时清空。")
        if (hint != null) Note(hint.orEmpty())
    }
}

@Composable
private fun RenewDialog(account: Account, project: ProjectInfo, model: PilotModel, onDismiss: () -> Unit, onSuccess: (String) -> Unit) {
    val c = LocalNativeColors.current
    var credits by remember { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(account.id) {
        model.fetchSummary { result -> credits = result.getOrNull()?.credits }
    }
    val price = project.price
    val days = project.days
    val preview = previewExpires(account.expiresAt, days)
    val short = credits != null && credits!! < price

    DialogCard(
        title = "续费「${account.remark}」？",
        onDismiss = { if (!busy) onDismiss() },
        actions = {
            PillButton("取消", { if (!busy) onDismiss() }, Modifier.weight(1f), height = 46.dp)
            PillButton("确认续费", {
                if (!busy && !short) {
                    busy = true
                    error = null
                    model.renewAccount(account.id, account.expiresAt) { res, err ->
                        busy = false
                        if (res != null) {
                            onSuccess("已续费 ${res.daysAdded} 天，到期 ${stamp(res.expiresAt)}，余额 ${res.creditsNow}")
                        } else {
                            error = err ?: "续费失败，请稍后再试"
                        }
                    }
                }
            }, Modifier.weight(1f), primary = true, enabled = !busy && !short, loading = busy, height = 46.dp)
        },
    ) {
        FactRow("本次扣", "$price 积分")
        FactRow("续", "$days 天")
        FactRow("到期时间", "${stamp(account.expiresAt)} → ${stamp(preview)}")
        FactRow(
            "续费后余额",
            when {
                credits == null -> "（读取中…）"
                credits!! - price < 0 -> "不足"
                else -> "${credits!! - price} 积分"
            },
        )
        if (account.status == "paused") {
            Note("这个号已暂停：账号库读不到它，剩余时间冻结；继续续费只延长到期时间。")
        } else if (account.status != "active") {
            Note("这个号已失效，续费后会自动恢复可用。")
        }
        if (short) Note("积分不足，先去「个人」页兑换卡密。")
        if (error != null) Note(error.orEmpty())
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    val c = LocalNativeColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.ink2, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(value, color = c.ink, fontSize = 15.sp)
    }
}
