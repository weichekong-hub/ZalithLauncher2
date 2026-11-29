/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.content.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import android.content.Context
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import com.movtery.cardgrid.model.CardLimits
import com.movtery.cardgrid.model.CardType
import com.movtery.zalithlauncher.BuildConfig
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.screens.content.home.server.ServerCardContent
import com.movtery.zalithlauncher.ui.screens.content.home.version.VersionCardContent

/** 系统卡片（不可变更），由启动器自行提供并绘制在网格之外 */
class SystemCard(val id: String, val content: @Composable () -> Unit)

/**
 * 用户卡片图标的圆角
 */
val CardIconShape = RoundedCornerShape(percent = 28)

/**
 * 主页卡片注册表
 */
object HomeCards {
    /** 版本卡片的类型 id */
    const val VERSION_CARD_TYPE_ID = "version_card"

    /** 服务器卡片的类型 id */
    const val SERVER_CARD_TYPE_ID = "server_card"

    private val versionCardType = CardType(
        typeId = VERSION_CARD_TYPE_ID,
        defaultSpan = IntOffset(10, 6),
        limits = CardLimits(
            minWidth = 10,
            minHeight = 4,
            maxHeight = 12
        ),
        content = { cardId ->
            VersionCardContent(cardId)
        }
    )

    /** 服务器卡片类型 */
    private val serverCardType = CardType(
        typeId = SERVER_CARD_TYPE_ID,
        defaultSpan = IntOffset(10, 6),
        limits = CardLimits(
            minWidth = 10,
            minHeight = 4,
            maxHeight = 12
        ),
        content = { cardId ->
            ServerCardContent(cardId)
        }
    )

    /** 版本卡片类型 */
    fun versionCardType(): CardType = versionCardType

    /** 服务器卡片类型 */
    fun serverCardType(): CardType = serverCardType

    /** 用户卡片类型注册表 */
    val userCardTypes: List<CardType> = listOf(versionCardType, serverCardType)

    /** 系统卡片（不可变更） */
    fun systemCards(): List<SystemCard> = buildList {
        if (BuildConfig.DEBUG) {
            add(debugWarningCard())
        }
        add(deviceStatsCard())
    }

    /**
     * 设备状态卡片：CPU 占用、内存、存储
     */
    private fun deviceStatsCard() = SystemCard(id = "system_device_stats") {
        val context = LocalContext.current
        var cpuUsage by remember { mutableStateOf(0) }
        var memUsed by remember { mutableStateOf(0L) }
        var memTotal by remember { mutableStateOf(0L) }
        var storageFree by remember { mutableStateOf(0L) }
        var cpuAvailable by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            var prevTotal = 0L
            var prevIdle = 0L
            while (true) {
                val (total, idle) = withContext(Dispatchers.IO) { readCpuTicks() }
                if (total > 0L) cpuAvailable = true
                if (prevTotal > 0 && total > prevTotal) {
                    val dt = total - prevTotal
                    val di = idle - prevIdle
                    cpuUsage = ((1f - di.toFloat() / dt) * 100f).toInt().coerceIn(0, 100)
                }
                prevTotal = total
                prevIdle = idle

                val mem = withContext(Dispatchers.IO) { readMemInfo(context) }
                memTotal = mem.first
                memUsed = mem.first - mem.second

                val storage = withContext(Dispatchers.IO) { readStorage(context) }
                storageFree = storage

                delay(2000)
            }
        }

        BackgroundCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "设备状态",
                    style = MaterialTheme.typography.titleMedium
                )
                StatRow(label = "CPU", value = if (cpuAvailable) "$cpuUsage%" else "N/A")
                StatRow(label = "核心", value = "${Runtime.getRuntime().availableProcessors()} 核")
                StatRow(label = "内存", value = formatGB(memUsed) + " / " + formatGB(memTotal))
                StatRow(label = "存储", value = formatGB(storageFree) + " 可用")
            }
        }
    }

    /**
     * debug版本关不掉的警告，防止有人把测试版当正式版用 XD
     */
    private fun debugWarningCard() = SystemCard(id = "system_debug_warning") {
        BackgroundCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.generic_warning),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.launcher_version_debug_warning, BuildKeys.LAUNCHER_NAME),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    modifier = Modifier
                        .alpha(0.8f)
                        .align(Alignment.End),
                    text = stringResource(R.string.launcher_version_debug_warning_cant_close),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}


@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/**
 * 读 /proc/stat 前两列，返回 (总 tick, 空闲 tick)。
 * 部分 Android 版本禁止普通应用读取该文件，失败时返回 (0, 0) 由界面显示 N/A。
 */
private fun readCpuTicks(): Pair<Long, Long> = runCatching {
    val line = File("/proc/stat").useLines { it.firstOrNull() } ?: return@runCatching 0L to 0L
    if (!line.startsWith("cpu ")) return@runCatching 0L to 0L
    val values = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
    if (values.size < 4) return@runCatching 0L to 0L
    val idle = values[3] + (values.getOrNull(4) ?: 0L)
    values.sum() to idle
}.getOrDefault(0L to 0L)

/** 通过 ActivityManager 取 (总内存, 可用内存)，避免读受限的 /proc/meminfo */
private fun readMemInfo(context: Context): Pair<Long, Long> = runCatching {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
    val info = android.app.ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    info.totalMem to info.availMem
}.getOrDefault(0L to 0L)

/** 存储可用空间（字节） */
private fun readStorage(context: Context): Long = runCatching {
    StatFs(context.filesDir.path).availableBytes
}.getOrDefault(0L)

private fun formatGB(bytes: Long): String =
    "%.1f GB".format(bytes / 1024.0 / 1024.0 / 1024.0)
