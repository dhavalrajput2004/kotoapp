package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.ChatRoomUiModel
import com.example.model.InboxFilter
import com.example.model.MessageMode
import com.example.model.RoomKind
import com.example.model.SyncedContactUiModel
import com.example.model.UiState
import com.example.model.UserProfileUiModel
import com.example.ui.components.KotoQrCodeCard
import com.example.ui.theme.InstrumentSerifFontFamily
import com.example.ui.theme.KotoEditorialTheme
import com.example.ui.theme.LocalKotoPalette
import com.example.ui.theme.PlusJakartaSansFontFamily

@Composable
fun KotoEditorialInboxContent(
    userProfile: UserProfileUiModel,
    currentTheme: KotoEditorialTheme,
    isPlaying: Boolean,
    inboxFilter: InboxFilter,
    searchQuery: String,
    roomsState: UiState<List<ChatRoomUiModel>>,
    syncedContacts: List<SyncedContactUiModel>,
    isSyncingDeviceContacts: Boolean,
    showCreateRoomSheet: Boolean,
    showJoinCodeDialog: Boolean,
    onSearchQueryChanged: (String) -> Unit,
    onSelectFilter: (InboxFilter) -> Unit,
    onOpenRoom: (ChatRoomUiModel) -> Unit,
    onToggleAudio: () -> Unit,
    onCycleTheme: () -> Unit,
    onShowCreateRoom: (Boolean) -> Unit,
    onShowJoinCode: (Boolean) -> Unit,
    onOpenProfileQr: () -> Unit,
    onCreateRoom: (String, String, RoomKind, KotoEditorialTheme, Boolean) -> Unit,
    onAddPersonByPhone: (String, String) -> Unit,
    onAddPersonByUsername: (String) -> Unit,
    onJoinByCode: (String) -> Unit,
    onInviteFriendByPhone: (String, String, Boolean) -> Unit,
    onSaveUserProfile: (String, String) -> Unit,
    onSyncDeviceContacts: (Context) -> Unit,
    onCopyToast: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKotoPalette.current

    Column(modifier = modifier.fillMaxSize()) {
        // 1. Clean Top Header (No "Editorial Inbox" subtitle)
        Surface(
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Row: HiFi Branded Icon + Title + Clickable User Profile & QR Pill + Sign Out
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.hifi_icon_fg),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = stringResource(R.string.brand_title),
                            fontFamily = InstrumentSerifFontFamily,
                            fontSize = 28.sp,
                            letterSpacing = 0.08.em,
                            color = palette.ink
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.surfaceSolid,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenProfileQr)
                                .testTag("open_profile_qr_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent)
                                )
                                Text(
                                    text = buildString {
                                        append(userProfile.displayName)
                                        if (userProfile.username.isNotBlank()) {
                                            append(" · @")
                                            append(userProfile.username)
                                        }
                                    },
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.QrCode,
                                    contentDescription = "My QR Card",
                                    tint = palette.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceSolid)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.sign_out),
                                tint = palette.inkMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Second Row: Music/Lighting Pill + Add Person (Phone / @Username / QR) + New Chat Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = CircleShape,
                        color = palette.surfaceSolid,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent.copy(alpha = 0.14f))
                                    .clickable(onClick = onToggleAudio)
                                    .testTag("inbox_audio_play_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = stringResource(R.string.play_pause_ambient),
                                    tint = palette.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(onClick = onCycleTheme)
                                    .testTag("inbox_cycle_theme_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${currentTheme.themeName} · ${currentTheme.trackName}",
                                    fontFamily = InstrumentSerifFontFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 14.sp,
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.UnfoldMore,
                                    contentDescription = null,
                                    tint = palette.inkMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Add Person Pill (Phone / @Username / Invite Code & QR)
                    Surface(
                        shape = CircleShape,
                        color = palette.surfaceSolid,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onShowJoinCode(true) }
                            .testTag("open_join_code_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.join_with_code),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = palette.ink
                            )
                        }
                    }

                    // New Chat Pill
                    Surface(
                        shape = CircleShape,
                        color = palette.accent,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onShowCreateRoom(true) }
                            .testTag("open_create_room_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = palette.btnInk,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.new_loft_or_dm),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = palette.btnInk
                            )
                        }
                    }
                }

                // Third Row: Search Bar
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surfaceSolid,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = palette.inkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_rooms_hint),
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 13.sp,
                                    color = palette.inkMuted.copy(alpha = 0.7f)
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChanged,
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 13.sp,
                                    color = palette.ink
                                ),
                                cursorBrush = SolidColor(palette.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("inbox_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChanged("") },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    tint = palette.inkMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                // Fourth Row: Filter Tabs (All / Chats / Groups)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InboxFilter.entries.forEach { filter ->
                        val isSelected = inboxFilter == filter
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) palette.ink else palette.surfaceSolid,
                            border = BorderStroke(1.dp, if (isSelected) palette.ink else palette.border),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onSelectFilter(filter) }
                                .testTag("inbox_filter_${filter.name.lowercase()}")
                        ) {
                            Text(
                                text = filter.label,
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp,
                                color = if (isSelected) palette.bg else palette.ink,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = palette.border)

        // 2. Chat List Stream (Short cards: ONLY Names and Last Chat)
        when (roomsState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp
                    )
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = roomsState.message,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 13.5.sp,
                        color = palette.inkMuted
                    )
                }
            }

            is UiState.Success -> {
                val filteredRooms = remember(roomsState.data, inboxFilter, searchQuery) {
                    roomsState.data.filter { room ->
                        val matchesKind = when (inboxFilter) {
                            InboxFilter.ALL -> true
                            InboxFilter.DIRECT -> room.roomKind == RoomKind.DM
                            InboxFilter.LOFTS -> room.roomKind == RoomKind.LOFT
                        }
                        val q = searchQuery.trim()
                        val matchesQuery = q.isEmpty() ||
                            room.title.contains(q, ignoreCase = true) ||
                            room.subtitle.contains(q, ignoreCase = true) ||
                            room.lastMessageText.contains(q, ignoreCase = true) ||
                            room.inviteCode.contains(q, ignoreCase = true)
                        matchesKind && matchesQuery
                    }
                }

                if (filteredRooms.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No chats found",
                                fontFamily = InstrumentSerifFontFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 22.sp,
                                color = palette.ink
                            )
                            Text(
                                text = "Tap Add Person or New Chat to connect with real friends.",
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 12.5.sp,
                                color = palette.inkMuted
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("editorial_inbox_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = filteredRooms,
                            key = { it.id }
                        ) { room ->
                            ShortChatCard(
                                room = room,
                                onClick = { onOpenRoom(room) }
                            )
                        }
                    }
                }
            }
        }
    }

    // New Chat / Group Dialog (Real Users Only by default: hasCompanionBots = false)
    if (showCreateRoomSheet) {
        CreateChatDialog(
            initialTheme = currentTheme,
            onDismiss = { onShowCreateRoom(false) },
            onCreate = onCreateRoom
        )
    }

    // 3-Way Add Person Dialog: Phone + Contacts Sync, @Username Handle, and Invite Code & QR Card
    if (showJoinCodeDialog) {
        KotoAddPersonDialog(
            userProfile = userProfile,
            syncedContacts = syncedContacts,
            isSyncingDeviceContacts = isSyncingDeviceContacts,
            onDismiss = { onShowJoinCode(false) },
            onAddByPhone = onAddPersonByPhone,
            onAddByUsername = onAddPersonByUsername,
            onJoinByCode = onJoinByCode,
            onInviteByPhone = onInviteFriendByPhone,
            onSaveUserProfile = onSaveUserProfile,
            onSyncDeviceContacts = onSyncDeviceContacts,
            onCopyToast = onCopyToast
        )
    }
}

