package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChatRoomDocument
import com.example.model.ChatRoomUiModel
import com.example.model.DeviceContactEntry
import com.example.model.MessageMode
import com.example.model.ReplyQuote
import com.example.model.RoomKind
import com.example.model.RoomMessageDocument
import com.example.model.SyncedContactDocument
import com.example.model.SyncedContactUiModel
import com.example.model.UserDirectoryDocument
import com.example.model.UserProfileDocument
import com.example.model.UserProfileUiModel
import com.example.ui.theme.KotoEditorialTheme
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.random.Random

class KotoFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "User must be signed in with Google before accessing Firestore."
        }
        return uid
    }

    fun currentUserDisplayName(): String {
        val user = auth.currentUser
        val raw = user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "You"
        return raw.take(80)
    }

    fun currentUserEmail(): String? = auth.currentUser?.email?.take(160)

    fun defaultUsernameForUser(displayName: String, uid: String): String {
        val base = displayName.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(22)
        return if (base.length >= 2) {
            base
        } else {
            "user_${uid.take(6).lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "k")}"
        }
    }

    fun personalInviteCodeForUsername(username: String, uid: String): String {
        val clean = normalizeUsername(username).uppercase(Locale.US).replace("_", "")
        val suffix = uid.take(4).uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "K")
        val prefix = clean.take(6).ifBlank { "USER" }
        return "$prefix-$suffix".take(20)
    }

    fun observeRooms(userId: String): Flow<List<ChatRoomUiModel>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    val docs = snapshot.toObjects(
                        ChatRoomDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    docs.map { it.toUiModel(uid) }
                        .sortedByDescending { it.updatedAtMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSyncedContacts(userId: String): Flow<List<SyncedContactUiModel>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid/contacts"
        emitAll(
            db.collection("users").document(uid).collection("contacts")
                .snapshots()
                .map { snapshot ->
                    val docs = snapshot.toObjects(
                        SyncedContactDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    docs.map { it.toUiModel() }
                        .sortedWith(
                            compareByDescending<SyncedContactUiModel> { it.isRegisteredOnKoto }
                                .thenBy { it.contactName.lowercase(Locale.US) }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfileUiModel> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    val profile = snapshot.toObject(
                        UserProfileDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val disp = profile?.displayName?.ifBlank { currentUserDisplayName() }
                        ?: currentUserDisplayName()
                    val uname = profile?.username?.takeIf { it.isNotBlank() }
                        ?: defaultUsernameForUser(disp, uid)
                    val phone = profile?.phoneNumber.orEmpty()
                    val inviteCode = personalInviteCodeForUsername(uname, uid)
                    UserProfileUiModel(
                        uid = uid,
                        displayName = disp,
                        username = uname,
                        phoneNumber = phone,
                        personalInviteCode = inviteCode
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String, roomId: String): Flow<List<RoomMessageDocument>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        require(roomId.isNotBlank()) { "Room ID must not be blank" }
        val path = "rooms/$roomId/messages"
        emitAll(
            db.collection("rooms").document(roomId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    val docs = snapshot.toObjects(
                        RoomMessageDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    docs.sortedBy { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserAndDefaultRooms(userId: String): Result<Unit> {
        var currentPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val displayName = currentUserDisplayName()
            val email = currentUserEmail()
            val defaultUsername = defaultUsernameForUser(displayName, uid)

            val resolvedUsername: String
            val resolvedPhone: String

            if (!userSnap.exists()) {
                resolvedUsername = defaultUsername
                resolvedPhone = ""
                val createProfileMap = mapOf(
                    "uid" to uid,
                    "displayName" to displayName,
                    "username" to resolvedUsername,
                    "email" to email,
                    "preferredTheme" to "linen",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(createProfileMap).await()
            } else {
                val existingUsername = userSnap.getString("username").orEmpty()
                resolvedUsername = existingUsername.ifBlank { defaultUsername }
                resolvedPhone = userSnap.getString("phoneNumber").orEmpty()
                val updateProfileMap = mapOf(
                    "displayName" to displayName,
                    "username" to resolvedUsername,
                    "email" to email,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.update(updateProfileMap).await()
            }

            // Register the user's @username and phone number in /directory so other real users can find them
            upsertDirectoryEntry(
                uid = uid,
                displayName = displayName,
                username = resolvedUsername,
                phoneNumber = resolvedPhone
            )

            currentPath = "rooms"
            val existingRooms = db.collection("rooms")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()

            if (existingRooms.isEmpty) {
                seedDefaultRoomsForUser(uid, displayName)
            }

            currentPath = "users/$uid/contacts"
            val existingContacts = userRef.collection("contacts").get().await()
            if (existingContacts.isEmpty) {
                seedDefaultContactsForUser(uid)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    private suspend fun upsertDirectoryEntry(
        uid: String,
        displayName: String,
        username: String,
        phoneNumber: String
    ) {
        val cleanUsername = normalizeUsername(username)
        if (cleanUsername.length !in 2..32) return

        val inviteCode = personalInviteCodeForUsername(cleanUsername, uid)
        val userRoomId = usernameToRoomId(cleanUsername)
        val userDirKey = "user_$cleanUsername"
        val userDirRef = db.collection("directory").document(userDirKey)

        try {
            val snap = userDirRef.get().await()
            if (!snap.exists()) {
                userDirRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "displayName" to displayName.take(80),
                        "username" to cleanUsername,
                        "phoneNumber" to phoneNumber.take(40),
                        "inviteCode" to inviteCode,
                        "roomId" to userRoomId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (snap.getString("ownerUid") == uid) {
                userDirRef.update(
                    mapOf(
                        "displayName" to displayName.take(80),
                        "username" to cleanUsername,
                        "phoneNumber" to phoneNumber.take(40),
                        "inviteCode" to inviteCode,
                        "roomId" to userRoomId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (_: Exception) {
            // Directory collision with another user's handle is ignored gracefully
        }

        val phoneDigits = KotoContactsHelper.normalizePhoneDigits(phoneNumber)
        if (phoneDigits.length in 6..15) {
            val phoneDirKey = "phone_$phoneDigits"
            val phoneDirRef = db.collection("directory").document(phoneDirKey)
            val phoneRoomId = inviteCodeToRoomId(phoneDigits)
            try {
                val phoneSnap = phoneDirRef.get().await()
                if (!phoneSnap.exists()) {
                    phoneDirRef.set(
                        mapOf(
                            "ownerUid" to uid,
                            "displayName" to displayName.take(80),
                            "username" to cleanUsername,
                            "phoneNumber" to phoneNumber.take(40),
                            "inviteCode" to phoneDigits,
                            "roomId" to phoneRoomId,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else if (phoneSnap.getString("ownerUid") == uid) {
                    phoneDirRef.update(
                        mapOf(
                            "displayName" to displayName.take(80),
                            "username" to cleanUsername,
                            "phoneNumber" to phoneNumber.take(40),
                            "inviteCode" to phoneDigits,
                            "roomId" to phoneRoomId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (_: Exception) {
                // Ignore directory collision
            }
        }
    }

    suspend fun saveUserProfileDetails(
        rawPhone: String,
        rawUsername: String
    ): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val cleanedPhone = rawPhone.trim().take(40)
            val cleanedUsername = normalizeUsername(rawUsername)
            require(cleanedUsername.length in 2..32) {
                "Username must be 2–32 letters, numbers, or underscores."
            }

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val updateMap = mutableMapOf<String, Any>(
                "username" to cleanedUsername,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanedPhone.isNotBlank()) {
                updateMap["phoneNumber"] = cleanedPhone
            }
            userRef.update(updateMap).await()

            upsertDirectoryEntry(
                uid = uid,
                displayName = currentUserDisplayName(),
                username = cleanedUsername,
                phoneNumber = cleanedPhone
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveUserPhoneNumber(rawPhone: String): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val cleanedPhone = rawPhone.trim().take(40)
            require(cleanedPhone.length >= 4) { "Enter a valid phone number." }
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "phoneNumber" to cleanedPhone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val snap = userRef.get().await()
            val disp = currentUserDisplayName()
            val uname = snap.getString("username")?.takeIf { it.isNotBlank() }
                ?: defaultUsernameForUser(disp, uid)
            upsertDirectoryEntry(
                uid = uid,
                displayName = disp,
                username = uname,
                phoneNumber = cleanedPhone
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun seedDefaultContactsForUser(uid: String) {
        val suffix = uid.take(6).replace(Regex("[^a-zA-Z0-9]"), "x").ifBlank { "user" }
        val contactsRef = db.collection("users").document(uid).collection("contacts")
        val initialContacts = listOf(
            mapOf(
                "ownerUid" to uid,
                "contactName" to "Maya Lin",
                "phoneNumber" to "+1 555 234 8891",
                "normalizedPhone" to "15552348891",
                "isRegisteredOnKoto" to true,
                "invitedCount" to 0L,
                "roomId" to "dm_maya_$suffix",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "ownerUid" to uid,
                "contactName" to "Aarav Mehta",
                "phoneNumber" to "+1 555 892 4410",
                "normalizedPhone" to "15558924410",
                "isRegisteredOnKoto" to true,
                "invitedCount" to 0L,
                "roomId" to "dm_aarav_$suffix",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "ownerUid" to uid,
                "contactName" to "Rahul Sharma",
                "phoneNumber" to "+91 98765 43210",
                "normalizedPhone" to "919876543210",
                "isRegisteredOnKoto" to false,
                "invitedCount" to 0L,
                "roomId" to inviteCodeToRoomId("919876543210"),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "ownerUid" to uid,
                "contactName" to "Priya Patel",
                "phoneNumber" to "+91 98201 55432",
                "normalizedPhone" to "919820155432",
                "isRegisteredOnKoto" to false,
                "invitedCount" to 0L,
                "roomId" to inviteCodeToRoomId("919820155432"),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "ownerUid" to uid,
                "contactName" to "Sophia Chen",
                "phoneNumber" to "+1 555 309 2214",
                "normalizedPhone" to "15553092214",
                "isRegisteredOnKoto" to false,
                "invitedCount" to 0L,
                "roomId" to inviteCodeToRoomId("15553092214"),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        initialContacts.forEach { contactMap ->
            val norm = contactMap["normalizedPhone"] as String
            contactsRef.document("contact_$norm").set(contactMap).await()
        }
    }

    suspend fun syncDeviceContactsToFirebase(
        deviceContacts: List<DeviceContactEntry>
    ): Result<Int> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val contactsCol = db.collection("users").document(uid).collection("contacts")
            docPath = contactsCol.path

            val existingSnap = contactsCol.get().await()
            val existingIds = existingSnap.documents.map { it.id }.toSet()

            var syncedCount = 0
            for (entry in deviceContacts) {
                val norm = entry.normalizedPhone
                if (norm.length !in 4..20) continue
                val contactDocId = "contact_$norm"
                val contactRef = contactsCol.document(contactDocId)
                docPath = contactRef.path

                if (existingIds.contains(contactDocId)) {
                    contactRef.update(
                        mapOf(
                            "contactName" to entry.name.take(80),
                            "phoneNumber" to entry.phoneNumber.take(40),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    contactRef.set(
                        mapOf(
                            "ownerUid" to uid,
                            "contactName" to entry.name.take(80),
                            "phoneNumber" to entry.phoneNumber.take(40),
                            "normalizedPhone" to norm,
                            "isRegisteredOnKoto" to false,
                            "invitedCount" to 0L,
                            "roomId" to inviteCodeToRoomId(norm),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                syncedCount++
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertSingleSyncedContact(
        rawPhoneInput: String,
        contactName: String,
        isRegistered: Boolean,
        incrementInvite: Boolean = false
    ): Result<SyncedContactUiModel> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val formattedPhone = rawPhoneInput.trim().take(40)
            val normalizedKey = KotoContactsHelper.normalizePhoneDigits(rawPhoneInput)
            require(normalizedKey.length in 4..20) {
                "Please enter a valid phone number."
            }
            val cleanName = contactName.trim().ifBlank { formattedPhone }.take(80)
            val contactDocId = "contact_$normalizedKey"
            val roomId = inviteCodeToRoomId(normalizedKey)
            val contactRef = db.collection("users").document(uid)
                .collection("contacts").document(contactDocId)
            docPath = contactRef.path

            val snap = contactRef.get().await()
            val nextInviteCount = if (snap.exists()) {
                val currentCount = snap.getLong("invitedCount") ?: 0L
                if (incrementInvite) currentCount + 1L else currentCount
            } else {
                if (incrementInvite) 1L else 0L
            }

            if (snap.exists()) {
                val existingRegistered = snap.getBoolean("isRegisteredOnKoto") ?: false
                contactRef.update(
                    mapOf(
                        "contactName" to cleanName,
                        "phoneNumber" to formattedPhone,
                        "isRegisteredOnKoto" to (existingRegistered || isRegistered),
                        "invitedCount" to nextInviteCount,
                        "roomId" to roomId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                contactRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "contactName" to cleanName,
                        "phoneNumber" to formattedPhone,
                        "normalizedPhone" to normalizedKey,
                        "isRegisteredOnKoto" to isRegistered,
                        "invitedCount" to nextInviteCount,
                        "roomId" to roomId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(
                SyncedContactUiModel(
                    id = contactDocId,
                    contactName = cleanName,
                    phoneNumber = formattedPhone,
                    normalizedPhone = normalizedKey,
                    isRegisteredOnKoto = isRegistered,
                    invitedCount = nextInviteCount.toInt(),
                    roomId = roomId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun seedDefaultRoomsForUser(uid: String, displayName: String) {
        val suffix = uid.take(6).replace(Regex("[^a-zA-Z0-9]"), "x").ifBlank { "user" }
        val loftRoomId = "loft_quiet_$suffix"
        val mayaDmId = "dm_maya_$suffix"
        val aaravDmId = "dm_aarav_$suffix"
        val inviteSuffix = uid.take(4).uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "K")

        // 1. Friends Group (Sample Shared Group with Maya & Aarav)
        val loftRef = db.collection("rooms").document(loftRoomId)
        loftRef.set(
            mapOf(
                "title" to "Friends Group",
                "subtitle" to "Maya, Aarav & $displayName",
                "roomKind" to "loft",
                "themeId" to "linen",
                "inviteCode" to "GRP-$inviteSuffix",
                "allowJoin" to true,
                "hasCompanionBots" to true,
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "lastMessageText" to "Tap Aa in the message box to switch your live font style.",
                "lastMessageSenderName" to displayName,
                "lastMessageMode" to "normal",
                "messageCount" to 4L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val initialLoftMessages = listOf(
            mapOf(
                "roomId" to loftRoomId,
                "ownerUid" to uid,
                "senderId" to "maya",
                "senderName" to "Maya",
                "mode" to "normal",
                "text" to "Put the kettle on and opened the window. The evening air finally cooled down.",
                "whisperRevealed" to true,
                "reacted" to false,
                "reactionCount" to 0L,
                "seenByNames" to listOf("Maya", "Aarav", displayName),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "roomId" to loftRoomId,
                "ownerUid" to uid,
                "senderId" to "aarav",
                "senderName" to "Aarav",
                "mode" to "whisper",
                "text" to "Quietly replaying that vinyl loop from last Sunday—still my favorite.",
                "whisperRevealed" to false,
                "reacted" to false,
                "reactionCount" to 0L,
                "seenByNames" to listOf("Aarav", "Maya"),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "roomId" to loftRoomId,
                "ownerUid" to uid,
                "senderId" to "maya",
                "senderName" to "Maya",
                "mode" to "resonate",
                "text" to "Some chats feel like sitting together by a warm window.",
                "whisperRevealed" to true,
                "reacted" to true,
                "reactionCount" to 1L,
                "seenByNames" to listOf("Maya", "Aarav", displayName),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "roomId" to loftRoomId,
                "ownerUid" to uid,
                "senderId" to uid,
                "senderName" to displayName,
                "mode" to "normal",
                "text" to "Tap Aa in the message box to switch your live font style.",
                "whisperRevealed" to true,
                "reacted" to false,
                "reactionCount" to 0L,
                "seenByNames" to listOf(displayName, "Maya", "Aarav"),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        initialLoftMessages.forEachIndexed { idx, msgMap ->
            loftRef.collection("messages").document("seed_m${idx + 1}").set(msgMap).await()
        }

        // 2. Maya Lin (Sample 1-on-1 Chat with companion bot)
        val mayaRef = db.collection("rooms").document(mayaDmId)
        mayaRef.set(
            mapOf(
                "title" to "Maya Lin",
                "subtitle" to "+1 555 234 8891",
                "roomKind" to "dm",
                "themeId" to "matcha",
                "inviteCode" to "15552348891",
                "allowJoin" to false,
                "hasCompanionBots" to true,
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "readByUids" to emptyList<String>(),
                "lastMessageText" to "Saved a fresh matcha playlist for our afternoon study session.",
                "lastMessageSenderName" to "Maya",
                "lastMessageMode" to "resonate",
                "messageCount" to 2L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        mayaRef.collection("messages").document("seed_maya_1").set(
            mapOf(
                "roomId" to mayaDmId,
                "ownerUid" to uid,
                "senderId" to "maya",
                "senderName" to "Maya",
                "mode" to "normal",
                "text" to "Hey $displayName, the rain just started tapping against the skylight.",
                "whisperRevealed" to true,
                "reacted" to false,
                "reactionCount" to 0L,
                "seenByNames" to listOf("Maya"),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        mayaRef.collection("messages").document("seed_maya_2").set(
            mapOf(
                "roomId" to mayaDmId,
                "ownerUid" to uid,
                "senderId" to "maya",
                "senderName" to "Maya",
                "mode" to "resonate",
                "text" to "Saved a fresh matcha playlist for our afternoon study session.",
                "whisperRevealed" to true,
                "reacted" to false,
                "reactionCount" to 0L,
                "seenByNames" to listOf("Maya"),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        // 3. Aarav Mehta (Sample 1-on-1 Chat with companion bot)
        val aaravRef = db.collection("rooms").document(aaravDmId)
        aaravRef.set(
            mapOf(
                "title" to "Aarav Mehta",
                "subtitle" to "+1 555 892 4410",
                "roomKind" to "dm",
                "themeId" to "midnight",
                "inviteCode" to "15558924410",
                "allowJoin" to false,
                "hasCompanionBots" to true,
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "lastMessageText" to "Try holding the Send button and sliding up for a Bold Slam message.",
                "lastMessageSenderName" to "Aarav",
                "lastMessageMode" to "normal",
                "messageCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        aaravRef.collection("messages").document("seed_aarav_1").set(
            mapOf(
                "roomId" to aaravDmId,
                "ownerUid" to uid,
                "senderId" to "aarav",
                "senderName" to "Aarav",
                "mode" to "normal",
                "text" to "Try holding the Send button and sliding up for a Bold Slam message.",
                "whisperRevealed" to true,
                "reacted" to false,
                "reactionCount" to 0L,
                "seenByNames" to listOf("Aarav", displayName),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun addPersonByUsername(
        rawUsername: String,
        theme: KotoEditorialTheme,
        existingRooms: List<ChatRoomUiModel>
    ): Result<String> {
        var docPath = "directory"
        return try {
            val uid = requireUserId()
            val cleanedHandle = normalizeUsername(rawUsername)
            require(cleanedHandle.length in 2..32) {
                "Enter a valid @username (e.g. @rahul)"
            }

            // 1. Check /directory/user_<handle> in Firebase to see if this real user is registered
            val dirRef = db.collection("directory").document("user_$cleanedHandle")
            docPath = dirRef.path
            val dirSnap = try {
                dirRef.get().await()
            } catch (_: Exception) {
                null
            }
            val dirEntry = dirSnap?.toObject(UserDirectoryDocument::class.java)

            val resolvedTitle = dirEntry?.displayName?.takeIf { it.isNotBlank() }
                ?: "@$cleanedHandle"
            val resolvedSubtitle = if (!dirEntry?.phoneNumber.isNullOrBlank()) {
                "@$cleanedHandle · ${dirEntry?.phoneNumber}"
            } else {
                "@$cleanedHandle"
            }
            val inviteCode = dirEntry?.inviteCode?.takeIf { it.length in 4..20 }
                ?: "AT-${cleanedHandle.uppercase(Locale.US).replace("_", "").take(14)}".padEnd(4, 'X')
            val targetRoomId = dirEntry?.roomId?.takeIf { it.isNotBlank() }
                ?: usernameToRoomId(cleanedHandle)

            // 2. Check if already in user's existing rooms
            val existingMatch = existingRooms.firstOrNull { room ->
                room.id == targetRoomId ||
                    room.subtitle.contains("@$cleanedHandle", ignoreCase = true) ||
                    room.inviteCode.equals(inviteCode, ignoreCase = true)
            }
            if (existingMatch != null) {
                return Result.success(existingMatch.id)
            }

            val roomRef = db.collection("rooms").document(targetRoomId)
            docPath = roomRef.path

            // 3. Try joining existing shared room via Action 2
            val joinedExisting = try {
                roomRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "readByUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                true
            } catch (_: Exception) {
                false
            }
            if (joinedExisting) {
                return Result.success(targetRoomId)
            }

            // 4. Otherwise create a real-user 1-on-1 chat (hasCompanionBots = false!)
            val senderName = currentUserDisplayName()
            val welcomeText = "Connected with $resolvedTitle (@$cleanedHandle)"
            val roomPayload = mapOf(
                "title" to resolvedTitle.take(80),
                "subtitle" to resolvedSubtitle.take(120),
                "roomKind" to RoomKind.DM.id,
                "themeId" to theme.id,
                "inviteCode" to inviteCode.take(20),
                "allowJoin" to true,
                "hasCompanionBots" to false, // Real users only in new chats!
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "lastMessageText" to welcomeText,
                "lastMessageSenderName" to senderName,
                "lastMessageMode" to "normal",
                "messageCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(roomPayload).await()

            roomRef.collection("messages").document("welcome_1").set(
                mapOf(
                    "roomId" to targetRoomId,
                    "ownerUid" to uid,
                    "senderId" to uid,
                    "senderName" to senderName,
                    "mode" to "normal",
                    "text" to welcomeText,
                    "whisperRevealed" to true,
                    "reacted" to false,
                    "reactionCount" to 0L,
                    "seenByNames" to listOf(senderName),
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(targetRoomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addPersonByPhoneNumber(
        rawPhoneInput: String,
        contactName: String,
        theme: KotoEditorialTheme,
        existingRooms: List<ChatRoomUiModel>,
        markInvited: Boolean = false
    ): Result<String> {
        var docPath = "rooms"
        return try {
            val uid = requireUserId()
            val trimmedInput = rawPhoneInput.trim()

            // If user typed an @username into the input, route to username lookup
            if (trimmedInput.startsWith("@")) {
                return addPersonByUsername(trimmedInput, theme, existingRooms)
            }

            val digitsOnly = trimmedInput.filter { it.isDigit() }
            val normalizedKey = if (digitsOnly.length >= 6) {
                digitsOnly.takeLast(15)
            } else {
                trimmedInput.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(18)
            }
            require(normalizedKey.length >= 4) {
                "Please enter a valid phone number or invite code."
            }

            // Look up /directory/phone_<digits> to see if this contact is registered on Koto
            var directoryName = ""
            var directoryUsername = ""
            if (digitsOnly.length >= 6) {
                try {
                    val dirSnap = db.collection("directory")
                        .document("phone_$normalizedKey")
                        .get()
                        .await()
                    if (dirSnap.exists()) {
                        directoryName = dirSnap.getString("displayName").orEmpty()
                        directoryUsername = dirSnap.getString("username").orEmpty()
                    }
                } catch (_: Exception) {
                    // Directory lookup is optional
                }
            }

            val resolvedName = contactName.trim()
                .ifBlank { directoryName }
                .ifBlank { trimmedInput.ifBlank { normalizedKey } }
                .take(80)

            // Sync this contact into the user's Firebase Contacts subcollection
            if (digitsOnly.length >= 6) {
                upsertSingleSyncedContact(
                    rawPhoneInput = trimmedInput,
                    contactName = resolvedName,
                    isRegistered = true,
                    incrementInvite = markInvited
                )
            }

            // 1. Check if user already has a chat with this phone number or code
            val existingMatch = existingRooms.firstOrNull { room ->
                val roomDigits = room.inviteCode.filter { it.isDigit() }
                val subDigits = room.subtitle.filter { it.isDigit() }
                room.inviteCode.equals(normalizedKey, ignoreCase = true) ||
                    room.inviteCode.replace("-", "").equals(normalizedKey, ignoreCase = true) ||
                    (digitsOnly.length >= 6 && (roomDigits == normalizedKey || subDigits == normalizedKey))
            }
            if (existingMatch != null) {
                return Result.success(existingMatch.id)
            }

            val targetRoomId = inviteCodeToRoomId(normalizedKey)
            val docRef = db.collection("rooms").document(targetRoomId)
            docPath = docRef.path

            // 2. If another real user already created this room, join it via Action 2
            val joinedExisting = try {
                docRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "readByUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                true
            } catch (_: Exception) {
                false
            }
            if (joinedExisting) {
                return Result.success(targetRoomId)
            }

            // 3. Otherwise create a new real-user 1-on-1 chat (hasCompanionBots = false!)
            val formattedPhone = trimmedInput.ifBlank { normalizedKey }.take(40)
            val subtitleWithHandle = if (directoryUsername.isNotBlank()) {
                "@$directoryUsername · $formattedPhone"
            } else {
                formattedPhone
            }
            val senderName = currentUserDisplayName()
            val welcomeText = if (markInvited) {
                "Invited $resolvedName ($formattedPhone) to chat on HiFi."
            } else {
                "Say hi to $resolvedName"
            }

            val roomPayload = mapOf(
                "title" to resolvedName,
                "subtitle" to subtitleWithHandle.take(120),
                "roomKind" to RoomKind.DM.id,
                "themeId" to theme.id,
                "inviteCode" to normalizedKey,
                "allowJoin" to true,
                "hasCompanionBots" to false, // Real users only in new chats!
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "lastMessageText" to welcomeText,
                "lastMessageSenderName" to senderName,
                "lastMessageMode" to "normal",
                "messageCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(roomPayload).await()

            val firstMsgRef = docRef.collection("messages").document("welcome_1")
            firstMsgRef.set(
                mapOf(
                    "roomId" to targetRoomId,
                    "ownerUid" to uid,
                    "senderId" to uid,
                    "senderName" to senderName,
                    "mode" to "normal",
                    "text" to welcomeText,
                    "whisperRevealed" to true,
                    "reacted" to false,
                    "reactionCount" to 0L,
                    "seenByNames" to listOf(senderName),
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(targetRoomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createRoom(
        title: String,
        subtitle: String,
        roomKind: RoomKind,
        theme: KotoEditorialTheme,
        hasCompanionBots: Boolean = false
    ): Result<String> {
        var docPath = "rooms"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Name cannot be empty." }

            val subDigits = subtitle.filter { it.isDigit() }
            val cleanSubtitle = subtitle.trim().ifEmpty {
                if (roomKind == RoomKind.DM) "Real-Time Chat" else "Group Chat"
            }.take(120)

            if (roomKind == RoomKind.DM && subDigits.length in 6..15) {
                upsertSingleSyncedContact(
                    rawPhoneInput = subtitle.trim(),
                    contactName = cleanTitle,
                    isRegistered = true
                )
            }

            val inviteCode = if (subDigits.length in 6..15) {
                subDigits
            } else {
                val codeChars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
                val randomCode = (1..4).map { codeChars[Random.nextInt(codeChars.length)] }.joinToString("")
                val prefix = if (roomKind == RoomKind.DM) "CHAT" else "GRP"
                "$prefix-$randomCode"
            }
            val roomId = inviteCodeToRoomId(inviteCode)

            val docRef = db.collection("rooms").document(roomId)
            docPath = docRef.path
            val senderName = currentUserDisplayName()
            val welcomeText = if (roomKind == RoomKind.DM) {
                "Started a real-time chat with $cleanTitle."
            } else {
                "Created group $cleanTitle. Share code $inviteCode or QR card to invite friends."
            }

            val roomPayload = mapOf(
                "title" to cleanTitle,
                "subtitle" to cleanSubtitle,
                "roomKind" to roomKind.id,
                "themeId" to theme.id,
                "inviteCode" to inviteCode,
                "allowJoin" to true,
                "hasCompanionBots" to hasCompanionBots, // Defaults to false for all new real-user chats!
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "lastMessageText" to welcomeText,
                "lastMessageSenderName" to senderName,
                "lastMessageMode" to "normal",
                "messageCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(roomPayload).await()

            val firstMsgRef = docRef.collection("messages").document("welcome_1")
            firstMsgRef.set(
                mapOf(
                    "roomId" to roomId,
                    "ownerUid" to uid,
                    "senderId" to uid,
                    "senderName" to senderName,
                    "mode" to "normal",
                    "text" to welcomeText,
                    "whisperRevealed" to true,
                    "reacted" to false,
                    "reactionCount" to 0L,
                    "seenByNames" to listOf(senderName),
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByInviteCode(
        rawCode: String,
        existingRooms: List<ChatRoomUiModel>
    ): Result<String> {
        val trimmed = rawCode.trim()
        return if (trimmed.startsWith("@")) {
            addPersonByUsername(
                rawUsername = trimmed,
                theme = KotoEditorialTheme.LINEN,
                existingRooms = existingRooms
            )
        } else {
            addPersonByPhoneNumber(
                rawPhoneInput = trimmed,
                contactName = "",
                theme = KotoEditorialTheme.LINEN,
                existingRooms = existingRooms
            )
        }
    }

    suspend fun markRoomAsRead(
        room: ChatRoomUiModel,
        messages: List<RoomMessageDocument>
    ): Result<Unit> {
        var docPath = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val readerName = currentUserDisplayName()
            if (!room.readByUids.contains(uid)) {
                val roomRef = db.collection("rooms").document(room.id)
                docPath = roomRef.path
                roomRef.update(
                    mapOf(
                        "readByUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            messages.takeLast(5).forEach { msg ->
                if (!msg.seenByNames.contains(readerName)) {
                    val msgRef = db.collection("rooms").document(room.id)
                        .collection("messages").document(msg.id)
                    docPath = msgRef.path
                    msgRef.update(
                        mapOf(
                            "seenByNames" to FieldValue.arrayUnion(readerName),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRoomTheme(roomId: String, theme: KotoEditorialTheme): Result<Unit> {
        var docPath = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(roomId.isNotBlank()) { "Room ID must not be blank" }
            val roomRef = db.collection("rooms").document(roomId)
            docPath = roomRef.path
            roomRef.update(
                mapOf(
                    "themeId" to theme.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val userRef = db.collection("users").document(uid)
            userRef.update(
                mapOf(
                    "preferredTheme" to theme.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        room: ChatRoomUiModel,
        messageId: String,
        senderId: String,
        senderName: String,
        mode: MessageMode,
        text: String,
        replyTo: ReplyQuote?,
        seenByNames: List<String>,
        markUnreadForCurrentUser: Boolean = false
    ): Result<Unit> {
        var docPath = "rooms/${room.id}/messages/$messageId"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(2000)
            require(cleanText.isNotEmpty()) { "Message text cannot be empty." }
            val msgRef = db.collection("rooms").document(room.id)
                .collection("messages").document(messageId)
            docPath = msgRef.path

            val memberList = if (room.memberUids.contains(uid)) {
                room.memberUids
            } else {
                (room.memberUids + uid).take(20)
            }

            val payload = mapOf(
                "roomId" to room.id,
                "ownerUid" to uid,
                "senderId" to senderId.take(128),
                "senderName" to senderName.take(80),
                "mode" to mode.id,
                "text" to cleanText,
                "replyToName" to replyTo?.name?.take(80),
                "replyToText" to replyTo?.text?.take(500),
                "whisperRevealed" to (mode != MessageMode.WHISPER),
                "reacted" to false,
                "reactionCount" to 0L,
                "seenByNames" to seenByNames.take(20),
                "memberUids" to memberList,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            msgRef.set(payload).await()

            val roomRef = db.collection("rooms").document(room.id)
            docPath = roomRef.path
            val updatedReadBy = if (markUnreadForCurrentUser) {
                emptyList<String>()
            } else {
                listOf(uid)
            }
            roomRef.update(
                mapOf(
                    "lastMessageText" to cleanText,
                    "lastMessageSenderName" to senderName.take(80),
                    "lastMessageMode" to mode.id,
                    "messageCount" to FieldValue.increment(1L),
                    "readByUids" to updatedReadBy,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun revealWhisperMessage(roomId: String, messageId: String): Result<Unit> {
        var docPath = "rooms/$roomId/messages/$messageId"
        return try {
            requireUserId()
            require(roomId.isNotBlank() && messageId.isNotBlank()) { "IDs must not be blank" }
            val msgRef = db.collection("rooms").document(roomId)
                .collection("messages").document(messageId)
            docPath = msgRef.path
            msgRef.update(
                mapOf(
                    "whisperRevealed" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reactToMessage(
        roomId: String,
        messageId: String,
        newCount: Int
    ): Result<Unit> {
        var docPath = "rooms/$roomId/messages/$messageId"
        return try {
            requireUserId()
            require(roomId.isNotBlank() && messageId.isNotBlank()) { "IDs must not be blank" }
            val msgRef = db.collection("rooms").document(roomId)
                .collection("messages").document(messageId)
            docPath = msgRef.path
            msgRef.update(
                mapOf(
                    "reacted" to true,
                    "reactionCount" to newCount.toLong().coerceAtLeast(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        fun normalizeUsername(raw: String): String {
            return raw.trim()
                .removePrefix("@")
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9_]"), "_")
                .trim('_')
                .take(32)
        }

        fun usernameToRoomId(username: String): String {
            val clean = normalizeUsername(username).ifBlank { "friend" }
            return "invite_user_$clean"
        }

        fun inviteCodeToRoomId(inviteCode: String): String {
            val cleaned = inviteCode.trim().uppercase(Locale.US)
                .replace(Regex("[^A-Z0-9]"), "")
            val formatted = if (cleaned.length > 4) {
                cleaned.substring(0, 4) + "_" + cleaned.substring(4)
            } else {
                cleaned
            }
            return "invite_${formatted.lowercase(Locale.US)}"
        }
    }
}
