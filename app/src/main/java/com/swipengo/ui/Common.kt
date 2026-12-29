package com.swipengo.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil.compose.AsyncImage
import com.swipengo.data.Backend
import com.swipengo.data.Event
import com.swipengo.data.Failure
import com.swipengo.data.GooglePlaces
import com.swipengo.data.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { error("no snackbar") }

// --- Loading and actions ---

@Stable
class Load<T> {
    var data by mutableStateOf<T?>(null)
    var error by mutableStateOf<String?>(null)
    var loading by mutableStateOf(true)
    internal var version by mutableIntStateOf(0)
    fun reload() { version++ }
}

/** Loads now, on [Load.reload], and whenever the screen comes back to the foreground. */
@Composable
fun <T> rememberLoad(vararg keys: Any?, block: suspend () -> T): Load<T> {
    val load = remember(*keys) { Load<T>() }
    LaunchedEffect(load, load.version) {
        load.loading = true
        try {
            load.data = block()
            load.error = null
        } catch (e: Failure) {
            load.error = e.message
        }
        load.loading = false
    }
    var seen by remember(load) { mutableStateOf(false) }
    LifecycleResumeEffect(load) {
        if (seen) load.reload()
        seen = true
        onPauseOrDispose { }
    }
    return load
}

@Stable
class Actions(private val scope: CoroutineScope, private val snackbar: SnackbarHostState) {
    var busy by mutableStateOf(false)
        private set

    /** Runs one action at a time and shows its failure. */
    fun run(onError: ((Failure) -> Boolean)? = null, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            var message: String? = null
            try {
                block()
            } catch (e: Failure) {
                if (onError?.invoke(e) != true) message = e.message
            } finally {
                busy = false
            }
            message?.let { say(it) }
        }
    }

    fun say(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
}

@Composable
fun rememberActions(): Actions {
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    return remember(scope, snackbar) { Actions(scope, snackbar) }
}

@Composable
fun <T> LoadBox(load: Load<T>, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val data = load.data
    Box(modifier.fillMaxSize()) {
        when {
            data != null -> content(data)
            load.error != null && !load.loading ->
                EmptyState("Qualcosa è andato storto", load.error.orEmpty(), "Riprova", load::reload)
            else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
    }
}

@Composable
fun EmptyState(title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            BigButton(action, onAction, Modifier.width(240.dp))
        }
    }
}

// --- Building blocks ---

@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false, icon: ImageVector? = null) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled && !busy, shape = CircleShape) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
        } else {
            if (icon != null) {
                Icon(icon, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text)
        }
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    OutlinedButton(onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled, shape = CircleShape) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Page(title: String, onBack: (() -> Unit)?, actions: @Composable () -> Unit = {}, bottom: @Composable () -> Unit = {}, content: @Composable (Modifier) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Indietro") }
                },
                actions = { actions() },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = bottom,
    ) { padding -> content(Modifier.padding(padding)) }
}

@Composable
fun Confirm(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(confirm, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onDismiss) { Text("Annulla") } },
    )
}

private val palettes = listOf(
    listOf(Color(0xFFFF6B3D), Color(0xFFB4126B)), listOf(Color(0xFF6A3DFF), Color(0xFF1C1259)),
    listOf(Color(0xFF00A38D), Color(0xFF063B5C)), listOf(Color(0xFFE0318C), Color(0xFF4A148C)),
    listOf(Color(0xFF2E7BFF), Color(0xFF1B1464)), listOf(Color(0xFFE08A00), Color(0xFF9C2A10)),
)
fun gradient(seed: Int) = Brush.linearGradient(palettes[Math.floorMod(seed, palettes.size)])

@Composable
fun Avatar(id: Int, name: String, pic: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(gradient(id)), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value * 0.42f).sp)
        if (pic != null) AsyncImage(Backend.picUrl(pic), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** Google photo of the place over a colour that identifies the event. */
@Composable
fun EventCover(event: Event, modifier: Modifier = Modifier, scrim: Boolean = true, content: @Composable () -> Unit = {}) {
    var photo by remember(event.googlePlaceId) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(event.googlePlaceId) { photo = event.googlePlaceId?.let { GooglePlaces.photo(it) } }
    Box(modifier.background(gradient(event.id))) {
        photo?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        if (scrim) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.25f to Color.Transparent, 1f to Color(0xE6100E17))))
        content()
    }
}

