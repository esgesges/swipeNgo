package com.swipengo.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.swipengo.data.Event
import com.swipengo.data.EventDetail
import com.swipengo.data.EventId
import com.swipengo.data.EventUser
import com.swipengo.data.Person
import com.swipengo.data.ReportRequest
import com.swipengo.data.Session
import com.swipengo.data.apiCall

private class EventPage(val detail: EventDetail, val requests: List<Person>)

@Composable
fun EventScreen(eventId: Int, onBack: () -> Unit, onUser: (Int) -> Unit, onChat: () -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    val load = rememberLoad(eventId) {
        val detail = apiCall { event(EventId(eventId)) }
        EventPage(detail, if (detail.pendingRequests > 0) apiCall { joinRequests(EventId(eventId)) }.requests else emptyList())
    }
    val actions = rememberActions()
    var dialog by remember { mutableStateOf<String?>(null) }
    val event = load.data?.detail?.event
    val mine = event != null && event.userId == Session.me?.id

    fun change(block: suspend () -> Unit) = actions.run { block(); load.reload() }
    fun answer(person: Person, accept: Boolean) = change {
        apiCall { EventUser(eventId, person.id).let { if (accept) approve(it) else reject(it) } }
    }

    Page("", onBack, actions = {
        if (event != null) {
            IconButton({ context.shareInvite(event) }) { Icon(Icons.Rounded.Share, "Invita amici") }
            var menu by remember { mutableStateOf(false) }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, "Altre opzioni") }
                DropdownMenu(menu, { menu = false }) {
                    fun pick(action: () -> Unit) = { menu = false; action() }
                    if (mine) {
                        DropdownMenuItem({ Text("Modifica") }, pick(onEdit))
                        DropdownMenuItem({ Text("Elimina evento") }, pick { dialog = "delete" })
                    } else {
                        if (event.myStatus == "joined") DropdownMenuItem({ Text("Abbandona") }, pick { dialog = "leave" })
                        DropdownMenuItem({ Text("Segnala evento") }, pick { dialog = "report" })
                    }
                }
            }
        }
    }, bottom = { if (event != null) JoinBar(event, actions.busy, onChat, onJoin = { change { apiCall { participate(EventId(eventId)) } } }, onCancel = { dialog = "leave" }) }) { modifier ->
        LoadBox(load, modifier) { page ->
            val e = page.detail.event
            LazyColumn(contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    EventCover(e, Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(32.dp))) {
                        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.Bottom) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (e.isPrivate) Tag("Su richiesta", Icons.Rounded.Lock, Color.White, com.swipengo.ui.theme.Ink)
                                statusLabel(e)?.let { Tag(it, null, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary) }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(e.name, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 3)
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { EventMeta(e, MaterialTheme.colorScheme.onBackground, 3) }
                        FilledTonalIconButton({
                            val uri = Uri.parse("geo:${e.lat},${e.lon}?q=${e.lat},${e.lon}(${Uri.encode(e.name)})")
                            try { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (_: ActivityNotFoundException) { actions.say("Nessuna app di mappe installata") }
                        }) { Icon(Icons.Rounded.Directions, "Apri nelle mappe") }
                    }
                }
                if (e.desc.isNotEmpty()) item { Text(e.desc, style = MaterialTheme.typography.bodyLarge) }
                if (page.requests.isNotEmpty()) {
                    item { Text("Vogliono partecipare", style = MaterialTheme.typography.titleLarge) }
                    items(page.requests, key = { "r${it.id}" }) { person ->
                        PersonRow(person, { onUser(person.id) }) {
                            FilledTonalIconButton({ answer(person, false) }, enabled = !actions.busy) { Icon(Icons.Rounded.Close, "Rifiuta ${person.nome}") }
                            FilledIconButton({ answer(person, true) }, enabled = !actions.busy) { Icon(Icons.Rounded.Check, "Accetta ${person.nome}") }
                        }
                    }
                }
                item { Text("Chi c'è", style = MaterialTheme.typography.titleLarge) }
                items(page.detail.participants, key = { it.id }) { person ->
                    PersonRow(person, { onUser(person.id) }) { if (person.id == e.userId) Tag("Organizza") }
                }
            }
        }
    }

    when (dialog) {
        "delete" -> Confirm("Eliminare l'evento?", "Verranno eliminati anche la chat e i partecipanti. Non si può annullare.", "Elimina", { dialog = null }) {
            actions.run { apiCall { deleteEvent(EventId(eventId)) }; onBack() }
        }
        "leave" -> Confirm("Non vieni più?", if (event?.isPrivate == true) "Per tornare dovrai chiedere di nuovo all'organizzatore." else "Potrai unirti di nuovo quando vuoi.", "Conferma", { dialog = null }) {
            change { apiCall { leave(EventId(eventId)) } }
        }
        "report" -> ReportDialog("event", eventId, actions) { dialog = null }
    }
}

@Composable
private fun JoinBar(event: Event, busy: Boolean, onChat: () -> Unit, onJoin: () -> Unit, onCancel: () -> Unit) {
    val ended = event.endAt < System.currentTimeMillis()
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).navigationBarsPadding().padding(20.dp, 12.dp)) {
        when {
            event.myStatus == "joined" -> BigButton("Apri la chat", onChat, icon = Icons.Rounded.ChatBubble)
            ended -> BigButton("Evento terminato", {}, enabled = false)
            event.myStatus == "pending" -> SecondaryButton("Annulla richiesta", onCancel, enabled = !busy)
            event.myStatus == "rejected" -> BigButton("Richiesta non accettata", {}, enabled = false)
            event.isPrivate -> BigButton("Chiedi di partecipare", onJoin, busy = busy)
            else -> BigButton("Ci sono!", onJoin, busy = busy)
        }
    }
}

@Composable
fun PersonRow(person: Person, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(person.id, person.nome, person.pic, 48.dp)
        Spacer(Modifier.width(14.dp))
        Text(person.fullName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        trailing()
    }
}

private val reasons = listOf("Spam o truffa", "Comportamento offensivo", "Contenuti inappropriati", "Profilo o evento falso", "Mi sento in pericolo")

@Composable
fun ReportDialog(type: String, id: Int, actions: Actions, onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cosa non va?") },
        text = {
            Column {
                reasons.forEach {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { reason = it }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(reason == it, { reason = it })
                        Text(it)
                    }
                }
            }
        },
        confirmButton = {
            TextButton({
                onDismiss()
                actions.run { apiCall { report(ReportRequest(type, id, reason!!)) }; actions.say("Segnalazione inviata. Grazie!") }
            }, enabled = reason != null) { Text("Invia") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Annulla") } },
    )
}
