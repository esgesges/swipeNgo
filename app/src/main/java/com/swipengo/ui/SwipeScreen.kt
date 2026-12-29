package com.swipengo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swipengo.data.Event
import com.swipengo.data.EventId
import com.swipengo.data.Session
import com.swipengo.data.apiCall
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun SwipeScreen(onEvent: (Int) -> Unit, onCreate: () -> Unit) {
    val (load, askLocation) = rememberNearby()
    val actions = rememberActions()
    var seen by rememberSaveable { mutableStateOf(listOf<Int>()) }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        Text("Che si fa?", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.headlineMedium)
        LoadBox(load) { nearby ->
            val deck = nearby.events.filter { it.id !in seen && it.myStatus == null && it.userId != Session.me?.id }
            if (deck.isEmpty()) {
                if (nearby.position == null) EmptyState("Dove sei?", "Attiva la posizione per vedere gli eventi intorno a te.", "Attiva posizione", askLocation)
                else if (seen.isNotEmpty()) EmptyState("Hai visto tutto", "Vuoi ripassare gli eventi che hai scartato?", "Ricomincia") { seen = emptyList(); load.reload() }
                else EmptyState("Nessun nuovo evento", "Nel raggio di 15 km non c'è altro da scoprire. Proponi tu qualcosa!", "Crea evento", onCreate)
            } else Deck(deck, onEvent) { event, join ->
                seen = seen + event.id
                if (join) actions.run {
                    val status = apiCall { participate(EventId(event.id)) }.status
                    actions.say(if (status == "pending") "Richiesta inviata a ${event.adminName}" else "Ci sei! Trovi la chat in Uscite")
                }
            }
        }
    }
}

@Composable
private fun Deck(deck: List<Event>, onOpen: (Int) -> Unit, onSwiped: (Event, Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val top = deck.first()
    val offset = remember(top.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val swiped by rememberUpdatedState(onSwiped)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth.toFloat()
        fun fling(join: Boolean) {
            if (offset.isRunning && abs(offset.targetValue.x) > width) return
            scope.launch {
                offset.animateTo(Offset(if (join) width * 1.5f else -width * 1.5f, offset.value.y), tween(240))
                swiped(top, join)
            }
        }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp)) {
                deck.take(2).reversed().forEach { event ->
                    key(event.id) {
                        val isTop = event.id == top.id
                        val modifier = if (isTop) Modifier
                            .graphicsLayer {
                                translationX = offset.value.x
                                translationY = offset.value.y
                                rotationZ = offset.value.x / width * 14f
                            }
                            .pointerInput(event.id) {
                                detectDragGestures(
                                    onDragEnd = {
                                        if (abs(offset.value.x) > width * 0.28f) fling(offset.value.x > 0)
                                        else scope.launch { offset.animateTo(Offset.Zero, spring(dampingRatio = 0.6f)) }
                                    },
                                    onDragCancel = { scope.launch { offset.animateTo(Offset.Zero) } },
                                ) { change, drag ->
                                    change.consume()
                                    scope.launch { offset.snapTo(offset.value + Offset(drag.x, drag.y * 0.35f)) }
                                }
                            }
                            .clickable { onOpen(event.id) }
                        else Modifier.graphicsLayer {
                            val s = 0.94f + 0.06f * (abs(offset.value.x) / width).coerceAtMost(1f)
                            scaleX = s
                            scaleY = s
                        }
                        SwipeCard(event, modifier) { if (isTop) offset.value.x / width else 0f }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally)) {
                FilledIconButton({ fling(false) }, Modifier.size(64.dp), colors = IconButtonDefaults.filledIconButtonColors(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)) {
                    Icon(Icons.Rounded.Close, "Salta", Modifier.size(30.dp))
                }
                FilledIconButton({ fling(true) }, Modifier.size(64.dp)) {
                    Icon(Icons.Rounded.Check, if (top.isPrivate) "Chiedi di partecipare" else "Partecipa", Modifier.size(30.dp))
                }
            }
        }
    }
}

@Composable
private fun SwipeCard(event: Event, modifier: Modifier, progress: () -> Float) {
    EventCover(event, modifier.fillMaxSize().clip(RoundedCornerShape(32.dp))) {
        Box(Modifier.fillMaxSize().padding(24.dp)) {
            Row(Modifier.align(Alignment.TopStart), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                event.distanceKm?.let { Tag(formatKm(it), null, Color.White, com.swipengo.ui.theme.Ink) }
                if (event.isPrivate) Tag("Su richiesta", Icons.Rounded.Lock, Color.White, com.swipengo.ui.theme.Ink)
            }
            val colors = MaterialTheme.colorScheme
            Box(Modifier.align(Alignment.Center).graphicsLayer { alpha = (progress() * 4).coerceIn(0f, 1f) }) { Stamp(if (event.isPrivate) "CHIEDO" else "CI SONO", colors.tertiary, colors.onTertiary) }
            Box(Modifier.align(Alignment.Center).graphicsLayer { alpha = (-progress() * 4).coerceIn(0f, 1f) }) { Stamp("SALTO", Color.White, com.swipengo.ui.theme.Ink) }
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(event.name, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (event.desc.isNotEmpty()) Text(event.desc, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                EventMeta(event, Color.White)
            }
        }
    }
}

@Composable
private fun Stamp(text: String, container: Color, content: Color) {
    androidx.compose.material3.Surface(color = container, contentColor = content, shape = CircleShape) {
        Text(text, Modifier.padding(horizontal = 24.dp, vertical = 12.dp), style = MaterialTheme.typography.headlineSmall)
    }
}
