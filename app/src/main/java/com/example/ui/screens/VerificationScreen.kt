package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.BihanStrings
import com.example.ui.theme.BihanBlue
import com.example.ui.theme.BihanEmerald
import com.example.ui.theme.BihanRed
import com.example.ui.viewmodel.BihanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerificationScreen(
    viewModel: BihanViewModel,
    strings: BihanStrings,
    onBack: () -> Unit
) {
    val profile by viewModel.myProfile.collectAsStateWithLifecycle()
    val existingReq by viewModel.myVerificationRequest.collectAsStateWithLifecycle()

    val categories = listOf("Creator", "Public Figure", "Journalist", "Organization", "Developer")
    var fullName by remember(profile) { mutableStateOf(profile?.displayName ?: "") }
    var category by remember { mutableStateOf(categories.first()) }
    var reason by remember { mutableStateOf("") }
    var docNote by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.verificationCenter) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = BihanBlue, modifier = Modifier.size(38.dp))
                    Column {
                        Text("BIHAN Blue Verification Badge", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Verified accounts display the authentic blue checkmark across posts, comments, reels, and search. Only authorized BIHAN admins can approve requests.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (profile?.verified == true) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BihanEmerald.copy(alpha = 0.12f)),
                    border = BorderStroke(1.dp, BihanEmerald),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = BihanBlue)
                        Column {
                            Text("Your profile is Verified!", style = MaterialTheme.typography.titleMedium)
                            Text("Your blue badge is active across BIHAN.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else {
                existingReq?.let { req ->
                    val statusColor = when (req.status) {
                        "APPROVED" -> BihanEmerald
                        "REJECTED" -> BihanRed
                        else -> BihanBlue
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, statusColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(color = statusColor.copy(alpha = 0.14f), shape = MaterialTheme.shapes.small) {
                                Text(
                                    text = "Application Status: ${req.status}",
                                    color = statusColor,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text("Category: ${req.category}", style = MaterialTheme.typography.bodyMedium)
                            Text("Reason: ${req.reason}", style = MaterialTheme.typography.bodySmall)
                            if (!req.reviewNote.isNullOrBlank()) {
                                Text("Admin Note: ${req.reviewNote}", style = MaterialTheme.typography.bodySmall, color = statusColor)
                            }
                        }
                    }
                }

                if (existingReq == null || existingReq?.status == "REJECTED") {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Legal / Public Full Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verification_name_input")
                    )

                    Text("Category", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        categories.take(3).forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        categories.drop(3).forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Why should this account be verified?") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verification_reason_input")
                    )

                    OutlinedTextField(
                        value = docNote,
                        onValueChange = { docNote = it },
                        label = { Text("Official link or identity reference (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { viewModel.submitVerification(fullName, category, reason, docNote) },
                        enabled = fullName.trim().length >= 2 && reason.trim().length >= 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("submit_verification_button")
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.submit)
                    }
                }
            }
        }
    }
}
