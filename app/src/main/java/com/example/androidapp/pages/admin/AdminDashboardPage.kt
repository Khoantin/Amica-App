package com.example.androidapp.pages.admin

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.pages.dashboardpage.DashboardTile
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.pages.dashboardpage.DashboardGreeting
import com.example.androidapp.pages.accountsettings.SettingsOutlinedButton
import com.example.androidapp.ui.components.AmicaSubtitle
import com.example.androidapp.data.AdminDashboardStats
import com.example.androidapp.data.AdminEmergencyStats
import com.example.androidapp.data.CheckInTimerStore
import com.example.androidapp.pages.emergency.CheckInTimerLogic
import com.example.androidapp.pages.staffmessaging.UnreadBadge
import com.example.androidapp.pages.staffmessaging.unreadDescription
import com.example.androidapp.ui.components.AmicaDialog
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSectionTitle
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTitle
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.google.firebase.auth.FirebaseAuth

private val StatNumber = AmicaText.Title.copy(fontSize = 30.sp, lineHeight = 36.sp, fontFeatureSettings = "tnum")

@Composable
fun AdminDashboardPage(
    state: AdminDashboardUiState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
    onManageResources: () -> Unit,
    onManageGuidance: () -> Unit = {},
    onManageAccounts: () -> Unit = {},
    onStaffMessages: () -> Unit = {},
    staffUnread: Int = 0,
    emergencyState: AdminEmergencyUiState = AdminEmergencyUiState(),
    onRetryEmergency: () -> Unit = {},
    displayName: String = ""
) {
    AdminDashboardContent(
        state = state,
        onRefresh = onRefresh,
        onLogout = onLogout,
        onManageResources = onManageResources,
        onManageGuidance = onManageGuidance,
        onManageAccounts = onManageAccounts,
        onStaffMessages = onStaffMessages,
        staffUnread = staffUnread,
        emergencyState = emergencyState,
        onRetryEmergency = onRetryEmergency,
        displayName = displayName
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminDashboardContent(
    state: AdminDashboardUiState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
    onManageResources: () -> Unit,
    onManageGuidance: () -> Unit = {},
    onManageAccounts: () -> Unit = {},
    onStaffMessages: () -> Unit = {},
    staffUnread: Int = 0,
    emergencyState: AdminEmergencyUiState = AdminEmergencyUiState(),
    onRetryEmergency: () -> Unit = {},
    // Preview-only: draw the page with the sign-out dialog open.
    initialShowSignOut: Boolean = false,
    displayName: String = ""
) {
    var showSignOutDialog by rememberSaveable { mutableStateOf(initialShowSignOut) }
    val loading = state.isLoading || emergencyState.isLoading

    AmicaScreen(scrollable = false, bottomClearance = 0.dp) {
        PullToRefreshBox(
            isRefreshing = loading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                AdminHeader(
                    displayName = displayName,
                    updatedAtMillis = state.stats?.generatedAtMillis,
                    refreshEnabled = !loading,
                    onRefresh = onRefresh
                )

                Spacer(Modifier.height(16.dp))

                AmicaSectionTitle("Account overview", Modifier.padding(bottom = 8.dp))
                val stats = state.stats
                when {
                    stats != null -> OverviewGrid(stats)
                    state.errorMessage != null -> ErrorCard(
                        message = state.errorMessage,
                        retryEnabled = !state.isLoading,
                        onRetry = onRefresh
                    )
                    else -> StatTilesSkeleton("Loading account statistics")
                }

                Spacer(Modifier.height(20.dp))
                AmicaSectionTitle("Admin tools", Modifier.padding(bottom = 8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TwoColumnRow {
                        ToolRow("Accounts", "Review and manage accounts", Icons.Outlined.ManageAccounts, onManageAccounts, modifier = Modifier.weight(1f))
                        ToolRow("Regional resources", "Edit support listings", Icons.Outlined.Map, onManageResources, modifier = Modifier.weight(1f))
                    }
                    TwoColumnRow {
                        ToolRow("Emergency guidance", "Manage published guides", Icons.Outlined.HealthAndSafety, onManageGuidance, modifier = Modifier.weight(1f))
                        ToolRow("Staff messages", "Communicate with support staff", Icons.Outlined.ChatBubbleOutline, onStaffMessages, staffUnread, Modifier.weight(1f))
                    }
                }

                Spacer(Modifier.height(20.dp))
                AmicaSectionTitle("Emergency activity", Modifier.padding(bottom = 8.dp))
                val emergency = emergencyState.stats
                when {
                    emergency != null -> EmergencyActivity(emergency)
                    emergencyState.errorMessage != null -> ErrorCard(
                        message = emergencyState.errorMessage,
                        retryEnabled = !emergencyState.isLoading,
                        onRetry = onRetryEmergency
                    )
                    else -> StatTilesSkeleton("Loading emergency activity")
                }

                Spacer(Modifier.height(20.dp))
                AmicaSectionTitle("Emergency alerts by trigger", Modifier.padding(bottom = 8.dp))
                if (emergency != null) {
                    TriggerBreakdown(emergency)
                    Spacer(Modifier.height(8.dp))
                    AdminInfoBox("Counts only. Administrators can't see who sent an alert or where they are.")
                } else {
                    Text("Trigger counts will appear once emergency activity loads.", style = AmicaText.Caption)
                }

                Spacer(Modifier.height(20.dp))

                // ACCOUNT STATUS
                AmicaSectionTitle("Account status", Modifier.padding(bottom = 12.dp))

                when {
                    stats != null -> AccountStatusCard(stats)
                    state.errorMessage != null -> Text(
                        text = "Status counts will appear once statistics load.",
                        style = AmicaText.Subtitle
                    )
                    else -> AccountStatusSkeleton()
                }

                Spacer(Modifier.height(24.dp))
                SettingsOutlinedButton(
                    text = "Sign out",
                    onClick = { showSignOutDialog = true },
                    color = AmicaBurntOrange
                )
                Spacer(Modifier.height(QuickExitClearance))
            }
        }
    }

    if (showSignOutDialog) {
        SignOutDialog(
            onSignOut = {
                showSignOutDialog = false
                onLogout()
            },
            onCancel = { showSignOutDialog = false }
        )
    }
}

// ---------------------------------------------------------
// HEADER
// ---------------------------------------------------------

@Composable
private fun AdminHeader(
    displayName: String,
    updatedAtMillis: Long?,
    refreshEnabled: Boolean,
    onRefresh: () -> Unit
) {
    var now by remember { mutableStateOf(java.time.LocalDateTime.now()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            now = java.time.LocalDateTime.now()
            kotlinx.coroutines.delay(30_000L)
        }
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                AmicaTitle(DashboardGreeting.title(now.hour, displayName))
                Spacer(Modifier.height(4.dp))
                AmicaSubtitle(DashboardGreeting.dateLine(now.toLocalDate()))
            }
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.example.androidapp.R.drawable.amica_icon),
                contentDescription = null,
                modifier = Modifier.padding(start = 16.dp).size(48.dp)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoleChip(text = "Administrator")
            Spacer(Modifier.weight(1f))
            if (updatedAtMillis != null) {
                Text("Updated ${adminUpdatedTime(updatedAtMillis)}", style = AmicaText.Caption)
            }
            IconButton(onClick = onRefresh, enabled = refreshEnabled) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh statistics", tint = AmicaTeal)
            }
        }
    }
}

