package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.MediaUtils
import com.example.data.model.ChatFilter
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.MessageType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.RockChatLogo
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalRockColors

@Composable
fun ChatListPane(
    currentUid: String,
    myProfile: UserProfile?,
    conversationsState: UiState<List<Conversation>>,
    profiles: Map<String, UserProfile>,
    selectedFilter: ChatFilter,
    showFilterChips: Boolean,
    searchQuery: String,
    activeConversationId: String?,
    onSelectFilter: (ChatFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onConversationClick: (Conversation) -> Unit,
    onNewChatClick: () -> Unit,
    onOpenProfileClick: () -> Unit,
    onTogglePin: (Conversation) -> Unit,
    onToggleArchive: (Conversation) -> Unit,
    onToggleMute: (Conversation) -> Unit,
    onDeleteConversation: (Conversation) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSearchBar by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    val rock = LocalRockColors.current

    val allConversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val unreadConversations = remember(allConversations, currentUid) {
        allConversations.filter { (it.unreadCounts[currentUid] ?: 0L) > 0L }
    }

    val filteredConversations = remember(allConversations, selectedFilter, searchQuery, profiles, currentUid) {
        allConversations.filter { conv ->
            val archived = currentUid in conv.archivedBy
            val matchesFilter = when (selectedFilter) {
                ChatFilter.ALL -> !archived
                ChatFilter.PERSONAL -> !archived && conv.type == ConversationType.DIRECT.wireValue
                ChatFilter.GROUPS -> !archived && conv.type == ConversationType.GROUP.wireValue
                ChatFilter.UNREAD -> !archived && (conv.unreadCounts[currentUid] ?: 0L) > 0L
                ChatFilter.ARCHIVED -> archived
            }
            if (!matchesFilter) return@filter false
            if (searchQuery.isBlank()) return@filter true
            val q = searchQuery.trim().lowercase()
            val title = resolveTitle(conv, profiles, currentUid).lowercase()
            title.contains(q) || conv.lastMessageText.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (showFilterChips) {
                    RockChatLogo(size = 34.dp)
                }
                Column {
                    Text(
                        text = if (showFilterChips) "ROCK CHAT" else "Conversations",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    if (showFilterChips && unreadConversations.isNotEmpty()) {
                        Text(
                            text = "${unreadConversations.size} unread",
                            style = MaterialTheme.typography.labelSmall,
                            color = rock.accentGlow
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        showSearchBar = !showSearchBar
                        if (!showSearchBar) onSearchChange("")
                    },
                    modifier = Modifier.testTag("chat_list_search_button")
                ) {
                    Icon(
                        imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.cd_search_messages),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showNotificationsDialog = true },
                    modifier = Modifier.testTag("chat_list_notifications_button")
                ) {
                    Box {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = stringResource(R.string.cd_notifications),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (unreadConversations.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onNewChatClick,
                    modifier = Modifier.testTag("new_conversation_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddComment,
                        contentDescription = stringResource(R.string.cd_new_chat),
                        tint = rock.accentGlow
                    )
                }
                if (showFilterChips) {
                    Box(
                        modifier = Modifier
                            .padding(start = 2.dp, end = 6.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenProfileClick)
                            .testTag("chat_list_profile_button")
                    ) {
                        UserAvatar(
                            name = myProfile?.displayName ?: "Me",
                            avatarData = myProfile?.avatarData ?: "",
                            size = 34.dp,
                            onlineState = myProfile?.onlineState
                        )
                    }
                }
            }
        }

        // Expandable Search Bar
        AnimatedVisibility(visible = showSearchBar || searchQuery.isNotBlank()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("chat_list_search_input")
            )
        }

        // Filter Chips (Phone / Compact mode)
        if (showFilterChips) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ChatFilter.entries) { filter ->
                    val selected = filter == selectedFilter
                    val badgeCount = if (filter == ChatFilter.UNREAD) unreadConversations.size else 0
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilter(filter) },
                        label = {
                            Text(
                                text = if (badgeCount > 0) "${filter.label} ($badgeCount)" else filter.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = rock.accentGlow,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        // Conversation List Content
        when (conversationsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                ErrorStateCard(
                    message = conversationsState.message,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxSize()
                )
            }
            is UiState.Success -> {
                if (filteredConversations.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = if (searchQuery.isNotBlank()) "No matches found" else "No ${selectedFilter.label.lowercase()} chats yet",
                        subtitle = if (selectedFilter == ChatFilter.ARCHIVED) {
                            "Archived conversations appear here."
                        } else {
                            "Start a direct conversation or create a group from Contacts."
                        },
                        actionLabel = if (selectedFilter != ChatFilter.ARCHIVED) "Start a chat" else null,
                        onAction = if (selectedFilter != ChatFilter.ARCHIVED) onNewChatClick else null,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 6.dp, horizontal = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredConversations, key = { it.id }) { conversation ->
                            val isSelected = conversation.id == activeConversationId
                            val isGroup = conversation.type == ConversationType.GROUP.wireValue
                            val peer = if (!isGroup) {
                                val otherUid = conversation.memberUids.firstOrNull { it != currentUid }
                                otherUid?.let { profiles[it] }
                            } else null
                            val title = resolveTitle(conversation, profiles, currentUid)
                            val unread = conversation.unreadCounts[currentUid] ?: 0L

                            ConversationRowCard(
                                conversation = conversation,
                                title = title,
                                avatarData = if (isGroup) conversation.avatarData else peer?.avatarData ?: "",
                                onlineState = peer?.onlineState,
                                isGroup = isGroup,
                                isSelected = isSelected,
                                isPinned = currentUid in conversation.pinnedBy,
                                isArchived = currentUid in conversation.archivedBy,
                                isMuted = currentUid in conversation.mutedBy,
                                isMineLast = conversation.lastMessageSenderId == currentUid &&
                                    conversation.lastMessageType != MessageType.SYSTEM.wireValue,
                                unreadCount = unread,
                                onClick = { onConversationClick(conversation) },
                                onTogglePin = { onTogglePin(conversation) },
                                onToggleArchive = { onToggleArchive(conversation) },
                                onToggleMute = { onToggleMute(conversation) },
                                onDelete = { onDeleteConversation(conversation) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text("Notifications") },
            text = {
                if (unreadConversations.isEmpty()) {
                    Text(
                        "You're all caught up. No unread messages right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        unreadConversations.take(6).forEach { conv ->
                            val count = conv.unreadCounts[currentUid] ?: 0L
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showNotificationsDialog = false
                                        onConversationClick(conv)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = resolveTitle(conv, profiles, currentUid),
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = conv.lastMessageText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun ConversationRowCard(
    conversation: Conversation,
    title: String,
    avatarData: String,
    onlineState: String?,
    isGroup: Boolean,
    isSelected: Boolean,
    isPinned: Boolean,
    isArchived: Boolean,
    isMuted: Boolean,
    isMineLast: Boolean,
    unreadCount: Long,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onToggleMute: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val rock = LocalRockColors.current
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.background
    }
    val borderStroke = if (isSelected) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    } else null

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("conversation_card_${conversation.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = title,
                avatarData = avatarData,
                size = 48.dp,
                isGroup = isGroup,
                onlineState = onlineState
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = MediaUtils.formatConversationTime(conversation.lastMessageAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unreadCount > 0L) rock.accentGlow else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        when (MessageType.fromWire(conversation.lastMessageType)) {
                            MessageType.IMAGE -> Icon(Icons.Rounded.Photo, null, tint = rock.accentGlow, modifier = Modifier.size(14.dp))
                            MessageType.VIDEO -> Icon(Icons.Rounded.Videocam, null, tint = rock.accentGlow, modifier = Modifier.size(14.dp))
                            MessageType.VOICE -> Icon(Icons.Rounded.GraphicEq, null, tint = rock.accentGlow, modifier = Modifier.size(14.dp))
                            MessageType.DOCUMENT -> Icon(Icons.Rounded.InsertDriveFile, null, tint = rock.accentGlow, modifier = Modifier.size(14.dp))
                            else -> if (isMineLast) {
                                Icon(Icons.Rounded.DoneAll, null, tint = rock.accentGlow.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            text = conversation.lastMessageText.ifBlank { "No messages yet" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isPinned) {
                            Icon(Icons.Rounded.PushPin, "Pinned", tint = rock.accentGlow, modifier = Modifier.size(14.dp))
                        }
                        if (isMuted) {
                            Icon(Icons.Outlined.NotificationsOff, "Muted", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        }
                        if (unreadCount > 0L) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("conversation_menu_${conversation.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Conversation actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isPinned) "Unpin" else "Pin") },
                        leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                        onClick = { menuExpanded = false; onTogglePin() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isMuted) "Unmute" else "Mute") },
                        leadingIcon = { Icon(Icons.Outlined.NotificationsOff, null) },
                        onClick = { menuExpanded = false; onToggleMute() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isArchived) "Unarchive" else "Archive") },
                        leadingIcon = { Icon(Icons.Outlined.Archive, null) },
                        onClick = { menuExpanded = false; onToggleArchive() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

fun resolveTitle(
    conversation: Conversation,
    profiles: Map<String, UserProfile>,
    currentUid: String
): String {
    if (conversation.type == ConversationType.GROUP.wireValue) {
        return conversation.title.ifBlank { "Group Chat" }
    }
    val otherUid = conversation.memberUids.firstOrNull { it != currentUid }
    return otherUid?.let { profiles[it]?.displayName }?.takeIf { it.isNotBlank() } ?: "Rock Member"
}
