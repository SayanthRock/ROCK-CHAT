package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExitToApp
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.MediaUtils
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.MessageType
import com.example.data.model.UserProfile
import com.example.ui.components.RockGlassCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalRockColors

@Composable
fun ConversationInfoPane(
    currentUid: String,
    conversation: Conversation,
    profiles: Map<String, UserProfile>,
    allProfiles: List<UserProfile>,
    messages: List<ChatMessage>,
    onClose: (() -> Unit)? = null,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleArchive: () -> Unit,
    onUpdateGroupInfo: (String, String) -> Unit,
    onAddMember: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteConversation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rock = LocalRockColors.current
    val isGroup = conversation.type == ConversationType.GROUP.wireValue
    val isAdmin = currentUid in conversation.adminUids
    val peer = remember(conversation, profiles, currentUid) {
        if (isGroup) null else conversation.memberUids.firstOrNull { it != currentUid }?.let { profiles[it] }
    }
    val title = remember(conversation, profiles, currentUid) {
        resolveTitle(conversation, profiles, currentUid)
    }

    val mediaMessages = remember(messages) {
        messages.filter { !it.deleted && it.type == MessageType.IMAGE.wireValue && it.attachmentData.isNotBlank() }
    }
    val fileMessages = remember(messages) {
        messages.filter {
            !it.deleted && (it.type == MessageType.DOCUMENT.wireValue || it.type == MessageType.VIDEO.wireValue)
        }
    }

    var showEditGroup by remember { mutableStateOf(false) }
    var showAddMember by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isGroup) "Group Info" else "Contact Info",
                style = MaterialTheme.typography.titleLarge
            )
            if (onClose != null) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("info_close_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close info")
                }
            }
        }

        // Identity Card
        RockGlassCard(
            shapeRadius = 22.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    name = title,
                    avatarData = if (isGroup) conversation.avatarData else peer?.avatarData ?: "",
                    size = 76.dp,
                    isGroup = isGroup,
                    onlineState = peer?.onlineState
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isGroup) {
                        "${conversation.memberUids.size} members"
                    } else {
                        "@${peer?.username ?: "member"}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = rock.accentGlow
                )
                val bio = if (isGroup) conversation.description else peer?.bio.orEmpty()
                if (bio.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = bio,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isGroup && isAdmin) {
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { showEditGroup = true }) {
                        Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit group details")
                    }
                }
            }
        }

        // Chat Settings Toggles
        RockGlassCard(shapeRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
            InfoToggleRow(Icons.Outlined.PushPin, "Pinned", currentUid in conversation.pinnedBy) { onTogglePin() }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            InfoToggleRow(Icons.Outlined.NotificationsOff, "Mute notifications", currentUid in conversation.mutedBy) { onToggleMute() }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            InfoToggleRow(Icons.Outlined.Archive, "Archived", currentUid in conversation.archivedBy) { onToggleArchive() }
        }

        // Group Members
        if (isGroup) {
            RockGlassCard(shapeRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Members", style = MaterialTheme.typography.titleSmall)
                    if (isAdmin) {
                        IconButton(onClick = { showAddMember = true }) {
                            Icon(Icons.Outlined.PersonAdd, "Add member", tint = rock.accentGlow)
                        }
                    }
                }
                conversation.memberUids.forEach { uid ->
                    val member = profiles[uid]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = member?.displayName ?: "Member",
                            avatarData = member?.avatarData ?: "",
                            size = 36.dp,
                            onlineState = member?.onlineState
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uid == currentUid) "${member?.displayName ?: "You"} (You)" else member?.displayName ?: "Member",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (uid in conversation.adminUids) {
                                Text("Admin", style = MaterialTheme.typography.labelSmall, color = rock.accentGlow)
                            }
                        }
                        if (isAdmin && uid != currentUid) {
                            IconButton(onClick = { onRemoveMember(uid) }) {
                                Icon(Icons.Outlined.PersonRemove, "Remove member", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // Shared Media
        RockGlassCard(shapeRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
            Text("Shared Media (${mediaMessages.size})", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(10.dp))
            if (mediaMessages.isEmpty()) {
                Text(
                    "No photos shared yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                mediaMessages.take(6).chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { media ->
                            val bmp = remember(media.attachmentData) { MediaUtils.decodeBase64Bitmap(media.attachmentData) }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = media.attachmentName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        // Shared Files
        RockGlassCard(shapeRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
            Text("Shared Files (${fileMessages.size})", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            if (fileMessages.isEmpty()) {
                Text(
                    "No files shared yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                fileMessages.take(8).forEach { file ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.InsertDriveFile, null, tint = rock.accentGlow, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.attachmentName.ifBlank { "Document" }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(MediaUtils.formatFileSize(file.attachmentSizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Danger Actions
        if (isGroup) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onLeaveGroup)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.ExitToApp, null, tint = MaterialTheme.colorScheme.error)
                    Text("Leave group", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (!isGroup || isAdmin) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showDeleteConfirm = true }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                    Text("Delete conversation", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showEditGroup) {
        var titleInput by remember { mutableStateOf(conversation.title) }
        var descInput by remember { mutableStateOf(conversation.description) }
        AlertDialog(
            onDismissRequest = { showEditGroup = false },
            title = { Text("Edit group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it.take(80) },
                        label = { Text("Group name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it.take(300) },
                        label = { Text("Description") },
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (titleInput.isNotBlank()) {
                            onUpdateGroupInfo(titleInput.trim(), descInput.trim())
                            showEditGroup = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditGroup = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddMember) {
        val candidates = allProfiles.filter { it.userId !in conversation.memberUids }
        AlertDialog(
            onDismissRequest = { showAddMember = false },
            title = { Text("Add member") },
            text = {
                if (candidates.isEmpty()) {
                    Text("Everyone discoverable is already in this group.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        candidates.take(12).forEach { candidate ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddMember(candidate.userId)
                                        showAddMember = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(candidate.displayName, candidate.avatarData, 34.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(candidate.displayName, style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddMember = false }) { Text("Close") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete conversation?") },
            text = { Text("This removes the conversation record from Rock Chat.") },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; onDeleteConversation() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun InfoToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
