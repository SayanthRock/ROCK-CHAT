package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocalPreferences
import com.example.core.MediaUtils
import com.example.core.NetworkConnectivityObserver
import com.example.core.PreferencesStore
import com.example.core.VoicePlaybackState
import com.example.core.VoiceRecorderManager
import com.example.core.VoiceRecordingState
import com.example.core.unwrapFirestoreError
import com.example.data.model.ChatFilter
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.MessageType
import com.example.data.model.OnlineState
import com.example.data.model.PendingAttachment
import com.example.data.model.PrivacyLastSeen
import com.example.data.model.ReplyTarget
import com.example.data.model.RockSticker
import com.example.data.model.ThemeMode
import com.example.data.model.TypingStatus
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.model.UserProfile
import com.example.data.repository.ChatRepository
import com.example.data.repository.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ChatWorkspaceViewModel(
    private val currentUid: String,
    private val appContext: Context,
    private val userRepository: UserRepository,
    private val chatRepository: ChatRepository,
    private val preferencesStore: PreferencesStore,
    connectivityObserver: NetworkConnectivityObserver
) : ViewModel() {

    private val voiceManager = VoiceRecorderManager(appContext)

    val isOnline: StateFlow<Boolean> = connectivityObserver.observeIsOnline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val localPrefs: StateFlow<LocalPreferences> = preferencesStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalPreferences())

    val recordingState: StateFlow<VoiceRecordingState> = voiceManager.recordingState
    val playbackState: StateFlow<VoicePlaybackState> = voiceManager.playbackState

    val accountState: StateFlow<UiState<UserAccount?>> = userRepository.observeAccount(currentUid)
        .map<UserAccount?, UiState<UserAccount?>> { account ->
            if (account != null) {
                viewModelScope.launch {
                    preferencesStore.syncFromCloud(
                        themeMode = ThemeMode.fromWire(account.themeMode),
                        language = account.language,
                        notificationsEnabled = account.notificationsEnabled,
                        readReceiptsEnabled = account.readReceiptsEnabled,
                        privacyLastSeen = PrivacyLastSeen.fromWire(account.privacyLastSeen)
                    )
                }
            }
            UiState.Success(account)
        }
        .catch { error ->
            val root = unwrapFirestoreError(error) ?: throw error
            emit(UiState.Error(root.message ?: "Unable to load account settings."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myProfileState: StateFlow<UiState<UserProfile?>> = userRepository.observeMyProfile(currentUid)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error) ?: throw error
            emit(UiState.Error(root.message ?: "Unable to load profile."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val profilesState: StateFlow<UiState<List<UserProfile>>> = userRepository.observeDiscoverableProfiles(currentUid)
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error) ?: throw error
            emit(UiState.Error(root.message ?: "Unable to load contacts."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<Conversation>>> = chatRepository.observeConversations(currentUid)
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error) ?: throw error
            emit(UiState.Error(root.message ?: "Unable to load conversations."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _selectedFilter = MutableStateFlow(ChatFilter.ALL)
    val selectedFilter: StateFlow<ChatFilter> = _selectedFilter.asStateFlow()

    private val _chatSearchQuery = MutableStateFlow("")
    val chatSearchQuery: StateFlow<String> = _chatSearchQuery.asStateFlow()

    private val _contactsSearchQuery = MutableStateFlow("")
    val contactsSearchQuery: StateFlow<String> = _contactsSearchQuery.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _inThreadSearchQuery = MutableStateFlow("")
    val inThreadSearchQuery: StateFlow<String> = _inThreadSearchQuery.asStateFlow()

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _replyTarget = MutableStateFlow<ReplyTarget?>(null)
    val replyTarget: StateFlow<ReplyTarget?> = _replyTarget.asStateFlow()

    private val _editingMessage = MutableStateFlow<ChatMessage?>(null)
    val editingMessage: StateFlow<ChatMessage?> = _editingMessage.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
    val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _forwardingMessage = MutableStateFlow<ChatMessage?>(null)
    val forwardingMessage: StateFlow<ChatMessage?> = _forwardingMessage.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                chatRepository.observeMessages(convId, currentUid)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreError(error) ?: throw error
                        emit(UiState.Error(root.message ?: "Unable to load messages."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val typingUsersState: StateFlow<List<TypingStatus>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                chatRepository.observeTyping(convId, currentUid)
                    .catch { error ->
                        if (unwrapFirestoreError(error) == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private var typingDebounceJob: Job? = null
    private var lastMarkedSignature: String = ""

    init {
        refreshCacheSize()
        viewModelScope.launch {
            userRepository.updatePresence(OnlineState.ONLINE)
        }
    }

    fun selectFilter(filter: ChatFilter) {
        _selectedFilter.value = filter
    }

    fun updateChatSearch(query: String) {
        _chatSearchQuery.value = query
    }

    fun updateContactsSearch(query: String) {
        _contactsSearchQuery.value = query
    }

    fun updateInThreadSearch(query: String) {
        _inThreadSearchQuery.value = query
    }

    fun selectConversation(conversationId: String?) {
        if (_activeConversationId.value != conversationId) {
            voiceManager.stopPlayback()
            voiceManager.cancelRecording()
            _replyTarget.value = null
            _editingMessage.value = null
            _pendingAttachment.value = null
            _inThreadSearchQuery.value = ""
            _composerText.value = ""
            lastMarkedSignature = ""
        }
        _activeConversationId.value = conversationId
    }

    fun openDirectChat(otherUid: String, onOpened: (String) -> Unit = {}) {
        viewModelScope.launch {
            val result = chatRepository.openOrCreateDirectConversation(otherUid)
            result.onSuccess { convId ->
                selectConversation(convId)
                onOpened(convId)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Could not open conversation.")
            }
        }
    }

    fun createGroup(
        title: String,
        description: String,
        memberUids: List<String>,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = chatRepository.createGroupConversation(title, description, memberUids)
            result.onSuccess { convId ->
                selectConversation(convId)
                _snackbarEvents.tryEmit("Group created.")
                onCreated(convId)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Could not create group.")
            }
        }
    }

    fun updateComposerText(value: String, activeConversation: Conversation?) {
        _composerText.value = value
        if (activeConversation == null) return
        val myName = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        typingDebounceJob?.cancel()
        typingDebounceJob = viewModelScope.launch {
            if (value.isNotBlank()) {
                chatRepository.setTypingStatus(activeConversation, myName, true)
                delay(2800L)
                chatRepository.setTypingStatus(activeConversation, myName, false)
            } else {
                chatRepository.setTypingStatus(activeConversation, myName, false)
            }
        }
    }

    fun startReply(message: ChatMessage) {
        _editingMessage.value = null
        val preview = when {
            message.deleted -> "Deleted message"
            message.text.isNotBlank() -> message.text
            message.type == MessageType.IMAGE.wireValue -> "Photo"
            message.type == MessageType.VOICE.wireValue -> "Voice message"
            message.type == MessageType.DOCUMENT.wireValue -> message.attachmentName.ifBlank { "Document" }
            message.type == MessageType.VIDEO.wireValue -> "Video"
            else -> "Message"
        }.take(120)
        _replyTarget.value = ReplyTarget(
            messageId = message.id,
            senderName = message.senderName,
            previewText = preview
        )
    }

    fun clearReply() {
        _replyTarget.value = null
    }

    fun startEdit(message: ChatMessage) {
        if (message.senderId != currentUid || message.deleted) return
        _replyTarget.value = null
        _pendingAttachment.value = null
        _editingMessage.value = message
        _composerText.value = message.text
    }

    fun clearEdit() {
        _editingMessage.value = null
        _composerText.value = ""
    }

    fun setForwardingMessage(message: ChatMessage?) {
        _forwardingMessage.value = message
    }

    fun forwardMessageTo(targetConversation: Conversation) {
        val msg = _forwardingMessage.value ?: return
        val myName = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        _forwardingMessage.value = null
        viewModelScope.launch {
            val attachment = if (msg.attachmentName.isNotBlank() || msg.attachmentData.isNotBlank()) {
                PendingAttachment(
                    type = MessageType.fromWire(msg.type),
                    name = msg.attachmentName,
                    mimeType = msg.attachmentMimeType,
                    sizeBytes = msg.attachmentSizeBytes,
                    encodedData = msg.attachmentData,
                    voiceDurationMs = msg.voiceDurationMs
                )
            } else null
            chatRepository.sendMessage(
                conversation = targetConversation,
                senderName = myName,
                text = msg.text,
                type = MessageType.fromWire(msg.type),
                attachment = attachment,
                forwardedFrom = msg.senderName
            ).onSuccess {
                _snackbarEvents.tryEmit("Message forwarded.")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Failed to forward message.")
            }
        }
    }

    fun attachMediaUri(uri: Uri, forcedType: MessageType? = null) {
        viewModelScope.launch {
            val result = MediaUtils.readDocumentAttachment(appContext, uri, forcedType)
            result.onSuccess { attachment ->
                _pendingAttachment.value = attachment
                if (attachment.encodedData.isEmpty() && attachment.type != MessageType.IMAGE) {
                    _snackbarEvents.tryEmit("Large file attached as metadata (350 KB inline limit without Firebase Storage).")
                }
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Could not load selected file.")
            }
        }
    }

    fun clearPendingAttachment() {
        _pendingAttachment.value = null
    }

    fun sendCurrentMessage(conversation: Conversation) {
        val editing = _editingMessage.value
        val text = _composerText.value.trim()
        val attachment = _pendingAttachment.value
        val reply = _replyTarget.value

        if (editing != null) {
            if (text.isEmpty()) return
            _isSending.value = true
            viewModelScope.launch {
                chatRepository.editMessage(conversation.id, editing.id, text)
                    .onSuccess {
                        _editingMessage.value = null
                        _composerText.value = ""
                    }
                    .onFailure { err ->
                        _snackbarEvents.tryEmit(err.message ?: "Failed to edit message.")
                    }
                _isSending.value = false
            }
            return
        }

        if (text.isEmpty() && attachment == null) return
        val myName = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        _isSending.value = true
        typingDebounceJob?.cancel()

        viewModelScope.launch {
            val result = chatRepository.sendMessage(
                conversation = conversation,
                senderName = myName,
                text = text,
                type = attachment?.type ?: MessageType.TEXT,
                attachment = attachment,
                replyTo = reply
            )
            result.onSuccess {
                _composerText.value = ""
                _pendingAttachment.value = null
                _replyTarget.value = null
                chatRepository.setTypingStatus(conversation, myName, false)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Failed to send message.")
            }
            _isSending.value = false
        }
    }

    fun sendSticker(conversation: Conversation, sticker: RockSticker) {
        val myName = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        viewModelScope.launch {
            chatRepository.sendMessage(
                conversation = conversation,
                senderName = myName,
                text = "${sticker.glyph}|${sticker.label}|${sticker.subtitle}",
                type = MessageType.STICKER
            ).onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Failed to send sticker.")
            }
        }
    }

    fun startVoiceRecording(conversation: Conversation) {
        voiceManager.startRecording(
            scope = viewModelScope,
            onMaxDurationReached = { stopAndSendVoiceRecording(conversation) }
        ).onFailure { err ->
            _snackbarEvents.tryEmit(err.message ?: "Microphone unavailable.")
        }
    }

    fun cancelVoiceRecording() {
        voiceManager.cancelRecording()
    }

    fun stopAndSendVoiceRecording(conversation: Conversation) {
        val myName = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        val clipResult = voiceManager.stopRecordingAndEncode()
        clipResult.onSuccess { clip ->
            val attachment = PendingAttachment(
                type = MessageType.VOICE,
                name = "Voice note",
                mimeType = "audio/mp4",
                sizeBytes = clip.sizeBytes,
                encodedData = clip.base64Audio,
                voiceDurationMs = clip.durationMs
            )
            viewModelScope.launch {
                chatRepository.sendMessage(
                    conversation = conversation,
                    senderName = myName,
                    text = "",
                    type = MessageType.VOICE,
                    attachment = attachment,
                    replyTo = _replyTarget.value
                ).onSuccess {
                    _replyTarget.value = null
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "Failed to send voice note.")
                }
            }
        }.onFailure { err ->
            _snackbarEvents.tryEmit(err.message ?: "Could not save voice recording.")
        }
    }

    fun toggleVoicePlayback(message: ChatMessage) {
        voiceManager.togglePlayVoice(
            scope = viewModelScope,
            messageId = message.id,
            base64Audio = message.attachmentData,
            fallbackDurationMs = message.voiceDurationMs
        ).onFailure { err ->
            _snackbarEvents.tryEmit(err.message ?: "Unable to play voice note.")
        }
    }

    fun toggleReaction(conversationId: String, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            chatRepository.toggleReaction(conversationId, message, emoji)
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "Could not add reaction.")
                }
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            chatRepository.softDeleteMessage(conversationId, messageId)
                .onSuccess { _snackbarEvents.tryEmit("Message deleted.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.message ?: "Could not delete message.") }
        }
    }

    fun markThreadReadIfNeeded(conversation: Conversation, messages: List<ChatMessage>) {
        val receiptsEnabled = localPrefs.value.readReceiptsEnabled
        val unread = if (receiptsEnabled) {
            messages.filter { currentUid !in it.readBy && it.senderId != currentUid }
        } else emptyList()
        val hasUnreadBadge = (conversation.unreadCounts[currentUid] ?: 0L) > 0L
        if (unread.isEmpty() && !hasUnreadBadge) return

        val signature = "${conversation.id}:${unread.lastOrNull()?.id}:$hasUnreadBadge"
        if (signature == lastMarkedSignature) return
        lastMarkedSignature = signature

        viewModelScope.launch {
            if (receiptsEnabled && unread.isNotEmpty()) {
                chatRepository.markMessagesRead(conversation, unread)
            } else if (hasUnreadBadge) {
                chatRepository.clearUnreadCount(conversation)
            }
        }
    }

    fun togglePin(conversation: Conversation) {
        viewModelScope.launch {
            chatRepository.togglePin(conversation)
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Action failed.") }
        }
    }

    fun toggleArchive(conversation: Conversation) {
        viewModelScope.launch {
            val archiving = currentUid !in conversation.archivedBy
            chatRepository.toggleArchive(conversation)
                .onSuccess {
                    _snackbarEvents.tryEmit(if (archiving) "Conversation archived." else "Unarchived.")
                }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Action failed.") }
        }
    }

    fun toggleMute(conversation: Conversation) {
        viewModelScope.launch {
            val muting = currentUid !in conversation.mutedBy
            chatRepository.toggleMute(conversation)
                .onSuccess {
                    _snackbarEvents.tryEmit(if (muting) "Notifications muted." else "Notifications unmuted.")
                }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Action failed.") }
        }
    }

    fun updateGroupInfo(conversationId: String, title: String, description: String) {
        viewModelScope.launch {
            chatRepository.updateGroupInfo(conversationId, title, description)
                .onSuccess { _snackbarEvents.tryEmit("Group updated.") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not update group.") }
        }
    }

    fun removeGroupMember(conversation: Conversation, memberUid: String) {
        viewModelScope.launch {
            chatRepository.removeGroupMember(conversation, memberUid)
                .onSuccess { _snackbarEvents.tryEmit("Member removed.") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not remove member.") }
        }
    }

    fun addGroupMember(conversation: Conversation, memberUid: String) {
        viewModelScope.launch {
            chatRepository.addGroupMember(conversation, memberUid)
                .onSuccess { _snackbarEvents.tryEmit("Member added.") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not add member.") }
        }
    }

    fun leaveGroup(conversation: Conversation, onLeft: () -> Unit = {}) {
        viewModelScope.launch {
            chatRepository.leaveGroup(conversation)
                .onSuccess {
                    selectConversation(null)
                    _snackbarEvents.tryEmit("You left the group.")
                    onLeft()
                }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not leave group.") }
        }
    }

    fun deleteConversation(conversationId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            chatRepository.deleteConversation(conversationId)
                .onSuccess {
                    if (_activeConversationId.value == conversationId) selectConversation(null)
                    _snackbarEvents.tryEmit("Conversation deleted.")
                    onDeleted()
                }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not delete conversation.") }
        }
    }

    fun saveProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarData: String? = null,
        coverData: String? = null,
        discoverable: Boolean = true,
        onSaved: () -> Unit = {}
    ) {
        _isSavingProfile.value = true
        viewModelScope.launch {
            userRepository.createOrUpdateProfile(
                displayName = displayName,
                username = username,
                bio = bio,
                avatarData = avatarData,
                coverData = coverData,
                discoverable = discoverable
            ).onSuccess {
                _snackbarEvents.tryEmit("Profile saved.")
                onSaved()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Could not save profile.")
            }
            _isSavingProfile.value = false
        }
    }

    fun saveProfileImage(uri: Uri, isCover: Boolean) {
        val current = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            MediaUtils.compressUriToDataUri(
                context = appContext,
                uri = uri,
                maxDimension = if (isCover) 960 else 512,
                maxBytes = MediaUtils.MAX_PROFILE_IMAGE_BYTES
            ).onSuccess { dataUri ->
                saveProfile(
                    displayName = current.displayName,
                    username = current.username,
                    bio = current.bio,
                    avatarData = if (isCover) null else dataUri,
                    coverData = if (isCover) dataUri else null,
                    discoverable = current.discoverable
                )
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Could not process image.")
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesStore.setThemeMode(mode)
            userRepository.updateAccountPreferences(themeMode = mode)
        }
    }

    fun setLanguage(language: String) {
        viewModelScope.launch {
            preferencesStore.setLanguage(language)
            userRepository.updateAccountPreferences(language = language)
            _snackbarEvents.tryEmit("Language set to $language.")
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setNotificationsEnabled(enabled)
            userRepository.updateAccountPreferences(notificationsEnabled = enabled)
        }
    }

    fun setReadReceiptsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setReadReceiptsEnabled(enabled)
            userRepository.updateAccountPreferences(readReceiptsEnabled = enabled)
        }
    }

    fun setPrivacyLastSeen(privacy: PrivacyLastSeen) {
        viewModelScope.launch {
            preferencesStore.setPrivacyLastSeen(privacy)
            userRepository.updateAccountPreferences(privacyLastSeen = privacy)
        }
    }

    fun setPresence(state: OnlineState) {
        viewModelScope.launch {
            userRepository.updatePresence(state)
        }
    }

    fun refreshCacheSize() {
        _cacheSizeBytes.value = MediaUtils.calculateCacheSizeBytes(appContext)
    }

    fun clearCache() {
        val cleared = MediaUtils.clearAppCache(appContext)
        _cacheSizeBytes.value = 0L
        _snackbarEvents.tryEmit("Cleared ${MediaUtils.formatFileSize(cleared)} of cache.")
    }

    fun resolveConversationTitle(conversation: Conversation, profiles: Map<String, UserProfile>): String {
        if (conversation.type == ConversationType.GROUP.wireValue) {
            return conversation.title.ifBlank { "Group Chat" }
        }
        val otherUid = conversation.memberUids.firstOrNull { it != currentUid }
        return otherUid?.let { profiles[it]?.displayName }?.takeIf { it.isNotBlank() } ?: "Rock Member"
    }

    fun resolveDirectPeer(conversation: Conversation, profiles: Map<String, UserProfile>): UserProfile? {
        if (conversation.type == ConversationType.GROUP.wireValue) return null
        val otherUid = conversation.memberUids.firstOrNull { it != currentUid } ?: return null
        return profiles[otherUid]
    }

    fun emitMessage(text: String) {
        _snackbarEvents.tryEmit(text)
    }

    suspend fun prepareSignOut() {
        voiceManager.release()
        userRepository.updatePresence(OnlineState.OFFLINE)
    }

    override fun onCleared() {
        super.onCleared()
        typingDebounceJob?.cancel()
        voiceManager.release()
    }
}
