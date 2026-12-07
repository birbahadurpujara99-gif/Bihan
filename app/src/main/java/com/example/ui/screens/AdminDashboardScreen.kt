package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.BihanStrings
import com.example.ui.components.BihanAvatar
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.theme.BihanBlue
import com.example.ui.theme.BihanEmerald
import com.example.ui.theme.BihanRed
import com.example.ui.viewmodel.BihanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: BihanViewModel,
    strings: BihanStrings,
    onBack: () -> Unit
) {
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val users by viewModel.adminUsers.collectAsStateWithLifecycle()
    val posts by viewModel.adminPosts.collectAsStateWithLifecycle()
    val reports by viewModel.adminReports.collectAsStateWithLifecycle()
    val verifications by viewModel.adminVerifications.collectAsStateWithLifecycle()
    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = BihanBlue)
                        Text(strings.adminDashboard)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        if (!isAdmin) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = BihanRed, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text("Authorized Admins Only", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Only verified Super Admin BIR PUJARA or authorized moderators can access BIHAN Admin Controls.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            val tabs = listOf(
                "Overview",
                "Verify (${verifications.count { it.status == "PENDING" }})",
                "Users (${users.size})",
                "Reports (${reports.count { it.status == "OPEN" }})",
                "Posts (${posts.size})",
                "Settings"
            )
            ScrollableTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title) },
                        modifier = Modifier.testTag("admin_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Super Admin: BIR PUJARA", style = MaterialTheme.typography.titleLarge, color = BihanBlue)
                                    Text("BIHAN (बिहान) Global Control Center", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AdminStatCard("Total Users", "${users.size}", Modifier.weight(1f))
                                AdminStatCard("Active Posts", "${posts.count { !it.removed }}", Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AdminStatCard("Pending Badges", "${verifications.count { it.status == "PENDING" }}", Modifier.weight(1f))
                                AdminStatCard("Open Reports", "${reports.count { it.status == "OPEN" }}", Modifier.weight(1f))
                            }
                        }
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Official BIHAN Verified Account", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Create or verify the official @bihan platform account with the blue verified badge.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { viewModel.adminEnsureOfficialAccount() },
                                        modifier = Modifier.testTag("ensure_official_bihan_btn")
                                    ) {
                                        Icon(Icons.Default.Verified, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Activate Official BIHAN Verified Account")
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(verifications, key = { it.id }) { req ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${req.fullName} (@${req.username})", style = MaterialTheme.typography.titleSmall)
                                        Surface(
                                            color = BihanBlue.copy(alpha = 0.12f),
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(req.status, color = BihanBlue, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                    }
                                    Text("Category: ${req.category}", style = MaterialTheme.typography.bodySmall)
                                    Text(req.reason, style = MaterialTheme.typography.bodyMedium)
                                    if (!req.documentNote.isNullOrBlank()) {
                                        Text("Reference: ${req.documentNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { viewModel.adminReviewVerification(req.userId, true, "Approved by BIHAN Admin") },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = BihanEmerald)
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Approve Badge")
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.adminReviewVerification(req.userId, false, "Does not meet criteria yet") },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Reject")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(users, key = { it.userId }) { user ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        BihanAvatar(user.avatarUrl, user.displayName, size = 42.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                                if (user.verified) VerifiedBlueBadge(user.official, 15.dp)
                                            }
                                            Text("@${user.username} • ${if (user.suspended) "SUSPENDED" else "ACTIVE"}", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { viewModel.adminSetVerified(user.userId, !user.verified) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(if (user.verified) "Remove Badge" else "Grant Badge")
                                        }
                                        Button(
                                            onClick = { viewModel.adminSetUserSuspended(user.userId, !user.suspended) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (user.suspended) BihanEmerald else BihanRed
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(if (user.suspended) "Restore" else "Suspend")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(reports, key = { it.id }) { report ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${report.targetType} • ${report.status}", style = MaterialTheme.typography.labelLarge, color = BihanBlue)
                                    Text("Reason: ${report.reason}", style = MaterialTheme.typography.titleSmall)
                                    if (!report.details.isNullOrBlank()) {
                                        Text(report.details, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (report.status == "OPEN") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    if (report.targetType == "POST") {
                                                        viewModel.adminSetPostRemoved(report.targetId, true)
                                                    } else if (report.targetType == "USER") {
                                                        viewModel.adminSetUserSuspended(report.targetId, true)
                                                    }
                                                    viewModel.adminResolveReport(report.id, "RESOLVED")
                                                },
                                                modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.buttonColors(containerColor = BihanRed)
                                            ) { Text("Enforce & Resolve") }
                                            OutlinedButton(
                                                onClick = { viewModel.adminResolveReport(report.id, "DISMISSED") },
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Dismiss") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                4 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(posts, key = { it.id }) { post ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${post.authorName} • ${post.postType}", style = MaterialTheme.typography.titleSmall)
                                        Text(post.content.ifBlank { "[Media Post]" }, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                        Text(if (post.removed) "REMOVED" else "LIVE", style = MaterialTheme.typography.labelSmall, color = if (post.removed) BihanRed else BihanEmerald)
                                    }
                                    IconButton(onClick = { viewModel.adminSetPostRemoved(post.id, !post.removed) }) {
                                        Icon(
                                            imageVector = if (post.removed) Icons.Default.Restore else Icons.Default.Delete,
                                            contentDescription = if (post.removed) "Restore post" else "Remove post",
                                            tint = if (post.removed) BihanEmerald else BihanRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                5 -> {
                    var platformName by remember(settings) { mutableStateOf(settings?.platformName ?: "BIHAN") }
                    var tagline by remember(settings) { mutableStateOf(settings?.tagline ?: "Connecting People, Connecting the World.") }
                    var notice by remember(settings) { mutableStateOf(settings?.featuredNotice ?: "") }
                    var maintenance by remember(settings) { mutableStateOf(settings?.maintenanceMode ?: false) }
                    var allowReg by remember(settings) { mutableStateOf(settings?.allowNewRegistrations ?: true) }
                    var allowMedia by remember(settings) { mutableStateOf(settings?.allowMediaUploads ?: true) }

                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            OutlinedTextField(
                                value = platformName,
                                onValueChange = { platformName = it },
                                label = { Text("Platform Name") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = tagline,
                                onValueChange = { tagline = it },
                                label = { Text("Global Tagline") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = notice,
                                onValueChange = { notice = it },
                                label = { Text("Featured Feed Announcement (Optional)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Maintenance Mode")
                                Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Allow New Registrations")
                                Switch(checked = allowReg, onCheckedChange = { allowReg = it })
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Allow Media Uploads")
                                Switch(checked = allowMedia, onCheckedChange = { allowMedia = it })
                            }
                        }
                        item {
                            Button(
                                onClick = {
                                    viewModel.adminSaveSettings(platformName, tagline, maintenance, allowReg, allowMedia, notice)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Platform Settings")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = BihanBlue)
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
