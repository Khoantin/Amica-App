package com.example.androidapp.pages.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.data.AdminDashboardStats
import com.example.androidapp.ui.theme.AndroidAppTheme
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

// Layout values shared with DashboardPage (pages/dashboardpage/dashboard.kt)
// and SupportDashboardPage so the three role dashboards line up.
private val ScreenHorizontalPadding = 24.dp
private val ScreenTopSpacing = 96.dp
private val GridSpacing = 16.dp
private val CardShape = RoundedCornerShape(20.dp)
private val IconContainerShape = RoundedCornerShape(14.dp)
private val CardPadding = 16.dp
private val ToolCardMinHeight = 172.dp

// Keeps the last row clear of the shared floating Quick Exit button
// (48dp tall, 24dp from the bottom, drawn by AppNavigation).
private val QuickExitClearance = 96.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardPage(
    state: AdminDashboardUiState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
    onManageResources: () -> Unit,
    onManageGuidance: () -> Unit = {}
) {
    var showSignOutDialog by rememberSaveable { mutableStateOf(false) }

    PullToRefreshBox(
        isRefreshing = state.isLoading,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenHorizontalPadding)
        ) {
            Spacer(Modifier.height(ScreenTopSpacing))

            AdminHeader(onSignOutClick = { showSignOutDialog = true })

            Spacer(Modifier.height(24.dp))

            // -------------------------------------------------
            // OVERVIEW
            // -------------------------------------------------

            SectionTitle("Overview")

            val stats = state.stats

            when {
                stats != null -> OverviewGrid(stats)

                state.errorMessage != null -> ErrorCard(
                    message = state.errorMessage,
                    retryEnabled = !state.isLoading,
                    onRetry = onRefresh
                )

                else -> OverviewSkeleton()
            }

            Spacer(Modifier.height(24.dp))

            // -------------------------------------------------
            // ADMIN TOOLS
            // -------------------------------------------------

            SectionTitle("Admin tools")

            TwoColumnRow {
                AdminToolCard(
                    title = "Regional resources",
                    description = "Edit published support listings",
                    icon = Icons.Outlined.Map,
                    onClick = onManageResources,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )

                AdminToolCard(
                    title = "Emergency guidance",
                    description = "Write, review and publish guides",
                    icon = Icons.Outlined.HealthAndSafety,
                    onClick = onManageGuidance,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            Spacer(Modifier.height(GridSpacing))

            TwoColumnRow {
                AdminToolCard(
                    title = "Accounts",
                    description = "Review and manage accounts",
                    icon = Icons.Outlined.ManageAccounts,
                    onClick = null,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )

                AdminToolCard(
                    title = "Staff messages",
                    description = "Message support staff",
                    icon = Icons.Outlined.ChatBubbleOutline,
                    onClick = null,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            Spacer(Modifier.height(24.dp))

            // -------------------------------------------------
            // ACCOUNT STATUS
            // -------------------------------------------------

            SectionTitle("Account status")

            when {
                stats != null -> AccountStatusCard(stats)

                state.errorMessage != null -> Text(
                    text = "Status counts will appear once statistics load.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                else -> AccountStatusSkeleton()
            }

            if (stats != null) {
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Last updated " + DateFormat
                        .getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(Date(stats.generatedAtMillis)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(QuickExitClearance))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = null
                )
            },
            title = { Text("Sign out?") },
            text = {
                Text(
                    "This also clears your passcode and app settings on this " +
                        "device. You'll need to sign in again to return."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        onLogout()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Sign out")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSignOutDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

// -----------------------------------------------------------------
// HEADER
// -----------------------------------------------------------------

@Composable
private fun AdminHeader(onSignOutClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Same title treatment as DashboardPage and SupportDashboardPage.
            Text(
                text = "Admin dashboard",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() }
            )

            RoleChip(text = "Administrator")
        }

        TextButton(
            onClick = onSignOutClick,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Logout,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Sign out")
        }
    }
}

@Composable
private fun RoleChip(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = "Role: $text"
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.AdminPanelSettings,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .padding(bottom = 12.dp)
            .semantics { heading() }
    )
}

/** Two equal-width columns whose cards stretch to the taller one's height. */
@Composable
private fun TwoColumnRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(GridSpacing),
        content = content
    )
}

/** Icon block used by DashboardTile: primaryContainer, 14dp corners, 26dp icon. */
@Composable
private fun IconBlock(icon: ImageVector) {
    Surface(
        shape = IconContainerShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Icon(
            imageVector = icon,
            // Decorative: the tile's own content description names it.
            contentDescription = null,
            modifier = Modifier
                .padding(10.dp)
                .size(26.dp)
        )
    }
}

@Composable
private fun tileColors() = CardDefaults.cardColors(
    containerColor = MaterialTheme.colorScheme.surfaceVariant,
    contentColor = MaterialTheme.colorScheme.onSurface
)

// -----------------------------------------------------------------
// OVERVIEW
// -----------------------------------------------------------------

@Composable
private fun OverviewGrid(stats: AdminDashboardStats) {
    val users = stats.roles["user"] ?: 0L
    val support = stats.roles["support"] ?: 0L
    val admins = stats.roles["admin"] ?: 0L
    val otherRoles = stats.roles["other"] ?: 0L

    TwoColumnRow {
        StatTile(
            label = "Total accounts",
            value = stats.totalAccounts,
            icon = Icons.Outlined.Groups,
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
        StatTile(
            label = "Users",
            value = users,
            icon = Icons.Outlined.Person,
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
    }

    Spacer(Modifier.height(GridSpacing))

    TwoColumnRow {
        StatTile(
            label = "Support",
            value = support,
            icon = Icons.Outlined.SupportAgent,
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
        StatTile(
            label = "Admins",
            value = admins,
            icon = Icons.Outlined.AdminPanelSettings,
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
    }

    // The backend also counts profiles with a missing or unknown role.
    // Mention them so the tiles always add up to the total.
    if (otherRoles > 0) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "${formatCount(otherRoles)} " +
                (if (otherRoles == 1L) "account has" else "accounts have") +
                " another or missing role.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: Long,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val formatted = formatCount(value)

    Card(
        shape = CardShape,
        colors = tileColors(),
        modifier = modifier.clearAndSetSemantics {
            contentDescription = "$label: $formatted"
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBlock(icon)

            Column {
                CountText(text = formatted)
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OverviewSkeleton() {
    Column(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = "Loading account statistics"
        }
    ) {
        repeat(2) { row ->
            if (row > 0) Spacer(Modifier.height(GridSpacing))

            TwoColumnRow {
                repeat(2) {
                    Card(
                        shape = CardShape,
                        colors = tileColors(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(CardPadding),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SkeletonBlock(Modifier.size(46.dp), IconContainerShape)
                            SkeletonBlock(Modifier.width(56.dp).height(28.dp))
                            SkeletonBlock(Modifier.width(88.dp).height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkeletonBlock(
    modifier: Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(6.dp)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f))
    )
}

@Composable
private fun ErrorCard(
    message: String,
    retryEnabled: Boolean,
    onRetry: () -> Unit
) {
    Card(
        shape = CardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = "Error",
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = onRetry,
                enabled = retryEnabled,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Retry")
            }
        }
    }
}

// -----------------------------------------------------------------
// ADMIN TOOLS
// -----------------------------------------------------------------

/**
 * Mirrors DashboardTile's look. A null [onClick] marks a tool that isn't
 * built yet: the card is dimmed, shows a "Coming soon" badge and isn't clickable.
 */
@Composable
private fun AdminToolCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val available = onClick != null

    val body: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ToolCardMinHeight)
                .padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(Modifier.alpha(if (available) 1f else 0.5f)) {
                    IconBlock(icon)
                }

                if (!available) {
                    ComingSoonBadge()
                }
            }

            Column(Modifier.alpha(if (available) 1f else 0.6f)) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (onClick != null) {
        Card(
            onClick = onClick,
            shape = CardShape,
            colors = tileColors(),
            modifier = modifier.semantics {
                contentDescription = "$title. $description"
            }
        ) {
            body()
        }
    } else {
        // Not clickable, so TalkBack reads it as plain content.
        Card(
            shape = CardShape,
            colors = tileColors(),
            modifier = modifier.clearAndSetSemantics {
                contentDescription = "$title. Coming soon, not available yet."
            }
        ) {
            body()
        }
    }
}

@Composable
private fun ComingSoonBadge() {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
    ) {
        Text(
            text = "Coming soon",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

// -----------------------------------------------------------------
// ACCOUNT STATUS
// -----------------------------------------------------------------

private data class StatusEntry(
    val label: String,
    val count: Long,
    val badgeColor: Color,
    val onBadgeColor: Color,
    val barColor: Color
)

@Composable
private fun statusEntries(stats: AdminDashboardStats): List<StatusEntry> {
    val colors = MaterialTheme.colorScheme

    // Colour roles come from the app theme, not custom colours.
    val entries = listOf(
        StatusEntry(
            "Active", stats.statuses["active"] ?: 0L,
            colors.primaryContainer, colors.onPrimaryContainer, colors.primary
        ),
        StatusEntry(
            "Inactive", stats.statuses["inactive"] ?: 0L,
            colors.secondaryContainer, colors.onSecondaryContainer, colors.secondary
        ),
        StatusEntry(
            "Suspended", stats.statuses["suspended"] ?: 0L,
            colors.tertiaryContainer, colors.onTertiaryContainer, colors.tertiary
        ),
        StatusEntry(
            "Disabled", stats.statuses["disabled"] ?: 0L,
            colors.errorContainer, colors.onErrorContainer, colors.error
        )
    )

    val other = stats.statuses["other"] ?: 0L

    return if (other > 0) {
        entries + StatusEntry(
            "Other / unspecified", other,
            colors.surface, colors.onSurface, colors.outline
        )
    } else {
        entries
    }
}

@Composable
private fun AccountStatusCard(stats: AdminDashboardStats) {
    val entries = statusEntries(stats)
    val total = entries.sumOf { it.count }

    Card(
        shape = CardShape,
        colors = tileColors(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Thin proportional bar. Decorative: the rows below read out each count.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .clearAndSetSemantics { }
            ) {
                if (total > 0) {
                    entries.filter { it.count > 0 }.forEach { entry ->
                        Box(
                            modifier = Modifier
                                .weight(entry.count.toFloat())
                                .fillMaxHeight()
                                .background(entry.barColor)
                        )
                    }
                }
            }

            entries.forEach { entry ->
                StatusRow(entry)
            }

            Text(
                text = "Active is an account status, not an online indicator.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusRow(entry: StatusEntry) {
    val formatted = formatCount(entry.count)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "${entry.label}: $formatted"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Badge on the left, flexible space, count flush with the card's
        // inner padding edge. The badge has no weight, so it never shares
        // the free space with the spacer. The width cap makes long labels wrap
        // at large font sizes instead of squeezing the count off the card.
        Surface(
            shape = CircleShape,
            color = entry.badgeColor,
            contentColor = entry.onBadgeColor,
            modifier = Modifier.widthIn(max = 200.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(entry.barColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Spacer(Modifier.weight(1f))

        CountText(
            text = formatted,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun AccountStatusSkeleton() {
    Card(
        shape = CardShape,
        colors = tileColors(),
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "Loading account status"
            }
    ) {
        Column(
            modifier = Modifier.padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SkeletonBlock(Modifier.fillMaxWidth().height(8.dp), RoundedCornerShape(4.dp))
            repeat(4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SkeletonBlock(Modifier.width(96.dp).height(24.dp), RoundedCornerShape(12.dp))
                    SkeletonBlock(Modifier.width(32.dp).height(20.dp))
                }
            }
        }
    }
}

/**
 * Shared count style for the stat tiles and the account status rows, with
 * tabular figures ("tnum") so digits line up vertically. Both sit inside
 * CardPadding, so they share the same end padding too.
 */
@Composable
private fun CountText(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum"
        ),
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}

private fun formatCount(value: Long): String =
    NumberFormat.getIntegerInstance().format(value)

// -----------------------------------------------------------------
// PREVIEWS (sample data for the design preview only)
// -----------------------------------------------------------------

private val previewStats = AdminDashboardStats(
    totalAccounts = 42,
    roles = mapOf("user" to 31L, "support" to 8L, "admin" to 2L, "other" to 1L),
    statuses = mapOf(
        "active" to 35L,
        "inactive" to 3L,
        "suspended" to 2L,
        "disabled" to 1L,
        "other" to 1L
    ),
    generatedAtMillis = 1_795_000_000_000L
)

@Preview(name = "Loaded", showBackground = true, widthDp = 412, heightDp = 1500)
@Composable
private fun AdminDashboardLoadedPreview() {
    AndroidAppTheme(dynamicColor = false) {
        AdminDashboardPage(
            state = AdminDashboardUiState(stats = previewStats),
            onRefresh = {},
            onLogout = {},
            onManageResources = {},
            onManageGuidance = {}
        )
    }
}

@Preview(
    name = "Loaded, large font",
    showBackground = true,
    widthDp = 412,
    heightDp = 2000,
    fontScale = 2f
)
@Composable
private fun AdminDashboardLargeFontPreview() {
    AndroidAppTheme(dynamicColor = false) {
        AdminDashboardPage(
            state = AdminDashboardUiState(stats = previewStats),
            onRefresh = {},
            onLogout = {},
            onManageResources = {},
            onManageGuidance = {}
        )
    }
}

@Preview(name = "Loading", showBackground = true, widthDp = 412, heightDp = 1200)
@Composable
private fun AdminDashboardLoadingPreview() {
    AndroidAppTheme(dynamicColor = false) {
        AdminDashboardPage(
            state = AdminDashboardUiState(isLoading = true),
            onRefresh = {},
            onLogout = {},
            onManageResources = {}
        )
    }
}

@Preview(name = "Error", showBackground = true, widthDp = 412, heightDp = 1200)
@Composable
private fun AdminDashboardErrorPreview() {
    AndroidAppTheme(dynamicColor = false) {
        AdminDashboardPage(
            state = AdminDashboardUiState(
                errorMessage = "Unable to load dashboard statistics. Please try again."
            ),
            onRefresh = {},
            onLogout = {},
            onManageResources = {}
        )
    }
}
