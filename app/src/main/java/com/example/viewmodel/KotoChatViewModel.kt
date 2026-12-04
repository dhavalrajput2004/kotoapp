package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.KotoAudioEngine
import com.example.data.KotoContactsHelper
import com.example.data.KotoFirestoreRepository
import com.example.model.ChatMessage
import com.example.model.ChatRoomUiModel
import com.example.model.InboxFilter
import com.example.model.LiftOffFlyerState
import com.example.model.LiveInkPreviewState
import com.example.model.MessageMode
import com.example.model.ReplyQuote
import com.example.model.RoomKind
import com.example.model.RoomMessageDocument
import com.example.model.SyncedContactUiModel
import com.example.model.UiState
import com.example.model.UserProfileUiModel
import com.example.ui.theme.KotoEditorialTheme
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class KotoUiState(
    val activeRoomId: String? = null,
    val inboxFilter: InboxFilter = InboxFilter.ALL,
    val inboxSearchQuery: String = "",
    val inRoomSearchOpen: Boolean = false,
    val inRoomSearchQuery: String = "",
    val showCreateRoomSheet: Boolean = false,
    val showJoinCodeDialog: Boolean = false,
    val showProfileQrDialog: Boolean = false,
    val showRoomQrDialog: Boolean = false,
    val isSyncingDeviceContacts: Boolean = false,
    val themeIndex: Int = 0,
    val isPlaying: Boolean = false,
    val selectedTone: MessageMode = MessageMode.NORMAL,
    val liveInkEnabled: Boolean = true,
    val friendAuraOn: Boolean = false,
    val friendAuraNormalizedPos: Offset = Offset(0.56f, 0.44f),
    val userAuraActive: Boolean = false,
    val userAuraPosPx: Offset = Offset.Zero,
    val isAuraBlending: Boolean = false,
    val messageInput: String = "",
    val typingPulseSeed: Long = 0L,
    val replyTo: ReplyQuote? = null,
    val messages: List<ChatMessage> = emptyList(),
    val isRoomMessagesLoading: Boolean = false,
    val roomErrorMessage: String? = null,
    val hiddenMessageIdDuringFlight: String? = null,
    val liftOffFlyer: LiftOffFlyerState? = null,
    val liveInkPreview: LiveInkPreviewState? = null,
    val toastMessage: String? = null,
    val toastSeed: Long = 0L,
    val canvasRecoilSeed: Long = 0L,
    val mayaKnockSeed: Long = 0L,
    val aaravKnockSeed: Long = 0L
) {
    val currentTheme: KotoEditorialTheme
        get() = KotoEditorialTheme.entries[themeIndex % KotoEditorialTheme.entries.size]
}

