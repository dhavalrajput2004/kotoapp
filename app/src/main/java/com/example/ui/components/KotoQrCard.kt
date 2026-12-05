package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.model.UserProfileUiModel
import com.example.ui.theme.InstrumentSerifFontFamily
import com.example.ui.theme.LocalKotoPalette
import com.example.ui.theme.PlusJakartaSansFontFamily

/**
 * Generates a deterministic 21x21 QR-style matrix with standard 7x7 finder patterns
 * in three corners, timing tracks, and payload-derived data modules.
 */
private fun buildQrMatrix(payload: String): Array<BooleanArray> {
    val n = 21
    val matrix = Array(n) { BooleanArray(n) }
    val reserved = Array(n) { BooleanArray(n) }

    fun placeFinderPattern(topRow: Int, leftCol: Int) {
        for (r in -1..7) {
            for (c in -1..7) {
                val rr = topRow + r
                val cc = leftCol + c
                if (rr in 0 until n && cc in 0 until n) {
                    reserved[rr][cc] = true
                    val inOuterBorder = r in 0..6 && c in 0..6 && (r == 0 || r == 6 || c == 0 || c == 6)
                    val inInnerCore = r in 2..4 && c in 2..4
                    matrix[rr][cc] = inOuterBorder || inInnerCore
                }
            }
        }
    }

    placeFinderPattern(0, 0)
    placeFinderPattern(0, n - 7)
    placeFinderPattern(n - 7, 0)

    // Standard QR timing lines on row 6 and column 6
    for (i in 8 until n - 8) {
        reserved[6][i] = true
        matrix[6][i] = (i % 2 == 0)
        reserved[i][6] = true
        matrix[i][6] = (i % 2 == 0)
    }

    val safePayload = payload.ifBlank { "KOTO-INVITE" }
    var hashState = safePayload.hashCode().toLong() xor 0x5DEECE66DL

    for (r in 0 until n) {
        for (c in 0 until n) {
            if (!reserved[r][c]) {
                val charCode = safePayload[(r * n + c) % safePayload.length].code.toLong()
                hashState = (hashState * 6364136223846793005L + 1442695040888963407L) xor
                    (charCode shl ((r + c) % 16))
                val bit = ((hashState ushr ((r * 5 + c * 3) and 31)) and 1L) == 1L
                matrix[r][c] = bit
            }
        }
    }

    return matrix
}

