package com.example.androidapp.pages.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.data.AdminAccount
import com.example.androidapp.data.AdminAccountOptions
import com.example.androidapp.data.AdminAccountsLogic
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.components.AmicaAlertDialog
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaSectionTitle
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaCream
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

private const val SAVING_NOTICE = "Saving… please wait."

@Composable
fun AdminAccountsPage(
    viewModel: AdminAccountsViewModel,
    onBack: () -> Unit
) {
    AdminAccountsContent(
        state = viewModel.state,
        onBack = onBack,
        onRefresh = viewModel::refresh,
        onLoadMore = viewModel::loadMore,
        onRoleFilter = viewModel::setRoleFilter,
        onStatusFilter = viewModel::setStatusFilter,
        onQueryChange = viewModel::setQuery,
        onSelect = viewModel::select,
        onDismissDetails = viewModel::dismissDetails,
        onStartChange = viewModel::startStatusChange,
        onCancelChange = viewModel::cancelStatusChange,
        onConfirmChange = viewModel::confirmStatusChange,
        onStartRoleChange = viewModel::startRoleChange,
        onCancelRoleChange = viewModel::cancelRoleChange,
        onConfirmRoleChange = viewModel::confirmRoleChange,
        onDismissMessage = viewModel::clearMessage
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AdminAccountsContent(
    state: AdminAccountsUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onRoleFilter: (String?) -> Unit,
    onStatusFilter: (String?) -> Unit,
    onQueryChange: (String) -> Unit,
    onSelect: (String) -> Unit,
    onDismissDetails: () -> Unit,
    onStartChange: (String) -> Unit,
    onCancelChange: () -> Unit,
    onConfirmChange: (String) -> Unit,
    onStartRoleChange: () -> Unit,
    onCancelRoleChange: () -> Unit,
    onConfirmRoleChange: (role: String, reason: String) -> Unit,
    onDismissMessage: () -> Unit,
    // Preview-only.
    initialSavingNotice: Boolean = false
) {
    // Back or refresh during a save: say so, but still don't leave or reload.
    var savingNotice by remember { mutableStateOf(initialSavingNotice) }
    LaunchedEffect(state.isSaving) {
        if (!state.isSaving) savingNotice = false
    }

    val refreshOrWait: () -> Unit = {
        if (state.isSaving) savingNotice = true else onRefresh()
    }

    // Close the dialog, then the sheet, before leaving the screen.
    BackHandler {
        when {
            state.isSaving -> savingNotice = true
            state.pending != null -> onCancelChange()
            state.pendingRole != null -> onCancelRoleChange()
            state.selectedUid != null -> onDismissDetails()
            else -> onBack()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AmicaScreen(scrollable = false, bottomClearance = 0.dp) {
            PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = refreshOrWait,
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {

                    // HEADER
                    item(key = "header") {
                        Column {
                            AmicaTopBar(
                                title = "Accounts",
                                subtitle = "Review and manage accounts.",
                                onBack = { if (state.isSaving) savingNotice = true else onBack() },
                                backDescription = "Admin dashboard",
                                actions = {
                                    IconButton(onClick = refreshOrWait, enabled = !state.isLoading) {
                                        Icon(
                                            Icons.Outlined.Refresh,
                                            contentDescription = "Refresh accounts",
                                            tint = AmicaTeal
                                        )
                                    }
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                            RoleChip(text = "Administrator")
                            Spacer(Modifier.height(20.dp))
                        }
                    }

                    // SEARCH AND FILTERS
                    item(key = "filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            AmicaTextField(
                                value = state.query,
                                onValueChange = onQueryChange,
                                label = "Search loaded accounts",
                                placeholder = "Name or email",
                                singleLine = true,
                                leading = {
                                    Icon(Icons.Outlined.Search, contentDescription = null, tint = AmicaTeal)
                                },
                                trailing = {
                                    if (state.query.isNotEmpty()) {
                                        IconButton(onClick = { onQueryChange("") }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = AmicaTeal)
                                        }
                                    }
                                }
                            )

                            FilterGroup(
                                label = "Role",
                                options = AdminAccountOptions.roles,
                                selected = state.roleFilter,
                                enabled = !state.isSaving,
                                onSelect = onRoleFilter
                            )

                            FilterGroup(
                                label = "Status",
                                options = AdminAccountOptions.statuses,
                                selected = state.statusFilter,
                                enabled = !state.isSaving,
                                onSelect = onStatusFilter
                            )

                            Spacer(Modifier.height(8.dp))
                        }
                    }

                    // ACCOUNTS
                    item(key = "list-title") {
                        Column {
                            AmicaSectionTitle("Accounts", Modifier.padding(bottom = 8.dp))
                            if (state.hasLoaded && state.error == null && !state.isLoading) {
                                Text(
                                    text = loadedSummary(state),
                                    style = AmicaText.Caption,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                            }
                        }
                    }

                    val visible = state.visibleAccounts

                    when {
                        state.isLoading && state.accounts.isEmpty() -> {
                            item(key = "loading") { AccountListSkeleton() }
                        }

                        state.error != null -> {
                            item(key = "error") {
                                ErrorCard(
                                    message = state.error,
                                    retryEnabled = !state.isLoading,
                                    onRetry = refreshOrWait
                                )
                            }
                        }

                        state.hasLoaded && visible.isEmpty() -> {
                            item(key = "empty") {
                                EmptyCard(
                                    text = if (state.query.isNotBlank()) {
                                        "No loaded accounts match \"${state.query.trim()}\"."
                                    } else {
                                        "No accounts match these filters."
                                    }
                                )
                            }
                        }

                        else -> {
                            items(visible, key = { it.uid }) { account ->
                                AccountRow(
                                    account = account,
                                    isSelf = account.uid == state.currentUid,
                                    onClick = { onSelect(account.uid) }
                                )
                                Spacer(Modifier.height(12.dp))
                            }
                        }
                    }

                    // PAGINATION
                    if (state.error == null && state.nextCursor != null) {
                        item(key = "load-more") {
                            LoadMoreFooter(state = state, onLoadMore = onLoadMore)
                        }
                    }

                    item(key = "bottom") {
                        // Room for the pinned banner as well as Quick Exit.
                        val banner = state.message != null || savingNotice
                        Spacer(Modifier.height(QuickExitClearance + if (banner) 88.dp else 0.dp))
                    }
                }
            }
        }

        // Pinned above the Quick Exit clearance, so it's seen after acting far down the list.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = AmicaDimens.ScreenGutter)
                .padding(bottom = QuickExitClearance),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (savingNotice) {
                AdminBanner(SAVING_NOTICE, isError = false, solid = true)
            }
            state.message?.let { message ->
                AdminBanner(message, isError = false, onDismiss = onDismissMessage, solid = true)
            }
        }
    }

    state.selectedAccount?.let { account ->
        AdminPrivacySheet(onDismissRequest = { if (!state.isSaving) onDismissDetails() }) {
            AccountDetailsContent(
                account = account,
                isSaving = state.isSaving,
                onStartChange = onStartChange,
                onStartRoleChange = onStartRoleChange
            )
        }
    }

    state.pending?.let { pending ->
        StatusChangeDialog(
            pending = pending,
            isSaving = state.isSaving,
            error = state.actionError,
            onCancel = onCancelChange,
            onConfirm = onConfirmChange
        )
    }

    state.pendingRole?.let { pending ->
        RoleChangeDialog(
            pending = pending,
            isSaving = state.isSaving,
            error = state.actionError,
            onCancel = onCancelRoleChange,
            onConfirm = onConfirmRoleChange
        )
    }
}

private fun loadedSummary(state: AdminAccountsUiState): String {
    val loaded = state.accounts.size
    val shown = state.visibleAccounts.size
    val more = if (state.nextCursor != null) " More available." else ""

    return if (state.query.isBlank()) {
        "$loaded loaded.$more"
    } else {
        "Showing $shown of $loaded loaded.$more"
    }
}

// ---------------------------------------------------------
// FILTERS
// ---------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(
    label: String,
    options: Map<String, String>,
    selected: String?,
    enabled: Boolean,
    onSelect: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = AmicaText.Label)
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminSelectableChip("All", selected == null, enabled) { onSelect(null) }
            options.forEach { (value, text) ->
                AdminSelectableChip(text, selected == value, enabled) { onSelect(value) }
            }
        }
    }
}

