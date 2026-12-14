package org.dpdns.openfan.amaster.nativepilot

import android.os.Build
import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import org.json.JSONObject

private val palette = darkColorScheme(background = Color(0xFF0C1930), surface = Color(0xFF142647),
    primary = Color(0xFF53E6BF), onPrimary = Color(0xFF07271F), secondary = Color(0xFFF2C97A),
    onSurface = Color.White, onSurfaceVariant = Color(0xFFBBCBE1), outline = Color(0xFF8096B5))

class PilotModel : ViewModel() {
    private val api by lazy { Api(transport(Build.VERSION.SDK_INT < 29)) }
    var state by mutableStateOf(Screen())
        private set
    init { refresh() }

    fun refresh(login: JSONObject? = null) {
        if (state.busy) return
        val old = state.home
        state = Screen(old, busy = true)
        viewModelScope.launch {
            state = withContext(Dispatchers.IO) {
                try { api.load(old, login) }
                catch (e: Exception) { Screen(old, error = "网络组件初始化异常，请重试") }
                catch (e: LinkageError) { Screen(old, error = "当前设备缺少兼容的 TLS 组件") }
            }
        }
    }
    fun logout() {
        if (state.busy) return
        api.logout()
        state = Screen()
        refresh()
    }
}

class MainActivity : ComponentActivity() {
    private val model by viewModels<PilotModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(0), navigationBarStyle = SystemBarStyle.dark(0))
        setContent { MaterialTheme(colorScheme = palette) { Surface(color = palette.background) { Pilot(model) } } }
    }
}

@Composable private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable private fun Pilot(model: PilotModel) {
    val s = model.state
    val home = s.home
    Box(Modifier.fillMaxSize().background(palette.background).safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 560.dp).fillMaxWidth(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.mark), null, Modifier.size(44.dp))
                    Text("A-Master", Modifier.padding(start = 12.dp).weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    if (home != null) TextButton(onClick = model::logout, enabled = !s.busy) { Text("退出") }
                    else Text("原生验证版", color = palette.secondary, style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("最近一次请求", color = palette.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            Text(if (s.busy) "正在连接…" else s.trace.ifBlank { "尚未连接" }, color = if (s.trace.startsWith("TLS")) palette.primary else palette.onSurface)
                        }
                        TextButton(onClick = { model.refresh() }, enabled = !s.busy) { Text(if (home == null) "重测" else "刷新") }
                    }
                    if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (s.error.isNotEmpty()) Text(s.error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = palette.error)
                }
            }
            if (home == null) item(key = "login") { Login(s.busy) { model.refresh(it) } }
            else {
                item {
                    Panel {
                        Text(home.user, style = MaterialTheme.typography.titleLarge)
                        Text("${home.credits} 积分", color = palette.secondary, style = MaterialTheme.typography.headlineMedium)
                        if (home.bind) Text("请先在网页版绑定 QQ，完成后点上方刷新。")
                    }
                }
                home.projects?.let { rows ->
                    item { Text("项目中心  ·  ${rows.size}", style = MaterialTheme.typography.titleMedium) }
                    if (rows.isEmpty()) item { Text("暂无上架项目", color = palette.onSurfaceVariant) }
                    items(rows) { p -> Panel {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        if (p.desc.isNotBlank()) Text(p.desc, color = palette.onSurfaceVariant)
                        Text(p.cost, color = palette.primary)
                    } }
                }
            }
        }
    }
}

@Composable private fun Login(busy: Boolean, submit: (JSONObject) -> Unit) {
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Panel {
        Text("登录 A-Master", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, label = { Text("用户名") })
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
            label = { Text("密码") }, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        Button(onClick = {
            submit(JSONObject().put("username", name.trim()).put("password", password))
            password = ""
        }, enabled = !busy && name.isNotBlank() && password.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("登录") }
        Text("使用网站账号。登录状态仅保留在本次运行中。", style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
    }
}
