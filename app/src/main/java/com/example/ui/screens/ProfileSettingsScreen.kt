package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalPreferences
import com.example.core.MediaUtils
import com.example.data.model.OnlineState
import com.example.data.model.PrivacyLastSeen
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.ui.components.RockGlassCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalRockColors

@Composable
fun ProfileSettingsScreen(
    email: String?,
    myProfile: UserProfile?,
    preferences: LocalPreferences,
    cacheSizeBytes: Long,
    isSavingProfile: Boolean,
    onPickProfileImage: (Uri, Boolean) -> Unit,
    onSaveProfile: (displayName: String, username: String, bio: String, discoverable: Boolean) -> Unit,
    onSetPresence: (OnlineState) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (String) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onReadReceiptsToggle: (Boolean) -> Unit,
    onPrivacyLastSeenChange: (PrivacyLastSeen) -> Unit,
    onClearCache: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rock = LocalRockColors.current
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickProfileImage(uri, false) }
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickProfileImage(uri, true) }

    val coverBitmap = remember(myProfile?.coverData) {
        MediaUtils.decodeBase64Bitmap(myProfile?.coverData)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Profile & Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Profile Card with Cover + Avatar
            RockGlassCard(shapeRadius = 26.dp, contentPadding = PaddingValues(0.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable {
                            coverPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("settings_cover_picker")
                ) {
                    if (coverBitmap != null) {
                        Image(
                            bitmap = coverBitmap.asImageBitmap(),
                            contentDescription = "Profile cover",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.AddAPhoto, null, tint = rock.accentGlow, modifier = Modifier.size(14.dp))
                            Text("Cover", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(36.dp))
                                .clickable {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("settings_avatar_picker")
                        ) {
                            UserAvatar(
                                name = myProfile?.displayName ?: "Rock Member",
                                avatarData = myProfile?.avatarData ?: "",
                                size = 66.dp,
                                onlineState = myProfile?.onlineState
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = myProfile?.displayName ?: "Rock Member",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "@${myProfile?.username ?: "member"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = rock.accentGlow
                            )
                            if (!email.isNullOrBlank()) {
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(
                            onClick = { showEditProfileDialog = true },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }

                    if (!myProfile?.bio.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = myProfile?.bio ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Presence Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OnlineState.entries.forEach { state ->
                            val selected = OnlineState.fromWire(myProfile?.onlineState) == state
                            FilterChip(
                                selected = selected,
                                onClick = { onSetPresence(state) },
                                label = { Text(state.label) },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }
            }

            // Appearance & Themes
            RockGlassCard(shapeRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                SectionHeader(Icons.Outlined.Palette, "Appearance & Themes")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = preferences.themeMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onThemeChange(mode) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelLarge) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("theme_chip_${mode.wireValue}")
                        )
                    }
                }
            }

            // Privacy & Security
            RockGlassCard(shapeRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                SectionHeader(Icons.Outlined.Lock, "Privacy & Security")
                Spacer(Modifier.height(10.dp))
                SettingsSwitchRow(
                    label = "Read receipts",
                    subtitle = "Send & view blue double-check marks",
                    checked = preferences.readReceiptsEnabled,
                    onCheckedChange = onReadReceiptsToggle
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))
                Text("Last seen visibility", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrivacyLastSeen.entries.forEach { opt ->
                        FilterChip(
                            selected = preferences.privacyLastSeen == opt,
                            onClick = { onPrivacyLastSeenChange(opt) },
                            label = { Text(opt.label) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.Security, null, tint = rock.accentGlow, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Authenticated via Google Sign-In. Private emails are strictly isolated in owner-only Firestore documents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Notifications, Language, Storage & Help
            RockGlassCard(shapeRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                SectionHeader(Icons.Outlined.Notifications, "Preferences")
                Spacer(Modifier.height(8.dp))
                SettingsSwitchRow(
                    label = "In-app notifications",
                    subtitle = "Highlight unread alerts & badge counts",
                    checked = preferences.notificationsEnabled,
                    onCheckedChange = onNotificationsToggle
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsActionRow(
                    icon = Icons.Outlined.Language,
                    label = "Language",
                    trailing = preferences.language,
                    onClick = { showLanguageDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsActionRow(
                    icon = Icons.Outlined.Storage,
                    label = "Storage & cache",
                    trailing = MediaUtils.formatFileSize(cacheSizeBytes),
                    onClick = onClearCache
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsActionRow(
                    icon = Icons.Outlined.CleaningServices,
                    label = "Clear media & audio cache",
                    trailing = "Clear",
                    onClick = onClearCache
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsActionRow(
                    icon = Icons.Outlined.HelpOutline,
                    label = "Help & support",
                    trailing = "v1.0",
                    onClick = { showHelpDialog = true }
                )
            }

            // Sign Out
            Button(
                onClick = { showSignOutConfirm = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.Outlined.Logout, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(18.dp))
        }
    }

    if (showEditProfileDialog) {
        var nameInput by remember { mutableStateOf(myProfile?.displayName ?: "") }
        var userInput by remember { mutableStateOf(myProfile?.username ?: "") }
        var bioInput by remember { mutableStateOf(myProfile?.bio ?: "") }
        var discoverable by remember { mutableStateOf(myProfile?.discoverable ?: true) }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(60) },
                        label = { Text("Display name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = userInput,
                        onValueChange = { userInput = MediaUtils.sanitizeUsername(it) },
                        label = { Text("Username") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { bioInput = it.take(240) },
                        label = { Text("Bio") },
                        maxLines = 3
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Discoverable", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = discoverable, onCheckedChange = { discoverable = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSavingProfile && nameInput.isNotBlank() && userInput.length >= 3,
                    onClick = {
                        onSaveProfile(nameInput.trim(), userInput.trim(), bioInput.trim(), discoverable)
                        showEditProfileDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showLanguageDialog) {
        val languages = listOf("English", "Español", "Français", "Deutsch", "हिन्दी", "മലയാളം")
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Choose Language") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    languages.forEach { lang ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (preferences.language == lang) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onLanguageChange(lang)
                                    showLanguageDialog = false
                                }
                        ) {
                            Text(lang, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("Close") }
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Rock Chat Help & Notes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "ROCK CHAT — Connect Beyond Limits (v1.0)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "Real-time chats, reactions, replies, editing, voice notes, documents, and themes are synced directly through Cloud Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Note: Media and voice clips up to 350 KB sync inline. Larger HD videos, Email/Password sign-in, and FCM background push require additional setup in the Firebase Console.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) { Text("Got it") }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign out of Rock Chat?") },
            text = { Text("Your conversations remain safely synced in Cloud Firestore.") },
            confirmButton = {
                TextButton(onClick = { showSignOutConfirm = false; onSignOut() }) {
                    Text("Sign Out", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = LocalRockColors.current.accentGlow, modifier = Modifier.size(18.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    label: String,
    trailing: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelMedium,
            color = LocalRockColors.current.accentGlow
        )
    }
}
