package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.MediaUtils
import com.example.core.VoicePlaybackState
import com.example.core.VoiceRecordingState
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.MessageType
import com.example.data.model.PendingAttachment
import com.example.data.model.ReplyTarget
import com.example.data.model.RockSticker
import com.example.data.model.RockStickers
import com.example.data.model.TypingStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmojiStickerPickerPanel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.MessageStatusTicks
import com.example.ui.components.TypingDotsIndicator
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalRockColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationPane(
    currentUid: String,
    conversation: Conversation,
    allConversations: List<Conversation>,
    profiles: Map<String, UserProfile>,
    messagesState: UiState<List<ChatMessage>>,
    typingUsers: List<TypingStatus>,
    composerText: String,
    replyTarget: ReplyTarget?,
    editingMessage: ChatMessage?,
    pendingAttachment: PendingAttachment?,
    forwardingMessage: ChatMessage?,
    inThreadSearchQuery: String,
    isSending: Boolean,
    recordingState: VoiceRecordingState,
    playbackState: VoicePlaybackState,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpenInfo: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onComposerTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onSendSticker: (RockSticker) -> Unit,
    onAttachUri: (Uri, MessageType?) -> Unit,
    onClearAttachment: () -> Unit,
    onClearReply: () -> Unit,
    onClearEdit: () -> Unit,
    onStartReply: (ChatMessage) -> Unit,
    onStartEdit: (ChatMessage) -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit,
    onToggleReaction: (ChatMessage, String) -> Unit,
    onOpenForward: (ChatMessage) -> Unit,
    onDismissForward: () -> Unit,
    onForwardTo: (Conversation) -> Unit,
    onStartRecording: () -> Unit,
    onStopAndSendRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onToggleVoicePlay: (ChatMessage) -> Unit,
    onMarkRead: (List<ChatMessage>) -> Unit,
    onShowMessage: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val rock = LocalRockColors.current
    val listState = rememberLazyListState()

    var showSearch by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }

    val isGroup = conversation.type == ConversationType.GROUP.wireValue
    val peer = remember(conversation, profiles, currentUid) {
        if (isGroup) null else conversation.memberUids.firstOrNull { it != currentUid }?.let { profiles[it] }
    }
    val title = remember(conversation, profiles, currentUid) {
        resolveTitle(conversation, profiles, currentUid)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachUri(uri, MessageType.IMAGE)
    }
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachUri(uri, MessageType.VIDEO)
    }
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAttachUri(uri, MessageType.DOCUMENT)
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartRecording()
        else onShowMessage(context.getString(R.string.mic_permission_rationale))
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val visibleMessages = remember(messages, inThreadSearchQuery) {
        if (inThreadSearchQuery.isBlank()) messages
        else {
            val q = inThreadSearchQuery.trim().lowercase()
            messages.filter {
                !it.deleted && (it.text.lowercase().contains(q) || it.attachmentName.lowercase().contains(q))
            }
        }
    }

    LaunchedEffect(messages.size, conversation.id) {
        if (messages.isNotEmpty()) {
            onMarkRead(messages)
            if (inThreadSearchQuery.isBlank()) {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Thread Header
        Surface(
            color = rock.glassSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("thread_back_button")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    } else {
                        Spacer(Modifier.width(10.dp))
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenInfo)
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = title,
                            avatarData = if (isGroup) conversation.avatarData else peer?.avatarData ?: "",
                            size = 40.dp,
                            isGroup = isGroup,
                            onlineState = peer?.onlineState
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            when {
                                typingUsers.isNotEmpty() -> {
                                    val typingLabel = if (typingUsers.size == 1) {
                                        "${typingUsers.first().displayName} typing"
                                    } else {
                                        "${typingUsers.size} people typing"
                                    }
                                    TypingDotsIndicator(label = typingLabel)
                                }
                                isGroup -> Text(
                                    text = "${conversation.memberUids.size} members",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                peer?.onlineState == "online" -> Text(
                                    text = "Online",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = rock.online
                                )
                                else -> Text(
                                    text = MediaUtils.formatLastSeen(peer?.lastSeenAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) onSearchQueryChange("")
                        },
                        modifier = Modifier.testTag("thread_search_button")
                    ) {
                        Icon(
                            imageVector = if (showSearch) Icons.Rounded.Close else Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.cd_search_messages),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenInfo,
                        modifier = Modifier.testTag("thread_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.cd_chat_info),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                AnimatedVisibility(visible = showSearch) {
                    OutlinedTextField(
                        value = inThreadSearchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search messages in this chat…") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("thread_search_input")
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            }
        }

        // Messages Stream
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                is UiState.Error -> ErrorStateCard(
                    message = messagesState.message,
                    onRetry = onRetry,
                    modifier = Modifier.align(Alignment.Center)
                )
                is UiState.Success -> {
                    if (visibleMessages.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Mood,
                            title = if (inThreadSearchQuery.isNotBlank()) "No messages match" else "Say hello",
                            subtitle = if (inThreadSearchQuery.isNotBlank()) {
                                "Try another keyword."
                            } else {
                                "Send a message, photo, voice note, or sticker to start the thread."
                            },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(visibleMessages, key = { _, msg -> msg.id }) { index, msg ->
                                val prevDate = visibleMessages.getOrNull(index - 1)?.let {
                                    MediaUtils.formatDateDivider(it.createdAt)
                                }
                                val currDate = MediaUtils.formatDateDivider(msg.createdAt)
                                if (prevDate != currDate) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Text(
                                                text = currDate,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                val isMine = msg.senderId == currentUid
                                val isReadByOther = msg.readBy.any { it != currentUid }
                                MessageBubbleRow(
                                    message = msg,
                                    isMine = isMine,
                                    isGroup = isGroup,
                                    isReadByOther = isReadByOther,
                                    playbackState = playbackState,
                                    onTapOrLongPress = {
                                        if (!msg.deleted) selectedMessage = msg
                                    },
                                    onReactionChipClick = { emoji ->
                                        onToggleReaction(msg, emoji)
                                    },
                                    onPlayVoice = { onToggleVoicePlay(msg) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Composer Strip
        Surface(
            color = rock.glassSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                // Reply / Edit Banner
                AnimatedVisibility(visible = replyTarget != null || editingMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(34.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingMessage != null) "Editing message" else "Replying to ${replyTarget?.senderName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = rock.accentGlow
                            )
                            Text(
                                text = editingMessage?.text ?: replyTarget?.previewText.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { if (editingMessage != null) onClearEdit() else onClearReply() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                        }
                    }
                }

                // Pending Attachment Banner
                AnimatedVisibility(visible = pendingAttachment != null) {
                    pendingAttachment?.let { att ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (att.type) {
                                    MessageType.IMAGE -> Icons.Outlined.PhotoLibrary
                                    MessageType.VIDEO -> Icons.Outlined.VideoLibrary
                                    else -> Icons.Outlined.InsertDriveFile
                                },
                                contentDescription = null,
                                tint = rock.accentGlow
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = att.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${MediaUtils.formatFileSize(att.sizeBytes)}${if (att.encodedData.isEmpty() && att.type != MessageType.IMAGE) " · metadata only" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = onClearAttachment) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove attachment")
                            }
                        }
                    }
                }

                // Live Recording Bar OR Standard Input Row
                if (recordingState.recording) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(onClick = onCancelRecording) {
                            Icon(Icons.Outlined.DeleteOutline, "Discard recording", tint = MaterialTheme.colorScheme.error)
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                        Text(
                            text = "Recording ${MediaUtils.formatDuration(recordingState.elapsedMs)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LinearProgressIndicator(
                            progress = { recordingState.amplitude.coerceIn(0.08f, 1f) },
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = rock.accentGlow
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onStopAndSendRecording)
                                .testTag("stop_send_voice_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Stop, stringResource(R.string.cd_stop_recording), tint = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { showEmojiPicker = !showEmojiPicker },
                            modifier = Modifier.testTag("emoji_picker_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mood,
                                contentDescription = stringResource(R.string.cd_emoji_picker),
                                tint = if (showEmojiPicker) rock.accentGlow else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showAttachSheet = true },
                            modifier = Modifier.testTag("attach_file_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AttachFile,
                                contentDescription = stringResource(R.string.cd_attach_file),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = composerText,
                            onValueChange = onComposerTextChange,
                            placeholder = { Text(stringResource(R.string.composer_placeholder)) },
                            maxLines = 4,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_composer_input")
                        )

                        val canSend = composerText.isNotBlank() || pendingAttachment != null || editingMessage != null
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !isSending) {
                                    if (canSend) {
                                        onSend()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) onStartRecording()
                                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                                .testTag(if (canSend) "send_message_button" else "record_voice_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (canSend) Icons.AutoMirrored.Rounded.Send else Icons.Outlined.Mic,
                                        contentDescription = stringResource(
                                            if (canSend) R.string.cd_send_message else R.string.cd_record_voice
                                        ),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showEmojiPicker) {
                    EmojiStickerPickerPanel(
                        onEmojiSelected = { emoji -> onComposerTextChange(composerText + emoji) },
                        onStickerSelected = { sticker ->
                            onSendSticker(sticker)
                            showEmojiPicker = false
                        }
                    )
                }
            }
        }
    }

    // Attachment Picker Sheet
    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text("Share in chat", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.attachment_storage_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AttachOptionTile(Icons.Outlined.PhotoLibrary, "Photo", Modifier.weight(1f)) {
                        showAttachSheet = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    AttachOptionTile(Icons.Outlined.VideoLibrary, "Video", Modifier.weight(1f)) {
                        showAttachSheet = false
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                    AttachOptionTile(Icons.Outlined.InsertDriveFile, "Document", Modifier.weight(1f)) {
                        showAttachSheet = false
                        documentPicker.launch(arrayOf("*/*"))
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Message Actions Sheet
    selectedMessage?.let { msg ->
        ModalBottomSheet(
            onDismissRequest = { selectedMessage = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                // Quick Emoji Reactions Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RockStickers.quickReactions.forEach { emoji ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable {
                                    onToggleReaction(msg, emoji)
                                    selectedMessage = null
                                }
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 22.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))

                ActionSheetRow(Icons.AutoMirrored.Rounded.Reply, stringResource(R.string.reply)) {
                    onStartReply(msg); selectedMessage = null
                }
                ActionSheetRow(Icons.AutoMirrored.Rounded.Forward, stringResource(R.string.forward)) {
                    onOpenForward(msg); selectedMessage = null
                }
                if (msg.text.isNotBlank()) {
                    ActionSheetRow(Icons.Outlined.ContentCopy, stringResource(R.string.copy)) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Rock Chat", msg.text))
                        onShowMessage("Copied to clipboard.")
                        selectedMessage = null
                    }
                }
                if (msg.senderId == currentUid && msg.type == MessageType.TEXT.wireValue) {
                    ActionSheetRow(Icons.Outlined.Edit, stringResource(R.string.edit)) {
                        onStartEdit(msg); selectedMessage = null
                    }
                }
                if (msg.senderId == currentUid) {
                    ActionSheetRow(
                        icon = Icons.Outlined.DeleteOutline,
                        label = stringResource(R.string.delete),
                        destructive = true
                    ) {
                        onDeleteMessage(msg); selectedMessage = null
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // Forward Message Dialog
    if (forwardingMessage != null) {
        AlertDialog(
            onDismissRequest = onDismissForward,
            title = { Text("Forward message") },
            text = {
                val targets = allConversations.filter { it.id != conversation.id }
                if (targets.isEmpty()) {
                    Text("No other conversations available.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        targets.take(10).forEach { target ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onForwardTo(target) }
                            ) {
                                Text(
                                    text = resolveTitle(target, profiles, currentUid),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissForward) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun MessageBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    isGroup: Boolean,
    isReadByOther: Boolean,
    playbackState: VoicePlaybackState,
    onTapOrLongPress: () -> Unit,
    onReactionChipClick: (String) -> Unit,
    onPlayVoice: () -> Unit
) {
    val rock = LocalRockColors.current
    val msgType = MessageType.fromWire(message.type)
    val bubbleShape = if (isMine) {
        RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
    } else {
        RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = bubbleShape,
            color = when {
                message.deleted -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                isMine -> rock.bubbleOutgoing
                else -> rock.bubbleIncoming
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (isMine) rock.bubbleOutgoingBorder else rock.bubbleIncomingBorder
            ),
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = onTapOrLongPress,
                    onLongClick = onTapOrLongPress
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                if (isGroup && !isMine && !message.deleted) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = rock.accentGlow
                    )
                    Spacer(Modifier.height(2.dp))
                }

                if (message.forwardedFrom.isNotBlank() && !message.deleted) {
                    Text(
                        text = "Forwarded from ${message.forwardedFrom}",
                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                }

                if (message.replyToMessageId.isNotBlank() && !message.deleted) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(rock.accentGlow)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = message.replyToSenderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = rock.accentGlow
                                )
                                Text(
                                    text = message.replyToText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                if (message.deleted) {
                    Text(
                        text = "This message was deleted",
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    when (msgType) {
                        MessageType.IMAGE -> {
                            val bmp = remember(message.attachmentData) {
                                MediaUtils.decodeBase64Bitmap(message.attachmentData)
                            }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = message.attachmentName.ifBlank { "Shared photo" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                AttachmentChipCard(Icons.Outlined.PhotoLibrary, message.attachmentName.ifBlank { "Photo" }, MediaUtils.formatFileSize(message.attachmentSizeBytes))
                            }
                            if (message.text.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(message.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        MessageType.VIDEO -> {
                            AttachmentChipCard(
                                Icons.Rounded.Videocam,
                                message.attachmentName.ifBlank { "Video clip" },
                                "${MediaUtils.formatFileSize(message.attachmentSizeBytes)} · preview"
                            )
                            if (message.text.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(message.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        MessageType.DOCUMENT -> {
                            AttachmentChipCard(
                                Icons.Outlined.InsertDriveFile,
                                message.attachmentName.ifBlank { "Document" },
                                MediaUtils.formatFileSize(message.attachmentSizeBytes)
                            )
                            if (message.text.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(message.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        MessageType.VOICE -> {
                            val active = playbackState.messageId == message.id && playbackState.playing
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.widthIn(min = 190.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onPlayVoice)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (active) "Pause voice note" else "Play voice note",
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    LinearProgressIndicator(
                                        progress = { if (active) playbackState.progress else 0f },
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                        color = rock.accentGlow
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Icon(Icons.Rounded.GraphicEq, null, tint = rock.accentGlow, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = MediaUtils.formatDuration(
                                                if (active) playbackState.currentMs else message.voiceDurationMs
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        MessageType.STICKER -> {
                            val parts = message.text.split("|")
                            val glyph = parts.getOrNull(0) ?: message.text
                            val label = parts.getOrNull(1) ?: ""
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = glyph, fontSize = 44.sp)
                                if (label.isNotBlank()) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = rock.accentGlow
                                    )
                                }
                            }
                        }
                        else -> Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.edited && !message.deleted) {
                        Text(
                            text = "edited",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = MediaUtils.formatMessageTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isMine && !message.deleted) {
                        MessageStatusTicks(isRead = isReadByOther)
                    }
                }
            }
        }

        // Reaction Chips
        if (message.reactions.isNotEmpty() && !message.deleted) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                message.reactions.forEach { (emoji, uids) ->
                    if (uids.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onReactionChipClick(emoji) }
                        ) {
                            Text(
                                text = "$emoji ${uids.size}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentChipCard(icon: ImageVector, name: String, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, null, tint = LocalRockColors.current.accentGlow, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AttachOptionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, label, tint = LocalRockColors.current.accentGlow, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: ImageVector,
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}
