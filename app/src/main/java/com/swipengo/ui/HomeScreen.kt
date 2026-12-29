package com.swipengo.ui

import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.PointOfInterest
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.swipengo.data.Event
import com.swipengo.data.LOCATION_PERMISSIONS
import com.swipengo.data.Position
import com.swipengo.data.apiCall
import com.swipengo.data.currentPosition
import com.swipengo.data.hasLocation
import kotlinx.coroutines.launch

/** Used only when the phone gives no position. */
private val FALLBACK = LatLng(45.4384, 10.9916)

class Nearby(val events: List<Event>, val position: LatLng?)

@Composable
fun rememberNearby(): Pair<Load<Nearby>, () -> Unit> {
    val context = LocalContext.current
    val load = rememberLoad {
        val here = context.currentPosition()
        val around = here ?: FALLBACK
        Nearby(apiCall { nearby(Position(around.latitude, around.longitude)) }.places, here)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { load.reload() }
    return load to { launcher.launch(LOCATION_PERMISSIONS) }
}

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onEvent: (Int) -> Unit, onCreate: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (load, askLocation) = rememberNearby()
    val camera = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(FALLBACK, 12f) }
    var asked by rememberSaveable { mutableStateOf(false) }
    var centred by rememberSaveable { mutableStateOf(false) }
    var place by remember { mutableStateOf<List<Event>?>(null) }
    var poi by remember { mutableStateOf<PointOfInterest?>(null) }

    LaunchedEffect(Unit) {
        if (!asked && !context.hasLocation()) askLocation()
        asked = true
    }
    LaunchedEffect(load.data) {
        val here = load.data?.position
        if (here != null && !centred) {
            centred = true
            camera.move(CameraUpdateFactory.newLatLngZoom(here, 14f))
        }
    }

    val events = load.data?.events.orEmpty()
    BottomSheetScaffold(
        sheetPeekHeight = 190.dp,
        sheetContainerColor = MaterialTheme.colorScheme.background,
        sheetContent = {
            LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text(
                        when {
                            load.data == null && load.error == null -> "Cerco eventi…"
                            events.isEmpty() -> "Ancora niente qui"
                            else -> "Vicino a te"
                        }, style = MaterialTheme.typography.headlineSmall,
                    )
                }
                if (load.error != null) item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(load.error.orEmpty(), Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                        TextButton(load::reload) { Text("Riprova") }
                    }
                } else if (load.data != null && events.isEmpty()) item {
                    Text("Nessun evento nel raggio di 15 km. Tocca un locale sulla mappa o il + per proporre tu qualcosa.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(events, key = { it.id }) { EventCard(it, { onEvent(it.id) }) }
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            GoogleMap(
                Modifier.fillMaxSize(), cameraPositionState = camera,
                properties = MapProperties(isMyLocationEnabled = load.data?.position != null && context.hasLocation()),
                uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false, mapToolbarEnabled = false),
                mapColorScheme = if (isSystemInDarkTheme()) ComposeMapColorScheme.DARK else ComposeMapColorScheme.LIGHT,
                contentPadding = PaddingValues(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), bottom = 190.dp),
                onPOIClick = { poi = it },
            ) {
                events.groupBy { it.placeId }.forEach { (placeId, here) ->
                    androidx.compose.runtime.key(placeId) {
                        val label = if (here.size > 1) "${here.size} eventi" else here[0].name.let { if (it.length > 18) it.take(17) + "…" else it }
                        MarkerComposable(
                            label, state = rememberUpdatedMarkerState(LatLng(here[0].lat, here[0].lon)),
                            contentDescription = label,
                            onClick = { if (here.size == 1) onEvent(here[0].id) else place = here; true },
                        ) { Pin(label, here.size > 1) }
                    }
                }
            }
            Column(Modifier.statusBarsPadding().padding(12.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (load.loading) Surface(shape = CircleShape, shadowElevation = 4.dp) { CircularProgressIndicator(Modifier.padding(8.dp)) }
                else if (load.data?.position == null) Surface(shape = MaterialTheme.shapes.medium, shadowElevation = 4.dp) {
                    Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Posizione non disponibile: mostro Verona", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(askLocation) { Text("Attiva") }
                    }
                }
            }
            SmallFloatingActionButton({
                val here = load.data?.position
                if (here == null) askLocation() else scope.launch { camera.animate(CameraUpdateFactory.newLatLngZoom(here, 14f)) }
            }, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 206.dp), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Icon(Icons.Rounded.MyLocation, "Vai alla mia posizione")
            }
        }
    }

    place?.let { here ->
        ModalBottomSheet({ place = null }) {
            LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("${here.size} eventi qui", style = MaterialTheme.typography.headlineSmall) }
                items(here.sortedByDescending { it.participants }, key = { it.id }) { EventCard(it, { place = null; onEvent(it.id) }) }
            }
        }
    }
    poi?.let { p ->
        ModalBottomSheet({ poi = null }) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(p.name.replace('\n', ' '), style = MaterialTheme.typography.headlineSmall)
                Text("Ti va di uscire qui? Proponi un evento e vedi chi si unisce.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                BigButton("Crea evento qui", { poi = null; onCreate(p.placeId) }, Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun Pin(label: String, many: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.clip(CircleShape).background(if (many) colors.tertiary else colors.primary).border(2.dp, Color.White, CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(label, color = if (many) colors.onTertiary else colors.onPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black)
    }
}
