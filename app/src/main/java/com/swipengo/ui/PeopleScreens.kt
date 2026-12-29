package com.swipengo.ui

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.swipengo.data.ContactsRequest
import com.swipengo.data.Failure
import com.swipengo.data.Person
import com.swipengo.data.ProfileRequest
import com.swipengo.data.Session
import com.swipengo.data.UserId
import com.swipengo.data.apiCall
import com.swipengo.data.contactEmailHashes
import com.swipengo.data.has
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream

// --- My events ---

@Composable
fun MyEventsScreen(onEvent: (Int) -> Unit, onChat: (Int) -> Unit, onExplore: () -> Unit) {
    val load = rememberLoad { apiCall { myEvents() }.events }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("Le tue uscite", Modifier.padding(20.dp, 16.dp), style = MaterialTheme.typography.headlineMedium)
        LoadBox(load) { events ->
            if (events.isEmpty()) return@LoadBox EmptyState("Agenda vuota", "Quando partecipi a un evento lo trovi qui, insieme alla sua chat.", "Scopri eventi", onExplore)
            val now = System.currentTimeMillis()
            val (ended, coming) = events.partition { it.endAt < now }
            LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("" to coming, "Appena finite" to ended.reversed()).forEach { (title, group) ->
                    if (title.isNotEmpty() && group.isNotEmpty()) item {
                        Column(Modifier.padding(top = 12.dp)) {
                            Text(title, style = MaterialTheme.typography.titleLarge)
                            Text("Evento e chat vengono eliminati dopo 2 giorni", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(group, key = { it.id }) { event ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            EventCard(event, { onEvent(event.id) }, Modifier.weight(1f))
                            if (event.myStatus == "joined") FilledTonalIconButton({ onChat(event.id) }, Modifier.padding(start = 8.dp)) {
                                Icon(Icons.Rounded.ChatBubble, "Chat di ${event.name}")
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- Profiles ---

@Composable
private fun ProfileHeader(id: Int, name: String, age: Int?, pic: String?, bio: String, avatar: @Composable (@Composable () -> Unit) -> Unit = { it() }) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        avatar { Avatar(id, name, pic, 132.dp) }
        Spacer(Modifier.height(16.dp))
        Text(listOfNotNull(name, age?.toString()).joinToString(", "), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(bio.ifEmpty { "Ancora nessuna descrizione" }, textAlign = TextAlign.Center, color = if (bio.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun ProfileScreen(onEdit: () -> Unit, onSettings: () -> Unit, onFriends: () -> Unit) {
    val me = Session.me ?: return
    val context = LocalContext.current
    val actions = rememberActions()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) actions.run {
            val bytes = context.compress(uri) ?: throw Failure("photo", "Non riesco a leggere questa immagine")
            Session.update(apiCall { uploadPic(MultipartBody.Part.createFormData("photo", "photo.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))) })
        }
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        IconButton(onSettings, Modifier.align(Alignment.End)) { Icon(Icons.Rounded.Settings, "Impostazioni") }
        ProfileHeader(me.id, "${me.nome} ${me.cognome}".trim(), me.age, me.pic, me.bio) { avatar ->
            Box(Modifier.clickable(enabled = !actions.busy, onClickLabel = "Cambia foto", onClick = pick)) {
                avatar()
                FilledTonalIconButton(pick, Modifier.align(Alignment.BottomEnd), enabled = !actions.busy) { Icon(Icons.Rounded.CameraAlt, "Cambia foto") }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (me.age == null) Text("Aggiungi la tua età: senza, non vedi gli eventi con una fascia d'età.", color = MaterialTheme.colorScheme.error)
        BigButton("Modifica profilo", onEdit, icon = Icons.Rounded.Edit)
        SecondaryButton("Trova e invita amici", onFriends, icon = Icons.Rounded.GroupAdd)
    }
}

@Composable
fun EditProfileScreen(onBack: () -> Unit) {
    val me = Session.me ?: return
    var name by rememberSaveable { mutableStateOf(me.nome) }
    var surname by rememberSaveable { mutableStateOf(me.cognome) }
    var bio by rememberSaveable { mutableStateOf(me.bio) }
    var age by rememberSaveable { mutableStateOf(me.age?.toString() ?: "") }
    val actions = rememberActions()
    Page("Modifica profilo", onBack) { modifier ->
        FormColumn(modifier) {
            Field(name, { name = it }, "Nome", max = 40)
            Field(surname, { surname = it }, "Cognome", max = 40)
            Field(age, { v -> age = v.filter(Char::isDigit) }, "Età", type = KeyboardType.Number, max = 3)
            Field(bio, { bio = it }, "Raccontati in due righe", max = 300, lines = 4, hint = "${bio.length}/300")
            BigButton("Salva", {
                actions.run {
                    Session.update(apiCall { updateProfile(ProfileRequest(name.trim(), surname.trim(), bio.trim(), age.toInt())) })
                    onBack()
                }
            }, enabled = name.isNotBlank() && age.isNotEmpty(), busy = actions.busy)
        }
    }
}

@Composable
fun UserScreen(userId: Int, onBack: () -> Unit) {
    val load = rememberLoad(userId) { apiCall { user(UserId(userId)) } }
    val actions = rememberActions()
    var dialog by remember { mutableStateOf<String?>(null) }
    Page("", onBack, actions = {
        var menu by remember { mutableStateOf(false) }
        Box {
            IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, "Altre opzioni") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Segnala") }, { menu = false; dialog = "report" })
                DropdownMenuItem({ Text("Blocca") }, { menu = false; dialog = "block" })
            }
        }
    }) { modifier ->
        LoadBox(load, modifier) { person ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
                ProfileHeader(person.id, person.fullName, person.age, person.pic, person.bio.orEmpty())
            }
        }
    }
    when (dialog) {
        "report" -> ReportDialog("user", userId, actions) { dialog = null }
        "block" -> Confirm("Bloccare questa persona?", "Non vedrete più i vostri eventi, profili e messaggi. Puoi sbloccarla dalle impostazioni.", "Blocca", { dialog = null }) {
            actions.run { apiCall { block(UserId(userId)) }; onBack() }
        }
    }
}

// --- Friends ---

@Composable
fun FriendsScreen(onBack: (() -> Unit)?, onUser: (Int) -> Unit, onDone: (() -> Unit)? = null) {
    val context = LocalContext.current
    val actions = rememberActions()
    var matches by remember { mutableStateOf<List<Person>?>(null) }
    fun sync() = actions.run {
        val hashes = context.contactEmailHashes()
        matches = if (hashes.isEmpty()) emptyList() else apiCall { matchContacts(ContactsRequest(hashes)) }.matches
    }
    val toggle = rememberContactToggle(actions) { on -> if (on) sync() else matches = null }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (Session.contactSync && context.has(Manifest.permission.READ_CONTACTS)) sync() }

    Page(if (onDone != null) "In compagnia è meglio" else "Amici", onBack, actions = { if (onDone != null) TextButton(onDone) { Text("Salta") } }) { modifier ->
        LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                BigButton("Invita con un link", { context.shareInvite() }, icon = Icons.Rounded.Share)
                Session.me?.inviteCode?.let { Text("Il tuo codice invito: $it", Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            item { ContactSwitch(toggle) }
            matches?.let { found ->
                item { Text(if (found.isEmpty()) "Nessuno dei tuoi contatti è ancora qui: invitali tu!" else "Già su swipeNgo", style = MaterialTheme.typography.titleMedium) }
                items(found, key = { it.id }) { PersonRow(it, { onUser(it.id) }) }
            }
            if (onDone != null) item { SecondaryButton("Inizia", onDone) }
        }
    }
}

@Composable
private fun rememberContactToggle(actions: Actions, onChange: (Boolean) -> Unit): (Boolean) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { Session.enableContactSync(true); onChange(true) } else actions.say("Per trovare gli amici serve l'accesso ai contatti")
    }
    return { on ->
        when {
            !on -> { Session.enableContactSync(false); onChange(false) }
            context.has(Manifest.permission.READ_CONTACTS) -> { Session.enableContactSync(true); onChange(true) }
            else -> launcher.launch(Manifest.permission.READ_CONTACTS)
        }
    }
}

@Composable
private fun ContactSwitch(onToggle: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Trova amici dai contatti", style = MaterialTheme.typography.titleMedium)
            Text("Confrontiamo solo un codice ricavato dalle loro email. La rubrica resta sul telefono.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(Session.contactSync, onToggle)
    }
}

// --- Settings ---

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val me = Session.me ?: return
    val load = rememberLoad { apiCall { blocked() }.blocked }
    val actions = rememberActions()
    var dialog by remember { mutableStateOf<String?>(null) }
    val toggle = rememberContactToggle(actions) {}
    Page("Impostazioni", onBack) { modifier ->
        LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Text("Account", style = MaterialTheme.typography.titleLarge)
                Text(me.email.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { ContactSwitch(toggle) }
            item { Text("Persone bloccate", style = MaterialTheme.typography.titleLarge) }
            val blocked = load.data
            if (blocked.isNullOrEmpty()) item { Text(load.error ?: if (blocked == null) "Carico…" else "Non hai bloccato nessuno", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else items(blocked, key = { it.id }) { person ->
                PersonRow(person, {}) {
                    TextButton({ actions.run { apiCall { unblock(UserId(person.id)) }; load.reload() } }, enabled = !actions.busy) { Text("Sblocca") }
                }
            }
            item {
                SecondaryButton("Esci", {
                    actions.run {
                        // Signing out must work offline too
                        try { apiCall { logout() } } catch (_: Failure) { }
                        Session.close()
                    }
                }, Modifier.padding(top = 12.dp), enabled = !actions.busy)
                TextButton({ dialog = "delete" }, Modifier.fillMaxWidth()) { Text("Elimina account", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (dialog == "delete") Confirm("Eliminare l'account?", "Spariranno il profilo, i tuoi messaggi e gli eventi che hai creato. Non si può annullare.", "Elimina", { dialog = null }) {
        actions.run { apiCall { deleteAccount() }; Session.close() }
    }
}

/** At most 1024 px and upright; re-encoding also strips the GPS position from the photo. */
private suspend fun Context.compress(uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
        val bitmap = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@withContext null
        val degrees = contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f }
        } ?: 0f
        val upright = if (degrees == 0f) bitmap else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
        ByteArrayOutputStream().also { upright.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}
