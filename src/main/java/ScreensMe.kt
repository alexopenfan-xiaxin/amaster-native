package org.dpdns.openfan.amaster.nativepilot

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class PayResult(val kind: String, val credits: Long = 0)

@Composable
fun MeScreen(model: PilotModel) {
    val c = LocalNativeColors.current
    val user = model.user
    val summary = model.summary
    var redeemOpen by remember { mutableStateOf(false) }
    var passwordOpen by remember { mutableStateOf(false) }
    var topupOpen by remember { mutableStateOf(false) }
    var payResult by remember { mutableStateOf<PayResult?>(null) }
    var rechecking by remember { mutableStateOf(false) }
    var lastOrder by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    LaunchedEffect(model.openRedeem) {
        if (model.openRedeem) {
            redeemOpen = true
            model.consumeRedeem()
        }
    }

    val scope = rememberCoroutineScope()

    suspend fun checkOrder(order: String, attempts: Int) {
        var lastError = false
        for (i in 0 until attempts) {
            val result = model.syncPayWait(order)
            val d = result.getOrNull()
            if (d != null) {
                if (d.status == "paid") {
                    payResult = PayResult("success", d.credits)
                    return
                }
                if (d.expired || d.status == "closed") {
                    payResult = PayResult("expired")
                    return
                }
            } else {
                lastError = true
            }
            if (i < attempts - 1) delay(2000)
        }
        payResult = PayResult(if (lastError) "queryFailed" else "unpaid")
    }

    fun startSync(order: String, attempts: Int) {
        if (rechecking) return
        rechecking = true
        payResult = PayResult("checking")
        scope.launch {
            try {
                checkOrder(order, attempts)
            } finally {
                rechecking = false
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Atmosphere(AtmosphereKind.QUIET)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(bottom = 112.dp),
        ) {
            TopBar()
            PageTitle("个人")
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                GlassPanel(radius = 26.dp, padding = PaddingValues(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).background(c.well, CircleShape), contentAlignment = Alignment.Center) {
                            Text(
                                (user?.username.orEmpty().ifBlank { "a" }).take(1).lowercase(),
                                color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(user?.username ?: "—", color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text("账号状态 · 正常", color = c.ink2, fontSize = 15.sp)
                        }
                    }
                }

                GlassPanel(
                    radius = 26.dp,
                    padding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("积分", color = c.ink2, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextBtn("充值", { topupOpen = true }, color = c.amberText, fontSize = 15.sp)
                        Spacer(Modifier.width(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { model.navigate(Route.Ledger) }) {
                            Text("明细", color = c.ink, fontSize = 15.sp)
                            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(16.dp), tint = c.ink3)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Figure(formatNumber(summary?.credits ?: user?.credits ?: 0), "积分", 64.sp, 26.sp)
                }

                GlassPanel(radius = 26.dp, padding = PaddingValues(vertical = 4.dp), modifier = Modifier.fillMaxWidth()) {
                    RowItem("兑换卡密", icon = Icons.Outlined.ConfirmationNumber, showChevron = true, onClick = { redeemOpen = true })
                    NativeDivider(60.dp)
                    RowItem("修改密码", icon = Icons.Outlined.Key, showChevron = true, onClick = { passwordOpen = true })
                }

                GlassPanel(radius = 26.dp, padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("外观", color = c.ink, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(12.dp))
                        SegmentedControl(
                            options = listOf("跟随系统", "浅色", "深色"),
                            selected = model.themeMode.ordinal,
                            onSelect = { model.setTheme(ThemeMode.entries[it]) },
                            modifier = Modifier.width(216.dp),
                        )
                    }
                }

                Row(Modifier.padding(start = 2.dp, top = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TextBtn("退出登录", { model.logout() }, color = c.ink2, fontSize = 13.sp)
                    TextBtn("管理后台", { model.openAdmin() }, color = c.ink3, fontSize = 13.sp)
                }
            }
        }
    }

    if (redeemOpen) {
        RedeemDialog(model, onDismiss = { redeemOpen = false })
    }
    if (passwordOpen) {
        PasswordDialog(model, onDismiss = { passwordOpen = false })
    }
    if (topupOpen) {
        TopupDialog(
            model,
            onDismiss = { topupOpen = false },
            onOrderCreated = { order, payUrl ->
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(payUrl)))
                } catch (_: Exception) {
                }
                lastOrder = order
                topupOpen = false
                startSync(order, 5)
            },
            onQueryOrder = { order -> startSync(order, 1) },
        )
    }

    val result = payResult
    if (result != null) {
        val title = when (result.kind) {
            "success" -> "充值成功"
            "checking" -> "正在确认支付"
            "expired" -> "订单已过期"
            "queryFailed" -> "查询失败"
            else -> "还没收到付款"
        }
        DialogCard(
            title = title,
            onDismiss = { if (result.kind != "checking") payResult = null },
            actions = when (result.kind) {
                "success" -> {
                    { PrimaryCta("知道了", { payResult = null }, Modifier.fillMaxWidth()) }
                }
                "checking" -> null
                else -> {
                    {
                        PillButton("稍后再说", { payResult = null }, Modifier.weight(1f), height = 46.dp)
                        PillButton("点击查询", {
                            lastOrder?.let { startSync(it, 1) }
                        }, Modifier.weight(1f), primary = true, height = 46.dp, enabled = lastOrder != null && !rechecking, loading = rechecking)
                    }
                }
            },
        ) {
            when (result.kind) {
                "success" -> {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("+${result.credits}", color = c.ink, fontSize = 36.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(4.dp))
                        Text("积分", color = c.ink2, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("当前余额 ${formatNumber(model.summary?.credits ?: 0)} 积分", color = c.ink2, fontSize = 13.sp)
                }
                "checking" -> {
                    Note("平台到账通知可能延迟几秒，正在确认…")
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().height(4.dp).background(c.well, RoundedCornerShape(50))) {
                        Box(Modifier.fillMaxWidth(0.5f).fillMaxHeight().background(c.amber, RoundedCornerShape(50)))
                    }
                }
                else -> Note(
                    when (result.kind) {
                        "expired" -> "超过支付时限，积分没有到账"
                        "queryFailed" -> "平台暂时连不上，稍后再试"
                        else -> "这笔订单还在等支付，付完再点查询"
                    }
                )
            }
        }
    }
}