// ---------------------------------------------------------
// ROWS
// ---------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountRow(
    account: AdminAccount,
    isSelf: Boolean,
    onClick: () -> Unit
) {
    val status = amicaStatusStyle(account.accountStatus)
    val role = AdminAccountOptions.roleLabel(account.role)
    val name = account.displayName.ifBlank { "No name" }

    val description = buildString {
        append("$name, ${account.email}, $role, ${status.label}")
        if (isSelf) append(". This is you. Your own account can't be changed here.")
    }

    val body: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AdminAvatar(name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = AmicaText.CardTitle, modifier = Modifier.weight(1f, fill = false))
                    if (isSelf) {
                        Spacer(Modifier.width(8.dp))
                        AdminChip("You", fill = AmicaTeal, ink = Color.White)
                    }
                }
                Text(account.email.ifBlank { "No email" }, style = AmicaText.CardBody)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    RoleTag(account.role)
                    StatusBadge(status)
                }
            }
            if (!isSelf) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AmicaTeal)
            }
        }
    }

    if (isSelf) {
        // No actions on your own account, so the row isn't clickable.
        AdminCard(modifier = Modifier.clearAndSetSemantics { contentDescription = description }) {
            body()
        }
    } else {
        AdminCard(
            onClick = onClick,
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = "$description. Opens details and actions."
                // clearAndSetSemantics drops the click action; add it back.
                semanticsOnClick(label = "Open details") {
                    onClick()
                    true
                }
            }
        ) {
            body()
        }
    }
}

