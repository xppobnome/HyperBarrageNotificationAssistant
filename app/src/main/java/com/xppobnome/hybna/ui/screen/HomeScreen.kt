package com.xppobnome.hybna.ui.screen

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xppobnome.hybna.BuildInfo
import com.xppobnome.hybna.FeatureConfig
import com.xppobnome.hybna.ui.AppSelectActivity
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(
    xposedActive: Boolean,
    targetVersion: String?,
    frameworkLabel: String? = null,
    config: FeatureConfig.Config = FeatureConfig.Config(),
    scope: List<String> = emptyList(),
    hideIcon: Boolean = false,
    onConfigChange: (FeatureConfig.Config) -> Unit = {},
    onHideIconChange: (Boolean) -> Unit = {},
) {
    val scrollBehavior = MiuixScrollBehavior()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = "澎湃弹幕通知助手",
                largeTitle = "澎湃弹幕通知助手",
                subtitle = "v${BuildInfo.VERSION} · LSPosed 模块",
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = innerPadding,
        ) {
            item { StatusCard(xposedActive, targetVersion, frameworkLabel, scope) }
            item { Spacer(Modifier.height(16.dp)) }

            // 点击穿透放在最上方：它是本模块的主功能
            item { SmallTitle(text = "点击穿透") }
            item {
                AppListCard(
                    enabled = config.touchThroughEnabled,
                    count = config.touchThroughApps.size,
                    title = "弹幕点击穿透",
                    description = "选中应用的弹幕不拦截触摸，点击直接穿透到下层应用",
                    onEnabledChange = { onConfigChange(config.copy(touchThroughEnabled = it)) },
                    onManage = {
                        context.startActivity(Intent(context, AppSelectActivity::class.java))
                    },
                )
            }
            item { Spacer(Modifier.height(8.dp)) }

            item { SmallTitle(text = "基础功能") }
            item { BasicSwitchCard(config, onConfigChange) }
            item { Spacer(Modifier.height(8.dp)) }

            item { SmallTitle(text = "使用步骤") }
            item { StepsCard() }
            item { Spacer(Modifier.height(8.dp)) }

            item { SmallTitle(text = "外观") }
            item { AppearanceCard(hideIcon, onHideIconChange) }
            item { Spacer(Modifier.height(8.dp)) }

            item { SmallTitle(text = "关于") }
            item { AboutCard() }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

// ---------------------------------------------------------------- 状态

@Composable
private fun StatusCard(
    xposedActive: Boolean,
    targetVersion: String?,
    frameworkLabel: String?,
    scope: List<String>,
) {
    val barrageInScope = "com.xiaomi.barrage" in scope
    val systemUiInScope = "com.android.systemui" in scope

    Card(
        modifier = Modifier.padding(horizontal = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        SectionTitle("运行状态")
        Spacer(Modifier.height(12.dp))
        StatusRow(
            label = "LSPosed 注入状态",
            value = if (xposedActive) {
                frameworkLabel?.let { "已激活 · $it" } ?: "已激活"
            } else {
                "未检测到注入，请确认 LSPosed 已启用模块"
            },
            highlight = xposedActive,
        )
        Spacer(Modifier.height(10.dp))
        StatusRow(
            label = "弹幕通知 com.xiaomi.barrage",
            value = buildString {
                append(targetVersion?.let { "已安装 v$it" } ?: "未检测到目标应用")
                if (xposedActive) append(if (barrageInScope) " · 作用域已勾选" else " · 作用域未勾选")
            },
            highlight = targetVersion != null && (!xposedActive || barrageInScope),
        )
        Spacer(Modifier.height(10.dp))
        StatusRow(
            label = "系统界面 com.android.systemui",
            value = if (!xposedActive) "作用域需勾选（用于弹幕与通知同显）"
            else if (systemUiInScope) "作用域已勾选"
            else "作用域未勾选，通知同显将不生效",
            highlight = xposedActive && systemUiInScope,
        )
    }
}

@Composable
private fun StatusRow(label: String, value: String, highlight: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (highlight) StatusGreen else StatusGray),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(text = label, color = MiuixTheme.colorScheme.onSurface)
            Text(
                text = value,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
            )
        }
    }
}

// ---------------------------------------------------------------- 纯开关

