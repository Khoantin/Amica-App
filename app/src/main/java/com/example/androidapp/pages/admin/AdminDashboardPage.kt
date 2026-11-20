package com.example.androidapp.pages.admin
import androidx.compose.foundation.layout.safeDrawingPadding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

@Composable
fun AdminDashboardPage(
    state: AdminDashboardUiState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
    onManageResources: () -> Unit,
    onManageGuidance: () -> Unit = {}
){
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Administrator",
                style = MaterialTheme.typography.headlineSmall
            )

            TextButton(onClick = onLogout) {
                Text("Sign out")
            }
        }

        Text(
            text = "Admin tools",
            style = MaterialTheme.typography.titleLarge
        )

        AdminHubButton(
            title = "Manage regional resources",
            description = "Edit published support listings by region",
            onClick = onManageResources
        )

        AdminHubButton(
            title = "Emergency guidance",
            description = "Write, review and publish safety guides",
            onClick = onManageGuidance
        )

        AdminHubButton(
            title = "Accounts",
            description = "Coming soon",
            onClick = null
        )

        AdminHubButton(
            title = "Staff messages",
            description = "Coming soon",
            onClick = null
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Account overview",
            style = MaterialTheme.typography.titleLarge
        )

        Button(
            enabled = !state.isLoading,
            onClick = onRefresh
        ) {
            Text("Refresh")
        }

        if (state.isLoading) {
            CircularProgressIndicator()
            Text("Loading account statistics…")
        }

        state.errorMessage?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error
            )
        }

        state.stats?.let { stats ->
            DashboardCountCard(
                title = "Total accounts",
                rows = listOf("All registered profiles" to stats.totalAccounts)
            )

            DashboardCountCard(
                title = "Account roles",
                rows = listOf(
                    "Users" to stats.roles.getValue("user"),
                    "Support" to stats.roles.getValue("support"),
                    "Administrators" to stats.roles.getValue("admin"),
                    "Other / unspecified" to stats.roles.getValue("other")
                )
            )

            DashboardCountCard(
                title = "Account status",
                rows = listOf(
                    "Active" to stats.statuses.getValue("active"),
                    "Inactive" to stats.statuses.getValue("inactive"),
                    "Suspended" to stats.statuses.getValue("suspended"),
                    "Disabled" to stats.statuses.getValue("disabled"),
                    "Other / unspecified" to stats.statuses.getValue("other")
                )
            )

            Text(
                text = "Active is an account status, not an online indicator.",
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                text = "Updated: " +
                        DateFormat.getDateTimeInstance(
                            DateFormat.SHORT,
                            DateFormat.SHORT
                        ).format(Date(stats.generatedAtMillis)),
                style = MaterialTheme.typography.bodySmall
            )
        }

        // Space for the existing global Quick Exit button.
        Spacer(modifier = Modifier.height(80.dp))
    }
}

/**
 * One entry in the admin hub. A null [onClick] renders the entry disabled,
 * for tools that are planned but not built yet.
 */
@Composable
private fun AdminHubButton(
    title: String,
    description: String,
    onClick: (() -> Unit)?
) {
    Button(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun DashboardCountCard(
    title: String,
    rows: List<Pair<String, Long>>
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )

            rows.forEach { (label, count) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label)
                    Text(count.toString())
                }
            }
        }
    }
}