@Composable
private fun RedeemDialog(model: PilotModel, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    DialogCard(
        title = "兑换卡密",
        onDismiss = { if (!busy) onDismiss() },
        actions = {
            PillButton("取消", { if (!busy) onDismiss() }, Modifier.weight(1f), height = 46.dp)
            PillButton("兑换", {
                if (!busy) {
                    val trimmed = code.trim()
                    if (trimmed.isEmpty()) {
                        error = "请输入卡密"
                    } else {
                        busy = true
                        error = null
                        model.redeem(trimmed) { res, err ->
                            busy = false
                            if (res != null) {
                                code = ""
                                onDismiss()
                                model.showToast("已兑换 ${res.amount} 积分，当前 ${res.creditsNow} 积分")
                            } else {
                                error = err ?: "兑换暂时不可用，请稍后再试"
                            }
                        }
                    }
                }
            }, Modifier.weight(1f), primary = true, enabled = !busy, loading = busy, height = 46.dp)
        },
    ) {
        DialogInput(code, { code = it; error = null }, placeholder = "20 位卡密")
        if (error != null) Note(error.orEmpty())
    }
}

@Composable
private fun PasswordDialog(model: PilotModel, onDismiss: () -> Unit) {
    val c = LocalNativeColors.current
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun submit() {
        if (busy) return
        if (old.isEmpty() || new.isEmpty()) {
            error = "请填写旧密码和新密码"
            return
        }
        if (new != again) {
            error = "两次输入的新密码不一致"
            return
        }
        if (new.length < 8) {
            error = "新密码至少 8 位"
            return
        }
        busy = true
        error = null
        model.changePassword(old, new) { err ->
            busy = false
            if (err != null) error = err else {
                old = ""; new = ""; again = ""
                onDismiss()
                model.showToast("密码已更新")
            }
        }
    }
    DialogCard(
        title = "修改密码",
        onDismiss = { if (!busy) onDismiss() },
        actions = {
            Spacer(Modifier.weight(1f))
            TextBtn("取消", { if (!busy) onDismiss() })
            PillButton("保存", { submit() }, primary = true, loading = busy, enabled = !busy, height = 40.dp)
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text("旧密码", color = c.ink2, fontSize = 15.sp, modifier = Modifier.padding(bottom = 4.dp))
                DialogInput(old, { old = it; error = null }, password = true)
            }
            Column {
                Text("新密码", color = c.ink2, fontSize = 15.sp, modifier = Modifier.padding(bottom = 4.dp))
                DialogInput(new, { new = it; error = null }, password = true)
            }
            Column {
                Text("确认新密码", color = c.ink2, fontSize = 15.sp, modifier = Modifier.padding(bottom = 4.dp))
                DialogInput(again, { again = it; error = null }, password = true)
            }
            if (error != null) Text(error.orEmpty(), color = c.danger, fontSize = 13.sp)
        }
    }
}