@Composable
private fun AccountListSkeleton() {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.clearAndSetSemantics { contentDescription = "Loading accounts" }
    ) {
        repeat(3) {
            AdminCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SkeletonBlock(Modifier.size(44.dp), RoundedCornerShape(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeletonBlock(Modifier.width(140.dp).height(18.dp))
                        SkeletonBlock(Modifier.width(200.dp).height(12.dp))
                        SkeletonBlock(Modifier.width(120.dp).height(22.dp), RoundedCornerShape(11.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCard(text: String) {
    AdminCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AmicaIconBlock(Icons.Outlined.PersonSearch)
            Text(text, style = AmicaText.Body, modifier = Modifier.padding(horizontal = 8.dp))
        }
    }
}

@Composable
private fun LoadMoreFooter(
    state: AdminAccountsUiState,
    onLoadMore: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.query.isNotBlank()) {
            Text(
                text = "Search only covers loaded accounts. Load more to search further.",
                style = AmicaText.Caption
            )
        }

        state.loadMoreError?.let { error ->
            Text(error, style = AmicaText.CardBody, color = AmicaBurntOrange)
        }

        if (state.isLoadingMore) {
            CircularProgressIndicator(
                color = AmicaTeal,
                modifier = Modifier
                    .size(32.dp)
                    .semantics { contentDescription = "Loading more accounts" }
            )
        } else {
            AmicaSecondaryButton(
                text = if (state.loadMoreError != null) "Retry loading more" else "Load more",
                onClick = onLoadMore,
                enabled = !state.isLoading && !state.isSaving,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ---------------------------------------------------------
// DETAILS SHEET (AdminPrivacySheet applies the privacy hooks)
// ---------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountDetailsContent(
    account: AdminAccount,
    isSaving: Boolean,
    onStartChange: (String) -> Unit,
    onStartRoleChange: () -> Unit
) {
    val name = account.displayName.ifBlank { "No name" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenHorizontalPadding)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AdminAvatar(name, size = 52.dp, fontSize = 18.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = AmicaText.DialogTitle, modifier = Modifier.semantics { heading() })
                Text(account.email.ifBlank { "No email" }, style = AmicaText.Subtitle)
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RoleTag(account.role)
            StatusBadge(amicaStatusStyle(account.accountStatus))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DateCell("Created", account.createdAtMillis, Modifier.weight(1f))
            DateCell("Status last changed", account.statusUpdatedAtMillis, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DateCell("Role last changed", account.roleUpdatedAtMillis, Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
        }

        // ---------------- account status ----------------
        AdminCard(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetSectionTitle("Account status")
            AdminAccountsLogic.availableTargets(account.accountStatus).forEach { target ->
                StatusActionButton(target = target, enabled = !isSaving, onClick = { onStartChange(target) })
            }
        }

        // ---------------- role ----------------
        val isAdmin = account.role == "admin"
        val isActive = account.accountStatus == "active"

        AdminCard(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetSectionTitle("Role")
            Text(
                text = when {
                    isAdmin ->
                        "Admins can manage accounts and roles, regional resources " +
                            "and emergency guidance."
                    isActive ->
                        "Making this account an admin gives it full admin access. " +
                            "Any support connections must be unlinked before its " +
                            "role can change."
                    else ->
                        "Only active accounts can be made admins. Reactivate this " +
                            "account first."
                },
                style = AmicaText.CardBody
            )
            AdminOutlinedButton(
                text = if (isAdmin) "Remove admin rights" else "Make admin",
                onClick = onStartRoleChange,
                enabled = !isSaving && (isAdmin || isActive),
                color = if (isAdmin) AmicaBurntOrange else AmicaTeal,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text(
            text = "Each change asks for a reason and is recorded in the admin audit log.",
            style = AmicaText.Caption
        )

        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

@Composable
private fun DateCell(label: String, millis: Long?, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = AmicaText.Caption)
        Text(adminDateTime(millis), style = AmicaText.Body)
    }
}

@Composable
private fun SheetSectionTitle(text: String) {
    Text(text, style = AmicaText.CardTitle, modifier = Modifier.semantics { heading() })
}

private fun actionLabel(target: String): String = when (target) {
    "active" -> "Reactivate"
    "suspended" -> "Suspend"
    else -> "Disable"
}

@Composable
private fun StatusActionButton(target: String, enabled: Boolean, onClick: () -> Unit) {
    val modifier = Modifier.fillMaxWidth()
    when (target) {
        "active" -> AmicaPrimaryButton(
            text = actionLabel(target), onClick = onClick, enabled = enabled, modifier = modifier
        )
        "suspended" -> AdminOutlinedButton(
            text = actionLabel(target), onClick = onClick, enabled = enabled,
            color = AmicaBurntOrange, modifier = modifier
        )
        else -> AdminDestructiveButton(
            text = actionLabel(target), onClick = onClick, enabled = enabled, modifier = modifier
        )
    }
}

// ---------------------------------------------------------
// CONFIRMATION DIALOGS (privacy hooks on the dialog and the reason field)
// ---------------------------------------------------------

private fun effectText(target: String, name: String): String {
    val sessions = "If they're signed in right now, they'll be signed out within " +
        "about an hour, when their current session expires. Their data isn't deleted."

    return when (target) {
        "active" ->
            "$name will be able to sign in again with their existing email and " +
                "password, and their account status will be Active."

        "suspended" ->
            "$name won't be able to sign in or use the app while suspended. " +
                "Use this for a temporary hold. You can reactivate the account later.\n\n$sessions"

        else ->
            "$name won't be able to sign in or use the app. Use this for an account " +
                "that should stay closed. It can still be reactivated later.\n\n$sessions"
    }
}

@Composable
private fun ReasonField(reason: String, touched: Boolean, valid: Boolean, enabled: Boolean, onChange: (String) -> Unit) {
    AmicaTextField(
        value = reason,
        onValueChange = onChange,
        label = "Reason (required)",
        enabled = enabled,
        isError = touched && !valid,
        minLines = 3,
        maxLines = 6,
        supportingText = "${reason.trim().length}/${AdminAccountOptions.REASON_MAX} · " +
            "At least ${AdminAccountOptions.REASON_MIN} characters. " +
            "Saved in the admin audit log.",
        singleLine = false,
        modifier = Modifier.trackPrivacyInteraction()
    )
}

@Composable
private fun DialogError(text: String) {
    Text(
        text = text,
        style = AmicaText.Body,
        color = AmicaBurntOrange,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
    )
}

@Composable
private fun ConfirmButton(
    label: String,
    destructive: Boolean,
    enabled: Boolean,
    isSaving: Boolean,
    onClick: () -> Unit
) {
    val color = if (destructive) AmicaBurntOrange else AmicaTeal
    AmicaTextButton(onClick = onClick, enabled = enabled, contentColor = color) {
        if (isSaving) {
            CircularProgressIndicator(
                color = color,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .size(18.dp)
                    .semantics { contentDescription = "Saving" }
            )
        } else {
            Text(label)
        }
    }
}

@Composable
internal fun StatusChangeDialog(
    pending: PendingStatusChange,
    isSaving: Boolean,
    error: String?,
    onCancel: () -> Unit,
    onConfirm: (String) -> Unit
) {
    // Kept per change, so a retry after an error reuses the same reason.
    var reason by rememberSaveable(pending.account.uid, pending.toStatus) { mutableStateOf("") }
    var touched by rememberSaveable(pending.account.uid, pending.toStatus) { mutableStateOf(false) }

    val valid = AdminAccountsLogic.isValidReason(reason)
    val name = pending.account.displayName.ifBlank { pending.account.email }
    val action = actionLabel(pending.toStatus)

    AmicaAlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = { if (!isSaving) onCancel() },
        title = { Text("$action account?") },
        text = {
            PrivacyDialogFocus()
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(effectText(pending.toStatus, name), style = AmicaText.Body)
                ReasonField(reason, touched, valid, enabled = !isSaving) {
                    reason = it.take(AdminAccountOptions.REASON_MAX + 50)
                    touched = true
                }
                error?.let { DialogError(it) }
            }
        },
        confirmButton = {
            ConfirmButton(
                label = if (error != null) "Try again" else action,
                destructive = pending.toStatus != "active",
                enabled = valid && !isSaving,
                isSaving = isSaving,
                onClick = { onConfirm(reason) }
            )
        },
        dismissButton = {
            AmicaTextButton(onClick = onCancel, enabled = !isSaving, contentColor = AmicaMutedInk) {
                Text("Cancel")
            }
        }
    )
}

private fun roleEffectText(pending: PendingRoleChange, toRole: String, name: String): String =
    if (pending.isPromotion) {
        "$name will get full admin access, including account management. " +
            "They'll be able to see every account, suspend, disable or " +
            "reactivate accounts, change roles (including other admins'), " +
            "and edit regional resources and emergency guidance.\n\n" +
            "They'll see the admin dashboard the next time they open the app.\n\n" +
            "If the account has any support connections, including pending " +
            "or declined requests, they must be unlinked before its role " +
            "can change."
    } else {
        "$name will lose admin access right away. Admin tools stop working " +
            "for them on their next action, even if the app is open. " +
            "They'll see the ${AdminAccountOptions.roleLabel(toRole)} " +
            "dashboard the next time they open the app.\n\n" +
            "Their account status and data don't change."
    }

@Composable
internal fun RoleChangeDialog(
    pending: PendingRoleChange,
    isSaving: Boolean,
    error: String?,
    onCancel: () -> Unit,
    onConfirm: (role: String, reason: String) -> Unit
) {
    // Kept per change, so a retry after an error reuses the same input.
    var reason by rememberSaveable(pending.account.uid, pending.isPromotion) { mutableStateOf("") }
    var touched by rememberSaveable(pending.account.uid, pending.isPromotion) { mutableStateOf(false) }
    var toRole by rememberSaveable(pending.account.uid, pending.isPromotion) {
        mutableStateOf(pending.choices.first())
    }

    val valid = AdminAccountsLogic.isValidReason(reason)
    val name = pending.account.displayName.ifBlank { pending.account.email }
    val action = if (pending.isPromotion) "Make admin" else "Remove admin rights"

    AmicaAlertDialog(
        modifier = Modifier.trackPrivacyInteraction(),
        onDismissRequest = { if (!isSaving) onCancel() },
        title = {
            Text(if (pending.isPromotion) "Make $name an admin?" else "Remove admin rights?")
        },
        text = {
            PrivacyDialogFocus()
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(roleEffectText(pending, toRole, name), style = AmicaText.Body)

                if (!pending.isPromotion) {
                    Text("New role", style = AmicaText.Label, modifier = Modifier.semantics { heading() })
                    Column(Modifier.selectableGroup()) {
                        pending.choices.forEach { choice ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .selectable(
                                        selected = toRole == choice,
                                        enabled = !isSaving,
                                        role = Role.RadioButton,
                                        onClick = { toRole = choice }
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = toRole == choice,
                                    onClick = null,
                                    enabled = !isSaving,
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = AmicaTeal,
                                        unselectedColor = AmicaMutedInk
                                    )
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(AdminAccountOptions.roleLabel(choice), style = AmicaText.Body)
                            }
                        }
                    }
                }

                ReasonField(reason, touched, valid, enabled = !isSaving) {
                    reason = it.take(AdminAccountOptions.REASON_MAX + 50)
                    touched = true
                }

                // Backend messages explain support links, the last admin, or
                // an unchanged role.
                error?.let { DialogError(it) }
            }
        },
        confirmButton = {
            ConfirmButton(
                label = if (error != null) "Try again" else action,
                destructive = !pending.isPromotion,
                enabled = valid && !isSaving,
                isSaving = isSaving,
                onClick = { onConfirm(toRole, reason) }
            )
        },
        dismissButton = {
            AmicaTextButton(onClick = onCancel, enabled = !isSaving, contentColor = AmicaMutedInk) {
                Text("Cancel")
            }
        }
    )
}

// ---------------------------------------------------------
// PREVIEWS (sample data, no view model)
// ---------------------------------------------------------

private val previewAccounts = listOf(
    AdminAccount("admin-1", "Priya Admin", "priya@example.com", "admin", "active", 1_760_000_000_000, null),
    AdminAccount("admin-2", "Casey Admin", "casey@example.com", "admin", "active", 1_761_000_000_000, null, 1_792_000_000_000),
    AdminAccount("user-1", "Alex Morgan", "alex@example.com", "user", "active", 1_765_000_000_000, null),
    AdminAccount("support-1", "Sam Rivera", "sam.rivera@example.org", "support", "suspended", 1_766_000_000_000, 1_790_000_000_000),
    AdminAccount("user-2", "Jordan Lee", "jordan@example.com", "user", "disabled", 1_767_000_000_000, 1_791_000_000_000),
    AdminAccount("user-3", "", "no-name@example.com", "user", "inactive", null, null)
)

@Composable
private fun PreviewContent(state: AdminAccountsUiState, savingNotice: Boolean = false) {
    AndroidAppTheme(dynamicColor = false) {
        AdminAccountsContent(
            state = state,
            onBack = {}, onRefresh = {}, onLoadMore = {},
            onRoleFilter = {}, onStatusFilter = {}, onQueryChange = {},
            onSelect = {}, onDismissDetails = {}, onStartChange = {},
            onCancelChange = {}, onConfirmChange = {},
            onStartRoleChange = {}, onCancelRoleChange = {}, onConfirmRoleChange = { _, _ -> },
            onDismissMessage = {},
            initialSavingNotice = savingNotice
        )
    }
}

@Composable
private fun SheetPreview(account: AdminAccount) {
    AndroidAppTheme(dynamicColor = false) {
        androidx.compose.material3.Surface(color = AmicaCream) {
            AccountDetailsContent(account = account, isSaving = false, onStartChange = {}, onStartRoleChange = {})
        }
    }
}

@Preview(name = "01 Accounts · loaded", showBackground = true, widthDp = 412, heightDp = 1700)
@Composable
private fun AdminAccountsLoadedPreview() = PreviewContent(
    AdminAccountsUiState(currentUid = "admin-1", accounts = previewAccounts, nextCursor = "user-3", hasLoaded = true)
)

@Preview(name = "02 Accounts · bottom banner", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun AdminAccountsBannerPreview() = PreviewContent(
    AdminAccountsUiState(
        currentUid = "admin-1",
        accounts = previewAccounts,
        hasLoaded = true,
        message = "Casey Admin's admin rights were removed. They now have the User role."
    )
)

@Preview(name = "03 Accounts · saving notice", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun AdminAccountsSavingPreview() = PreviewContent(
    AdminAccountsUiState(currentUid = "admin-1", accounts = previewAccounts, hasLoaded = true, isSaving = true),
    savingNotice = true
)

@Preview(name = "04 Accounts · empty", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun AdminAccountsEmptyPreview() = PreviewContent(AdminAccountsUiState(statusFilter = "disabled", hasLoaded = true))

@Preview(name = "05 Accounts · loading", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun AdminAccountsLoadingPreview() = PreviewContent(AdminAccountsUiState(isLoading = true))

@Preview(name = "06 Accounts · error", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun AdminAccountsErrorPreview() = PreviewContent(
    AdminAccountsUiState(error = "The service could not be reached. Check your connection and try again.")
)

@Preview(name = "07 Sheet · user", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun AccountDetailsUserPreview() = SheetPreview(previewAccounts[2])

@Preview(name = "08 Sheet · suspended support", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun AccountDetailsSuspendedPreview() = SheetPreview(previewAccounts[3])

@Preview(name = "09 Sheet · admin", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun AccountDetailsAdminPreview() = SheetPreview(previewAccounts[1])

@Preview(name = "10 Dialog · suspend", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun StatusChangeDialogPreview() {
    AndroidAppTheme(dynamicColor = false) {
        StatusChangeDialog(
            pending = PendingStatusChange(previewAccounts[2], "suspended"),
            isSaving = false, error = null, onCancel = {}, onConfirm = {}
        )
    }
}

@Preview(name = "11 Dialog · disable, sign-in retry needed", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun StatusChangeDialogRetryPreview() {
    AndroidAppTheme(dynamicColor = false) {
        StatusChangeDialog(
            pending = PendingStatusChange(previewAccounts[4], "disabled"),
            isSaving = false,
            error = "The account status was saved, but updating sign-in access failed. " +
                "Try the same change again to finish it.",
            onCancel = {}, onConfirm = {}
        )
    }
}

@Preview(name = "12 Dialog · make admin", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun RoleChangePromotePreview() {
    AndroidAppTheme(dynamicColor = false) {
        RoleChangeDialog(
            pending = PendingRoleChange(previewAccounts[2], listOf("admin")),
            isSaving = false, error = null, onCancel = {}, onConfirm = { _, _ -> }
        )
    }
}

@Preview(name = "13 Dialog · remove admin rights, last admin", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun RoleChangeDemotePreview() {
    AndroidAppTheme(dynamicColor = false) {
        RoleChangeDialog(
            pending = PendingRoleChange(previewAccounts[1], listOf("user", "support")),
            isSaving = false,
            error = "This is the last active administrator. Make another account an admin " +
                "before removing these admin rights.",
            onCancel = {}, onConfirm = { _, _ -> }
        )
    }
}
