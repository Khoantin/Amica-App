package com.example.androidapp.pages.messagingpage

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.ChatAttachment
import com.example.androidapp.data.ChatConversation
import com.example.androidapp.data.ChatMessage
import com.example.androidapp.data.ConversationDoc
import com.example.androidapp.data.MessagingRepository
import com.example.androidapp.data.PendingAttachment
import com.example.androidapp.data.SupportLink
import com.example.androidapp.data.UserRepository
import com.example.androidapp.data.attachmentError
import com.example.androidapp.data.buildInbox
import com.example.androidapp.data.canSend
import com.example.androidapp.data.toFriendlyFirestoreMessage
import com.example.androidapp.data.toFriendlyStorageMessage
import com.google.firebase.firestore.ListenerRegistration
import java.io.File

data class InboxUiState(
    val isLoading: Boolean = true,
    val conversations: List<ChatConversation> = emptyList(),
    val isOffline: Boolean = false,
    val errorMessage: String? = null
)

data class ThreadUiState(
    val isLoading: Boolean = true,
    val messages: List<ChatMessage> = emptyList(),
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val sendError: String? = null,
    val isUploading: Boolean = false,
    val openingPath: String? = null      // storage path of the file being downloaded
)

class MessagingViewModel(
    private val repository: MessagingRepository = MessagingRepository(),
    authRepository: AuthRepository = AuthRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    var inbox by mutableStateOf(InboxUiState())
        private set

    var thread by mutableStateOf(ThreadUiState())
        private set

    var openConversationId by mutableStateOf<String?>(null)
        private set

    private val myUid: String? = authRepository.currentUser?.uid
    private var myName = ""

    private var userLinks: List<SupportLink> = emptyList()
    private var supportLinks: List<SupportLink> = emptyList()
    private var docs: List<ConversationDoc> = emptyList()
    private var userLinksLoaded = false
    private var supportLinksLoaded = false
    private var docsLoaded = false
    private var docsFromCache = false
    private var linkError: String? = null
    private var docError: String? = null
    private var markReadInFlight = false

    private val listeners = mutableListOf<ListenerRegistration>()
    private var threadListener: ListenerRegistration? = null

    init {
        val uid = myUid
        if (uid == null) {
            inbox = InboxUiState(isLoading = false, errorMessage = "You must be signed in.")
        } else {
            userRepository.getProfile(uid) { result ->
                result.onSuccess { myName = it?.displayName.orEmpty() }
            }

            listeners += repository.listenToLinks("userId", uid) { result ->
                userLinksLoaded = true
                result.onSuccess { userLinks = it; linkError = null }
                    .onFailure { linkError = it.toFriendlyFirestoreMessage() }
                refreshInbox()
            }
            listeners += repository.listenToLinks("supportId", uid) { result ->
                supportLinksLoaded = true
                result.onSuccess { supportLinks = it; linkError = null }
                    .onFailure { linkError = it.toFriendlyFirestoreMessage() }
                refreshInbox()
            }
            listeners += repository.listenToConversations(uid) { result ->
                docsLoaded = true
                result.onSuccess {
                    docs = it.items
                    docsFromCache = it.fromCache
                    docError = null
                }.onFailure { docError = it.toFriendlyFirestoreMessage() }
                refreshInbox()
            }
        }
    }

    private fun refreshInbox() {
        val uid = myUid ?: return
        inbox = InboxUiState(
            isLoading = !(userLinksLoaded && supportLinksLoaded && docsLoaded) &&
                    linkError == null && docError == null,
            conversations = buildInbox(uid, userLinks + supportLinks, docs),
            isOffline = docsLoaded && docsFromCache,
            errorMessage = linkError ?: docError
        )
        markReadIfNeeded()
    }

    // ---------------------------------------------------------
    // OPEN / CLOSE A CONVERSATION
    // ---------------------------------------------------------

    fun openConversation(id: String) {
        val uid = myUid ?: return
        if (openConversationId == id) return
        closeConversation()
        openConversationId = id
        thread = ThreadUiState()

        threadListener = repository.listenToMessages(id, uid) { result ->
            if (openConversationId != id) return@listenToMessages
            result.onSuccess {
                thread = thread.copy(
                    isLoading = false,
                    messages = it.items,
                    isOffline = it.fromCache,
                    errorMessage = null
                )
                markReadIfNeeded()
            }.onFailure {
                thread = thread.copy(
                    isLoading = false,
                    errorMessage = it.toFriendlyFirestoreMessage()
                )
            }
        }

        // Let the other person see my name, once, if the stored one is missing/different.
        val link = linkFor(id)
        if (link != null && myName.isNotBlank() &&
            docs.firstOrNull { it.id == id }?.participantNames?.get(uid) != myName
        ) {
            repository.publishMyName(id, link.userId, link.supportId, uid, myName)
        }
    }

    fun closeConversation() {
        threadListener?.remove()
        threadListener = null
        openConversationId = null
        thread = ThreadUiState()
    }

    // ---------------------------------------------------------
    // SEND (text, optionally with one file)
    // ---------------------------------------------------------

    /**
     * onAccepted runs once the message has been accepted for sending: immediately for
     * text, or after the file upload finishes when there is an attachment. The screen
     * uses it to clear the draft, so a failed upload does not lose what was typed.
     */
    fun sendMessage(
        text: String,
        attachment: PendingAttachment? = null,
        onAccepted: () -> Unit = {}
    ) {
        val uid = myUid ?: return
        val id = openConversationId ?: return
        if (!canSend(text, attachment != null) || thread.isUploading) return

        val link = linkFor(id)
        if (link == null) {
            thread = thread.copy(sendError = "This connection is no longer active.")
            return
        }
        val recipient = if (link.userId == uid) link.supportId else link.userId

        if (attachment == null) {
            commitMessage(id, link, uid, recipient, text, null)
            onAccepted()
            return
        }

        val problem = attachmentError(attachment)
        if (problem != null) {
            thread = thread.copy(sendError = problem)
            return
        }

        thread = thread.copy(isUploading = true, sendError = null)
        repository.uploadAttachment(id, attachment) { result ->
            result.onSuccess { uploaded ->
                // Send even if the person left the thread while the upload ran.
                commitMessage(id, link, uid, recipient, text, uploaded)
                if (openConversationId == id) {
                    thread = thread.copy(isUploading = false)
                    onAccepted()
                }
            }.onFailure {
                if (openConversationId == id) {
                    thread = thread.copy(
                        isUploading = false,
                        sendError = it.toFriendlyStorageMessage()
                    )
                }
            }
        }
    }

    private fun commitMessage(
        conversationId: String,
        link: SupportLink,
        uid: String,
        recipient: String,
        text: String,
        attachment: ChatAttachment?
    ) {
        repository.sendMessage(
            conversationId = conversationId,
            userId = link.userId,
            supportId = link.supportId,
            senderUid = uid,
            senderName = myName,
            recipientUid = recipient,
            text = text,
            attachment = attachment
        ) { result ->
            // Only called once the server answers. A rejected write is rolled back by Firestore.
            result.onFailure {
                if (openConversationId == conversationId) {
                    thread = thread.copy(
                        sendError = "A message could not be sent. " + it.toFriendlyFirestoreMessage()
                    )
                }
            }
        }
    }

    // ---------------------------------------------------------
    // OPEN A RECEIVED FILE
    // ---------------------------------------------------------

    /** Downloads to the app cache, then calls onReady so the screen can open it. */
    fun openAttachment(
        attachment: ChatAttachment,
        cacheDir: File,
        onReady: (File, String) -> Unit
    ) {
        val id = openConversationId ?: return
        if (thread.openingPath != null) return

        // Only files that belong to THIS conversation may be fetched.
        if (!attachment.path.startsWith("message-files/$id/")) {
            thread = thread.copy(sendError = "That file is not available.")
            return
        }

        thread = thread.copy(openingPath = attachment.path, sendError = null)
        val folder = File(cacheDir, "message_files").apply { mkdirs() }
        val destination = File(folder, attachment.path.substringAfterLast('/'))

        repository.downloadAttachment(attachment.path, destination) { result ->
            if (openConversationId != id) return@downloadAttachment
            result.onSuccess {
                thread = thread.copy(openingPath = null)
                onReady(it, attachment.contentType.ifBlank { "*/*" })
            }.onFailure {
                thread = thread.copy(
                    openingPath = null,
                    sendError = it.toFriendlyStorageMessage()
                )
            }
        }
    }

    fun showThreadError(message: String) {
        thread = thread.copy(sendError = message)
    }

    fun clearSendError() {
        thread = thread.copy(sendError = null)
    }

    // ---------------------------------------------------------
    // READ STATUS
    // ---------------------------------------------------------

    private fun markReadIfNeeded() {
        val uid = myUid ?: return
        val id = openConversationId ?: return
        val unread = inbox.conversations.firstOrNull { it.id == id }?.unreadCount ?: 0
        if (unread > 0 && !markReadInFlight) {
            markReadInFlight = true
            repository.markRead(id, uid) { markReadInFlight = false }
        }
    }

    private fun linkFor(id: String): SupportLink? =
        (userLinks + supportLinks).firstOrNull { it.id == id && it.status == "accepted" }

    override fun onCleared() {
        listeners.forEach { it.remove() }
        listeners.clear()
        threadListener?.remove()
        super.onCleared()
    }
}