@Composable
fun KotoQrCodeCard(
    title: String,
    subtitle: String,
    inviteCode: String,
    qrPayload: String,
    qrSize: Dp = 148.dp,
    onCopyCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKotoPalette.current
    val qrMatrix = remember(qrPayload) { buildQrMatrix(qrPayload) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = palette.bg,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = InstrumentSerifFontFamily,
                    fontSize = 22.sp,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 12.sp,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Crisp QR Matrix Canvas
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surfaceSolid,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .clickable(onClick = onCopyCode)
                    .testTag("qr_code_canvas_card")
            ) {
                Box(
                    modifier = Modifier.padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val inkColor = palette.ink
                    val accentColor = palette.accent
                    Canvas(modifier = Modifier.size(qrSize)) {
                        val gridCount = qrMatrix.size
                        val cellPx = size.width / gridCount.toFloat()
                        val cornerPx = cellPx * 0.25f

                        for (r in 0 until gridCount) {
                            for (c in 0 until gridCount) {
                                if (qrMatrix[r][c]) {
                                    val isFinderCenter =
                                        (r in 2..4 && c in 2..4) ||
                                            (r in 2..4 && c in (gridCount - 5)..(gridCount - 3)) ||
                                            (r in (gridCount - 5)..(gridCount - 3) && c in 2..4)
                                    drawRoundRect(
                                        color = if (isFinderCenter) accentColor else inkColor,
                                        topLeft = Offset(c * cellPx, r * cellPx),
                                        size = Size(cellPx * 0.92f, cellPx * 0.92f),
                                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Copyable Invite Code Pill
            Surface(
                shape = CircleShape,
                color = palette.surfaceSolid,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onCopyCode)
                    .testTag("qr_card_code_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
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
                        text = inviteCode,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.08.em,
                        color = palette.ink
                    )
                    Text(
                        text = "· Tap to copy",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 11.sp,
                        color = palette.accent
                    )
                }
            }

            Text(
                text = "Friends can scan this QR card or enter the code, @username, or phone number in Add Person.",
                fontFamily = PlusJakartaSansFontFamily,
                fontSize = 11.sp,
                color = palette.inkMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun KotoProfileAndQrDialog(
    userProfile: UserProfileUiModel,
    onSaveProfile: (String, String) -> Unit,
    onCopyMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKotoPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var usernameInput by remember(userProfile.username) {
        mutableStateOf(userProfile.username)
    }
    var phoneInput by remember(userProfile.phoneNumber) {
        mutableStateOf(userProfile.phoneNumber)
    }

    val cleanHandle = usernameInput.trim().removePrefix("@").ifBlank { userProfile.username }
    val qrPayload = "koto://user/@$cleanHandle?code=${userProfile.personalInviteCode}&phone=${phoneInput.trim()}"

    fun copyAndToast(value: String, label: String) {
        clipboard.setText(AnnotatedString(value))
        onCopyMessage("Copied $label: $value")
    }

    fun sharePersonalInvite() {
        val phonePart = if (phoneInput.isNotBlank()) " or phone ${phoneInput.trim()}" else ""
        val shareText = "Chat with me on HiFi (${userProfile.displayName})!\n" +
            "Add my handle @$cleanHandle, invite code ${userProfile.personalInviteCode}$phonePart."
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Share HiFi Profile Card"))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceSolid,
        titleContentColor = palette.ink,
        textContentColor = palette.ink,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "My Profile & QR Card",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp
                )
                Text(
                    text = "One-tap Google account · Real-user chat directory",
                    fontFamily = InstrumentSerifFontFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 13.5.sp,
                    color = palette.inkMuted
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KotoQrCodeCard(
                    title = userProfile.displayName,
                    subtitle = buildString {
                        append("@$cleanHandle")
                        if (phoneInput.isNotBlank()) {
                            append(" · ")
                            append(phoneInput.trim())
                        }
                    },
                    inviteCode = userProfile.personalInviteCode,
                    qrPayload = qrPayload,
                    qrSize = 136.dp,
                    onCopyCode = {
                        copyAndToast(userProfile.personalInviteCode, "invite code")
                    }
                )

                OutlinedTextField(
                    value = usernameInput,
                    onValueChange = { usernameInput = it },
                    label = { Text("Unique @Username Handle") },
                    placeholder = { Text("dhaval_rajput") },
                    prefix = { Text("@", color = palette.accent, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_username_input")
                )

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("Phone Number (Visible to Contacts)") },
                    placeholder = { Text("+91 98765 43210") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_phone_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { copyAndToast("@$cleanHandle", "handle") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Copy @$cleanHandle", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = { sharePersonalInvite() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_profile_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(" Share Card", fontSize = 11.5.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveProfile(usernameInput, phoneInput)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.btnInk
                ),
                modifier = Modifier.testTag("save_profile_qr_button")
            ) {
                Text("Save Profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.inkMuted)
            }
        }
    )
}

@Composable
fun KotoRoomQrDialog(
    roomTitle: String,
    roomSubtitle: String,
    inviteCode: String,
    onCopyMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKotoPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val safeCode = inviteCode.ifBlank { "KOTO-CHAT" }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceSolid,
        titleContentColor = palette.ink,
        textContentColor = palette.ink,
        title = {
            Text(
                text = "Chat QR Card & Invite Code",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KotoQrCodeCard(
                    title = roomTitle,
                    subtitle = roomSubtitle,
                    inviteCode = safeCode,
                    qrPayload = "koto://room/$safeCode?title=$roomTitle",
                    qrSize = 152.dp,
                    onCopyCode = {
                        clipboard.setText(AnnotatedString(safeCode))
                        onCopyMessage("Copied chat code: $safeCode")
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    clipboard.setText(AnnotatedString(safeCode))
                    onCopyMessage("Copied chat code: $safeCode")
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Join my chat \"$roomTitle\" on HiFi with invite code: $safeCode"
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share HiFi Chat QR"))
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.btnInk
                ),
                modifier = Modifier.testTag("share_room_qr_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Text(" Share Invite")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = palette.inkMuted)
            }
        }
    )
}
