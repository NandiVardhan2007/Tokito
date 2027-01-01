package com.teamtokito.tokito.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamtokito.tokito.R
import com.teamtokito.tokito.ui.theme.Tokito
import com.teamtokito.tokito.update.UpdateState
import com.teamtokito.tokito.update.Updates

/** A new version: what it brings, and one button that leads through download and install. Nothing when there is none. */
@Composable
fun UpdateCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = Tokito.colors
    val state by Updates.state.collectAsStateWithLifecycle()
    val release = state.offer ?: return
    val problem = (state as? UpdateState.Available)?.problem ?: (state as? UpdateState.Ready)?.problem
    InsetGroup(modifier) {
        row("update") {
            InsetRow(
                title = stringResource(R.string.up_available, release.version),
                subtitle = when {
                    problem != null -> stringResource(problem)
                    state is UpdateState.Loading -> stringResource(R.string.up_loading)
                    state is UpdateState.Ready -> stringResource(R.string.up_ready)
                    else -> stringResource(R.string.up_stays, packSize(release.apk.bytes))
                },
                subtitleLines = 4,
                icon = AppleSymbols.CloudDownload,
                iconTint = colors.accent,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                trailing = { (state as? UpdateState.Loading)?.let { DownloadRing(it.share) } }
            )
        }
        row("update-more") {
            Column(Modifier.padding(horizontal = Space.l, vertical = Space.m)) {
                release.changes.forEach {
                    Text("•  $it", style = MaterialTheme.typography.bodyMedium, color = colors.textMid, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 6.dp))
                }
                if (state is UpdateState.Loading) SecondaryButton(text = stringResource(R.string.c_cancel), onClick = Updates::cancel)
                else if (state is UpdateState.Ready) PrimaryButton(text = stringResource(R.string.up_install), onClick = { Updates.install(context) })
                else PrimaryButton(text = stringResource(R.string.up_get), onClick = { Updates.download(context) })
            }
        }
    }
}