@Composable
fun Tag(text: String, icon: ImageVector? = null, container: Color = MaterialTheme.colorScheme.secondaryContainer, content: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Surface(color = container, contentColor = content, shape = CircleShape) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
fun MetaRow(icon: ImageVector, text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines: Int = 1) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = color)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun EventMeta(event: Event, color: Color, addressLines: Int = 1) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MetaRow(Icons.Rounded.Schedule, formatRange(event.startAt, event.endAt), color)
        MetaRow(Icons.Rounded.Place, event.address, color, addressLines)
        MetaRow(Icons.Rounded.Group, people(event.participants), color)
        ageLabel(event.ageMin, event.ageMax)?.let { MetaRow(Icons.Rounded.Cake, it, color) }
    }
}

@Composable
fun EventCard(event: Event, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            DateBadge(event)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(event.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MetaRow(Icons.Rounded.Place, event.address)
                MetaRow(Icons.Rounded.Group, listOfNotNull(people(event.participants), event.distanceKm?.let(::formatKm), ageLabel(event.ageMin, event.ageMax)).joinToString(" · "))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (event.isPrivate) Tag("Su richiesta", Icons.Rounded.Lock)
                    statusLabel(event)?.let { Tag(it, null, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer) }
                }
            }
        }
    }
}

@Composable
private fun DateBadge(event: Event) {
    Column(
        Modifier.size(62.dp, 78.dp).clip(RoundedCornerShape(16.dp)).background(gradient(event.id)),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(format("d", event.startAt), color = Color.White, fontSize = 24.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black)
        Text(format("MMM", event.startAt).uppercase(), color = Color.White, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold)
        Text(format("HH:mm", event.startAt), color = Color.White, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

// --- Texts ---

fun people(n: Int) = if (n == 1) "1 partecipante" else "$n partecipanti"
fun formatKm(km: Double) = if (km < 1) "${(km * 10).toInt() * 100} m".takeIf { km >= 0.1 } ?: "qui vicino" else String.format(Locale.ITALIAN, "%.1f km", km)
fun ageLabel(min: Int?, max: Int?): String? = when {
    min != null && max != null -> if (min == max) "$min anni" else "$min–$max anni"
    min != null -> "Dai $min anni"
    max != null -> "Fino a $max anni"
    else -> null
}
fun statusLabel(event: Event): String? = when {
    event.endAt < System.currentTimeMillis() -> "Terminato"
    event.userId == Session.me?.id -> "Organizzi tu"
    event.myStatus == "joined" -> "Ci sei"
    event.myStatus == "pending" -> "In attesa"
    event.myStatus == "rejected" -> "Non accettato"
    else -> null
}
fun format(pattern: String, millis: Long): String = SimpleDateFormat(pattern, Locale.ITALIAN).format(Date(millis))
fun sameDay(a: Long, b: Long) = format("yyyyMMdd", a) == format("yyyyMMdd", b)
fun dayLabel(millis: Long, now: Long = System.currentTimeMillis()): String {
    val tomorrow = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
    return when {
        sameDay(millis, now) -> "Oggi"
        sameDay(millis, tomorrow) -> "Domani"
        else -> format("EEE d MMM", millis).replaceFirstChar { it.uppercase() }
    }
}
fun formatRange(start: Long, end: Long): String {
    // A night out ending at 2 am still reads as one evening
    val short = sameDay(start, end) || end - start < 12 * 3600_000L
    return "${dayLabel(start)}, ${format("HH:mm", start)} – " + if (short) format("HH:mm", end) else "${dayLabel(end)}, ${format("HH:mm", end)}"
}

const val RELEASES_URL = "https://github.com/esgesges/swipeNgo/releases"

fun Context.shareInvite(event: Event? = null) {
    val code = Session.me?.inviteCode
    val text = buildString {
        if (event != null) append("Vieni a \"${event.name}\"? ${formatRange(event.startAt, event.endAt)}, ${event.address}.\n\n")
        else append("Scopri chi esce vicino a te con swipeNgo!\n\n")
        append("Scarica l'app: $RELEASES_URL")
        if (code != null) append("\nCodice invito: $code")
    }
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Invita"))
}