@Composable
private fun ShortChatCard(
    room: ChatRoomUiModel,
    onClick: () -> Unit
) {
    val palette = LocalKotoPalette.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("room_card_${room.id}"),
        shape = RoundedCornerShape(18.dp),
        color = if (room.hasUnread) palette.bubbleMe else palette.surfaceSolid,
        border = BorderStroke(
            width = 1.dp,
            color = if (room.hasUnread) palette.accent else palette.border
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Row 1: Dot + Contact/Group Name + Unread Badge + Timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(room.theme.accent)
                    )
                    Text(
                        text = room.title,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (room.hasUnread) {
                        Surface(
                            shape = CircleShape,
                            color = palette.accent
                        ) {
                            Text(
                                text = stringResource(R.string.unread_badge_label),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.sp,
                                letterSpacing = 0.08.em,
                                color = palette.btnInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = room.lastMessageTimeLabel,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 11.5.sp,
                        color = palette.inkMuted
                    )
                }
            }

            // Row 2: Last Chat Message Only
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val isWhisper = room.lastMessageMode == MessageMode.WHISPER
                val isResonate = room.lastMessageMode == MessageMode.RESONATE
                val isSlam = room.lastMessageMode == MessageMode.SLAM
                val senderPrefix = if (room.lastMessageSenderName.isNotBlank() &&
                    !room.title.startsWith(room.lastMessageSenderName, ignoreCase = true)
                ) {
                    "${room.lastMessageSenderName}: "
                } else {
                    ""
                }

                Text(
                    text = (senderPrefix + room.lastMessageText).ifBlank { "Say hi…" },
                    fontFamily = if (isWhisper || isResonate) InstrumentSerifFontFamily else PlusJakartaSansFontFamily,
                    fontStyle = if (isWhisper || isResonate) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (isSlam) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = if (isWhisper || isResonate) 15.5.sp else 13.5.sp,
                    color = palette.ink.copy(alpha = if (isWhisper) 0.55f else 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .then(if (isWhisper) Modifier.blur(2.5.dp) else Modifier)
                )
            }
        }
    }
}