@Composable
private fun BasicSwitchCard(
    config: FeatureConfig.Config,
    onConfigChange: (FeatureConfig.Config) -> Unit
) {
    Card(
        modifier = Modifier.padding(horizontal = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        SwitchRow(
            title = "完整内容展示",
            description = "弹幕过长时展示完整文字，不截断成「内容...」",
            checked = config.fullContent,
        ) { onConfigChange(config.copy(fullContent = it)) }
        Spacer(Modifier.height(14.dp))
        SwitchRow(
            title = "弹幕与通知横幅同显",
            description = "弹幕和普通通知横幅同时展示，互不抑制",
            checked = config.dualDisplay,
        ) { onConfigChange(config.copy(dualDisplay = it)) }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text = title, color = MiuixTheme.colorScheme.onSurface, fontSize = 15.sp)
            Text(
                text = description,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// ---------------------------------------------------------------- 带应用管理的功能卡片

@Composable
private fun AppListCard(
    enabled: Boolean,
    count: Int,
    title: String,
    description: String,
    onEnabledChange: (Boolean) -> Unit,
    onManage: () -> Unit,
) {
    Card(
        modifier = Modifier.padding(horizontal = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(text = title, color = MiuixTheme.colorScheme.onSurface, fontSize = 15.sp)
                Text(
                    text = description,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = enabled, onCheckedChange = onEnabledChange)
        }

        Spacer(Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                .clickable { onManage() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = if (count > 0) "已选 $count 个应用" else "尚未选择应用",
                color = if (count > 0) MiuixTheme.colorScheme.onSurface
                else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )
            Text(text = "管理", color = XiaomiBlue, fontSize = 14.sp)
        }
    }
}

// ---------------------------------------------------------------- 步骤

@Composable
private fun StepsCard() {
    Card(
        modifier = Modifier.padding(horizontal = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        val steps = listOf(
            Step("在 LSPosed 中启用模块，作用域勾选「弹幕通知」与「系统界面」"),
            Step("需将应用添加到游戏空间，功能才会生效"),
            Step("打开「弹幕点击穿透」开关，点「管理」选择应用"),
            Step("修改后强制停止「弹幕通知」与「系统界面」，再重新打开验证"),
        )
        steps.forEachIndexed { i, step ->
            if (i > 0) Spacer(Modifier.height(8.dp))
            Row {
                Text(
                    text = "${i + 1}.",
                    color =  XiaomiBlue,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = step.text,
                    color =  MiuixTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                )
            }
        }
    }
}


private data class Step(val text: String)

// ---------------------------------------------------------------- 外观

@Composable
private fun AppearanceCard(
    hideIcon: Boolean,
    onHideIconChange: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.padding(horizontal = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        SwitchRow(
            title = "隐藏桌面图标",
            description = "彻底隐藏桌面图标与名称，之后从「LSPosed → 模块 → 澎湃弹幕通知助手 → 模块设置」进入本页关闭",
            checked = hideIcon,
            onCheckedChange = onHideIconChange,
        )
    }
}

// ---------------------------------------------------------------- 关于

@Composable
private fun AboutCard() {
    Card(
        modifier = Modifier.padding(horizontal = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        InfoRow("模块版本", "v${BuildInfo.VERSION} · ${BuildInfo.BUILD_DATE}")
        InfoRow("适配版本", "弹幕通知 3.0.0")
        InfoRow("适用环境", "澎湃OS · Root · LSPosed 1.8.0+")
        RepoLinkRow()
        InfoRow("声明", "仅供个人设备学习研究使用")
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, color = MiuixTheme.colorScheme.onSurface, fontSize = 17.sp)
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.padding(top = 8.dp)) {
        Text(text = label, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, fontSize = 14.sp)
        Spacer(Modifier.width(12.dp))
        Text(text = value, color = MiuixTheme.colorScheme.onSurface, fontSize = 14.sp)
    }
}

/** 项目仓库链接：蓝色可点击，点击后用系统浏览器打开 */
@Composable
private fun RepoLinkRow() {
    val context = LocalContext.current
    val url = "https://github.com/xppobnome/HyperBarrageNotificationAssistant"
    Row(
        modifier = Modifier
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "项目仓库", color = MiuixTheme.colorScheme.onSurfaceVariantSummary, fontSize = 14.sp)
        Spacer(Modifier.width(12.dp))
        Text(
            text = url,
            color = XiaomiBlue,
            fontSize = 14.sp,
            textDecoration = TextDecoration.Underline,
        )
    }
}

private val StatusGreen = Color(0xFF34C759)
private val StatusGray = Color(0xFFBDBDBD)
private val XiaomiBlue = Color(0xFF3482FF)