@Composable
private fun TopupDialog(
    model: PilotModel,
    onDismiss: () -> Unit,
    onOrderCreated: (String, String) -> Unit,
    onQueryOrder: (String) -> Unit,
) {
    val c = LocalNativeColors.current
    var tiers by remember { mutableStateOf<List<Tier>>(emptyList()) }
    var tiersError by remember { mutableStateOf<String?>(null) }
    var tierId by remember { mutableStateOf("p10") }
    var payType by remember { mutableStateOf("alipay") }
    var busy by remember { mutableStateOf(false) }
    var payError by remember { mutableStateOf<String?>(null) }
    var payOrder by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        model.tiers { result ->
            val list = result.getOrNull()
            if (list != null) {
                tiers = list
                if (list.none { it.id == tierId }) tierId = list.firstOrNull()?.id ?: "p10"
            } else tiersError = model.errorText(result)
        }
    }
    val selected = tiers.find { it.id == tierId }
    val yuan = selected?.moneyYuan ?: "0"

    DialogCard(
        title = "充值",
        onDismiss = { if (!busy) onDismiss() },
    ) {
        if (tiers.isEmpty()) {
            if (tiersError == null) LoadingBox(Modifier.height(120.dp))
            else Note(tiersError.orEmpty())
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiers.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { t ->
                            val on = t.id == tierId
                            Surface(
                                onClick = { if (!busy) tierId = t.id },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(24.dp),
                                color = if (on) c.selected else c.well,
                                contentColor = c.ink,
                                border = if (on) BorderStroke(1.5.dp, c.amber) else null,
                            ) {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text("${t.credits}", color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                                        Spacer(Modifier.width(3.dp))
                                        Text("积分", color = c.ink2, fontSize = 13.sp, modifier = Modifier.padding(bottom = 3.dp))
                                    }
                                    Text("${t.moneyYuan} 元", color = c.ink2, fontSize = 13.sp)
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SegmentedControl(
                options = listOf("支付宝", "微信"),
                selected = if (payType == "wxpay") 1 else 0,
                onSelect = { if (!busy) payType = if (it == 1) "wxpay" else "alipay" },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (payError != null) Note(payError.orEmpty(), color = c.danger)
        if (payOrder != null) {
            Spacer(Modifier.height(10.dp))
            Note("支付完成后回到这里，查询到账结果。")
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (payOrder != null) {
                PillButton("查询支付结果", { onQueryOrder(payOrder!!) }, Modifier.weight(1f), height = 44.dp)
            } else {
                Spacer(Modifier.weight(1f))
                TextBtn("取消", { if (!busy) onDismiss() })
            }
            PillButton(
                if (payOrder != null) "重新下单" else "支付 $yuan 元",
                {
                    if (!busy && tiers.isNotEmpty()) {
                        busy = true
                        payError = null
                        model.createPay(tierId, payType) { result ->
                            busy = false
                            val created = result.getOrNull()
                            if (created != null) {
                                payOrder = created.outTradeNo
                                onOrderCreated(created.outTradeNo, created.payUrl)
                            } else {
                                val e = result.exceptionOrNull()
                                payError = if (e is ApiException) e.message else model.friendly(e as Throwable)
                            }
                        }
                    }
                },
                primary = true, enabled = !busy && tiers.isNotEmpty(), loading = busy, height = 44.dp,
            )
        }
    }
}

@Composable
fun LedgerScreen(model: PilotModel) {
    val c = LocalNativeColors.current
    val page = model.ledger
    Box(Modifier.fillMaxSize()) {
        Atmosphere(AtmosphereKind.QUIET)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(bottom = 30.dp),
        ) {
            Box(Modifier.padding(start = 20.dp, top = 4.dp)) {
                IconCircleButton(Icons.Outlined.ArrowBack, { model.back() }, "返回")
            }
            PageTitle("积分明细", tight = true)
            Lede("当前 ${formatNumber(model.summary?.credits ?: 0)} 积分")
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                when {
                    model.ledgerLoading && page == null -> GlassPanel(radius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                        LoadingBox(Modifier.height(160.dp))
                    }
                    model.ledgerError.isNotBlank() && page == null -> {
                        Note(model.ledgerError)
                        Spacer(Modifier.height(8.dp))
                        PillButton("重试", { model.loadLedger() }, height = 40.dp)
                    }
                    page == null || page.items.isEmpty() -> GlassPanel(radius = 26.dp, padding = PaddingValues(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("还没有流水。", color = c.ink2, fontSize = 15.sp)
                    }
                    else -> GlassPanel(radius = 26.dp, padding = PaddingValues(vertical = 4.dp), modifier = Modifier.fillMaxWidth()) {
                        page.items.forEachIndexed { index, row ->
                            if (index > 0) NativeDivider(18.dp)
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 18.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(row.action, color = c.ink, fontSize = 17.sp, lineHeight = 22.sp)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        if (row.detail != null) "${row.detail} · ${ledgerWhen(row.createdAt)}" else ledgerWhen(row.createdAt),
                                        color = c.ink3, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        (if (row.delta > 0) "+" else "−") + formatNumber(kotlin.math.abs(row.delta)),
                                        color = if (row.delta > 0) c.amberText else c.ink2,
                                        fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text("余 ${formatNumber(row.balanceAfter)}", color = c.ink3, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
