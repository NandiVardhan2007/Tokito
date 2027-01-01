package com.teamtokito.tokito.ui.screens

import androidx.compose.ui.res.stringResource
import com.teamtokito.tokito.R
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.teamtokito.tokito.db.entities.Memory
import com.teamtokito.tokito.db.entities.NotificationEntity
import com.teamtokito.tokito.ui.components.AppleSymbols
import com.teamtokito.tokito.ui.components.BarIconButton
import com.teamtokito.tokito.ui.components.EmptyState
import com.teamtokito.tokito.ui.components.HeaderStyle
import com.teamtokito.tokito.ui.components.JellyRadio
import com.teamtokito.tokito.ui.components.JellyRadioItem
import com.teamtokito.tokito.ui.components.LargeTitleScaffold
import com.teamtokito.tokito.ui.components.LargeTitleSubtitle
import com.teamtokito.tokito.ui.components.SearchField
import com.teamtokito.tokito.ui.components.Space
import com.teamtokito.tokito.ui.components.insetSection
import com.teamtokito.tokito.ui.components.skeletonSection
import com.teamtokito.tokito.ui.components.PastelCard
import com.teamtokito.tokito.ui.components.BentoRow
import com.teamtokito.tokito.ui.components.appear
import androidx.compose.ui.unit.dp
import com.teamtokito.tokito.ui.theme.Pastel
import com.teamtokito.tokito.ui.theme.Tokito
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

private const val PreviewCount = 4

private fun NotificationEntity.matches(q: String) =
    rawTitle.contains(q, ignoreCase = true) || rawText.contains(q, ignoreCase = true) || packageName.contains(q, ignoreCase = true)

private fun Memory.matches(q: String) =
    key.contains(q, ignoreCase = true) || value.contains(q, ignoreCase = true) || category.contains(q, ignoreCase = true)

/** Library: your saved things (IDs, mail, facts) and a search over the facts. */
@Composable
fun LibraryScreen(
    memories: List<Memory>,
    categories: List<String>,
    actions: LibraryActions,
    onOpenKnows: () -> Unit,
    onOpenVault: () -> Unit = {},
    onOpenEmail: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    loading: Boolean = false
) {
    val colors = Tokito.colors
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Memory?>(null) }
    var adding by remember { mutableStateOf(false) }
    val q = query.trim()
    val known = remember(q, memories) { if (q.isEmpty()) memories else memories.filter { it.matches(q) } }

    val sUses = stringResource(R.string.lb_uses)
    val sKnows = stringResource(R.string.lb_knows)
    val sSeeAll = stringResource(R.string.lb_see_all)
    LargeTitleScaffold(
        title = stringResource(R.string.tab_library),
        subtitle = {
            LargeTitleSubtitle(stringResource(R.string.lb_subtitle))
        },
        actions = {
            BarIconButton(
                icon = AppleSymbols.Plus,
                contentDescription = stringResource(R.string.lb_add_cd),
                tint = colors.textHigh,
                onClick = { adding = true }
            )
        }
    ) {
        item(key = "search") {
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.lb_search),
                modifier = Modifier.padding(horizontal = Space.gutter).padding(top = Space.s)
            )
        }

        if (q.isEmpty()) {
            item(key = "quick-tiles") {
                Column(Modifier.padding(top = Space.l)) {
                    BentoRow(
                        1.25f to { m -> PastelCard(stringResource(R.string.lb_vault), Pastel.Lavender, AppleSymbols.PersonCard, m.appear(0), chip = stringResource(R.string.lb_vault_d), minHeight = 210.dp, onClick = onOpenVault) },
                        1f to { m -> PastelCard(stringResource(R.string.lb_knows), Pastel.Pink, AppleSymbols.Bookmark, m.appear(1), big = memories.size.toString(), onClick = onOpenKnows) }
                    )
                    BentoRow(
                        1f to { m -> PastelCard(stringResource(R.string.cal_title), Pastel.Mint, AppleSymbols.Calendar, m.appear(2), onClick = onOpenReminders) },
                        1.25f to { m -> PastelCard(stringResource(R.string.lb_emails), Pastel.Yellow, AppleSymbols.Envelope, m.appear(3), chip = stringResource(R.string.lb_emails_d), onClick = onOpenEmail) }
                    )
                }
            }
        }

        if (loading) {
            skeletonSection("knows-loading", rows = 2, withIcon = false)
            return@LargeTitleScaffold
        }
        if (q.isNotEmpty() && known.isEmpty()) {
            item(key = "no-results") {
                EmptyState(icon = AppleSymbols.Search, title = stringResource(R.string.lb_no_results), message = stringResource(R.string.lb_no_match, q))
            }
        }

        if (known.isNotEmpty() || q.isEmpty()) {
            val shown = if (q.isEmpty()) known.take(PreviewCount) else known
            insetSection(
                key = "knows",
                header = sKnows,
                headerStyle = HeaderStyle.Prominent,
                headerAction = if (q.isEmpty() && memories.size > PreviewCount) sSeeAll to onOpenKnows else null,
                footer = if (memories.isEmpty()) null else sUses
            ) {
                if (shown.isEmpty()) {
                    row("none") {
                        EmptyState(
                            icon = AppleSymbols.Bookmark,
                            title = stringResource(R.string.c_nothing_yet),
                            message = stringResource(R.string.lb_empty_msg),
                            compact = true
                        )
                    }
                } else {
                    rows(shown, key = { it.id }) { MemoryRow(it, actions, onEdit = { m -> editing = m }) }
                }
            }
        }
    }

    if (adding || editing != null) {
        MemoryEditor(
            initial = editing,
            knownCategories = categories,
            onDismiss = { adding = false; editing = null },
            onSave = { key, value, category ->
                actions.onSaveMemory(editing, key, value, category)
                adding = false
                editing = null
            }
        )
    }
}

