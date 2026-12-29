package com.swipengo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.swipengo.data.Backend
import com.swipengo.data.EventId
import com.swipengo.data.Failure
import com.swipengo.data.Message
import com.swipengo.data.SendMessage
import com.swipengo.data.Session
import com.swipengo.data.apiCall
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/** Messages come from the socket; after every (re)connection the ones missed meanwhile are fetched. */
class ChatViewModel : ViewModel() {
    var messages by mutableStateOf<List<Message>?>(null)
        private set
    var title by mutableStateOf("Chat")
        private set
    var hasOlder by mutableStateOf(false)
        private set
    var error by mutableStateOf<Failure?>(null)
        private set
    private var job: Job? = null

    fun connect(eventId: Int) {
        job?.cancel()
        job = viewModelScope.launch {
            var wait = 1000L
            while (true) {
                val events = Channel<Any>(Channel.UNLIMITED) // Unit = connected, Message = received, closed = disconnected
                val socket = Backend.http.newWebSocket(Backend.chatSocketRequest(eventId), object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) { events.trySend(Unit) }
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        runCatching { Backend.gson.fromJson(text, Message::class.java) }.getOrNull()?.let { events.trySend(it) }
                    }
                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null); events.close() }
                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { events.close() }
                })
                try {
                    // Also when the socket fails: it tells whether we lost access or just the network
                    sync(eventId)
                    for (e in events) if (e is Message) add(listOf(e)) else { wait = 1000L; sync(eventId) }
                } catch (e: Failure) {
                    error = e
                    if (e.code != "network" && !e.code.startsWith("http_5") && e.code != "internal") return@launch
                } finally {
                    socket.cancel()
                }
                delay(wait)
                wait = (wait * 2).coerceAtMost(30_000)
            }
        }
    }

    fun disconnect() { job?.cancel() }

    private suspend fun sync(eventId: Int) {
        if (title == "Chat") title = apiCall { event(EventId(eventId)) }.event.name
        val last = messages?.lastOrNull()?.id
        if (last == null) {
            val page = apiCall { messages(eventId) }
            hasOlder = page.hasMore
            messages = messages.orEmpty()
            add(page.messages)
        } else {
            var after = last
            do {
                val page = apiCall { messages(eventId, after = after) }
                add(page.messages)
                after = page.messages.lastOrNull()?.id ?: after
            } while (page.hasMore)
        }
        error = null
    }

    suspend fun older(eventId: Int) {
        val page = apiCall { messages(eventId, before = messages?.firstOrNull()?.id) }
        hasOlder = page.hasMore
        add(page.messages)
    }

    suspend fun send(eventId: Int, text: String) = add(listOf(apiCall { send(SendMessage(eventId, text)) }))

    private fun add(new: List<Message>) {
        messages = (messages.orEmpty() + new).distinctBy { it.id }.sortedBy { it.id }
    }
}

@Composable
fun ChatScreen(eventId: Int, onBack: () -> Unit, onUser: (Int) -> Unit, onEvent: (Int) -> Unit, chat: ChatViewModel = viewModel()) {
    LifecycleStartEffect(eventId) {
        chat.connect(eventId)
        onStopOrDispose { chat.disconnect() }
    }
    val actions = rememberActions()
    var draft by rememberSaveable { mutableStateOf("") }
    val messages = chat.messages
    val error = chat.error
    Page(chat.title, onBack, actions = { IconButton({ onEvent(eventId) }) { Icon(Icons.Rounded.Info, "Dettagli evento") } }) { modifier ->
        if (messages == null || (error != null && error.code != "network")) {
            if (error != null) EmptyState("Chat non disponibile", error.message.orEmpty(), "Riprova") { chat.connect(eventId) }
            else LoadBox(Load<Unit>(), modifier) {}
            return@Page
        }
        Column(modifier.consumeWindowInsets(WindowInsets.navigationBars).fillMaxSize().imePadding()) {
            if (error != null) Text("Connessione assente, riprovo…", Modifier.fillMaxWidth().padding(4.dp), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            val list = rememberLazyListState()
            LaunchedEffect(messages.lastOrNull()?.id) {
                if (list.firstVisibleItemIndex <= 2 || messages.lastOrNull()?.userId == Session.me?.id) list.animateScrollToItem(0)
            }
            if (messages.isEmpty()) Column(Modifier.weight(1f)) { EmptyState("Rompi il ghiaccio", "Scrivi il primo messaggio e mettetevi d'accordo.") }
            else LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), list, reverseLayout = true,
                contentPadding = PaddingValues(16.dp, 8.dp), verticalArrangement = Arrangement.Bottom,
            ) {
                val shown = messages.asReversed()
                itemsIndexed(shown, key = { _, m -> m.id }) { i, m ->
                    val previous = shown.getOrNull(i + 1)
                    val newDay = previous == null || !sameDay(previous.ts, m.ts)
                    Column {
                        if (newDay) Text(dayLabel(m.ts), Modifier.fillMaxWidth().padding(vertical = 12.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Bubble(m, first = newDay || previous.userId != m.userId, onUser)
                    }
                }
                if (chat.hasOlder) item {
                    TextButton({ actions.run { chat.older(eventId) } }, Modifier.fillMaxWidth(), enabled = !actions.busy) { Text("Messaggi precedenti") }
                }
            }
            Row(Modifier.padding(12.dp, 8.dp), verticalAlignment = Alignment.Bottom) {
                OutlinedTextField(
                    draft, { if (it.length <= 2000) draft = it }, Modifier.weight(1f), placeholder = { Text("Scrivi un messaggio") },
                    maxLines = 5, shape = RoundedCornerShape(26.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton({
                    val text = draft.trim()
                    actions.run { chat.send(eventId, text); if (draft.trim() == text) draft = "" }
                }, Modifier.size(54.dp), enabled = draft.isNotBlank() && !actions.busy) { Icon(Icons.AutoMirrored.Rounded.Send, "Invia") }
            }
        }
    }
}

@Composable
private fun Bubble(m: Message, first: Boolean, onUser: (Int) -> Unit) {
    val mine = m.userId == Session.me?.id
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = if (first) 10.dp else 3.dp), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        if (!mine) {
            if (first) Avatar(m.userId, m.nome.orEmpty(), m.pic, 34.dp, Modifier.clickable(onClickLabel = "Apri profilo") { onUser(m.userId) }) else Spacer(Modifier.width(34.dp))
            Spacer(Modifier.width(8.dp))
        }
        Surface(
            Modifier.widthIn(max = 290.dp), color = if (mine) colors.primary else colors.surfaceContainerHighest, contentColor = if (mine) colors.onPrimary else colors.onSurface,
            shape = RoundedCornerShape(20.dp, 20.dp, if (mine) 6.dp else 20.dp, if (mine) 20.dp else 6.dp),
        ) {
            Column(Modifier.padding(14.dp, 9.dp)) {
                if (!mine && first) Text(m.nome.orEmpty(), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                Text(m.text)
                Text(format("HH:mm", m.ts), Modifier.align(Alignment.End), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
