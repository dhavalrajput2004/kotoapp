package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ChatRoomUiModel
import com.example.model.LiftOffFlyerState
import com.example.model.MessageMode
import com.example.model.UiState
import com.example.ui.components.KotoAtmosphereBackground
import com.example.ui.components.KotoAuraOverlayCanvas
import com.example.ui.components.KotoComposer
import com.example.ui.components.KotoHeader
import com.example.ui.components.KotoLiveInkPreviewBubble
import com.example.ui.components.KotoMessageItem
import com.example.ui.components.KotoProfileAndQrDialog
import com.example.ui.components.KotoRoomQrDialog
import com.example.ui.theme.InstrumentSerifFontFamily
import com.example.ui.theme.KotoTheme
import com.example.ui.theme.LocalKotoPalette
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.viewmodel.KotoChatViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

private val EditorialCurve = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun KotoChatScreen(
    viewModel: KotoChatViewModel,
    onSignOutRequested: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val roomsState by viewModel.roomsState.collectAsStateWithLifecycle()
    val syncedContacts by viewModel.syncedContactsState.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfileState.collectAsStateWithLifecycle()
    val audioEnergy by viewModel.audioEnergy.collectAsStateWithLifecycle()

    val activeRoom = remember(uiState.activeRoomId, roomsState) {
        val id = uiState.activeRoomId ?: return@remember null
        (roomsState as? UiState.Success)?.data?.firstOrNull { it.id == id }
    }

    if (uiState.activeRoomId != null) {
        BackHandler {
            viewModel.closeActiveRoom()
        }
    }

    KotoTheme(editorialTheme = uiState.currentTheme) {
        val palette = LocalKotoPalette.current

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(palette.bgOuter)
                .statusBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            val isWideFrame = maxWidth > 540.dp
            val frameShape = if (isWideFrame) RoundedCornerShape(40.dp) else RoundedCornerShape(0.dp)
            val frameModifier = if (isWideFrame) {
                Modifier
                    .padding(16.dp)
                    .widthIn(max = 412.dp)
                    .heightIn(max = 852.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .shadow(28.dp, frameShape)
                    .clip(frameShape)
                    .background(palette.bg)
                    .border(1.dp, palette.border, frameShape)
            } else {
                Modifier
                    .fillMaxSize()
                    .background(palette.bg)
            }

            Box(modifier = frameModifier) {
                // 1. Live Ambient Lighting Background (drifting aurora + typing/audio reactive orbs)
                KotoAtmosphereBackground(
                    isPlaying = uiState.isPlaying,
                    audioEnergy = audioEnergy,
                    bpm = uiState.currentTheme.bpm,
                    isInChatRoom = uiState.activeRoomId != null,
                    typingPulseSeed = uiState.typingPulseSeed,
                    selectedTone = uiState.selectedTone
                )

                // 2. Chat List Inbox vs Active Chat Room
                if (uiState.activeRoomId == null) {
                    KotoEditorialInboxContent(
                        userProfile = userProfile,
                        currentTheme = uiState.currentTheme,
                        isPlaying = uiState.isPlaying,
                        inboxFilter = uiState.inboxFilter,
                        searchQuery = uiState.inboxSearchQuery,
                        roomsState = roomsState,
                        syncedContacts = syncedContacts,
                        isSyncingDeviceContacts = uiState.isSyncingDeviceContacts,
                        showCreateRoomSheet = uiState.showCreateRoomSheet,
                        showJoinCodeDialog = uiState.showJoinCodeDialog,
                        onSearchQueryChanged = viewModel::onInboxSearchQueryChanged,
                        onSelectFilter = viewModel::setInboxFilter,
                        onOpenRoom = viewModel::openRoom,
                        onToggleAudio = viewModel::toggleAudio,
                        onCycleTheme = viewModel::cycleTheme,
                        onShowCreateRoom = viewModel::setShowCreateRoomSheet,
                        onShowJoinCode = viewModel::setShowJoinCodeDialog,
                        onOpenProfileQr = { viewModel.setShowProfileQrDialog(true) },
                        onCreateRoom = viewModel::createNewRoom,
                        onAddPersonByPhone = viewModel::addPersonByPhone,
                        onAddPersonByUsername = viewModel::addPersonByUsername,
                        onJoinByCode = viewModel::joinRoomWithCode,
                        onInviteFriendByPhone = viewModel::inviteFriendByPhone,
                        onSaveUserProfile = viewModel::saveUserProfile,
                        onSyncDeviceContacts = viewModel::syncDeviceContacts,
                        onCopyToast = viewModel::showToast,
                        onSignOut = onSignOutRequested
                    )
                } else {
                    KotoActiveRoomStage(
                        activeRoom = activeRoom,
                        uiState = uiState,
                        viewModel = viewModel
                    )
                }

                // 3. My Profile & QR Code Card Modal Dialog
                if (uiState.showProfileQrDialog) {
                    KotoProfileAndQrDialog(
                        userProfile = userProfile,
                        onSaveProfile = viewModel::saveUserProfile,
                        onCopyMessage = viewModel::showToast,
                        onDismiss = { viewModel.setShowProfileQrDialog(false) }
                    )
                }

                // 4. Active Chat Room QR Code Card & Invite Modal Dialog
                if (uiState.showRoomQrDialog && activeRoom != null) {
                    KotoRoomQrDialog(
                        roomTitle = activeRoom.title,
                        roomSubtitle = activeRoom.subtitle,
                        inviteCode = activeRoom.inviteCode,
                        onCopyMessage = viewModel::showToast,
                        onDismiss = { viewModel.setShowRoomQrDialog(false) }
                    )
                }

                // 5. Floating Toast Notification Slot
                AnimatedVisibility(
                    visible = uiState.toastMessage != null,
                    enter = fadeIn(tween(220)) + slideInVertically(initialOffsetY = { -16 }, animationSpec = tween(250)),
                    exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { -16 }, animationSpec = tween(180)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 114.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.surfaceSolid,
                        border = BorderStroke(1.dp, palette.border),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = uiState.toastMessage.orEmpty(),
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = palette.ink,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KotoActiveRoomStage(
    activeRoom: ChatRoomUiModel?,
    uiState: com.example.viewmodel.KotoUiState,
    viewModel: KotoChatViewModel,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var frameRootOffset by remember { mutableStateOf(Offset.Zero) }
    var frameSize by remember { mutableStateOf(IntSize.Zero) }
    var inputFieldRootOffset by remember { mutableStateOf(Offset.Zero) }
    val bubbleRootOffsets = remember { mutableStateMapOf<String, Offset>() }

    // Whole-canvas recoil animation on Bold/Slam
    val canvasRecoilY = remember { Animatable(0f) }
    LaunchedEffect(uiState.canvasRecoilSeed) {
        if (uiState.canvasRecoilSeed > 0L) {
            canvasRecoilY.snapTo(0f)
            canvasRecoilY.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 420
                    0f at 0 using EditorialCurve
                    7f at 135 using EditorialCurve
                    (-2f) at 285 using EditorialCurve
                    0f at 420
                }
            )
        }
    }

    val filteredMessages = remember(uiState.messages, uiState.inRoomSearchQuery) {
        val q = uiState.inRoomSearchQuery.trim()
        if (q.isEmpty()) {
            uiState.messages
        } else {
            uiState.messages.filter { msg ->
                msg.text.contains(q, ignoreCase = true) ||
                    msg.name.contains(q, ignoreCase = true) ||
                    (msg.replyTo?.text?.contains(q, ignoreCase = true) == true)
            }
        }
    }

    // Auto-scroll to bottom when messages or live ink preview change
    LaunchedEffect(filteredMessages.size, uiState.liveInkPreview != null) {
        if (filteredMessages.isNotEmpty()) {
            listState.animateScrollToItem(filteredMessages.lastIndex)
        }
    }

    val blendDistanceThresholdPx = with(density) { 130.dp.toPx() }
    val touchSlopPx = with(density) { 14.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                frameRootOffset = coords.positionInRoot()
                frameSize = coords.size
            }
            .testTag("koto_phone_frame")
    ) {
        // 60fps Touch Light & Live Light Blend Canvas
        KotoAuraOverlayCanvas(
            friendAuraOn = uiState.friendAuraOn,
            friendAuraNormalizedPos = uiState.friendAuraNormalizedPos,
            userAuraActive = uiState.userAuraActive,
            userAuraPosPx = uiState.userAuraPosPx
        )

        Column(modifier = Modifier.fillMaxSize()) {
            KotoHeader(
                roomTitle = activeRoom?.title ?: "KŌTO",
                roomSubtitle = activeRoom?.subtitle ?: "online",
                inviteCode = activeRoom?.inviteCode.orEmpty(),
                hasCompanionBots = activeRoom?.hasCompanionBots ?: false,
                currentTheme = uiState.currentTheme,
                isPlaying = uiState.isPlaying,
                friendAuraOn = uiState.friendAuraOn,
                inRoomSearchOpen = uiState.inRoomSearchOpen,
                inRoomSearchQuery = uiState.inRoomSearchQuery,
                mayaKnockSeed = uiState.mayaKnockSeed,
                aaravKnockSeed = uiState.aaravKnockSeed,
                onBackToInbox = viewModel::closeActiveRoom,
                onToggleInRoomSearch = viewModel::toggleInRoomSearch,
                onInRoomSearchQueryChanged = viewModel::onInRoomSearchQueryChanged,
                onShareInviteCode = {
                    viewModel.setShowRoomQrDialog(true)
                },
                onPresenceTap = viewModel::handlePresenceTap,
                onToggleAudio = viewModel::toggleAudio,
                onCycleTheme = viewModel::cycleTheme,
                onToggleFriendAura = viewModel::toggleFriendAura
            )

            // Chat Stage (Hold empty canvas for Interactive Live Lighting)
            var stageRootOffset by remember { mutableStateOf(Offset.Zero) }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        stageRootOffset = coords.positionInRoot()
                    }
                    .pointerInput(uiState.friendAuraOn, uiState.friendAuraNormalizedPos, frameSize) {
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Final
                            )
                            if (down.isConsumed) return@awaitEachGesture

                            val initialStagePos = down.position
                            val initialFramePos = Offset(
                                x = initialStagePos.x + (stageRootOffset.x - frameRootOffset.x),
                                y = initialStagePos.y + (stageRootOffset.y - frameRootOffset.y)
                            )
                            var auraStarted = false
                            var cancelledByScrollOrBubble = false

                            val holdJob = scope.launch {
                                delay(165L)
                                if (!cancelledByScrollOrBubble) {
                                    auraStarted = true
                                    viewModel.startUserAura(initialFramePos)
                                    val friendCenter = Offset(
                                        x = frameSize.width * uiState.friendAuraNormalizedPos.x,
                                        y = frameSize.height * uiState.friendAuraNormalizedPos.y
                                    )
                                    val dist = hypot(
                                        (initialFramePos.x - friendCenter.x).toDouble(),
                                        (initialFramePos.y - friendCenter.y).toDouble()
                                    ).toFloat()
                                    viewModel.updateUserAuraPosition(
                                        posPx = initialFramePos,
                                        isCloseToFriend = dist < blendDistanceThresholdPx
                                    )
                                }
                            }

                            var pointerUp = false
                            while (!pointerUp) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Final)
                                val change = event.changes.firstOrNull()
                                if (change == null || !change.pressed) {
                                    pointerUp = true
                                } else {
                                    val moveDist = (change.position - initialStagePos).getDistance()
                                    if (!auraStarted && (change.isConsumed || moveDist > touchSlopPx)) {
                                        cancelledByScrollOrBubble = true
                                        holdJob.cancel()
                                        pointerUp = true
                                    } else if (auraStarted) {
                                        val framePos = Offset(
                                            x = change.position.x + (stageRootOffset.x - frameRootOffset.x),
                                            y = change.position.y + (stageRootOffset.y - frameRootOffset.y)
                                        )
                                        val friendCenter = Offset(
                                            x = frameSize.width * uiState.friendAuraNormalizedPos.x,
                                            y = frameSize.height * uiState.friendAuraNormalizedPos.y
                                        )
                                        val dist = hypot(
                                            (framePos.x - friendCenter.x).toDouble(),
                                            (framePos.y - friendCenter.y).toDouble()
                                        ).toFloat()
                                        viewModel.updateUserAuraPosition(
                                            posPx = framePos,
                                            isCloseToFriend = dist < blendDistanceThresholdPx
                                        )
                                    }
                                }
                            }

                            holdJob.cancel()
                            if (auraStarted) {
                                viewModel.stopUserAura()
                            }
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = canvasRecoilY.value.dp.toPx()
                        }
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("message_stream_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(
                            items = filteredMessages,
                            key = { it.id }
                        ) { msg ->
                            KotoMessageItem(
                                message = msg,
                                isHiddenForLiftOff = uiState.hiddenMessageIdDuringFlight == msg.id,
                                onBubbleTap = viewModel::onMessageBubbleTap,
                                onBubbleDoubleTap = viewModel::onMessageBubbleDoubleTap,
                                onSwipeReply = viewModel::attachReply,
                                onBubblePositioned = { id, rootPos ->
                                    bubbleRootOffsets[id] = rootPos
                                }
                            )
                        }
                    }

                    // Live Typing Real-Time Word-by-Word Preview
                    val livePreview = uiState.liveInkPreview
                    if (livePreview != null) {
                        KotoLiveInkPreviewBubble(preview = livePreview)
                    }
                }
            }

            // Bottom Composer with Live Input Font Styling
            KotoComposer(
                messageInput = uiState.messageInput,
                selectedTone = uiState.selectedTone,
                liveInkEnabled = uiState.liveInkEnabled,
                replyTo = uiState.replyTo,
                onInputChanged = viewModel::onMessageInputChanged,
                onSelectTone = viewModel::selectToneChip,
                onCycleToneStyle = viewModel::cycleToneStyle,
                onToggleLiveInk = viewModel::toggleLiveInk,
                onClearReply = viewModel::clearReply,
                onSendMessage = { mode -> viewModel.sendMessage(mode) },
                onGestureHudDirectionChanged = viewModel::onGestureHudDirectionChanged,
                onInputPositioned = { rootOffset ->
                    inputFieldRootOffset = rootOffset
                }
            )
        }

        // True Text Lift-Off Flyer Animation Overlay
        val flyer = uiState.liftOffFlyer
        if (flyer != null) {
            val startInFrame = Offset(
                x = (inputFieldRootOffset.x - frameRootOffset.x + with(density) { 8.dp.toPx() })
                    .coerceAtLeast(16f),
                y = (inputFieldRootOffset.y - frameRootOffset.y + with(density) { 3.dp.toPx() })
                    .coerceAtLeast(16f)
            )
            val rawTargetRoot = bubbleRootOffsets[flyer.targetMessageId]
            val targetInFrame = if (rawTargetRoot != null) {
                Offset(
                    x = (rawTargetRoot.x - frameRootOffset.x).coerceAtLeast(16f),
                    y = (rawTargetRoot.y - frameRootOffset.y).coerceAtLeast(16f)
                )
            } else {
                Offset(
                    x = (frameSize.width - with(density) { 220.dp.toPx() }).coerceAtLeast(24f),
                    y = (startInFrame.y - with(density) { 120.dp.toPx() }).coerceAtLeast(80f)
                )
            }

            LiftOffFlyerOverlay(
                flyer = flyer,
                startOffset = startInFrame,
                targetOffset = targetInFrame
            )
        }
    }
}