@Composable
private fun SignOutDialog(onSignOut: () -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val inPreview = LocalInspectionMode.current
    // Read once while the dialog is open.
    val timerWarning = remember {
        if (inPreview) {
            null
        } else {
            CheckInTimerLogic.signOutWarning(
                CheckInTimerStore.load(context),
                FirebaseAuth.getInstance().currentUser?.uid
            )
        }
    }

    // AmicaDialog applies trackPrivacyInteraction() and PrivacyDialogFocus().
    AmicaDialog(
        title = "Sign out?",
        onDismissRequest = onCancel,
        confirmButton = {
            AmicaTextButton(onClick = onSignOut, contentColor = AmicaBurntOrange) { Text("Sign out") }
        },
        dismissButton = {
            AmicaTextButton(onClick = onCancel) { Text("Cancel") }
        }
    ) {
        Text(
            "This also clears your private code and app settings on this device. " +
                "You'll need to sign in again to return." +
                timerWarning?.let { "\n\n$it" }.orEmpty(),
            style = AmicaText.Body
        )
    }
}

// ---------------------------------------------------------
// STAT TILES
// ---------------------------------------------------------

@Composable
private fun OverviewGrid(stats: AdminDashboardStats) {
    val users = stats.roles["user"] ?: 0L
    val support = stats.roles["support"] ?: 0L
    val admins = stats.roles["admin"] ?: 0L
    val otherRoles = stats.roles["other"] ?: 0L

    TwoColumnRow {
        StatTile("Total accounts", stats.totalAccounts, Icons.Outlined.Groups, Modifier.weight(1f).fillMaxHeight(), overview = true)
        StatTile("Personal users", users, Icons.Outlined.Person, Modifier.weight(1f).fillMaxHeight(), overview = true)
    }
    Spacer(Modifier.height(GridSpacing))
    TwoColumnRow {
        StatTile("Support staff", support, Icons.Outlined.SupportAgent, Modifier.weight(1f).fillMaxHeight(), overview = true)
        StatTile("Administrators", admins, Icons.Outlined.AdminPanelSettings, Modifier.weight(1f).fillMaxHeight(), overview = true)
    }

    // The backend also counts profiles with a missing or unknown role.
    // Mention them so the tiles always add up to the total.
    if (otherRoles > 0) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "${formatCount(otherRoles)} " +
                (if (otherRoles == 1L) "account has" else "accounts have") +
                " another or missing role.",
            style = AmicaText.Caption
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: Long,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    overview: Boolean = false
) {
    val formatted = formatCount(value)
    AmicaCard(
        modifier = modifier.border(1.dp, AmicaTeal, AmicaShapes.Card)
            .clearAndSetSemantics { contentDescription = "$label: $formatted" },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AmicaIconBlock(icon)
        Text(formatted, style = StatNumber, maxLines = 1, softWrap = false)
        Text(label, style = AmicaText.CardBody)
    }
}

