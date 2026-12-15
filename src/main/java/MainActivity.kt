package org.dpdns.openfan.amaster.nativepilot

import android.app.Activity
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

class MainActivity : androidx.activity.ComponentActivity() {
    private val model by viewModels<PilotModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val dark = resolveDark(model.themeMode)
            NativeTheme(dark) {
                val view = LocalView.current
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                AppRoot(model)
            }
        }
    }
}

@Composable
private fun AppRoot(model: PilotModel) {
    val c = LocalNativeColors.current
    val glassBackdrop = rememberLiquidGlassBackdrop()
    val contentBackdrop = rememberLiquidGlassBackdrop()
    val retryPressState = rememberLiquidPressState()
    CompositionLocalProvider(LocalLiquidGlassBackdrop provides glassBackdrop) {
        Box(Modifier.fillMaxSize().background(c.canvas)) {
            val user = model.user
            when {
            !model.booted -> {
                Atmosphere(AtmosphereKind.QUIET)
                LoadingBox()
            }
            model.bootError.isNotBlank() && user == null -> BootError(model.bootError, { model.boot() })
            user == null -> {
                BackHandler(enabled = model.route == Route.Register) { model.goLogin() }
                if (model.route == Route.Register) RegisterScreen(model) else LoginScreen(model)
            }
            user.qq.isNullOrBlank() -> QqBindScreen(model)
            !model.dataLoaded && model.loadError.isNotBlank() -> BootError(model.loadError, { model.refreshAll(false) })
            !model.dataLoaded -> {
                Atmosphere(AtmosphereKind.QUIET)
                LoadingBox()
            }
                else -> {
                    val admin = model.adminPage
                    if (admin != null) {
                        BackHandler {
                            when (admin) {
                                AdminPage.Login, AdminPage.Users -> model.closeAdmin()
                                else -> model.adminNavigate(AdminPage.Users)
                            }
                        }
                        Box(Modifier.fillMaxSize().layerBackdrop(contentBackdrop)) {
                            CompositionLocalProvider(LocalLiquidGlassBackdrop provides null) {
                                NativeTheme(false) { AdminRoot(model) }
                            }
                        }
                        ToastHost(model.toast, contentBackdrop)
                    } else {
                        BackHandler(enabled = model.canGoBack) { model.back() }
                        when (val route = model.route) {
                            Route.Dashboard, Route.Projects, Route.Mine, Route.Me -> {
                                Box(Modifier.fillMaxSize().layerBackdrop(contentBackdrop)) {
                                    when (route) {
                                        Route.Dashboard -> DashboardScreen(model)
                                        Route.Projects -> ProjectsScreen(model)
                                        Route.Mine -> MineScreen(model)
                                        Route.Me -> MeScreen(model)
                                        else -> {}
                                    }
                                }
                                NativeTabBar(model.route, { model.switchTab(it) }, contentBackdrop)
                            }
                            Route.Ledger -> Box(Modifier.fillMaxSize().layerBackdrop(contentBackdrop)) {
                                LedgerScreen(model)
                            }
                            is Route.Enroll -> Box(Modifier.fillMaxSize().layerBackdrop(contentBackdrop)) {
                                EnrollScreen(model, route.slug)
                            }
                            Route.Login, Route.Register -> Box(Modifier.fillMaxSize().layerBackdrop(contentBackdrop)) {
                                LoginScreen(model)
                            }
                        }
                        ToastHost(model.toast, contentBackdrop)
                        if (model.loadError.isNotBlank()) {
                            Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
                                Surface(
                                    onClick = { model.refreshAll(true) },
                                    modifier = Modifier.padding(top = 56.dp).liquidGlass(
                                        backdrop = contentBackdrop,
                                        shape = CircleShape,
                                        tint = c.fieldGlass,
                                        rimShine = c.fieldRimShine,
                                        shadow = if (c.dark) null else LiquidGlassTokens.ControlShadow,
                                        refraction = true,
                                        saturation = c.fieldSaturation,
                                        pressState = retryPressState,
                                    ),
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    contentColor = c.danger,
                                ) {
                                    Text("刷新失败，点击重试", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BootError(message: String, onRetry: () -> Unit) {
    val c = LocalNativeColors.current
    Box(Modifier.fillMaxSize()) {
        Atmosphere(AtmosphereKind.QUIET)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BrandPill()
            Spacer(Modifier.height(20.dp))
            Text("连接失败", color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(message, color = c.ink2, fontSize = 15.sp)
            Spacer(Modifier.height(20.dp))
            PillButton("重试", onRetry, primary = true, height = 44.dp)
        }
    }
}

private data class TabSpec(val route: Route, val label: String, val icon: ImageVector)

@Composable
private fun NativeTabBar(current: Route, onSelect: (Route) -> Unit, backdrop: Backdrop?) {
    val c = LocalNativeColors.current
    val tabs = remember {
        listOf(
            TabSpec(Route.Dashboard, "仪表盘", Icons.Outlined.Dashboard),
            TabSpec(Route.Projects, "项目中心", Icons.Outlined.GridView),
            TabSpec(Route.Mine, "我的项目", Icons.Outlined.Folder),
            TabSpec(Route.Me, "个人", Icons.Outlined.Person),
        )
    }
    val active = indexOfRoute(current).coerceIn(0, tabs.lastIndex)
    val state = rememberLiquidDragSelectState(tabs.size, active) { index ->
        onSelect(tabs[index].route)
    }
    val labelsBackdrop = rememberLayerBackdrop()
    val surfaceBackdrop = rememberLayerBackdrop()
    val lensBackdrop = rememberLiquidLensBackdrop(backdrop, labelsBackdrop)
    val shape = CircleShape
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            modifier = Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
                .fillMaxWidth().widthIn(max = 520.dp).height(60.dp),
        ) {
            Box(
                Modifier.matchParentSize().layerBackdrop(surfaceBackdrop).liquidGlassFlat(
                    backdrop = backdrop,
                    shape = shape,
                    tint = c.fieldGlass,
                    rimShine = c.fieldRimShine,
                    shadow = if (c.dark) null else LiquidGlassTokens.ControlShadow,
                    saturation = c.fieldSaturation,
                )
            )
            BoxWithConstraints(
                Modifier.matchParentSize().padding(4.dp).liquidDragSelect(state),
            ) {
                val slotWidth = maxWidth / tabs.size
                val visual = state.visualIndex
                Row(Modifier.fillMaxSize().layerBackdrop(labelsBackdrop)) {
                    tabs.forEachIndexed { index, tab ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (index != visual) {
                                Icon(tab.icon, null, Modifier.size(26.dp), tint = c.ink)
                                Spacer(Modifier.height(1.dp))
                                Text(tab.label, color = c.ink, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
                LiquidSelectionLens(
                    backdrop = lensBackdrop,
                    restBackdrop = surfaceBackdrop,
                    state = state,
                    slotWidth = slotWidth,
                    restTint = c.tabRestTint,
                    liftTint = c.tabLiftTint,
                    saturation = c.fieldSaturation,
                    rimShine = c.fieldRimShine,
                    refractionHeight = 4.dp,
                    refractionAmount = 10.dp,
                    blurRadius = 3.dp,
                    growX = LiquidInteractionTokens.TabLensGrowXDp.dp,
                    growY = LiquidInteractionTokens.TabLensGrowYDp.dp,
                    shadowColor = Color.Black.copy(alpha = 0.11f),
                )
                Row(Modifier.fillMaxSize()) {
                    tabs.forEachIndexed { index, tab ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (index == visual) {
                                Icon(tab.icon, null, Modifier.size(26.dp), tint = c.amber)
                                Spacer(Modifier.height(1.dp))
                                Text(tab.label, color = c.amber, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun indexOfRoute(route: Route): Int = when (route) {
    Route.Dashboard -> 0
    Route.Projects -> 1
    Route.Mine -> 2
    Route.Me -> 3
    else -> 0
}