@Composable
private fun LiftOffFlyerOverlay(
    flyer: LiftOffFlyerState,
    startOffset: Offset,
    targetOffset: Offset
) {
    val palette = LocalKotoPalette.current
    val density = LocalDensity.current
    val progress = remember(flyer.id) { Animatable(0f) }
    val durationMs = if (flyer.mode == MessageMode.SLAM) 265 else 335

    LaunchedEffect(flyer.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = EditorialCurve)
        )
    }

    val p = progress.value
    val dx = targetOffset.x - startOffset.x
    val dy = targetOffset.y - startOffset.y
    val arcLiftPx = with(density) { 16.dp.toPx() }

    val currentX = when {
        p < 0.55f -> {
            val t = p / 0.55f
            startOffset.x + dx * 0.45f * t
        }
        else -> {
            val t = (p - 0.55f) / 0.45f
            startOffset.x + dx * (0.45f + 0.55f * t)
        }
    }
    val currentY = when {
        p < 0.55f -> {
            val t = p / 0.55f
            startOffset.y + (dy * 0.65f - arcLiftPx) * t
        }
        else -> {
            val t = (p - 0.55f) / 0.45f
            val midY = startOffset.y + (dy * 0.65f - arcLiftPx)
            midY + (targetOffset.y - midY) * t
        }
    }
    val currentScale = when {
        p < 0.55f -> {
            val t = p / 0.55f
            0.95f + (1.03f - 0.95f) * t
        }
        else -> {
            val t = (p - 0.55f) / 0.45f
            1.03f - 0.03f * t
        }
    }

    val isItalicSerif = flyer.mode == MessageMode.RESONATE || flyer.mode == MessageMode.WHISPER
    val isBold = flyer.mode == MessageMode.SLAM

    Surface(
        modifier = Modifier
            .offset { IntOffset(currentX.roundToInt(), currentY.roundToInt()) }
            .graphicsLayer {
                scaleX = currentScale
                scaleY = currentScale
                alpha = 0.96f
            }
            .widthIn(max = 260.dp),
        shape = RoundedCornerShape(16.dp),
        color = palette.bubbleMe,
        border = BorderStroke(1.dp, palette.bubbleMeBorder),
        shadowElevation = 2.dp
    ) {
        Text(
            text = flyer.text,
            fontFamily = if (isItalicSerif) InstrumentSerifFontFamily else PlusJakartaSansFontFamily,
            fontStyle = if (isItalicSerif) FontStyle.Italic else FontStyle.Normal,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            fontSize = if (isItalicSerif) 17.sp else 14.sp,
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