@Composable
private fun StatTilesSkeleton(description: String) {
    Column(modifier = Modifier.clearAndSetSemantics { contentDescription = description }) {
        repeat(2) { row ->
            if (row > 0) Spacer(Modifier.height(GridSpacing))
            TwoColumnRow {
                repeat(2) {
                    AdminCard(modifier = Modifier.weight(1f)) {
                        SkeletonBlock(Modifier.size(46.dp), IconContainerShape)
                        SkeletonBlock(Modifier.width(56.dp).height(28.dp))
                        SkeletonBlock(Modifier.width(88.dp).height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmergencyActivity(stats: AdminEmergencyStats) {
    TwoColumnRow {
        StatTile("Active now", stats.activeNow, Icons.Outlined.NotificationsActive, Modifier.weight(1f).fillMaxHeight())
        StatTile("Last 7 days", stats.startedLast7Days, Icons.Outlined.DateRange, Modifier.weight(1f).fillMaxHeight())
    }
    Spacer(Modifier.height(GridSpacing))
    TwoColumnRow {
        StatTile("Last 30 days", stats.startedLast30Days, Icons.Outlined.CalendarMonth, Modifier.weight(1f).fillMaxHeight())
        StatTile("Cancelled (30 days)", stats.cancelledLast30Days, Icons.Outlined.Cancel, Modifier.weight(1f).fillMaxHeight())
    }

}

@Composable
private fun TriggerBreakdown(stats: AdminEmergencyStats) {
    val triggers = listOf(
        "Emergency button" to (stats.byTrigger["emergency_button"] ?: 0L),
        "Voice duress" to (stats.byTrigger["voice_duress"] ?: 0L),
        "Hidden trigger" to (stats.byTrigger["cover_gesture"] ?: 0L),
        "Check-in timer" to (stats.byTrigger["check_in_timer"] ?: 0L),
        "Duress passcode" to (stats.byTrigger["duress_passcode"] ?: 0L)
    )
    AdminCard(padding = 12.dp, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Last 30 days", style = AmicaText.Caption)
        triggers.forEach { (label, count) ->
            Row(
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {
                    contentDescription = "$label: ${formatCount(count)}"
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = AmicaText.CardBody, modifier = Modifier.weight(1f))
                Text(formatCount(count), style = AmicaText.Label)
            }
        }
    }
}

// ---------------------------------------------------------
// ADMIN TOOLS
// ---------------------------------------------------------

@Composable
private fun ToolRow(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    badgeCount: Int = 0,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxHeight()) {
        DashboardTile(
            title = title,
            subtitle = description,
            icon = icon,
            outline = AmicaTeal,
            onClick = onClick,
            modifier = Modifier.fillMaxSize().semantics {
                if (badgeCount > 0) contentDescription = "$title. $description. ${unreadDescription(badgeCount)}"
            }
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = AmicaTeal,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp).size(20.dp)
        )
        if (badgeCount > 0) {
            UnreadBadge(badgeCount, modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 36.dp))
        }
    }
}

// ---------------------------------------------------------
// ACCOUNT STATUS
// ---------------------------------------------------------

private data class StatusEntry(val style: AccountStatusStyle, val count: Long)

private fun statusEntries(stats: AdminDashboardStats): List<StatusEntry> {
    // Same statuses and labels as accountStatusStyle(), in Amica colours,
    // shared with the accounts list so a status always looks the same.
    val entries = listOf("active", "inactive", "suspended", "disabled").map { status ->
        StatusEntry(amicaStatusStyle(status), stats.statuses[status] ?: 0L)
    }
    val other = stats.statuses["other"] ?: 0L
    return if (other > 0) entries + StatusEntry(amicaStatusStyle("other"), other) else entries
}

@Composable
private fun AccountStatusCard(stats: AdminDashboardStats) {
    val entries = statusEntries(stats)
    val total = entries.sumOf { it.count }

    AdminCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Thin proportional bar. Decorative: the rows below read out each count.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(AmicaTeal.copy(alpha = 0.12f), CircleShape)
                .clearAndSetSemantics { }
        ) {
            if (total > 0) {
                entries.filter { it.count > 0 }.forEach { entry ->
                    Box(
                        modifier = Modifier
                            .weight(entry.count.toFloat())
                            .fillMaxHeight()
                            .background(entry.style.barColor, CircleShape)
                    )
                }
            }
        }

        androidx.compose.foundation.layout.BoxWithConstraints {
            val twoColumns = maxWidth >= 320.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.3f
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.chunked(if (twoColumns) 2 else 1).forEach { group ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        group.forEach { entry ->
                            val formatted = formatCount(entry.count)
                            Row(
                                modifier = Modifier.weight(1f).clearAndSetSemantics {
                                    contentDescription = "${entry.style.label}: $formatted"
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(entry.style)
                                Spacer(Modifier.weight(1f))
                                Text(formatted, style = AmicaText.CardTitle, modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                        if (twoColumns && group.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Text("Active is an account status, not an online indicator.", style = AmicaText.Caption)
    }
}

@Composable
private fun AccountStatusSkeleton() {
    AdminCard(
        modifier = Modifier.clearAndSetSemantics { contentDescription = "Loading account status" },
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SkeletonBlock(Modifier.fillMaxWidth().height(8.dp), RoundedCornerShape(4.dp))
        repeat(4) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SkeletonBlock(Modifier.width(96.dp).height(24.dp), RoundedCornerShape(12.dp))
                SkeletonBlock(Modifier.width(32.dp).height(20.dp))
            }
        }
    }
}

// ---------------------------------------------------------
// PREVIEWS (sample data, no view model)
// ---------------------------------------------------------

private val previewStats = AdminDashboardStats(
    totalAccounts = 42,
    roles = mapOf("user" to 31L, "support" to 8L, "admin" to 2L, "other" to 1L),
    statuses = mapOf("active" to 35L, "inactive" to 3L, "suspended" to 2L, "disabled" to 1L, "other" to 1L),
    generatedAtMillis = System.currentTimeMillis() - 5 * 60_000L
)

private val previewEmergency = AdminEmergencyStats(
    activeNow = 2,
    startedLast7Days = 5,
    startedLast30Days = 14,
    cancelledLast30Days = 4,
    byTrigger = mapOf("emergency_button" to 9L, "voice_duress" to 3L, "cover_gesture" to 2L, "check_in_timer" to 1L, "duress_passcode" to 1L),
    generatedAtMillis = 1_795_000_000_000L
)

@Preview(name = "01 Dashboard · loaded", showBackground = true, widthDp = 412, heightDp = 1700)
@Composable
private fun AdminDashboardLoadedPreview() {
    AndroidAppTheme(dynamicColor = false) {
        AdminDashboardPage(
            state = AdminDashboardUiState(stats = previewStats),
            onRefresh = {}, onLogout = {}, onManageResources = {},
            staffUnread = 3,
            emergencyState = AdminEmergencyUiState(stats = previewEmergency)
        )
    }
}

@Preview(name = "02 Dashboard · loading", showBackground = true, widthDp = 412, heightDp = 1500)
@Composable
private fun AdminDashboardLoadingPreview() {
    AndroidAppTheme(dynamicColor = false) {
        AdminDashboardPage(
            state = AdminDashboardUiState(isLoading = true),
            onRefresh = {}, onLogout = {}, onManageResources = {},
            emergencyState = AdminEmergencyUiState(isLoading = true)
        )
    }
}

@Preview(name = "03 Dashboard · emergency section error", showBackground = true, widthDp = 412, heightDp = 1600)
@Composable
private fun AdminDashboardEmergencyErrorPreview() {
    AndroidAppTheme(dynamicColor = false) {
        AdminDashboardPage(
            state = AdminDashboardUiState(stats = previewStats),
            onRefresh = {}, onLogout = {}, onManageResources = {},
            emergencyState = AdminEmergencyUiState(
                errorMessage = "Unable to load emergency activity. Please try again."
            )
        )
    }
}

@Preview(name = "04 Dashboard · sign-out dialog", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun AdminDashboardSignOutPreview() {
    AndroidAppTheme(dynamicColor = false) {
        AdminDashboardContent(
            state = AdminDashboardUiState(stats = previewStats),
            onRefresh = {}, onLogout = {}, onManageResources = {},
            emergencyState = AdminEmergencyUiState(stats = previewEmergency),
            initialShowSignOut = true
        )
    }
}

@Preview(name = "05 Dashboard · large font", showBackground = true, widthDp = 412, heightDp = 2400, fontScale = 2f)
@Composable
private fun AdminDashboardLargeFontPreview() {
    AndroidAppTheme(dynamicColor = false) {
        AdminDashboardPage(
            state = AdminDashboardUiState(stats = previewStats),
            onRefresh = {}, onLogout = {}, onManageResources = {},
            emergencyState = AdminEmergencyUiState(stats = previewEmergency)
        )
    }
}
