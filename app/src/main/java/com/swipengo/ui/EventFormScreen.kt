package com.swipengo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.model.AutocompletePrediction
import com.swipengo.data.Event
import com.swipengo.data.EventId
import com.swipengo.data.EventRequest
import com.swipengo.data.Failure
import com.swipengo.data.GooglePlaces
import com.swipengo.data.PickedPlace
import com.swipengo.data.Position
import com.swipengo.data.apiCall
import com.swipengo.data.currentPosition
import com.swipengo.data.geocode
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.delay

private const val HOUR = 3600_000L
private const val AGE_LOW = 14f
private const val AGE_HIGH = 60f // the end of the slider means "no upper limit"

/** Google Places returns the name apart from the address: show both, once. */
private fun PickedPlace.label() = if (name.isEmpty() || address.startsWith(name)) address else "$name, $address"

@Composable
fun EventFormScreen(eventId: Int?, googlePlaceId: String?, onBack: () -> Unit, onSaved: (Int) -> Unit) {
    if (eventId == null) return EventForm(null, googlePlaceId, onBack, onSaved)
    val load = remember { Load<Event>() }
    LaunchedEffect(load.version) {
        load.loading = true
        try { load.data = apiCall { event(EventId(eventId)) }.event } catch (e: Failure) { load.error = e.message }
        load.loading = false
    }
    if (load.data == null) Page("Modifica evento", onBack) { LoadBox(load, it) {} } else EventForm(load.data, null, onBack, onSaved)
}

@Composable
private fun EventForm(old: Event?, googlePlaceId: String?, onBack: () -> Unit, onSaved: (Int) -> Unit) {
    val context = LocalContext.current
    val actions = rememberActions()
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var desc by rememberSaveable { mutableStateOf(old?.desc ?: "") }
    var place by remember { mutableStateOf(old?.let { PickedPlace("", it.address, LatLng(it.lat, it.lon), it.googlePlaceId) }) }
    var start by rememberSaveable { mutableLongStateOf(old?.startAt ?: defaultStart()) }
    var end by rememberSaveable { mutableLongStateOf(old?.endAt ?: (defaultStart() + 3 * HOUR)) }
    var private by rememberSaveable { mutableStateOf(old?.isPrivate ?: false) }
    var limitAge by rememberSaveable { mutableStateOf(old?.ageMin != null || old?.ageMax != null) }
    var ageFrom by rememberSaveable { mutableStateOf(old?.ageMin?.toFloat() ?: if (old?.ageMax != null) AGE_LOW else 18f) }
    var ageTo by rememberSaveable { mutableStateOf(old?.ageMax?.toFloat() ?: if (old != null) AGE_HIGH else 30f) }

    var near by remember { mutableStateOf<LatLng?>(null) }
    var used by remember { mutableStateOf(emptyList<Event>()) }
    LaunchedEffect(Unit) {
        if (googlePlaceId != null && place == null) place = GooglePlaces.pick(googlePlaceId)
        near = context.currentPosition()
        near?.let {
            used = try { apiCall { nearby(Position(it.latitude, it.longitude)) }.places.distinctBy { e -> e.placeId } } catch (_: Failure) { emptyList() }
        }
    }

    val problem = when {
        end <= start -> "La fine deve essere dopo l'inizio"
        end <= System.currentTimeMillis() -> "Scegli una data futura"
        else -> null
    }
    Page(if (old == null) "Nuovo evento" else "Modifica evento", onBack, bottom = {
        Box(Modifier.navigationBarsPadding().padding(20.dp, 12.dp)) {
            BigButton(if (old == null) "Pubblica" else "Salva", {
                actions.run {
                    val p = place!!
                    val request = EventRequest(
                        old?.id, name.trim(), desc.trim(), p.label(), p.position.latitude, p.position.longitude, p.googlePlaceId, start, end,
                        if (private) "private" else "open",
                        if (limitAge && ageFrom > AGE_LOW) ageFrom.toInt() else null, if (limitAge && ageTo < AGE_HIGH) ageTo.toInt() else null,
                    )
                    onSaved(apiCall { if (old == null) addEvent(request) else editEvent(request) }.eventId)
                }
            }, enabled = name.isNotBlank() && place != null && problem == null, busy = actions.busy)
        }
    }) { modifier ->
        FormColumn(modifier) {
            Section("Cosa?")
            Field(name, { name = it }, "Titolo, es. Spritz dopo lezione", max = 80)
            Field(desc, { desc = it }, "Descrizione (facoltativa)", max = 1000, lines = 3)

            Section("Dove?")
            PlacePicker(place, near, used) { place = it }

            Section("Quando?")
            DateTimeRow("Inizio", start) { end += it - start; start = it }
            DateTimeRow("Fine", end) { end = it }
            if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)

            Section("Chi?")
            Choice(Icons.Rounded.Public, "Aperto a tutti", "Chi trova l'evento si unisce subito", !private) { private = false }
            Choice(Icons.Rounded.Lock, "Su richiesta", "Tutti lo vedono, ma decidi tu chi accettare", private) { private = true }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Fascia d'età", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (!limitAge) "Nessun limite"
                        else ageLabel(ageFrom.toInt().takeIf { ageFrom > AGE_LOW }, ageTo.toInt().takeIf { ageTo < AGE_HIGH }) ?: "Nessun limite",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(limitAge, { limitAge = it })
            }
            if (limitAge) RangeSlider(ageFrom..ageTo, { ageFrom = Math.round(it.start).toFloat(); ageTo = Math.round(it.endInclusive).toFloat() }, valueRange = AGE_LOW..AGE_HIGH)
        }
    }
}

