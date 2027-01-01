package com.ljyh.mei.ui.screen.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ljyh.mei.ui.component.glass.LocalMeiPageScroll
import com.ljyh.mei.ui.component.glass.MeiLargeTitle
import com.ljyh.mei.ui.component.glass.MeiPinnedPage
import com.ljyh.mei.ui.component.layout.meiPageGutter
import com.ljyh.mei.ui.local.LocalNavController
import java.util.Locale

/**
 * 设置 → 检查更新。版式对齐 GhReleaseBoost 的更新页：
 * 渐变横幅 → 版本信息卡 → 下载进度 → 更新日志 → 失败提示 → 底部三颗动作。
 * 自更新逻辑仍走 Mei 自己的 UpdateRepository（多镜像测速 + 断点续传）。
 */
@Composable
fun UpdateScreen(viewModel: UpdateViewModel = hiltViewModel()) {
    val nav = LocalNavController.current
    val state by viewModel.state.collectAsStateWithLifecycle()

    // 进入页面自动检查一次（状态未检查时）；已有结果不打断。
    LaunchedEffect(Unit) { viewModel.checkIfIdle() }

    MeiPinnedPage(
        title = "检查更新",
        onNavigateBack = nav::navigateUp,
    ) { paddingValues ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(LocalMeiPageScroll.current!!)
                .padding(paddingValues)
                .padding(horizontal = meiPageGutter()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MeiLargeTitle("检查更新", startPadding = 0.dp)

            UpdateBanner()

            val hasRelease = state.release != null
            val status = when {
                state.checking -> Triple("检查中…", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceContainerHigh)
                state.downloading -> Triple("下载中", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                state.downloadedFile != null -> Triple("已下载，待安装", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                state.upToDate -> Triple("已是最新", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceContainerHigh)
                hasRelease -> Triple("发现新版本", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                state.error != null -> Triple("检查失败", MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.errorContainer)
                else -> Triple("未检查", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceContainerHigh)
            }

            UpdateCard {
                UpdateInfoRow("当前版本") {
                    Text(
                        "v${state.currentVersion}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                if (hasRelease) {
                    UpdateInfoRow("最新版本") {
                        Text(
                            "v${state.release?.versionName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
                UpdateInfoRow("状态") {
                    Text(
                        status.first,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = status.second,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(status.third)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            if (state.downloading) {
                val detail = state.download
                UpdateCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            buildString {
                                append("正在下载 ${state.progress}%")
                                if (detail != null && detail.bytesPerSecond > 0) {
                                    append(" · ")
                                    append(formatSpeed(detail.bytesPerSecond))
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LinearProgressIndicator(
                            progress = { state.progress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (detail != null && detail.totalBytes > 0) {
                            Text(
                                buildString {
                                    append(formatBytes(detail.downloadedBytes))
                                    append(" / ")
                                    append(formatBytes(detail.totalBytes))
                                    if (detail.resumed) append(" · 接着上次继续")
                                    if (detail.source.isNotBlank()) append(" · 来源 ${detail.source}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            val release = state.release
            if (release != null && !release.notes.isNullOrBlank()) {
                val notes = remember(release.notes) { plainNotes(release.notes) }
                UpdateCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("更新日志", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "v${release.versionName}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            notes.take(2400),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 失败提示卡。
            if (state.error != null && !state.downloading) {
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        state.error.orEmpty(),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 断点续传提示。
            if (!state.downloading && state.error == null) {
                val detail = state.download
                if (detail != null && detail.downloadedBytes > 0 && detail.totalBytes > 0) {
                    Text(
                        "已保留 ${formatBytes(detail.downloadedBytes)}（${detail.percent}%），重试会从这里继续",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                "更新来自本应用的 GitHub Releases（多镜像自动测速）；首次更新需允许「安装未知应用」，最后一步的安装确认由系统弹窗完成。",
                fontSize = 11.5.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )

            // 底部三颗圆形动作：检查更新 / 下载或安装 / Releases 页。
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UpdateAction(Icons.Rounded.Refresh, "检查更新", enabled = !state.checking && !state.downloading) {
                    viewModel.check(force = true)
                }
                when {
                    state.downloadedFile != null -> UpdateAction(Icons.Rounded.InstallMobile, "安装更新") {
                        if (!viewModel.canInstallPackages()) {
                            viewModel.openInstallPermissionSetting()
                        } else {
                            viewModel.install()
                        }
                    }

                    hasRelease -> UpdateAction(
                        Icons.Rounded.CloudDownload,
                        "下载 v${release?.versionName}",
                        enabled = !state.downloading,
                    ) {
                        if (viewModel.canInstallPackages()) viewModel.download()
                        else viewModel.openInstallPermissionSetting()
                    }

                    else -> UpdateAction(Icons.Rounded.Check, "已是最新", enabled = false) {}
                }
                UpdateAction(Icons.Rounded.OpenInNew, "Releases") {
                    viewModel.openReleasePage()
                }
            }
        }
    }
}

/** 顶部渐变横幅：应用名与标语放左下角，右侧半透明更新图标做装饰。 */
@Composable
private fun UpdateBanner() {
    val gradient = Brush.linearGradient(
        listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.tertiary,
        ),
    )
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(2.1f)
            .clip(RoundedCornerShape(24.dp))
            .background(gradient),
    ) {
        Icon(
            Icons.Rounded.SystemUpdate,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.20f),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).size(92.dp),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 18.dp)) {
            Text(
                "NetMusic",
                fontSize = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                color = Color.White,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "凝光播放，多镜像加速更新",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.86f),
            )
        }
    }
}

@Composable
private fun UpdateCard(content: @Composable () -> Unit) {
    // 必须是 Column：之前用 Box 时「当前版本 / 最新版本 / 状态」三行全叠在同一位置。
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) { content() }
}

@Composable
private fun UpdateInfoRow(label: String, value: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        value()
    }
}

@Composable
private fun UpdateAction(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilledIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(52.dp)) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(24.dp))
        }
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 ->
        String.format(Locale.US, "%.2f GB", bytes / 1024.0 / 1024.0 / 1024.0)

    bytes >= 1024L * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format(Locale.US, "%d KB", bytes / 1024)
    else -> "$bytes B"
}

private fun formatSpeed(bytesPerSecond: Long): String =
    if (bytesPerSecond >= 1024L * 1024) {
        String.format(Locale.US, "%.1f MB/s", bytesPerSecond / 1024.0 / 1024.0)
    } else {
        String.format(Locale.US, "%d KB/s", bytesPerSecond / 1024)
    }

/**
 * 把 Release 原文里的 Markdown 标记清成可读纯文本（只用于展示，不改数据）。
 * 做法与 GhReleaseBoost 一致：去掉标题井号、列表符号、加粗/斜体、行内代码、链接、HTML 标签与代码围栏，
 * 列表项换成「· 」，避免卡片里满屏 ## / ###。
 */
private fun plainNotes(raw: String): String {
    if (raw.isBlank()) return ""
    val lines = ArrayList<String>()
    var inCode = false
    for (line in raw.lines()) {
        val t = line.trim()
        if (t.startsWith("```")) { inCode = !inCode; continue }
        if (inCode) { if (t.isNotEmpty()) lines.add(t); continue }
        if (t.isEmpty()) { if (lines.isNotEmpty() && lines.last().isNotEmpty()) lines.add(""); continue }
        if (t.matches(Regex("^[-*_]{3,}$"))) continue
        var s = t
        s = s.replace(Regex("^#{1,6}\\s*"), "")
        s = s.replace(Regex("^>\\s*"), "")
        s = s.replace(Regex("^[-*+]\\s+"), "· ")
        s = s.replace(Regex("^\\d+[.)]\\s+"), "")
        s = s.replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")
        s = s.replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")
        s = s.replace(Regex("`([^`]*)`"), "$1")
        s = s.replace(Regex("(\\*\\*|__|~~|\\*|_)"), "")
        s = s.replace(Regex("<[^>]+>"), "")
        s = s.trim()
        if (s.isNotEmpty()) lines.add(s)
    }
    val out = StringBuilder()
    for (l in lines) {
        if (l.isEmpty()) {
            if (out.isNotEmpty() && !out.endsWith("\n\n")) out.append('\n')
        } else {
            if (out.isNotEmpty() && !out.endsWith("\n")) out.append('\n')
            out.append(l)
        }
    }
    return out.toString().trim()
}
