package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firestore.RememberedAccount
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.localization.AppLanguage
import com.example.localization.BihanStrings
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutUser
import com.example.ui.theme.BihanBlue
import com.example.ui.theme.BihanRed
import com.example.ui.viewmodel.BihanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: BihanViewModel,
    strings: BihanStrings,
    language: AppLanguage,
    rememberSession: Boolean,
    rememberedAccounts: List<RememberedAccount>,
    isAdmin: Boolean,
    onRememberSessionChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onOpenVerification: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profile by viewModel.myProfile.collectAsStateWithLifecycle()
    val privateInfo by viewModel.myPrivateInfo.collectAsStateWithLifecycle()
    val activeUsers by viewModel.activeUsers.collectAsStateWithLifecycle()

    var showBlockedDialog by remember { mutableStateOf(false) }
    var showSwitchDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settings) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Language Card
            item(key = "lang_card") {
                SettingsSectionCard(title = strings.languageSetting, icon = Icons.Default.Language) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = { viewModel.setLanguage(lang) },
                                label = { Text("${lang.label} (${lang.nativeLabel})") },
                                modifier = Modifier.testTag("settings_lang_${lang.code}")
                            )
                        }
                    }
                }
            }

            // Verification & Admin
            item(key = "verification_admin_card") {
                SettingsSectionCard(title = "BIHAN Identity & Governance", icon = Icons.Default.Verified) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenVerification)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(strings.verificationCenter, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (profile?.verified == true) "Verified Blue Badge Active" else "Submit verification application",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("Open", color = BihanBlue, style = MaterialTheme.typography.labelLarge)
                    }

                    if (isAdmin) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenAdmin)
                                .padding(vertical = 8.dp)
                                .testTag("settings_admin_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = BihanBlue)
                                Column {
                                    Text(strings.adminDashboard, style = MaterialTheme.typography.titleSmall)
                                    Text("Super Admin: BIR PUJARA", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text("Manage", color = BihanBlue, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Privacy & Security
            item(key = "privacy_card") {
                val p = profile
                SettingsSectionCard(title = strings.privacySetting, icon = Icons.Default.Lock) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.privateAccount, style = MaterialTheme.typography.titleSmall)
                            Text("Only followers & friends see private updates", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = p?.privateAccount == true,
                            onCheckedChange = { checked ->
                                if (p != null) {
                                    viewModel.updateProfile(
                                        p.displayName, p.username, p.bio, p.location,
                                        p.avatarUrl, p.coverUrl, checked
                                    ) {}
                                }
                            }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Remember Login Session", style = MaterialTheme.typography.titleSmall)
                            Text("Auto sign-in on next launch", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = rememberSession, onCheckedChange = onRememberSessionChange)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/security"))
                                context.startActivity(intent)
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = BihanBlue)
                            Column {
                                Text("Google Account Security & Password", style = MaterialTheme.typography.titleSmall)
                                Text("Manage password & 2FA via Google", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text("Open", color = BihanBlue, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Notification Preferences
            item(key = "notif_prefs_card") {
                val info = privateInfo ?: UserPrivateInfo()
                SettingsSectionCard(title = strings.notificationsSetting, icon = Icons.Default.Notifications) {
                    NotificationToggleRow("All Notifications", info.pushEnabled) { v ->
                        viewModel.updateNotificationPrefs(v, info.notifyLikes, info.notifyComments, info.notifyFollows, info.notifyMessages, info.notifyCalls)
                    }
                    NotificationToggleRow("Likes & Reactions", info.notifyLikes) { v ->
                        viewModel.updateNotificationPrefs(info.pushEnabled, v, info.notifyComments, info.notifyFollows, info.notifyMessages, info.notifyCalls)
                    }
                    NotificationToggleRow("Comments & Replies", info.notifyComments) { v ->
                        viewModel.updateNotificationPrefs(info.pushEnabled, info.notifyLikes, v, info.notifyFollows, info.notifyMessages, info.notifyCalls)
                    }
                    NotificationToggleRow("Followers & Friend Requests", info.notifyFollows) { v ->
                        viewModel.updateNotificationPrefs(info.pushEnabled, info.notifyLikes, info.notifyComments, v, info.notifyMessages, info.notifyCalls)
                    }
                    NotificationToggleRow("Direct Messages", info.notifyMessages) { v ->
                        viewModel.updateNotificationPrefs(info.pushEnabled, info.notifyLikes, info.notifyComments, info.notifyFollows, v, info.notifyCalls)
                    }
                    NotificationToggleRow("Incoming Calls", info.notifyCalls) { v ->
                        viewModel.updateNotificationPrefs(info.pushEnabled, info.notifyLikes, info.notifyComments, info.notifyFollows, info.notifyMessages, v)
                    }
                }
            }

            // Blocked & Account Switching
            item(key = "accounts_card") {
                val blockedCount = privateInfo?.blockedUids?.size ?: 0
                SettingsSectionCard(title = "Accounts & Safety", icon = Icons.Default.SwapHoriz) {
                    OutlinedButton(
                        onClick = { showBlockedDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("${strings.blockedAccounts} ($blockedCount)")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showSwitchDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_switch_account_btn")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.accountSwitching)
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            signOutUser(credentialManager, scope, onSignedOut)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BihanBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.logout)
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = BihanRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.deleteAccount)
                    }
                }
            }

            item(key = "footer_credit") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("BIHAN (बिहान) v1.0", style = MaterialTheme.typography.titleSmall, color = BihanBlue)
                    Text(strings.developerCredit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showBlockedDialog) {
        val blockedIds = privateInfo?.blockedUids.orEmpty()
        val usersById = activeUsers.associateBy { it.userId }
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            title = { Text(strings.blockedAccounts) },
            text = {
                if (blockedIds.isEmpty()) {
                    Text("You have not blocked any accounts.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        blockedIds.forEach { uid ->
                            val user: UserProfile? = usersById[uid]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(user?.displayName ?: uid, style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { viewModel.toggleBlockUser(uid) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlockedDialog = false }) { Text("Done") }
            }
        )
    }

    if (showSwitchDialog) {
        AlertDialog(
            onDismissRequest = { showSwitchDialog = false },
            title = { Text(strings.accountSwitching) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Choose another Google account on this device to switch your active BIHAN profile immediately.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    rememberedAccounts.forEach { acc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(acc.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(acc.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (acc.uid == viewModel.currentUserId) {
                                Text("Active", color = BihanBlue, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSwitchDialog = false
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {},
                            onAuthError = {},
                            scope = scope
                        )
                    }
                ) {
                    Text(strings.switchOrAddAccount)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSwitchDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deleteAccount) },
            text = {
                Text("This permanently deletes your BIHAN profile and private settings from Firestore and logs you out. This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAccount {
                            signOutUser(credentialManager, scope, onSignedOut)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BihanRed)
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = BihanBlue)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun NotificationToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