@Composable
fun KnowsScreen(memories: List<Memory>, categories: List<String>, actions: LibraryActions, loading: Boolean = false, onBack: (() -> Unit)? = null) {
    var kind by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Memory?>(null) }
    var adding by remember { mutableStateOf(false) }
    val shown = if (kind == null) memories else memories.filter { it.category == kind }
    val byKind = remember(shown) { shown.groupBy { it.category }.toSortedMap() }

    val sAll = stringResource(R.string.c_all)
    LargeTitleScaffold(
        title = stringResource(R.string.lb_knows),
        subtitle = { LargeTitleSubtitle(if (memories.isEmpty()) stringResource(R.string.c_nothing_yet) else stringResource(R.string.lb_things, memories.size)) },
        onBack = onBack,
        actions = {
            BarIconButton(icon = AppleSymbols.Plus, contentDescription = stringResource(R.string.lb_add_cd), onClick = { adding = true })
        }
    ) {
        if (categories.size > 1) {
            item(key = "kinds") {
                val items = remember(categories) {
                    listOf(JellyRadioItem("__all__", sAll)) + categories.map { JellyRadioItem(it, it.titleCase()) }
                }
                JellyRadio(
                    items = items,
                    selectedValue = kind ?: "__all__",
                    onSelect = { value, _ -> kind = if (value == "__all__") null else value },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.gutter)
                )
            }
        }
        if (loading) {
            skeletonSection("knows-all-loading", rows = 4, withIcon = false)
            return@LargeTitleScaffold
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = AppleSymbols.Bookmark,
                    title = stringResource(R.string.c_nothing_yet),
                    message = stringResource(R.string.lb_empty_msg)
                )
            }
        }
        byKind.forEach { (category, items) ->
            insetSection(key = "kind-$category", header = category.titleCase()) {
                rows(items, key = { it.id }) { MemoryRow(it, actions, onEdit = { m -> editing = m }, showCategory = false) }
            }
        }
    }

    if (adding || editing != null) {
        MemoryEditor(
            initial = editing,
            knownCategories = categories,
            onDismiss = { adding = false; editing = null },
            onSave = { key, value, category ->
                actions.onSaveMemory(editing, key, value, category)
                adding = false
                editing = null
            }
        )
    }
}
