package org.dpdns.openfan.amaster.nativepilot

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

@Composable
fun DashboardScreen(model: PilotModel) {
    val c = LocalNativeColors.current
    val summary = model.summary
    Box(Modifier.fillMaxSize()) {
        Atmosphere(AtmosphereKind.SCENIC)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(bottom = 112.dp),
        ) {
            TopBar()
            PageTitle("仪表盘")
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 28.dp)) {
                Text("积分余额", color = c.ink2, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                if (summary == null) {
                    LoadingBox(Modifier.height(100.dp))
                } else {
                    Figure(formatNumber(summary.credits), "积分", 80.sp, 32.sp)
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 46.dp)) {
                Text("概览", color = c.ink2, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 18.dp, bottom = 8.dp))
                GlassPanel(radius = 26.dp, padding = PaddingValues(vertical = 4.dp)) {
                    RowItem("已上车项目", icon = Icons.Outlined.Layers, value = "${summary?.projectCount ?: 0} 个")
                    NativeDivider(60.dp)
                    RowItem("在用账号", icon = Icons.Outlined.Person, value = "${summary?.activeAccountCount ?: 0} 个")
                    NativeDivider(60.dp)
                    RowItem(
                        "7 天内到期", icon = Icons.Outlined.AccessTime,
                        value = "${summary?.expiringCount ?: 0} 个",
                        current = true, showChevron = true, onClick = { model.openExpiring() },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsScreen(model: PilotModel) {
    val c = LocalNativeColors.current
    val enrolled = remember(model.accounts) { model.accounts.groupingBy { it.projectId }.eachCount() }
    var tutorialFor by remember { mutableStateOf<ProjectInfo?>(null) }

    Box(Modifier.fillMaxSize()) {
        Atmosphere(AtmosphereKind.QUIET)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(bottom = 112.dp),
        ) {
            TopBar()
            PageTitle("项目中心")
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (model.projects.isEmpty()) {
                    GlassPanel(radius = 26.dp, padding = PaddingValues(18.dp)) {
                        Text("暂无上架项目", color = c.ink2, fontSize = 15.sp)
                    }
                }
                model.projects.forEach { project ->
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        radius = 26.dp,
                        padding = PaddingValues(18.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Text(
                                project.name, modifier = Modifier.weight(1f),
                                color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "${project.price} 积分", color = c.ink, fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold, lineHeight = 22.sp,
                            )
                        }
                        if (project.desc.isNotBlank()) {
                            Text(project.desc, color = c.ink2, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        if (project.cardLabels.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                project.cardLabels.forEach { label ->
                                    Box(
                                        Modifier.height(26.dp).background(c.well, RoundedCornerShape(50)).padding(horizontal = 11.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(label, color = c.ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                        Text(
                            if (project.type == "once") "一次性 · 不设有效期"
                            else "有效期 ${project.days} 天 · 周期 · 已上车 ${enrolled[project.id] ?: 0} 个",
                            color = c.ink2, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp),
                        )
                        Row(
                            Modifier.fillMaxWidth().padding(top = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextBtn("教程", { tutorialFor = project }, icon = Icons.Outlined.MenuBook)
                            PillButton("上车", { model.openEnroll(project.id) }, height = 40.dp)
                        }
                    }
                }
            }
        }
    }

    tutorialFor?.let { project ->
        TutorialSheet(project, model, onDismiss = { tutorialFor = null }, onEnroll = {
            tutorialFor = null
            model.openEnroll(project.id)
        })
    }
}

@Composable
private fun TutorialSheet(project: ProjectInfo, model: PilotModel, onDismiss: () -> Unit, onEnroll: () -> Unit) {
    val c = LocalNativeColors.current
    var tutorial by remember { mutableStateOf<Tutorial?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var nonce by remember { mutableStateOf(0) }

    LaunchedEffect(project.id, nonce) {
        loading = true
        error = null
        tutorial = null
        model.tutorial(project.id) { result ->
            loading = false
            val t = result.getOrNull()
            if (t != null) {
                if (!t.md.isNullOrBlank()) tutorial = t
            } else {
                val e = result.exceptionOrNull()
                val code = (e as? ApiException)?.code
                error = if (code == "bad_response") "网络返回的不是正常数据（可能在网络中间被拦了），点这里重试"
                else "教程加载失败，点这里重试"
            }
        }
    }

    AppSheet(
        title = "教程 · ${project.name}",
        onDismiss = onDismiss,
        footer = {
            PrimaryCta("上车", onEnroll)
        },
    ) {
        when {
            loading -> Text("正在加载教程…", color = c.ink2, fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
            error != null -> TextBtn(error.orEmpty(), { nonce++ }, color = c.danger)
            tutorial != null -> MarkdownView(tutorial?.md.orEmpty(), model)
            else -> Text("该项目的教程还没配置", color = c.ink2, fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
        }
    }
}

@Composable
fun MarkdownView(md: String, model: PilotModel) {
    val c = LocalNativeColors.current
    val lines = remember(md) { md.replace("\r\n", "\n").split('\n') }
    Column(Modifier.fillMaxWidth()) {
        var index = 0
        while (index < lines.size) {
            val raw = lines[index]
            val line = raw.trimEnd()
            when {
                line.trim().startsWith("```") -> {
                    val code = StringBuilder()
                    index++
                    while (index < lines.size && !lines[index].trim().startsWith("```")) {
                        if (code.isNotEmpty()) code.append('\n')
                        code.append(lines[index])
                        index++
                    }
                    Box(
                        Modifier.fillMaxWidth().padding(bottom = 12.dp).background(c.well, RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(code.toString(), color = c.ink, fontSize = 13.sp, lineHeight = 21.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                line.trim() == "---" || line.trim() == "***" -> {
                    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp).height(1.dp).background(c.hairline))
                }
                line.isBlank() -> {
                    Spacer(Modifier.height(6.dp))
                }
                line.startsWith("#### ") -> MarkdownHeading(line.removePrefix("#### "), 15, c, 18)
                line.startsWith("### ") -> MarkdownHeading(line.removePrefix("### "), 17, c, 20)
                line.startsWith("## ") -> MarkdownHeading(line.removePrefix("## "), 20, c, 24)
                line.startsWith("# ") -> MarkdownHeading(line.removePrefix("# "), 26, c, 24)
                line.startsWith("> ") -> {
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Box(Modifier.width(2.dp).height(46.dp).background(c.hairline))
                        Spacer(Modifier.width(14.dp))
                        Text(inlineMarkdown(line.removePrefix("> "), c), color = c.ink2, fontSize = 15.sp, lineHeight = 25.sp)
                    }
                }
                line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") -> {
                    val text = line.trimStart().substring(2)
                    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                        Text("•", color = c.ink3, fontSize = 15.sp, modifier = Modifier.width(20.dp))
                        Text(inlineMarkdown(text, c), color = c.ink, fontSize = 15.sp, lineHeight = 25.sp)
                    }
                }
                Regex("^\\d+\\.\\s").containsMatchIn(line.trimStart()) -> {
                    val match = Regex("^(\\d+)\\.\\s+(.*)$").find(line.trimStart())
                    val marker = match?.groupValues?.getOrNull(1)?.let { "$it." } ?: "•"
                    val text = match?.groupValues?.getOrNull(2) ?: line
                    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                        Text(marker, color = c.ink3, fontSize = 15.sp, modifier = Modifier.width(24.dp))
                        Text(inlineMarkdown(text, c), color = c.ink, fontSize = 15.sp, lineHeight = 25.sp)
                    }
                }
                Regex("^!\\[[^\\]]*\\]\\([^)]+\\)$").matches(line.trim()) -> {
                    val alt = Regex("^!\\[([^\\]]*)\\]\\(([^)]+)\\)$").find(line.trim())
                    MarkdownImage(alt?.groupValues?.getOrNull(1).orEmpty(), alt?.groupValues?.getOrNull(2).orEmpty(), model)
                }
                else -> {
                    Text(inlineMarkdown(line, c), color = c.ink, fontSize = 15.sp, lineHeight = 25.sp, modifier = Modifier.padding(bottom = 2.dp))
                }
            }
            index++
        }
    }
}

@Composable
private fun MarkdownHeading(text: String, size: Int, c: NativeColors, top: Int) {
    Text(
        inlineMarkdown(text, c), color = c.ink, fontSize = size.sp, fontWeight = FontWeight.SemiBold,
        lineHeight = (size * 1.3f).sp, modifier = Modifier.padding(top = top.dp, bottom = 8.dp),
    )
}

@Composable
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun inlineMarkdown(text: String, c: NativeColors): AnnotatedString {
    return remember(text, c) {
        buildAnnotatedString {
            var i = 0
            while (i < text.length) {
                when {
                    text.startsWith("**", i) -> {
                        val end = text.indexOf("**", i + 2)
                        if (end > i) {
                            pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                            append(text.substring(i + 2, end))
                            pop()
                            i = end + 2
                        } else {
                            append(text[i]); i++
                        }
                    }
                    text[i] == '`' -> {
                        val end = text.indexOf('`', i + 1)
                        if (end > i) {
                            pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, background = c.well))
                            append(text.substring(i + 1, end))
                            pop()
                            i = end + 1
                        } else {
                            append(text[i]); i++
                        }
                    }
                    text.startsWith("[", i) -> {
                        val close = text.indexOf("](", i)
                        val end = if (close > i) text.indexOf(")", close) else -1
                        if (close > i && end > close) {
                            val url = text.substring(close + 2, end)
                            withLink(
                                LinkAnnotation.Url(
                                    url,
                                    TextLinkStyles(
                                        style = SpanStyle(color = c.amberText, textDecoration = TextDecoration.Underline)
                                    ),
                                )
                            ) {
                                append(text.substring(i + 1, close))
                            }
                            i = end + 1
                        } else {
                            append(text[i]); i++
                        }
                    }
                    text[i] == '!' && i + 1 < text.length && text[i + 1] == '[' -> {
                        val close = text.indexOf("](", i)
                        val end = if (close > i) text.indexOf(")", close) else -1
                        if (close > i && end > close) {
                            append("[" + text.substring(i + 2, close) + "]")
                            i = end + 1
                        } else {
                            append(text[i]); i++
                        }
                    }
                    else -> {
                        append(text[i]); i++
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownImage(alt: String, url: String, model: PilotModel) {
    val c = LocalNativeColors.current
    var bitmap by remember(url) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        failed = false
        if (url.startsWith("data:image")) {
            val data = url.substringAfter(",", "")
            val bytes = runCatching { Base64.decode(data, Base64.DEFAULT) }.getOrNull()
            val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            if (bmp != null) bitmap = bmp.asImageBitmap() else failed = true
        } else {
            model.loadTutorialImage(url) { bytes ->
                val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                if (bmp != null) bitmap = bmp.asImageBitmap() else failed = true
            }
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp, contentDescription = alt,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).background(c.well, RoundedCornerShape(8.dp)),
            contentScale = ContentScale.FillWidth,
        )
    } else {
        Box(
            Modifier.fillMaxWidth().padding(vertical = 12.dp).aspectRatio(16f / 9f)
                .background(c.well, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (failed) "图片加载失败" else "图片加载中…", color = c.ink3, fontSize = 13.sp)
        }
    }
}
