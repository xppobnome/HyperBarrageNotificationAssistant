package com.xppobnome.hybna.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.xppobnome.hybna.AppInfo
import com.xppobnome.hybna.FeatureConfig
import com.xppobnome.hybna.FrameworkBridge
import com.xppobnome.hybna.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 点击穿透应用选择页。
 *
 * 已选中的应用统一排在列表最上方，方便随时查看和取消；
 * 其余应用按名称排序，支持按应用名 / 包名搜索。
 */
class AppSelectActivity : ComponentActivity() {

    private var apps by mutableStateOf(emptyList<AppInfo>())
    private var selected by mutableStateOf(emptySet<String>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val allApps = AppInfo.loadInstalledApps(this)
        val config = FrameworkBridge.readConfig()
        apps = allApps
        selected = config.touchThroughApps

        setContent {
            AppTheme {
                AppSelectScreen(
                    apps = apps,
                    selected = selected,
                    onToggle = { pkg ->
                        selected = if (pkg in selected) selected - pkg else selected + pkg
                    },
                    onDone = { saveAndFinish() },
                )
            }
        }
    }

    private fun saveAndFinish() {
        val config = FrameworkBridge.readConfig()
        FrameworkBridge.writeConfig(config.copy(touchThroughApps = selected))
        finish()
    }
}

@Composable
private fun AppSelectScreen(
    apps: List<AppInfo>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onDone: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    var keyword by remember { mutableStateOf("") }

    // 已选应用置顶，其余按名称排序（AppInfo 已按 label 排好，这里保持相对顺序稳定）
    val sorted = remember(apps, selected) {
        apps.sortedByDescending { it.packageName in selected }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = "选择点击穿透应用",
                subtitle = "选中应用的弹幕不拦截触摸，点击直接穿透到下层",
                scrollBehavior = scrollBehavior,
                actions = {
                    Text(
                        text = "完成",
                        color = XiaomiBlue,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .clickable { onDone() }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Text(
                text = if (selected.isEmpty()) "尚未选择应用" else "已选 ${selected.size} 个应用",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            // 搜索框
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                BasicTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(
                        color = MiuixTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                    ),
                    decorationBox = { inner ->
                        if (keyword.isEmpty()) {
                            Text(
                                text = "搜索应用名或包名",
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                fontSize = 14.sp,
                            )
                        }
                        inner()
                    },
                )
            }

            Spacer(Modifier.height(8.dp))

            val filtered = remember(keyword, sorted) {
                if (keyword.isEmpty()) sorted
                else sorted.filter {
                    it.label.contains(keyword, ignoreCase = true) ||
                        it.packageName.contains(keyword, ignoreCase = true)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val checked = app.packageName in selected
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clickable { onToggle(app.packageName) },
                        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                state = if (checked) ToggleableState.On else ToggleableState.Off,
                                onClick = { onToggle(app.packageName) },
                            )
                            Spacer(Modifier.width(12.dp))
                            AppIcon(app, 40)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    color = if (checked) XiaomiBlue
                                    else MiuixTheme.colorScheme.onSurface,
                                    fontSize = 15.sp,
                                )
                                Text(
                                    text = if (checked) "${app.packageName}  ·  已选"
                                    else app.packageName,
                                    color = if (checked) XiaomiBlue
                                    else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIcon(app: AppInfo, sizeDp: Int) {
    val icon = remember(app.packageName) {
        app.icon?.let { d -> runCatching { d.toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    }
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = app.label,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape((sizeDp / 5).dp)),
            contentScale = ContentScale.Fit,
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape((sizeDp / 5).dp))
                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
        )
    }
}

private val XiaomiBlue = androidx.compose.ui.graphics.Color(0xFF3482FF)
