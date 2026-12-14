package org.dpdns.openfan.amaster.nativepilot

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable

@Composable
private fun AuthBackdrop(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Atmosphere(AtmosphereKind.QUIET)
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 40.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

@Composable
private fun AuthBrand(wordmark: String, tagline: String) {
    val c = LocalNativeColors.current
    Column(Modifier.padding(bottom = 6.dp)) {
        Text(wordmark, color = c.ink, fontSize = 34.sp, fontWeight = FontWeight.Bold, lineHeight = 39.sp)
        Spacer(Modifier.height(4.dp))
        Text(tagline, color = c.ink2, fontSize = 15.sp)
    }
}

@Composable
private fun AuthNote(text: String) {
    val c = LocalNativeColors.current
    Text(text, modifier = Modifier.fillMaxWidth().padding(top = 2.dp), color = c.ink3, fontSize = 13.sp, textAlign = TextAlign.Center)
}

@Composable
fun LoginScreen(model: PilotModel) {
    val c = LocalNativeColors.current
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun submit() {
        if (busy) return
        if (username.isBlank() || password.isEmpty()) {
            error = "请输入用户名和密码"
            return
        }
        error = null
        busy = true
        model.login(username.trim(), password) { err ->
            busy = false
            if (err != null) {
                error = err
                password = ""
            }
        }
    }
    AuthBackdrop {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            AuthBrand("a 大师", "账号上车平台")
            GlassPanel(radius = 26.dp, padding = PaddingValues(vertical = 6.dp)) {
                FormField("用户名", username, { username = it; error = null }, placeholder = "用户名", invalid = error != null && username.isBlank())
                NativeDivider()
                FormField(
                    "密码", password, { password = it; error = null }, placeholder = "密码",
                    password = true, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done,
                    invalid = error != null && password.isEmpty(),
                )
            }
            if (error != null) Text(error.orEmpty(), color = c.danger, fontSize = 15.sp)
            PrimaryCta("登录", ::submit, loading = busy)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text("还没有账号？", color = c.ink3, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                Text(
                    "去注册",
                    color = c.amberText, fontSize = 13.sp, textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { if (!busy) model.goRegister() }.padding(top = 2.dp),
                )
            }
            AuthNote("忘记密码请联系管理员")
        }
    }
}

@Composable
fun RegisterScreen(model: PilotModel) {
    val c = LocalNativeColors.current
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var qq by rememberSaveable { mutableStateOf("") }
    var invite by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var badField by remember { mutableStateOf<String?>(null) }
    var banned by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun clearError() {
        error = null
        badField = null
    }
    fun submit() {
        if (busy || banned != null) return
        if (username.isBlank() || password.isEmpty() || qq.isBlank() || invite.isBlank()) {
            error = "请填写用户名、密码、QQ 号和邀请码"
            badField = when {
                username.isBlank() -> "username"
                password.isEmpty() -> "password"
                qq.isBlank() -> "qq"
                else -> "invite_code"
            }
            return
        }
        if (password.length < 8) {
            error = "密码至少 8 位"
            badField = "password"
            return
        }
        if (!Regex("^\\d{5,11}$").matches(qq.trim())) {
            error = "QQ 号是 5–11 位数字"
            badField = "qq"
            return
        }
        clearError()
        busy = true
        model.register(username.trim(), password, qq.trim(), invite.trim()) { err ->
            busy = false
            if (err != null) error = err
        }
    }
    AuthBackdrop {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            AuthBrand("a 大师", "邀请码注册")
            if (banned != null) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 16.dp)
                        .background(c.danger.copy(alpha = 0.12f), androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text("注册暂时不可用", color = c.danger, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "当前网络尝试次数过多，请 ${maxOf(1, ((banned ?: 1800) + 59) / 60)} 分钟后再试",
                        color = c.ink2, fontSize = 13.sp, lineHeight = 18.sp,
                    )
                }
            }
            GlassPanel(radius = 26.dp, padding = PaddingValues(vertical = 6.dp)) {
                FormField("用户名", username, { username = it; clearError() }, placeholder = "用户名", invalid = badField == "username")
                NativeDivider()
                FormField(
                    "密码", password, { password = it; clearError() }, placeholder = "至少 8 位",
                    password = true, keyboardType = KeyboardType.Password, invalid = badField == "password",
                )
                NativeDivider()
                FormField(
                    "QQ 号", qq, { qq = it; clearError() }, placeholder = "5–11 位数字",
                    keyboardType = KeyboardType.Number, invalid = badField == "qq",
                )
                NativeDivider()
                FormField(
                    "邀请码", invite, { invite = it; clearError() }, placeholder = "管理员给的邀请码",
                    imeAction = ImeAction.Done, invalid = badField == "invite_code",
                )
            }
            if (error != null) Text(error.orEmpty(), color = c.danger, fontSize = 15.sp)
            PrimaryCta("注册并登录", ::submit, loading = busy, enabled = banned == null)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text("已有账号？", color = c.ink3, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                Text(
                    "去登录",
                    color = c.amberText, fontSize = 13.sp, textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { if (!busy) model.goLogin() }.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
fun QqBindScreen(model: PilotModel) {
    val c = LocalNativeColors.current
    val username = model.user?.username.orEmpty()
    var qq by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun submit() {
        if (busy) return
        val value = qq.trim()
        if (value.isEmpty()) {
            error = "请填写 QQ 号"
            return
        }
        if (!Regex("^\\d{5,11}$").matches(value)) {
            error = "QQ 号是 5–11 位数字"
            return
        }
        error = null
        busy = true
        model.bindQq(value) { err ->
            busy = false
            if (err != null) error = err
        }
    }
    AuthBackdrop {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            AuthBrand("a 大师", "绑定 QQ 后才能使用")
            GlassPanel(radius = 26.dp, padding = PaddingValues(vertical = 6.dp)) {
                FormField(
                    "QQ 号", qq, { qq = it; error = null }, placeholder = "5–11 位数字",
                    keyboardType = KeyboardType.Number, imeAction = ImeAction.Done,
                    invalid = error != null && qq.isBlank(),
                )
            }
            if (error != null) Text(error.orEmpty(), color = c.danger, fontSize = 15.sp)
            PrimaryCta("绑定并继续", ::submit, loading = busy)
            AuthNote((if (username.isNotBlank()) "$username · " else "") + "绑定后不能自行修改，填错了请联系管理员")
        }
    }
}