@Composable
private fun CreateChatDialog(
    initialTheme: KotoEditorialTheme,
    onDismiss: () -> Unit,
    onCreate: (String, String, RoomKind, KotoEditorialTheme, Boolean) -> Unit
) {
    val palette = LocalKotoPalette.current
    var title by remember { mutableStateOf("") }
    var phoneOrTopic by remember { mutableStateOf("") }
    var roomKind by remember { mutableStateOf(RoomKind.DM) }
    var selectedTheme by remember { mutableStateOf(initialTheme) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceSolid,
        titleContentColor = palette.ink,
        textContentColor = palette.ink,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Start New Chat",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp
                )
                Text(
                    text = "Real users only · Shareable QR card & invite code",
                    fontFamily = InstrumentSerifFontFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 13.5.sp,
                    color = palette.inkMuted
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoomKind.entries.forEach { kind ->
                        val active = roomKind == kind
                        Surface(
                            shape = CircleShape,
                            color = if (active) palette.ink else palette.bg,
                            border = BorderStroke(1.dp, if (active) palette.ink else palette.border),
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { roomKind = kind }
                        ) {
                            Text(
                                text = kind.label,
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (active) palette.bg else palette.ink,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(
                            if (roomKind == RoomKind.DM) "Person's Name" else "Group Name"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_room_title_input")
                )

                OutlinedTextField(
                    value = phoneOrTopic,
                    onValueChange = { phoneOrTopic = it },
                    label = {
                        Text(
                            if (roomKind == RoomKind.DM) "Phone Number or @Username (Optional)" else "Group Description (Optional)"
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (roomKind == RoomKind.DM) KeyboardType.Text else KeyboardType.Text
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Chat Background Lighting",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = palette.inkMuted
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KotoEditorialTheme.entries.forEach { theme ->
                        val isChosen = selectedTheme == theme
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChosen) palette.bubbleMe else palette.bg,
                            border = BorderStroke(1.dp, if (isChosen) palette.accent else palette.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedTheme = theme }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(theme.accent)
                                    )
                                    Text(
                                        text = theme.themeName,
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.5.sp,
                                        color = palette.ink
                                    )
                                }
                                Text(
                                    text = theme.trackName,
                                    fontFamily = InstrumentSerifFontFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 13.5.sp,
                                    color = palette.inkMuted
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        // All newly created chats default to Real Users Only (hasCompanionBots = false)
                        onCreate(title, phoneOrTopic, roomKind, selectedTheme, false)
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.btnInk
                ),
                modifier = Modifier.testTag("confirm_create_room_button")
            ) {
                Text("Start Chat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.inkMuted)
            }
        }
    )
}

@Composable
private fun KotoAddPersonDialog(
    userProfile: UserProfileUiModel,
    syncedContacts: List<SyncedContactUiModel>,
    isSyncingDeviceContacts: Boolean,
    onDismiss: () -> Unit,
    onAddByPhone: (String, String) -> Unit,
    onAddByUsername: (String) -> Unit,
    onJoinByCode: (String) -> Unit,
    onInviteByPhone: (String, String, Boolean) -> Unit,
    onSaveUserProfile: (String, String) -> Unit,
    onSyncDeviceContacts: (Context) -> Unit,
    onCopyToast: (String) -> Unit
) {
    val palette = LocalKotoPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    // 0 = Phone, 1 = @Username, 2 = Code & QR
    var selectedTab by remember { mutableIntStateOf(0) }
    var phoneNumber by remember { mutableStateOf("") }
    var contactName by remember { mutableStateOf("") }
    var usernameHandle by remember { mutableStateOf("") }
    var inviteCodeInput by remember { mutableStateOf("") }

    var myPhoneInput by remember(userProfile.phoneNumber) { mutableStateOf(userProfile.phoneNumber) }
    var myUsernameInput by remember(userProfile.username) { mutableStateOf(userProfile.username) }
    var showMyProfileEditor by remember { mutableStateOf(userProfile.phoneNumber.isBlank()) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onSyncDeviceContacts(context)
        }
    }

    fun triggerDeviceContactSync() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            onSyncDeviceContacts(context)
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    fun launchSmsOrShareInvite(targetPhone: String, targetName: String) {
        val cleanPhone = targetPhone.trim()
        val displayFriend = targetName.trim().ifBlank { cleanPhone }
        val inviteMessage = "Hey $displayFriend! Chat with me on HiFi (${userProfile.displayName}). " +
            "Add my handle @${userProfile.username}, invite code ${userProfile.personalInviteCode}, or phone $cleanPhone."

        onInviteByPhone(cleanPhone, targetName, false)

        try {
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${Uri.encode(cleanPhone)}")
                putExtra("sms_body", inviteMessage)
            }
            if (smsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(smsIntent)
                return
            }
        } catch (_: Exception) {
            // Fall through to universal share sheet
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, inviteMessage)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Invite $displayFriend"))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceSolid,
        titleContentColor = palette.ink,
        textContentColor = palette.ink,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add Person to Chat",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp
                    )
                    if (selectedTab == 0) {
                        Surface(
                            shape = CircleShape,
                            color = palette.accent.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { triggerDeviceContactSync() }
                                .testTag("sync_device_contacts_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isSyncingDeviceContacts) {
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        strokeWidth = 1.5.dp,
                                        modifier = Modifier.size(12.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Sync Contacts",
                                        tint = palette.accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = if (isSyncingDeviceContacts) "Syncing…" else "Sync Contacts",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = palette.accent
                                )
                            }
                        }
                    }
                }

                // 3-Way Method Tabs: Phone | @Username | Code & QR
                val tabs = listOf("Phone", "@Username", "Code & QR")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabs.forEachIndexed { index, label ->
                        val isSelected = selectedTab == index
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) palette.ink else palette.bg,
                            border = BorderStroke(1.dp, if (isSelected) palette.ink else palette.border),
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { selectedTab = index }
                                .testTag("add_person_tab_$index")
                        ) {
                            Text(
                                text = label,
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                color = if (isSelected) palette.bg else palette.ink,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    // TAB 0: PHONE NUMBER & DEVICE CONTACTS SYNC
                    0 -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.bg,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (userProfile.phoneNumber.isNotBlank()) {
                                            "Visible to Contacts: ${userProfile.phoneNumber}"
                                        } else {
                                            "Add your phone number (visible to contacts)"
                                        },
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        color = palette.ink
                                    )
                                    Text(
                                        text = if (showMyProfileEditor) "Hide" else "Edit",
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = palette.accent,
                                        modifier = Modifier.clickable {
                                            showMyProfileEditor = !showMyProfileEditor
                                        }
                                    )
                                }
                                if (showMyProfileEditor) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = myPhoneInput,
                                            onValueChange = { myPhoneInput = it },
                                            placeholder = { Text("+91 98765 00000") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("my_phone_number_input")
                                        )
                                        Button(
                                            onClick = {
                                                if (myPhoneInput.trim().length >= 4) {
                                                    onSaveUserProfile(myUsernameInput, myPhoneInput)
                                                    showMyProfileEditor = false
                                                }
                                            },
                                            enabled = myPhoneInput.trim().length >= 4,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.ink,
                                                contentColor = palette.bg
                                            ),
                                            modifier = Modifier.testTag("save_my_phone_button")
                                        ) {
                                            Text("Save", fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text("Friend's Phone Number") },
                            placeholder = { Text("+91 98765 43210") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_code_input")
                        )

                        OutlinedTextField(
                            value = contactName,
                            onValueChange = { contactName = it },
                            label = { Text("Friend's Name (Optional)") },
                            placeholder = { Text("Rahul Sharma") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_phone_name_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (phoneNumber.trim().length >= 4) {
                                        launchSmsOrShareInvite(phoneNumber, contactName)
                                    }
                                },
                                enabled = phoneNumber.trim().length >= 4,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("invite_friend_sms_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = " Invite Friend",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 12.sp,
                                    color = palette.ink
                                )
                            }

                            Button(
                                onClick = {
                                    if (phoneNumber.trim().length >= 4) {
                                        onAddByPhone(phoneNumber, contactName)
                                    }
                                },
                                enabled = phoneNumber.trim().length >= 4,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.btnInk
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("confirm_join_code_button")
                            ) {
                                Text("Start Chat", fontSize = 12.sp)
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = palette.border)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Firebase Synced Contacts (${syncedContacts.size})",
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = palette.ink
                            )
                            Text(
                                text = "Phone visible to contacts",
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 10.5.sp,
                                color = palette.inkMuted
                            )
                        }

                        if (syncedContacts.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.bg,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Tap 'Sync Contacts' above to import phone numbers from your device or enter a number directly.",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 11.5.sp,
                                    color = palette.inkMuted,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 210.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                syncedContacts.take(15).forEach { contact ->
                                    SyncedContactRow(
                                        contact = contact,
                                        onChatClick = {
                                            onAddByPhone(contact.phoneNumber, contact.contactName)
                                        },
                                        onInviteClick = {
                                            launchSmsOrShareInvite(contact.phoneNumber, contact.contactName)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // TAB 1: UNIQUE @USERNAME HANDLE
                    1 -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.bg,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Your Handle: @${userProfile.username}",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = palette.ink
                                )
                                Text(
                                    text = "Share your @username so anyone can message you without needing your phone number.",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 11.5.sp,
                                    color = palette.inkMuted
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = myUsernameInput,
                                        onValueChange = { myUsernameInput = it },
                                        prefix = { Text("@", color = palette.accent) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("my_username_input")
                                    )
                                    Button(
                                        onClick = {
                                            if (myUsernameInput.trim().length >= 2) {
                                                onSaveUserProfile(myUsernameInput, myPhoneInput)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.ink,
                                            contentColor = palette.bg
                                        ),
                                        modifier = Modifier.testTag("save_my_username_button")
                                    ) {
                                        Text("Update", fontSize = 11.5.sp)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = usernameHandle,
                            onValueChange = { usernameHandle = it },
                            label = { Text("Friend's @Username Handle") },
                            placeholder = { Text("rahul_sharma") },
                            prefix = { Text("@", color = palette.accent, fontWeight = FontWeight.Bold) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_username_input")
                        )

                        Button(
                            onClick = {
                                if (usernameHandle.trim().removePrefix("@").length >= 2) {
                                    onAddByUsername(usernameHandle)
                                }
                            },
                            enabled = usernameHandle.trim().removePrefix("@").length >= 2,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.btnInk
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("confirm_add_username_button")
                        ) {
                            Text("Connect with @${usernameHandle.trim().removePrefix("@").ifBlank { "username" }}")
                        }
                    }

                    // TAB 2: SHAREABLE INVITE CODES & VISUAL QR CODE CARDS
                    2 -> {
                        OutlinedTextField(
                            value = inviteCodeInput,
                            onValueChange = { inviteCodeInput = it.uppercase() },
                            label = { Text("Enter Friend or Group Invite Code") },
                            placeholder = { Text("CHAT-4821 or GRP-9012") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invite_code_only_input")
                        )

                        Button(
                            onClick = {
                                if (inviteCodeInput.trim().length >= 3) {
                                    onJoinByCode(inviteCodeInput.trim())
                                }
                            },
                            enabled = inviteCodeInput.trim().length >= 3,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.btnInk
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("confirm_join_by_code_button")
                        ) {
                            Text("Join Chat with Code")
                        }

                        HorizontalDivider(thickness = 1.dp, color = palette.border)

                        KotoQrCodeCard(
                            title = userProfile.displayName,
                            subtitle = buildString {
                                append("@${userProfile.username}")
                                if (userProfile.phoneNumber.isNotBlank()) {
                                    append(" · ")
                                    append(userProfile.phoneNumber)
                                }
                            },
                            inviteCode = userProfile.personalInviteCode,
                            qrPayload = "koto://user/@${userProfile.username}?code=${userProfile.personalInviteCode}",
                            qrSize = 132.dp,
                            onCopyCode = {
                                clipboard.setText(AnnotatedString(userProfile.personalInviteCode))
                                onCopyToast("Copied your invite code: ${userProfile.personalInviteCode}")
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = palette.inkMuted)
            }
        }
    )
}

@Composable
private fun SyncedContactRow(
    contact: SyncedContactUiModel,
    onChatClick: () -> Unit,
    onInviteClick: () -> Unit
) {
    val palette = LocalKotoPalette.current

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.bg,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("synced_contact_${contact.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.contactName,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = contact.phoneNumber,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 11.sp,
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.surfaceSolid,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onInviteClick)
                        .testTag("invite_contact_${contact.id}")
                ) {
                    Text(
                        text = if (contact.invitedCount > 0) "Re-invite" else "Invite",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.5.sp,
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = palette.accent,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onChatClick)
                        .testTag("chat_contact_${contact.id}")
                ) {
                    Text(
                        text = "Chat",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp,
                        color = palette.btnInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