private fun defaultStart(): Long = Calendar.getInstance().apply {
    add(Calendar.HOUR_OF_DAY, 2)
    set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

@Composable
private fun Section(title: String) = Text(title, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleLarge)

@Composable
private fun Choice(icon: ImageVector, title: String, text: String, selected: Boolean, role: Role = Role.RadioButton, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(role = role, onClick = onClick),
        color = if (selected) colors.primaryContainer else colors.surfaceContainerLow, contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun PlacePicker(place: PickedPlace?, near: LatLng?, used: List<Event>, onPick: (PickedPlace?) -> Unit) {
    if (place != null) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(20.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Place, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(place.label(), Modifier.weight(1f))
                TextButton({ onPick(null) }) { Text("Cambia") }
            }
        }
        return
    }
    var searching by rememberSaveable { mutableStateOf(false) }
    Choice(Icons.Rounded.Search, "Scegli un luogo", "Un locale, una piazza o un indirizzo", false, Role.Button) { searching = true }
    if (searching) Dialog({ searching = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // Dialog windows do not follow the theme of the system bars by themselves
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val dark = isSystemInDarkTheme()
        SideEffect { window?.let { WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightStatusBars = !dark } }
        val snackbar = remember { SnackbarHostState() }
        CompositionLocalProvider(LocalSnackbar provides snackbar) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box {
                    PlaceSearch(near, used, onBack = { searching = false }) { onPick(it); searching = false }
                    SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).statusBarsPadding())
                }
            }
        }
    }
}

@Composable
private fun PlaceSearch(near: LatLng?, used: List<Event>, onBack: () -> Unit, onPick: (PickedPlace) -> Unit) {
    val context = LocalContext.current
    val actions = rememberActions()
    val focus = remember { FocusRequester() }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<AutocompletePrediction>?>(emptyList()) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(query) {
        if (query.trim().length < 3) { results = emptyList(); return@LaunchedEffect }
        delay(300)
        results = GooglePlaces.search(query.trim(), near)
    }
    Page("Dove?", onBack) { modifier ->
        Column(modifier.imePadding()) {
            Field(query, { query = it }, "Cerca un locale o un indirizzo", Modifier.padding(horizontal = 20.dp).focusRequester(focus), max = 200)
            LazyColumn(contentPadding = PaddingValues(12.dp)) {
                if (query.isBlank() && used.isNotEmpty()) {
                    item { Text("Già usati vicino a te", Modifier.padding(8.dp), style = MaterialTheme.typography.titleMedium) }
                    items(used.take(10), key = { it.placeId }) { e ->
                        PlaceRow(Icons.Rounded.Place, e.address.substringBefore(','), e.address.substringAfter(',', "").trim()) {
                            onPick(PickedPlace("", e.address, LatLng(e.lat, e.lon), e.googlePlaceId))
                        }
                    }
                }
                items(results.orEmpty(), key = { it.placeId }) { r ->
                    PlaceRow(Icons.Rounded.Place, r.getPrimaryText(null).toString(), r.getSecondaryText(null).toString()) {
                        actions.run { onPick(GooglePlaces.pick(r.placeId) ?: throw Failure("place", "Non riesco a caricare questo luogo")) }
                    }
                }
                if (query.trim().length >= 5) item {
                    PlaceRow(Icons.Rounded.EditLocationAlt, "Usa \"${query.trim()}\"", if (results == null) "Ricerca non disponibile: scrivi l'indirizzo completo" else "Inserisci l'indirizzo a mano") {
                        actions.run {
                            val (address, position) = context.geocode(query.trim()) ?: throw Failure("geocode", "Indirizzo non trovato: aggiungi via, numero e città")
                            onPick(PickedPlace("", address, position, null))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(icon: ImageVector, title: String, text: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(8.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (text.isNotEmpty()) Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeRow(label: String, value: Long, onChange: (Long) -> Unit) {
    var dialog by remember { mutableStateOf<String?>(null) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Pill(dayLabel(value)) { dialog = "date" }
        Pill(format("HH:mm", value)) { dialog = "time" }
    }
    val local = remember(value) { Calendar.getInstance().apply { timeInMillis = value } }
    fun with(change: Calendar.() -> Unit) = (local.clone() as Calendar).apply(change).timeInMillis
    if (dialog == "date") {
        // The picker works with midnights in UTC
        val today = utcMidnight(Calendar.getInstance())
        val state = rememberDatePickerState(utcMidnight(local), selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= today
        })
        DatePickerDialog({ dialog = null }, {
            TextButton({
                dialog = null
                state.selectedDateMillis?.let { utc ->
                    val d = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
                    onChange(with { set(d.get(Calendar.YEAR), d.get(Calendar.MONTH), d.get(Calendar.DAY_OF_MONTH)) })
                }
            }) { Text("OK") }
        }, dismissButton = { TextButton({ dialog = null }) { Text("Annulla") } }) { DatePicker(state) }
    }
    if (dialog == "time") {
        val state = rememberTimePickerState(local.get(Calendar.HOUR_OF_DAY), local.get(Calendar.MINUTE), true)
        AlertDialog({ dialog = null }, {
            TextButton({ dialog = null; onChange(with { set(Calendar.HOUR_OF_DAY, state.hour); set(Calendar.MINUTE, state.minute) }) }) { Text("OK") }
        }, dismissButton = { TextButton({ dialog = null }) { Text("Annulla") } }, title = { Text("$label alle") }, text = { TimePicker(state) })
    }
}

private fun utcMidnight(local: Calendar): Long = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
    clear()
    set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
}.timeInMillis

@Composable
private fun Pill(text: String, onClick: () -> Unit) {
    Surface(onClick, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Text(text, Modifier.padding(horizontal = 16.dp, vertical = 13.dp), style = MaterialTheme.typography.labelLarge)
    }
}
