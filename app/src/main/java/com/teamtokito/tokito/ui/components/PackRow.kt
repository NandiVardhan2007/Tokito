package com.teamtokito.tokito.ui.components

import android.text.format.Formatter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamtokito.tokito.R
import com.teamtokito.tokito.models.DownloadState
import com.teamtokito.tokito.models.Downloads
import com.teamtokito.tokito.models.Pack
import com.teamtokito.tokito.ui.theme.Tokito
import com.teamtokito.tokito.ui.theme.metricNumber

@Composable
fun packSize(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

val Pack.icon: ImageVector
    get() = when (this) {
        Pack.Ai -> AppleSymbols.Sparkles
        Pack.AiPlus -> AppleSymbols.Bolt
        Pack.Voices, Pack.Telugu -> AppleSymbols.Waveform
    }

/**
 * One download: what it is and its size, a ring while it runs, a tick when it is ready. [chosen] adds a switch instead,
 * for picking several first. A tap starts it, stops it, or calls [onInstalledClick].
 */
@Composable
fun PackRow(pack: Pack, chosen: Boolean? = null, onChoose: (Boolean) -> Unit = {}, onInstalledClick: (() -> Unit)? = null) {
    val context = LocalContext.current
    val colors = Tokito.colors
    val states by Downloads.state.collectAsStateWithLifecycle()
    val state = states[pack]
    val ready = state == null && Downloads.isInstalled(context, pack)
    InsetRow(
        title = stringResource(pack.title),
        subtitle = when {
            state is DownloadState.Failed -> stringResource(state.reason)
            ready -> stringResource(R.string.pk_ready)
            else -> stringResource(pack.about) + " · " + packSize(pack.bytes)
        },
        subtitleLines = 3,
        icon = pack.icon,
        iconTint = when {
            state is DownloadState.Failed -> colors.danger
            ready -> colors.success
            pack == Pack.Ai || pack == Pack.AiPlus -> colors.accent
            else -> colors.info
        },
        onClick = when {
            ready -> onInstalledClick
            state is DownloadState.Running -> ({ Downloads.cancel(context, pack) })
            chosen != null && state == null -> ({ onChoose(!chosen) })
            else -> ({ Downloads.start(context, pack) })
        },
        trailing = {
            when {
                state is DownloadState.Running -> DownloadRing(state.done.toFloat() / state.total)
                ready -> LiveIcon(AppleSymbols.CheckCircle, contentDescription = null, tint = colors.success, modifier = Modifier.size(26.dp))
                chosen != null && state == null -> SquishSwitch(checked = chosen, onCheckedChange = onChoose)
                else -> Icon(AppleSymbols.CloudDownload, contentDescription = null, tint = colors.textHigh, modifier = Modifier.size(24.dp))
            }
        }
    )
}

@Composable
fun DownloadRing(share: Float, modifier: Modifier = Modifier) {
    val colors = Tokito.colors
    Box(modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val arc = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width)
            val corner = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(colors.fill, 0f, 360f, useCenter = false, topLeft = corner, size = arc, style = stroke)
            drawArc(colors.accent, -90f, 360f * share, useCenter = false, topLeft = corner, size = arc, style = stroke)
        }
        Text("${(share * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.metricNumber(), color = colors.textHigh, maxLines = 1)
    }
}
