package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ChatFilter
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineBanner
import com.example.ui.components.RockChatLogo
import com.example.ui.theme.LocalRockColors
import com.example.ui.viewmodel.ChatWorkspaceViewModel

private enum class WorkspaceTab { CHATS, CONTACTS, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveChatShell(
    currentUid: String,
    userEmail: String?,
    viewModel: ChatWorkspaceViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val profilesState by viewModel.profilesState.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val typingUsers by viewModel.typingUsersState.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val chatSearch by viewModel.chatSearchQuery.collectAsStateWithLifecycle()
    val contactsSearch by viewModel.contactsSearchQuery.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val inThreadSearch by viewModel.inThreadSearchQuery.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val replyTarget by viewModel.replyTarget.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    val forwardingMessage by viewModel.forwardingMessage.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val isSavingProfile by viewModel.isSavingProfile.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val recordingState by viewModel.recordingState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableStateOf(WorkspaceTab.CHATS) }
    var showRightInfo by remember { mutableStateOf(false) }

    val myProfile = (myProfileState as? UiState.Success)?.data
    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val profilesMap = remember(allProfiles) { allProfiles.associateBy { it.userId } }
    val allConversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val activeConversation = remember(allConversations, activeConvId) {
        allConversations.firstOrNull { it.id == activeConvId }
    }
    val activeMessages = (messagesState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            OfflineBanner(visible = !isOnline)

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isExpanded = maxWidth >= 840.dp
                val isMedium = maxWidth in 600.dp..839.dp
                val rock = LocalRockColors.current

                when {
                    isExpanded -> {
                        // THREE-COLUMN LUXURY DESKTOP/TABLET LAYOUT
                        Row(modifier = Modifier.fillMaxSize()) {
                            // LEFT: Brand & Filters Rail
                            Column(
                                modifier = Modifier
                                    .width(216.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        RockChatLogo(size = 34.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "ROCK CHAT",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    Spacer(Modifier.height(14.dp))

                                    RailMenuItem(Icons.Outlined.ChatBubbleOutline, "All Chats", currentTab == WorkspaceTab.CHATS && selectedFilter == ChatFilter.ALL) {
                                        currentTab = WorkspaceTab.CHATS; viewModel.selectFilter(ChatFilter.ALL)
                                    }
                                    RailMenuItem(Icons.Outlined.PersonOutline, "Personal", currentTab == WorkspaceTab.CHATS && selectedFilter == ChatFilter.PERSONAL) {
                                        currentTab = WorkspaceTab.CHATS; viewModel.selectFilter(ChatFilter.PERSONAL)
                                    }
                                    RailMenuItem(Icons.Outlined.Group, "Groups", currentTab == WorkspaceTab.CHATS && selectedFilter == ChatFilter.GROUPS) {
                                        currentTab = WorkspaceTab.CHATS; viewModel.selectFilter(ChatFilter.GROUPS)
                                    }
                                    RailMenuItem(Icons.Outlined.MarkChatUnread, "Unread", currentTab == WorkspaceTab.CHATS && selectedFilter == ChatFilter.UNREAD) {
                                        currentTab = WorkspaceTab.CHATS; viewModel.selectFilter(ChatFilter.UNREAD)
                                    }
                                    RailMenuItem(Icons.Outlined.Archive, "Archived", currentTab == WorkspaceTab.CHATS && selectedFilter == ChatFilter.ARCHIVED) {
                                        currentTab = WorkspaceTab.CHATS; viewModel.selectFilter(ChatFilter.ARCHIVED)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    Spacer(Modifier.height(8.dp))
                                    RailMenuItem(Icons.Outlined.PeopleOutline, "Contacts", currentTab == WorkspaceTab.CONTACTS) {
                                        currentTab = WorkspaceTab.CONTACTS
                                    }
                                    RailMenuItem(Icons.Outlined.Settings, "Settings", currentTab == WorkspaceTab.SETTINGS) {
                                        currentTab = WorkspaceTab.SETTINGS
                                    }
                                }
                            }
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                            // CENTER + RIGHT
                            when (currentTab) {
                                WorkspaceTab.CONTACTS -> ContactsScreen(
                                    currentUid = currentUid,
                                    profilesState = profilesState,
                                    searchQuery = contactsSearch,
                                    onSearchChange = viewModel::updateContactsSearch,
                                    onStartDirectChat = { uid ->
                                        viewModel.openDirectChat(uid) { currentTab = WorkspaceTab.CHATS }
                                    },
                                    onCreateGroup = { title, desc, members ->
                                        viewModel.createGroup(title, desc, members) { currentTab = WorkspaceTab.CHATS }
                                    },
                                    onRetry = {},
                                    modifier = Modifier.weight(1f)
                                )
                                WorkspaceTab.SETTINGS -> ProfileSettingsScreen(
                                    email = userEmail,
                                    myProfile = myProfile,
                                    preferences = localPrefs,
                                    cacheSizeBytes = cacheSizeBytes,
                                    isSavingProfile = isSavingProfile,
                                    onPickProfileImage = viewModel::saveProfileImage,
                                    onSaveProfile = { n, u, b, d -> viewModel.saveProfile(n, u, b, discoverable = d) },
                                    onSetPresence = viewModel::setPresence,
                                    onThemeChange = viewModel::setThemeMode,
                                    onLanguageChange = viewModel::setLanguage,
                                    onNotificationsToggle = viewModel::setNotificationsEnabled,
                                    onReadReceiptsToggle = viewModel::setReadReceiptsEnabled,
                                    onPrivacyLastSeenChange = viewModel::setPrivacyLastSeen,
                                    onClearCache = viewModel::clearCache,
                                    onSignOut = onSignOut,
                                    modifier = Modifier.weight(1f)
                                )
                                WorkspaceTab.CHATS -> {
                                    ChatListPane(
                                        currentUid = currentUid,
                                        myProfile = myProfile,
                                        conversationsState = conversationsState,
                                        profiles = profilesMap,
                                        selectedFilter = selectedFilter,
                                        showFilterChips = false,
                                        searchQuery = chatSearch,
                                        activeConversationId = activeConvId,
                                        onSelectFilter = viewModel::selectFilter,
                                        onSearchChange = viewModel::updateChatSearch,
                                        onConversationClick = { viewModel.selectConversation(it.id) },
                                        onNewChatClick = { currentTab = WorkspaceTab.CONTACTS },
                                        onOpenProfileClick = { currentTab = WorkspaceTab.SETTINGS },
                                        onTogglePin = viewModel::togglePin,
                                        onToggleArchive = viewModel::toggleArchive,
                                        onToggleMute = viewModel::toggleMute,
                                        onDeleteConversation = { viewModel.deleteConversation(it.id) },
                                        onRetry = {},
                                        modifier = Modifier.width(320.dp)
                                    )
                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                                    if (activeConversation != null) {
                                        ConversationPane(
                                            currentUid = currentUid,
                                            conversation = activeConversation,
                                            allConversations = allConversations,
                                            profiles = profilesMap,
                                            messagesState = messagesState,
                                            typingUsers = typingUsers,
                                            composerText = composerText,
                                            replyTarget = replyTarget,
                                            editingMessage = editingMessage,
                                            pendingAttachment = pendingAttachment,
                                            forwardingMessage = forwardingMessage,
                                            inThreadSearchQuery = inThreadSearch,
                                            isSending = isSending,
                                            recordingState = recordingState,
                                            playbackState = playbackState,
                                            showBackButton = false,
                                            onBack = { viewModel.selectConversation(null) },
                                            onOpenInfo = { showRightInfo = !showRightInfo },
                                            onSearchQueryChange = viewModel::updateInThreadSearch,
                                            onComposerTextChange = { viewModel.updateComposerText(it, activeConversation) },
                                            onSend = { viewModel.sendCurrentMessage(activeConversation) },
                                            onSendSticker = { viewModel.sendSticker(activeConversation, it) },
                                            onAttachUri = viewModel::attachMediaUri,
                                            onClearAttachment = viewModel::clearPendingAttachment,
                                            onClearReply = viewModel::clearReply,
                                            onClearEdit = viewModel::clearEdit,
                                            onStartReply = viewModel::startReply,
                                            onStartEdit = viewModel::startEdit,
                                            onDeleteMessage = { viewModel.deleteMessage(activeConversation.id, it.id) },
                                            onToggleReaction = { m, e -> viewModel.toggleReaction(activeConversation.id, m, e) },
                                            onOpenForward = viewModel::setForwardingMessage,
                                            onDismissForward = { viewModel.setForwardingMessage(null) },
                                            onForwardTo = viewModel::forwardMessageTo,
                                            onStartRecording = { viewModel.startVoiceRecording(activeConversation) },
                                            onStopAndSendRecording = { viewModel.stopAndSendVoiceRecording(activeConversation) },
                                            onCancelRecording = viewModel::cancelVoiceRecording,
                                            onToggleVoicePlay = viewModel::toggleVoicePlayback,
                                            onMarkRead = { viewModel.markThreadReadIfNeeded(activeConversation, it) },
                                            onShowMessage = viewModel::emitMessage,
                                            onRetry = {},
                                            modifier = Modifier.weight(1f)
                                        )

                                        AnimatedVisibility(visible = showRightInfo) {
                                            Row {
                                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                                                ConversationInfoPane(
                                                    currentUid = currentUid,
                                                    conversation = activeConversation,
                                                    profiles = profilesMap,
                                                    allProfiles = allProfiles,
                                                    messages = activeMessages,
                                                    onClose = { showRightInfo = false },
                                                    onTogglePin = { viewModel.togglePin(activeConversation) },
                                                    onToggleMute = { viewModel.toggleMute(activeConversation) },
                                                    onToggleArchive = { viewModel.toggleArchive(activeConversation) },
                                                    onUpdateGroupInfo = { t, d -> viewModel.updateGroupInfo(activeConversation.id, t, d) },
                                                    onAddMember = { viewModel.addGroupMember(activeConversation, it) },
                                                    onRemoveMember = { viewModel.removeGroupMember(activeConversation, it) },
                                                    onLeaveGroup = { viewModel.leaveGroup(activeConversation) },
                                                    onDeleteConversation = { viewModel.deleteConversation(activeConversation.id) },
                                                    modifier = Modifier.width(300.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            EmptyStateCard(
                                                icon = Icons.Outlined.ChatBubbleOutline,
                                                title = "Select a conversation",
                                                subtitle = "Choose a chat on the left or start a new one in Contacts."
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    isMedium -> {
                        // TABLET TWO-COLUMN LAYOUT WITH NAVIGATION RAIL
                        Row(modifier = Modifier.fillMaxSize()) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                Spacer(Modifier.height(10.dp))
                                RockChatLogo(size = 32.dp)
                                Spacer(Modifier.height(18.dp))
                                NavigationRailItem(
                                    selected = currentTab == WorkspaceTab.CHATS,
                                    onClick = { currentTab = WorkspaceTab.CHATS },
                                    icon = { Icon(if (currentTab == WorkspaceTab.CHATS) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline, null) },
                                    label = { Text("Chats") }
                                )
                                NavigationRailItem(
                                    selected = currentTab == WorkspaceTab.CONTACTS,
                                    onClick = { currentTab = WorkspaceTab.CONTACTS },
                                    icon = { Icon(if (currentTab == WorkspaceTab.CONTACTS) Icons.Rounded.People else Icons.Outlined.PeopleOutline, null) },
                                    label = { Text("Contacts") }
                                )
                                NavigationRailItem(
                                    selected = currentTab == WorkspaceTab.SETTINGS,
                                    onClick = { currentTab = WorkspaceTab.SETTINGS },
                                    icon = { Icon(if (currentTab == WorkspaceTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings, null) },
                                    label = { Text("Settings") }
                                )
                            }
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                            when (currentTab) {
                                WorkspaceTab.CONTACTS -> ContactsScreen(
                                    currentUid = currentUid,
                                    profilesState = profilesState,
                                    searchQuery = contactsSearch,
                                    onSearchChange = viewModel::updateContactsSearch,
                                    onStartDirectChat = { uid -> viewModel.openDirectChat(uid) { currentTab = WorkspaceTab.CHATS } },
                                    onCreateGroup = { t, d, m -> viewModel.createGroup(t, d, m) { currentTab = WorkspaceTab.CHATS } },
                                    onRetry = {},
                                    modifier = Modifier.weight(1f)
                                )
                                WorkspaceTab.SETTINGS -> ProfileSettingsScreen(
                                    email = userEmail,
                                    myProfile = myProfile,
                                    preferences = localPrefs,
                                    cacheSizeBytes = cacheSizeBytes,
                                    isSavingProfile = isSavingProfile,
                                    onPickProfileImage = viewModel::saveProfileImage,
                                    onSaveProfile = { n, u, b, d -> viewModel.saveProfile(n, u, b, discoverable = d) },
                                    onSetPresence = viewModel::setPresence,
                                    onThemeChange = viewModel::setThemeMode,
                                    onLanguageChange = viewModel::setLanguage,
                                    onNotificationsToggle = viewModel::setNotificationsEnabled,
                                    onReadReceiptsToggle = viewModel::setReadReceiptsEnabled,
                                    onPrivacyLastSeenChange = viewModel::setPrivacyLastSeen,
                                    onClearCache = viewModel::clearCache,
                                    onSignOut = onSignOut,
                                    modifier = Modifier.weight(1f)
                                )
                                WorkspaceTab.CHATS -> {
                                    ChatListPane(
                                        currentUid = currentUid,
                                        myProfile = myProfile,
                                        conversationsState = conversationsState,
                                        profiles = profilesMap,
                                        selectedFilter = selectedFilter,
                                        showFilterChips = true,
                                        searchQuery = chatSearch,
                                        activeConversationId = activeConvId,
                                        onSelectFilter = viewModel::selectFilter,
                                        onSearchChange = viewModel::updateChatSearch,
                                        onConversationClick = { viewModel.selectConversation(it.id) },
                                        onNewChatClick = { currentTab = WorkspaceTab.CONTACTS },
                                        onOpenProfileClick = { currentTab = WorkspaceTab.SETTINGS },
                                        onTogglePin = viewModel::togglePin,
                                        onToggleArchive = viewModel::toggleArchive,
                                        onToggleMute = viewModel::toggleMute,
                                        onDeleteConversation = { viewModel.deleteConversation(it.id) },
                                        onRetry = {},
                                        modifier = Modifier.width(290.dp)
                                    )
                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                                    if (activeConversation != null) {
                                        ConversationPane(
                                            currentUid = currentUid,
                                            conversation = activeConversation,
                                            allConversations = allConversations,
                                            profiles = profilesMap,
                                            messagesState = messagesState,
                                            typingUsers = typingUsers,
                                            composerText = composerText,
                                            replyTarget = replyTarget,
                                            editingMessage = editingMessage,
                                            pendingAttachment = pendingAttachment,
                                            forwardingMessage = forwardingMessage,
                                            inThreadSearchQuery = inThreadSearch,
                                            isSending = isSending,
                                            recordingState = recordingState,
                                            playbackState = playbackState,
                                            showBackButton = false,
                                            onBack = { viewModel.selectConversation(null) },
                                            onOpenInfo = { showRightInfo = true },
                                            onSearchQueryChange = viewModel::updateInThreadSearch,
                                            onComposerTextChange = { viewModel.updateComposerText(it, activeConversation) },
                                            onSend = { viewModel.sendCurrentMessage(activeConversation) },
                                            onSendSticker = { viewModel.sendSticker(activeConversation, it) },
                                            onAttachUri = viewModel::attachMediaUri,
                                            onClearAttachment = viewModel::clearPendingAttachment,
                                            onClearReply = viewModel::clearReply,
                                            onClearEdit = viewModel::clearEdit,
                                            onStartReply = viewModel::startReply,
                                            onStartEdit = viewModel::startEdit,
                                            onDeleteMessage = { viewModel.deleteMessage(activeConversation.id, it.id) },
                                            onToggleReaction = { m, e -> viewModel.toggleReaction(activeConversation.id, m, e) },
                                            onOpenForward = viewModel::setForwardingMessage,
                                            onDismissForward = { viewModel.setForwardingMessage(null) },
                                            onForwardTo = viewModel::forwardMessageTo,
                                            onStartRecording = { viewModel.startVoiceRecording(activeConversation) },
                                            onStopAndSendRecording = { viewModel.stopAndSendVoiceRecording(activeConversation) },
                                            onCancelRecording = viewModel::cancelVoiceRecording,
                                            onToggleVoicePlay = viewModel::toggleVoicePlayback,
                                            onMarkRead = { viewModel.markThreadReadIfNeeded(activeConversation, it) },
                                            onShowMessage = viewModel::emitMessage,
                                            onRetry = {},
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                            EmptyStateCard(
                                                icon = Icons.Outlined.ChatBubbleOutline,
                                                title = "Select a chat",
                                                subtitle = "Pick a conversation to read and reply."
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (showRightInfo && activeConversation != null) {
                            ModalBottomSheet(onDismissRequest = { showRightInfo = false }) {
                                Box(Modifier.height(520.dp)) {
                                    ConversationInfoPane(
                                        currentUid = currentUid,
                                        conversation = activeConversation,
                                        profiles = profilesMap,
                                        allProfiles = allProfiles,
                                        messages = activeMessages,
                                        onClose = { showRightInfo = false },
                                        onTogglePin = { viewModel.togglePin(activeConversation) },
                                        onToggleMute = { viewModel.toggleMute(activeConversation) },
                                        onToggleArchive = { viewModel.toggleArchive(activeConversation) },
                                        onUpdateGroupInfo = { t, d -> viewModel.updateGroupInfo(activeConversation.id, t, d) },
                                        onAddMember = { viewModel.addGroupMember(activeConversation, it) },
                                        onRemoveMember = { viewModel.removeGroupMember(activeConversation, it) },
                                        onLeaveGroup = { viewModel.leaveGroup(activeConversation); showRightInfo = false },
                                        onDeleteConversation = { viewModel.deleteConversation(activeConversation.id); showRightInfo = false }
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        // COMPACT PHONE LAYOUT
                        if (activeConversation != null && currentTab == WorkspaceTab.CHATS) {
                            BackHandler { viewModel.selectConversation(null) }
                            ConversationPane(
                                currentUid = currentUid,
                                conversation = activeConversation,
                                allConversations = allConversations,
                                profiles = profilesMap,
                                messagesState = messagesState,
                                typingUsers = typingUsers,
                                composerText = composerText,
                                replyTarget = replyTarget,
                                editingMessage = editingMessage,
                                pendingAttachment = pendingAttachment,
                                forwardingMessage = forwardingMessage,
                                inThreadSearchQuery = inThreadSearch,
                                isSending = isSending,
                                recordingState = recordingState,
                                playbackState = playbackState,
                                showBackButton = true,
                                onBack = { viewModel.selectConversation(null) },
                                onOpenInfo = { showRightInfo = true },
                                onSearchQueryChange = viewModel::updateInThreadSearch,
                                onComposerTextChange = { viewModel.updateComposerText(it, activeConversation) },
                                onSend = { viewModel.sendCurrentMessage(activeConversation) },
                                onSendSticker = { viewModel.sendSticker(activeConversation, it) },
                                onAttachUri = viewModel::attachMediaUri,
                                onClearAttachment = viewModel::clearPendingAttachment,
                                onClearReply = viewModel::clearReply,
                                onClearEdit = viewModel::clearEdit,
                                onStartReply = viewModel::startReply,
                                onStartEdit = viewModel::startEdit,
                                onDeleteMessage = { viewModel.deleteMessage(activeConversation.id, it.id) },
                                onToggleReaction = { m, e -> viewModel.toggleReaction(activeConversation.id, m, e) },
                                onOpenForward = viewModel::setForwardingMessage,
                                onDismissForward = { viewModel.setForwardingMessage(null) },
                                onForwardTo = viewModel::forwardMessageTo,
                                onStartRecording = { viewModel.startVoiceRecording(activeConversation) },
                                onStopAndSendRecording = { viewModel.stopAndSendVoiceRecording(activeConversation) },
                                onCancelRecording = viewModel::cancelVoiceRecording,
                                onToggleVoicePlay = viewModel::toggleVoicePlayback,
                                onMarkRead = { viewModel.markThreadReadIfNeeded(activeConversation, it) },
                                onShowMessage = viewModel::emitMessage,
                                onRetry = {},
                                modifier = Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            )

                            if (showRightInfo) {
                                ModalBottomSheet(onDismissRequest = { showRightInfo = false }) {
                                    Box(Modifier.height(520.dp)) {
                                        ConversationInfoPane(
                                            currentUid = currentUid,
                                            conversation = activeConversation,
                                            profiles = profilesMap,
                                            allProfiles = allProfiles,
                                            messages = activeMessages,
                                            onClose = { showRightInfo = false },
                                            onTogglePin = { viewModel.togglePin(activeConversation) },
                                            onToggleMute = { viewModel.toggleMute(activeConversation) },
                                            onToggleArchive = { viewModel.toggleArchive(activeConversation) },
                                            onUpdateGroupInfo = { t, d -> viewModel.updateGroupInfo(activeConversation.id, t, d) },
                                            onAddMember = { viewModel.addGroupMember(activeConversation, it) },
                                            onRemoveMember = { viewModel.removeGroupMember(activeConversation, it) },
                                            onLeaveGroup = { viewModel.leaveGroup(activeConversation); showRightInfo = false },
                                            onDeleteConversation = { viewModel.deleteConversation(activeConversation.id); showRightInfo = false }
                                        )
                                    }
                                }
                            }
                        } else {
                            if (currentTab != WorkspaceTab.CHATS) {
                                BackHandler { currentTab = WorkspaceTab.CHATS }
                            }
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    when (currentTab) {
                                        WorkspaceTab.CHATS -> ChatListPane(
                                            currentUid = currentUid,
                                            myProfile = myProfile,
                                            conversationsState = conversationsState,
                                            profiles = profilesMap,
                                            selectedFilter = selectedFilter,
                                            showFilterChips = true,
                                            searchQuery = chatSearch,
                                            activeConversationId = activeConvId,
                                            onSelectFilter = viewModel::selectFilter,
                                            onSearchChange = viewModel::updateChatSearch,
                                            onConversationClick = { viewModel.selectConversation(it.id) },
                                            onNewChatClick = { currentTab = WorkspaceTab.CONTACTS },
                                            onOpenProfileClick = { currentTab = WorkspaceTab.SETTINGS },
                                            onTogglePin = viewModel::togglePin,
                                            onToggleArchive = viewModel::toggleArchive,
                                            onToggleMute = viewModel::toggleMute,
                                            onDeleteConversation = { viewModel.deleteConversation(it.id) },
                                            onRetry = {}
                                        )
                                        WorkspaceTab.CONTACTS -> ContactsScreen(
                                            currentUid = currentUid,
                                            profilesState = profilesState,
                                            searchQuery = contactsSearch,
                                            onSearchChange = viewModel::updateContactsSearch,
                                            onStartDirectChat = { uid ->
                                                viewModel.openDirectChat(uid) { currentTab = WorkspaceTab.CHATS }
                                            },
                                            onCreateGroup = { t, d, m ->
                                                viewModel.createGroup(t, d, m) { currentTab = WorkspaceTab.CHATS }
                                            },
                                            onRetry = {}
                                        )
                                        WorkspaceTab.SETTINGS -> ProfileSettingsScreen(
                                            email = userEmail,
                                            myProfile = myProfile,
                                            preferences = localPrefs,
                                            cacheSizeBytes = cacheSizeBytes,
                                            isSavingProfile = isSavingProfile,
                                            onPickProfileImage = viewModel::saveProfileImage,
                                            onSaveProfile = { n, u, b, d -> viewModel.saveProfile(n, u, b, discoverable = d) },
                                            onSetPresence = viewModel::setPresence,
                                            onThemeChange = viewModel::setThemeMode,
                                            onLanguageChange = viewModel::setLanguage,
                                            onNotificationsToggle = viewModel::setNotificationsEnabled,
                                            onReadReceiptsToggle = viewModel::setReadReceiptsEnabled,
                                            onPrivacyLastSeenChange = viewModel::setPrivacyLastSeen,
                                            onClearCache = viewModel::clearCache,
                                            onSignOut = onSignOut
                                        )
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                                NavigationBar(
                                    containerColor = rock.glassSurface,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    NavigationBarItem(
                                        selected = currentTab == WorkspaceTab.CHATS,
                                        onClick = { currentTab = WorkspaceTab.CHATS },
                                        icon = {
                                            Icon(
                                                imageVector = if (currentTab == WorkspaceTab.CHATS) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                                                contentDescription = null
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_chats)) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = rock.accentGlow,
                                            selectedTextColor = rock.accentGlow,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag("nav_tab_chats")
                                    )
                                    NavigationBarItem(
                                        selected = currentTab == WorkspaceTab.CONTACTS,
                                        onClick = { currentTab = WorkspaceTab.CONTACTS },
                                        icon = {
                                            Icon(
                                                imageVector = if (currentTab == WorkspaceTab.CONTACTS) Icons.Rounded.People else Icons.Outlined.PeopleOutline,
                                                contentDescription = null
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_contacts)) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = rock.accentGlow,
                                            selectedTextColor = rock.accentGlow,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag("nav_tab_contacts")
                                    )
                                    NavigationBarItem(
                                        selected = currentTab == WorkspaceTab.SETTINGS,
                                        onClick = { currentTab = WorkspaceTab.SETTINGS },
                                        icon = {
                                            Icon(
                                                imageVector = if (currentTab == WorkspaceTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                                contentDescription = null
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_settings)) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = rock.accentGlow,
                                            selectedTextColor = rock.accentGlow,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag("nav_tab_settings")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RailMenuItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val rock = LocalRockColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surface,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) rock.accentGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) rock.accentGlow else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