class KotoChatViewModel(
    private val repository: KotoFirestoreRepository,
    private val currentUserId: String,
    val audioEngine: KotoAudioEngine
) : ViewModel() {

    val audioEnergy: StateFlow<Float> = audioEngine.energy

    private val _uiState = MutableStateFlow(KotoUiState())
    val uiState: StateFlow<KotoUiState> = _uiState.asStateFlow()

    // Two-tier Flow error unwrapping for rooms list
    val roomsState: StateFlow<UiState<List<ChatRoomUiModel>>> = repository.observeRooms(currentUserId)
        .map<List<ChatRoomUiModel>, UiState<List<ChatRoomUiModel>>> { rooms ->
            UiState.Success(rooms)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing rooms", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load chats"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // Real-time Firebase Contacts stream (/users/{userId}/contacts)
    val syncedContactsState: StateFlow<List<SyncedContactUiModel>> =
        repository.observeSyncedContacts(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing synced contacts", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    // Current user's profile (displayName, @username, phoneNumber, personalInviteCode)
    val userProfileState: StateFlow<UserProfileUiModel> =
        repository.observeUserProfile(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val disp = repository.currentUserDisplayName()
                val uname = repository.defaultUsernameForUser(disp, currentUserId)
                emit(
                    UserProfileUiModel(
                        uid = currentUserId,
                        displayName = disp,
                        username = uname,
                        phoneNumber = "",
                        personalInviteCode = repository.personalInviteCodeForUsername(uname, currentUserId)
                    )
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UserProfileUiModel(
                    uid = currentUserId,
                    displayName = repository.currentUserDisplayName(),
                    username = repository.defaultUsernameForUser(repository.currentUserDisplayName(), currentUserId),
                    phoneNumber = "",
                    personalInviteCode = repository.personalInviteCodeForUsername(
                        repository.defaultUsernameForUser(repository.currentUserDisplayName(), currentUserId),
                        currentUserId
                    )
                )
            )

    private var activeRoomMessagesJob: Job? = null
    private var toastJob: Job? = null
    private var friendReplyJob: Job? = null
    private var lastKnockTapId: String? = null
    private var lastKnockTapTime: Long = 0L
    private var blendTriggered: Boolean = false
    private val animatedMessageSeeds = mutableMapOf<String, Long>()
    private var latestRoomMessageDocs: List<RoomMessageDocument> = emptyList()

    init {
        viewModelScope.launch {
            repository.ensureUserAndDefaultRooms(currentUserId)
        }
    }

    fun currentUserDisplayName(): String = repository.currentUserDisplayName()
    fun currentUserEmail(): String? = repository.currentUserEmail()

    fun setInboxFilter(filter: InboxFilter) {
        _uiState.update { it.copy(inboxFilter = filter) }
    }

    fun onInboxSearchQueryChanged(query: String) {
        _uiState.update { it.copy(inboxSearchQuery = query) }
    }

    fun toggleInRoomSearch() {
        _uiState.update {
            val nextOpen = !it.inRoomSearchOpen
            it.copy(
                inRoomSearchOpen = nextOpen,
                inRoomSearchQuery = if (nextOpen) it.inRoomSearchQuery else ""
            )
        }
    }

    fun onInRoomSearchQueryChanged(query: String) {
        _uiState.update { it.copy(inRoomSearchQuery = query) }
    }

    fun setShowCreateRoomSheet(show: Boolean) {
        _uiState.update { it.copy(showCreateRoomSheet = show) }
    }

    fun setShowJoinCodeDialog(show: Boolean) {
        _uiState.update { it.copy(showJoinCodeDialog = show) }
    }

    fun setShowProfileQrDialog(show: Boolean) {
        _uiState.update { it.copy(showProfileQrDialog = show) }
    }

    fun setShowRoomQrDialog(show: Boolean) {
        _uiState.update { it.copy(showRoomQrDialog = show) }
    }

    fun saveUserProfile(phoneNumber: String, username: String) {
        viewModelScope.launch {
            repository.saveUserProfileDetails(phoneNumber, username)
                .onSuccess {
                    val cleanHandle = KotoFirestoreRepository.normalizeUsername(username)
                    showToast("Saved profile @$cleanHandle")
                }
                .onFailure { err ->
                    showToast(err.localizedMessage ?: "Could not save profile")
                }
        }
    }

    fun saveUserPhoneNumber(phone: String) {
        viewModelScope.launch {
            repository.saveUserPhoneNumber(phone)
                .onSuccess {
                    showToast("Linked your phone number ${phone.trim()}")
                }
                .onFailure { err ->
                    showToast(err.localizedMessage ?: "Enter a valid phone number")
                }
        }
    }

    fun syncDeviceContacts(context: Context) {
        if (_uiState.value.isSyncingDeviceContacts) return
        _uiState.update { it.copy(isSyncingDeviceContacts = true) }
        viewModelScope.launch {
            val deviceContacts = KotoContactsHelper.readDevicePhoneContacts(context)
            if (deviceContacts.isEmpty()) {
                _uiState.update { it.copy(isSyncingDeviceContacts = false) }
                showToast("Firebase contacts synced")
                return@launch
            }
            val result = repository.syncDeviceContactsToFirebase(deviceContacts)
            _uiState.update { it.copy(isSyncingDeviceContacts = false) }
            result.onSuccess { count ->
                showToast("Synced $count device contacts to Firebase")
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Could not sync device contacts")
            }
        }
    }

    fun addPersonByUsername(rawUsername: String) {
        val currentRooms = (roomsState.value as? UiState.Success)?.data.orEmpty()
        val theme = _uiState.value.currentTheme
        viewModelScope.launch {
            val result = repository.addPersonByUsername(
                rawUsername = rawUsername,
                theme = theme,
                existingRooms = currentRooms
            )
            result.onSuccess { roomId ->
                _uiState.update { it.copy(showJoinCodeDialog = false) }
                val clean = KotoFirestoreRepository.normalizeUsername(rawUsername)
                showToast("Connected with @$clean")
                delay(240L)
                val matchedRoom = (roomsState.value as? UiState.Success)?.data
                    ?.firstOrNull { it.id == roomId }
                if (matchedRoom != null) {
                    openRoom(matchedRoom)
                }
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Enter a valid @username")
            }
        }
    }

    fun inviteFriendByPhone(
        phoneNumber: String,
        contactName: String,
        openChatAfterInvite: Boolean = false
    ) {
        val currentRooms = (roomsState.value as? UiState.Success)?.data.orEmpty()
        val theme = _uiState.value.currentTheme
        viewModelScope.launch {
            val result = repository.addPersonByPhoneNumber(
                rawPhoneInput = phoneNumber,
                contactName = contactName,
                theme = theme,
                existingRooms = currentRooms,
                markInvited = true
            )
            result.onSuccess { roomId ->
                val label = contactName.trim().ifBlank { phoneNumber.trim() }
                showToast("Invite ready for $label")
                if (openChatAfterInvite) {
                    _uiState.update { it.copy(showJoinCodeDialog = false) }
                    delay(220L)
                    val matchedRoom = (roomsState.value as? UiState.Success)?.data
                        ?.firstOrNull { it.id == roomId }
                    if (matchedRoom != null) {
                        openRoom(matchedRoom)
                    }
                }
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Could not prepare invite")
            }
        }
    }

    fun openRoom(room: ChatRoomUiModel) {
        val themeIdx = KotoEditorialTheme.entries.indexOf(room.theme).coerceAtLeast(0)
        val wasPlaying = _uiState.value.isPlaying
        _uiState.update {
            it.copy(
                activeRoomId = room.id,
                themeIndex = themeIdx,
                inRoomSearchOpen = false,
                inRoomSearchQuery = "",
                showRoomQrDialog = false,
                replyTo = null,
                liveInkPreview = null,
                isRoomMessagesLoading = true,
                roomErrorMessage = null
            )
        }
        if (wasPlaying) {
            audioEngine.startTrack(room.theme)
        }
        startObservingRoomMessages(room)
    }

    fun closeActiveRoom() {
        friendReplyJob?.cancel()
        activeRoomMessagesJob?.cancel()
        activeRoomMessagesJob = null
        stopUserAura()
        _uiState.update {
            it.copy(
                activeRoomId = null,
                inRoomSearchOpen = false,
                inRoomSearchQuery = "",
                showRoomQrDialog = false,
                replyTo = null,
                liveInkPreview = null,
                liftOffFlyer = null,
                hiddenMessageIdDuringFlight = null,
                friendAuraOn = false
            )
        }
    }

    private fun startObservingRoomMessages(room: ChatRoomUiModel) {
        activeRoomMessagesJob?.cancel()
        activeRoomMessagesJob = viewModelScope.launch {
            repository.observeMessages(currentUserId, room.id)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing room messages", rootError)
                    _uiState.update {
                        it.copy(
                            isRoomMessagesLoading = false,
                            roomErrorMessage = rootError.message ?: "Unable to sync messages"
                        )
                    }
                }
                .collect { docs ->
                    latestRoomMessageDocs = docs
                    val uiMessages = docs.map { doc ->
                        val seed = animatedMessageSeeds[doc.id] ?: 0L
                        doc.toUiModel(currentUserId = currentUserId, animationSeed = seed)
                    }
                    _uiState.update {
                        it.copy(
                            messages = uiMessages,
                            isRoomMessagesLoading = false,
                            roomErrorMessage = null
                        )
                    }
                    val activeRoom = currentActiveRoom() ?: room
                    repository.markRoomAsRead(activeRoom, docs)
                }
        }
    }

    fun createNewRoom(
        title: String,
        subtitle: String,
        roomKind: RoomKind,
        theme: KotoEditorialTheme,
        hasCompanionBots: Boolean = false
    ) {
        viewModelScope.launch {
            val result = repository.createRoom(
                title = title,
                subtitle = subtitle,
                roomKind = roomKind,
                theme = theme,
                hasCompanionBots = false // Real users only in new chats!
            )
            result.onSuccess { newRoomId ->
                _uiState.update { it.copy(showCreateRoomSheet = false) }
                showToast("Started chat with ${title.trim()}")
                delay(220L)
                val createdRoom = (roomsState.value as? UiState.Success)?.data
                    ?.firstOrNull { it.id == newRoomId }
                if (createdRoom != null) {
                    openRoom(createdRoom)
                }
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Could not create chat")
            }
        }
    }

    fun addPersonByPhone(phoneNumber: String, contactName: String) {
        val currentRooms = (roomsState.value as? UiState.Success)?.data.orEmpty()
        val theme = _uiState.value.currentTheme
        viewModelScope.launch {
            val result = repository.addPersonByPhoneNumber(
                rawPhoneInput = phoneNumber,
                contactName = contactName,
                theme = theme,
                existingRooms = currentRooms
            )
            result.onSuccess { roomId ->
                _uiState.update { it.copy(showJoinCodeDialog = false) }
                val label = contactName.trim().ifBlank { phoneNumber.trim() }
                showToast("Chat ready with $label")
                delay(240L)
                val matchedRoom = (roomsState.value as? UiState.Success)?.data
                    ?.firstOrNull { it.id == roomId }
                if (matchedRoom != null) {
                    openRoom(matchedRoom)
                }
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Enter a valid phone number or code")
            }
        }
    }

    fun joinRoomWithCode(rawCode: String) {
        val currentRooms = (roomsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            val result = repository.joinRoomByInviteCode(rawCode, currentRooms)
            result.onSuccess { roomId ->
                _uiState.update { it.copy(showJoinCodeDialog = false) }
                showToast("Connected to ${rawCode.trim()}")
                delay(240L)
                val matchedRoom = (roomsState.value as? UiState.Success)?.data
                    ?.firstOrNull { it.id == roomId }
                if (matchedRoom != null) {
                    openRoom(matchedRoom)
                }
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Enter a valid code, @username, or phone")
            }
        }
    }

    fun currentActiveRoom(): ChatRoomUiModel? {
        val roomId = _uiState.value.activeRoomId ?: return null
        val rooms = (roomsState.value as? UiState.Success)?.data.orEmpty()
        return rooms.firstOrNull { it.id == roomId }
    }

    fun onMessageInputChanged(text: String) {
        _uiState.update {
            it.copy(
                messageInput = text,
                typingPulseSeed = System.currentTimeMillis()
            )
        }
    }

    fun selectToneChip(mode: MessageMode) {
        _uiState.update {
            it.copy(
                selectedTone = mode,
                typingPulseSeed = System.currentTimeMillis()
            )
        }
    }

    fun cycleToneStyle() {
        val modes = MessageMode.entries
        val nextIndex = (modes.indexOf(_uiState.value.selectedTone) + 1) % modes.size
        val nextMode = modes[nextIndex]
        selectToneChip(nextMode)
        showToast("Font style: ${nextMode.label}")
    }

    fun toggleAudio() {
        val nextPlaying = !_uiState.value.isPlaying
        val theme = _uiState.value.currentTheme
        _uiState.update { it.copy(isPlaying = nextPlaying) }
        if (nextPlaying) {
            audioEngine.startTrack(theme)
            showToast("Playing ${theme.trackName}")
        } else {
            audioEngine.stopTrack()
        }
    }

    fun cycleTheme() {
        val nextIdx = (_uiState.value.themeIndex + 1) % KotoEditorialTheme.entries.size
        val nextTheme = KotoEditorialTheme.entries[nextIdx]
        val playing = _uiState.value.isPlaying
        _uiState.update { it.copy(themeIndex = nextIdx) }
        if (playing) {
            audioEngine.startTrack(nextTheme)
        }
        val activeRoomId = _uiState.value.activeRoomId
        if (!activeRoomId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.updateRoomTheme(activeRoomId, nextTheme)
            }
        }
        showToast("${nextTheme.themeName} · ${nextTheme.trackName}")
    }

    fun toggleFriendAura() {
        val nextOn = !_uiState.value.friendAuraOn
        if (nextOn) {
            val normX = 0.34f + Random.nextFloat() * 0.32f
            val normY = 0.36f + Random.nextFloat() * 0.24f
            blendTriggered = false
            _uiState.update {
                it.copy(
                    friendAuraOn = true,
                    friendAuraNormalizedPos = Offset(normX, normY),
                    isAuraBlending = false
                )
            }
            showToast("Live Light boost active — hold screen to blend")
        } else {
            blendTriggered = false
            _uiState.update {
                it.copy(
                    friendAuraOn = false,
                    isAuraBlending = false
                )
            }
        }
    }

    fun startUserAura(posPx: Offset) {
        _uiState.update {
            it.copy(
                userAuraActive = true,
                userAuraPosPx = posPx
            )
        }
        audioEngine.startAuraHum()
        audioEngine.vibrate(15L)
    }

    fun updateUserAuraPosition(posPx: Offset, isCloseToFriend: Boolean) {
        if (!_uiState.value.userAuraActive) return
        _uiState.update {
            it.copy(
                userAuraPosPx = posPx,
                isAuraBlending = isCloseToFriend && it.friendAuraOn
            )
        }
        if (isCloseToFriend && _uiState.value.friendAuraOn) {
            if (!blendTriggered) {
                blendTriggered = true
                audioEngine.playAuraBlendChime()
                audioEngine.vibratePattern(longArrayOf(18L, 40L, 22L))
                showToast("Light Blend ✨")
                scheduleCompanionReply("blend")
            }
        } else {
            blendTriggered = false
        }
    }

    fun stopUserAura() {
        if (_uiState.value.userAuraActive) {
            _uiState.update {
                it.copy(
                    userAuraActive = false,
                    isAuraBlending = false
                )
            }
            audioEngine.stopAuraHum()
        }
    }

    fun handlePresenceTap(friendId: String) {
        val now = System.currentTimeMillis()
        if (lastKnockTapId == friendId && now - lastKnockTapTime < 480L) {
            lastKnockTapId = null
            lastKnockTapTime = 0L
            audioEngine.playKnock()
            audioEngine.vibratePattern(longArrayOf(24L, 65L, 24L))

            val friendName = if (friendId == "maya") "Maya" else "Aarav"
            _uiState.update { state ->
                if (friendId == "maya") {
                    state.copy(mayaKnockSeed = now)
                } else {
                    state.copy(aaravKnockSeed = now)
                }
            }
            showToast("Nudged $friendName")
            scheduleCompanionReply("knock", friendName)
        } else {
            lastKnockTapId = friendId
            lastKnockTapTime = now
            showToast("Tap once more to nudge")
        }
    }

    fun toggleLiveInk() {
        val next = !_uiState.value.liveInkEnabled
        _uiState.update { it.copy(liveInkEnabled = next) }
        showToast(if (next) "Live Typing enabled" else "Live Typing paused")
    }

    fun attachReply(msg: ChatMessage) {
        val author = if (msg.sender == "me") "You" else msg.name
        _uiState.update {
            it.copy(replyTo = ReplyQuote(name = author, text = msg.text))
        }
        audioEngine.vibrate(16L)
    }

    fun clearReply() {
        _uiState.update { it.copy(replyTo = null) }
    }

    fun onMessageBubbleTap(msgId: String) {
        val msg = _uiState.value.messages.find { it.id == msgId } ?: return
        val roomId = _uiState.value.activeRoomId ?: return
        if (msg.mode == MessageMode.WHISPER && !msg.revealed) {
            _uiState.update { state ->
                state.copy(
                    messages = state.messages.map {
                        if (it.id == msgId) it.copy(revealed = true) else it
                    }
                )
            }
            audioEngine.playChime(523.25f)
            viewModelScope.launch {
                repository.revealWhisperMessage(roomId, msgId)
            }
        }
    }

    fun onMessageBubbleDoubleTap(msgId: String) {
        val msg = _uiState.value.messages.find { it.id == msgId } ?: return
        val roomId = _uiState.value.activeRoomId ?: return
        if (msg.mode == MessageMode.WHISPER && !msg.revealed) {
            onMessageBubbleTap(msgId)
            return
        }
        val nextCount = msg.reactionCount + 1
        animatedMessageSeeds[msgId] = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map {
                    if (it.id == msgId) {
                        it.copy(
                            reacted = true,
                            reactionCount = nextCount
                        )
                    } else it
                }
            )
        }
        audioEngine.playChime(783.99f)
        audioEngine.vibrate(14L)
        viewModelScope.launch {
            repository.reactToMessage(roomId, msgId, nextCount)
        }
    }

    fun sendMessage(modeOverride: MessageMode? = null) {
        val current = _uiState.value
        val activeRoom = currentActiveRoom() ?: return
        val text = current.messageInput.trim()
        if (text.isEmpty()) return

        val mode = modeOverride ?: current.selectedTone
        val now = System.currentTimeMillis()
        val msgId = "m_$now"
        val userDisplayName = repository.currentUserDisplayName()
        val replyQuote = current.replyTo

        val initialSeenBy = buildList {
            add(userDisplayName)
            if (activeRoom.hasCompanionBots) {
                if (activeRoom.roomKind == RoomKind.DM) {
                    add(activeRoom.title.substringBefore(" "))
                } else {
                    add("Maya")
                    add("Aarav")
                }
            }
        }

        animatedMessageSeeds[msgId] = now

        val flyer = LiftOffFlyerState(
            id = now,
            text = text,
            mode = mode,
            targetMessageId = msgId
        )

        _uiState.update { state ->
            state.copy(
                messageInput = "",
                replyTo = null,
                hiddenMessageIdDuringFlight = msgId,
                liftOffFlyer = flyer
            )
        }

        audioEngine.playLiftOff()

        viewModelScope.launch {
            repository.sendMessage(
                room = activeRoom,
                messageId = msgId,
                senderId = currentUserId,
                senderName = userDisplayName,
                mode = mode,
                text = text,
                replyTo = replyQuote,
                seenByNames = initialSeenBy
            )
        }

        val flightDurationMs = if (mode == MessageMode.SLAM) 270L else 340L
        viewModelScope.launch {
            delay(flightDurationMs)
            val landingSeed = System.currentTimeMillis()
            animatedMessageSeeds[msgId] = landingSeed
            _uiState.update { state ->
                state.copy(
                    hiddenMessageIdDuringFlight = null,
                    liftOffFlyer = null,
                    canvasRecoilSeed = if (mode == MessageMode.SLAM) landingSeed else state.canvasRecoilSeed,
                    messages = state.messages.map {
                        if (it.id == msgId) it.copy(animationSeed = landingSeed) else it
                    }
                )
            }
            when (mode) {
                MessageMode.SLAM -> {
                    audioEngine.playSlam()
                    audioEngine.vibrate(45L)
                }
                MessageMode.RESONATE -> {
                    audioEngine.playChime(659.25f)
                    audioEngine.vibratePattern(longArrayOf(12L, 32L, 12L))
                }
                MessageMode.WHISPER -> {
                    audioEngine.playChime(493.88f)
                    audioEngine.vibrate(10L)
                }
                MessageMode.NORMAL -> {
                    audioEngine.vibrate(10L)
                }
            }
        }

        // Only trigger companion bot reply in sample chats where hasCompanionBots == true!
        if (activeRoom.hasCompanionBots) {
            scheduleCompanionReply(mode.id)
        }
    }

    fun onGestureHudDirectionChanged() {
        audioEngine.vibrate(12L)
    }

    private data class CompanionResponse(
        val senderId: String,
        val name: String,
        val mode: MessageMode,
        val text: String
    )

    private fun scheduleCompanionReply(trigger: String, extraName: String = "") {
        val activeRoom = currentActiveRoom() ?: return
        if (!activeRoom.hasCompanionBots) return

        friendReplyJob?.cancel()
        val isDm = activeRoom.roomKind == RoomKind.DM

        val defaultResponderName = when {
            isDm && activeRoom.title.contains("Maya", ignoreCase = true) -> "Maya"
            isDm && activeRoom.title.contains("Aarav", ignoreCase = true) -> "Aarav"
            isDm -> activeRoom.title.substringBefore(" ").ifBlank { "Friend" }
            extraName.isNotBlank() -> extraName
            trigger == "slam" || trigger == "normal" -> "Aarav"
            else -> "Maya"
        }
        val defaultResponderId = if (defaultResponderName.equals("Aarav", ignoreCase = true)) {
            "aarav"
        } else {
            "maya"
        }

        val pick = when (trigger) {
            "slam" -> CompanionResponse(
                senderId = defaultResponderId,
                name = defaultResponderName,
                mode = MessageMode.NORMAL,
                text = "Felt that Bold message across the screen!"
            )
            "whisper" -> CompanionResponse(
                senderId = defaultResponderId,
                name = defaultResponderName,
                mode = MessageMode.WHISPER,
                text = "Keeping it quiet… tap to reveal this hidden message."
            )
            "resonate" -> CompanionResponse(
                senderId = defaultResponderId,
                name = defaultResponderName,
                mode = MessageMode.RESONATE,
                text = "Love how clean the italic font style looks."
            )
            "knock" -> CompanionResponse(
                senderId = defaultResponderId,
                name = defaultResponderName,
                mode = MessageMode.NORMAL,
                text = "Got your nudge—right here!"
            )
            "blend" -> CompanionResponse(
                senderId = defaultResponderId,
                name = defaultResponderName,
                mode = MessageMode.RESONATE,
                text = "Our live background lights just blended together."
            )
            else -> CompanionResponse(
                senderId = defaultResponderId,
                name = defaultResponderName,
                mode = MessageMode.NORMAL,
                text = "Got your message! The live background lighting looks awesome."
            )
        }

        val targetRoomId = activeRoom.id
        friendReplyJob = viewModelScope.launch {
            _uiState.update { it.copy(liveInkPreview = null) }
            delay(900L)
            if (_uiState.value.liveInkEnabled && _uiState.value.activeRoomId == targetRoomId) {
                val words = pick.text.split(" ")
                val sb = StringBuilder()
                for (i in words.indices) {
                    if (i > 0) sb.append(" ")
                    sb.append(words[i])
                    _uiState.update {
                        it.copy(
                            liveInkPreview = LiveInkPreviewState(
                                sender = pick.senderId,
                                name = pick.name,
                                visibleText = sb.toString()
                            )
                        )
                    }
                    delay(170L)
                }
                delay(340L)
                _uiState.update { it.copy(liveInkPreview = null) }
            }

            val latestRoom = currentActiveRoom() ?: activeRoom
            val replyId = "r_${System.currentTimeMillis()}"
            animatedMessageSeeds[replyId] = System.currentTimeMillis()
            repository.sendMessage(
                room = latestRoom,
                messageId = replyId,
                senderId = pick.senderId,
                senderName = pick.name,
                mode = pick.mode,
                text = pick.text,
                replyTo = null,
                seenByNames = listOf(pick.name, repository.currentUserDisplayName()),
                markUnreadForCurrentUser = (_uiState.value.activeRoomId != latestRoom.id)
            )
        }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        val seed = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                toastMessage = message,
                toastSeed = seed
            )
        }
        toastJob = viewModelScope.launch {
            delay(2400L)
            _uiState.update { state ->
                if (state.toastSeed == seed) state.copy(toastMessage = null) else state
            }
        }
    }

    fun stopAllBeforeSignOut() {
        friendReplyJob?.cancel()
        activeRoomMessagesJob?.cancel()
        audioEngine.stopTrack()
        audioEngine.stopAuraHum()
    }

    override fun onCleared() {
        super.onCleared()
        friendReplyJob?.cancel()
        activeRoomMessagesJob?.cancel()
        audioEngine.release()
    }

    private companion object {
        const val TAG = "KotoChatVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
