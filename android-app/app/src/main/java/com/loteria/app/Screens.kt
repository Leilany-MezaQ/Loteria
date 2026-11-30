package com.loteria.app

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VoiceOverOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val PREFS = "loteria"

// ================================================================== CONEXION

@Composable
fun ConnectScreen(state: UiState, onConnect: (ip: String, name: String, avatar: Int, photo: String?) -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var name by remember { mutableStateOf(prefs.getString("name", "") ?: "") }
    var ip by remember { mutableStateOf(prefs.getString("ip", "192.168.1.") ?: "") }

    val inf = rememberInfiniteTransition(label = "title")
    val wobble by inf.animateFloat(-3f, 3f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "wob")
    val breathe by inf.animateFloat(0.97f, 1.05f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "br")

    Box(Modifier.fillMaxSize()) {
        AnimatedBackground(flags = true)
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(64.dp))
            CallerBot(talking = false, modifier = Modifier.size(110.dp))
            BubbleText(
                "LOTERÍA", 58.sp,
                Modifier.graphicsLayer { rotationZ = wobble; scaleX = breathe; scaleY = breathe },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Conecta tu telefono y juega con tus amigos",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))

            val shape = RoundedCornerShape(26.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, shape)
                    .clip(shape)
                    .background(C.Cream.copy(alpha = 0.96f))
                    .border(4.dp, C.Ink, shape)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Field(Icons.Filled.Person, "Tu nombre", name, KeyboardType.Text) { name = it.take(12) }
                Field(Icons.Filled.Wifi, "IP o URL del servidor", ip, KeyboardType.Uri) { ip = it.trim() }
            }

            Spacer(Modifier.height(40.dp))
            FloatingButton("JUGAR", enabled = !state.connecting) {
                var avatar = prefs.getInt("avatar", -1)
                if (avatar !in 0..11) avatar = Random.nextInt(12)
                prefs.edit().putString("name", name).putString("ip", ip).putInt("avatar", avatar).apply()
                onConnect(ip, name, avatar, prefs.getString("photo", null))
            }
            Spacer(Modifier.height(30.dp))
            if (state.connecting) CircularProgressIndicator(color = Color.White, strokeWidth = 4.dp)
            AnimatedVisibility(state.message != null, enter = fadeIn(), exit = fadeOut()) {
                Banner(state.message ?: "")
            }
        }
    }
}

@Composable
private fun Field(icon: ImageVector, label: String, value: String, type: KeyboardType, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, null, tint = C.Pink) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = C.Pink,
            unfocusedBorderColor = C.Purple,
            focusedTextColor = C.Ink,
            unfocusedTextColor = C.Ink,
            cursorColor = C.Pink,
            focusedLabelColor = C.Pink,
            unfocusedLabelColor = C.Purple,
        ),
    )
}

@Composable
fun Banner(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Text(
        text,
        modifier = modifier
            .shadow(8.dp, shape)
            .clip(shape)
            .background(C.Cream)
            .border(3.dp, C.Ink, shape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        color = C.Ink, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, textAlign = TextAlign.Center,
    )
}

// ================================================================== LOBBY

@Composable
fun LobbyScreen(
    state: UiState,
    onStart: () -> Unit,
    onLeave: () -> Unit,
    onToggleMusic: () -> Unit,
    onAvatar: (Int) -> Unit,
    onName: (String) -> Unit,
    onPhoto: (String) -> Unit,
) {
    val canStart = state.isHost && state.players.size >= state.minPlayers
    Box(Modifier.fillMaxSize()) {
        AnimatedBackground(flags = true)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(54.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Filled.Close, onLeave)
                Spacer(Modifier.weight(1f))
                BubbleText("SALA", 34.sp)
                Spacer(Modifier.weight(1f))
                RoundIcon(if (state.musicOn) Icons.Filled.MusicNote else Icons.Filled.MusicOff, onToggleMusic)
            }
            Spacer(Modifier.height(6.dp))
            Pill("${state.players.size} / ${state.maxPlayers} jugadores  ·  minimo ${state.minPlayers}", Icons.Filled.Person)
            Spacer(Modifier.height(10.dp))

            ProfileCard(state, onAvatar, onName, onPhoto)
            Spacer(Modifier.height(10.dp))

            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (row in 0 until 3) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (col in 0 until 2) {
                            val slot = row * 2 + col
                            val p = state.players.getOrNull(slot)
                            PlayerSlot(p, slot, p?.id == state.myId, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            if (state.isHost) {
                FloatingButton("EMPEZAR", enabled = canStart, fontSize = 32.sp) { onStart() }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (canStart) "Todos listos" else "Faltan jugadores (minimo ${state.minPlayers})",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                )
            } else {
                WaitingPill("Esperando al anfitrion...")
            }
            Spacer(Modifier.height(14.dp))
        }
        AnimatedBanner(state.message, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 70.dp))
    }
}

/** Tarjeta para cambiar nombre y avatar dentro del lobby. */
@Composable
private fun ProfileCard(state: UiState, onAvatar: (Int) -> Unit, onName: (String) -> Unit, onPhoto: (String) -> Unit) {
    val ctx = LocalContext.current
    val audio = LocalAudio.current
    val prefs = remember { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val me = state.me
    var name by remember { mutableStateOf(prefs.getString("name", "") ?: "") }
    val myAvatar = me?.avatar ?: prefs.getInt("avatar", 0)
    val myPhoto = if (me?.photo == true) state.photos[state.myId] else null
    val taken = remember(state.players, state.myId) { state.players.filter { it.id != state.myId }.map { it.avatar }.toSet() }
    val scope = rememberCoroutineScope()
    var loadingPhoto by remember { mutableStateOf(false) }

    // Selector de fotos del sistema (no pide permisos de almacenamiento).
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        loadingPhoto = true
        scope.launch {
            val data = withContext(Dispatchers.Default) { PhotoAvatar.fromUri(ctx, uri) }
            loadingPhoto = false
            if (data != null) {
                prefs.edit().putString("photo", data).apply()
                audio?.play(Sfx.COIN, 0.6f)
                onPhoto(data)
            } else {
                audio?.play(Sfx.WRONG, 0.6f)
            }
        }
    }

    val bounce = remember { Animatable(1f) }
    LaunchedEffect(myAvatar, myPhoto) {
        bounce.snapTo(0.6f)
        bounce.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
    }

    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(10.dp, shape)
            .clip(shape)
            .background(C.Cream.copy(alpha = 0.97f))
            .border(4.dp, C.Ink, shape)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Avatar(
                    myAvatar, 62.dp, ring = C.Pink, ringWidth = 4.dp, photo = myPhoto,
                    modifier = Modifier.graphicsLayer { scaleX = bounce.value; scaleY = bounce.value; rotationY = (1f - bounce.value) * 180f },
                )
                if (loadingPhoto) CircularProgressIndicator(Modifier.size(62.dp), color = C.Pink, strokeWidth = 4.dp)
            }
            Spacer(Modifier.width(10.dp))
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(12)
                    prefs.edit().putString("name", name).apply()
                    onName(name)
                },
                label = { Text("Tu nombre de jugador") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = C.Pink, unfocusedBorderColor = C.Purple,
                    focusedTextColor = C.Ink, unfocusedTextColor = C.Ink, cursorColor = C.Pink,
                    focusedLabelColor = C.Pink, unfocusedLabelColor = C.Purple,
                ),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Elige tu avatar o sube una foto", color = C.Ink, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, modifier = Modifier.weight(1f))
            SmallAction(Icons.Filled.AddAPhoto, if (myPhoto == null) "FOTO" else "CAMBIAR", C.Pink) {
                audio?.play(Sfx.PEBBLE, 0.7f)
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            if (myPhoto != null) {
                Spacer(Modifier.width(6.dp))
                SmallAction(Icons.Filled.DeleteOutline, "QUITAR", C.Purple) {
                    prefs.edit().remove("photo").apply()
                    onAvatar(myAvatar)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        for (r in 0 until 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0 until 6) {
                    val i = r * 6 + c
                    val selected = i == myAvatar && myPhoto == null
                    val isTaken = i in taken
                    val sel by animateFloatAsState(if (selected) 1f else 0f, spring(Spring.DampingRatioMediumBouncy), label = "sel$i")
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp)
                            .graphicsLayer {
                                val s = 0.86f + 0.14f * sel
                                scaleX = s; scaleY = s
                                alpha = if (isTaken) 0.35f else 1f
                            }
                            .clickable(enabled = !isTaken && !selected) {
                                audio?.play(Sfx.PEBBLE, 0.7f)
                                prefs.edit().putInt("avatar", i).remove("photo").apply()
                                onAvatar(i)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Avatar(i, 60.dp, Modifier.fillMaxSize(), ring = if (selected) C.Orange else Color.White, ringWidth = if (selected) 4.dp else 2.dp)
                        if (isTaken) Icon(Icons.Filled.Lock, null, tint = C.Ink, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.shadow(4.dp, shape).clip(shape).background(color).border(2.dp, C.Ink, shape)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
    }
}

@Composable
private fun Pill(text: String, icon: ImageVector) {
    val pill = RoundedCornerShape(50)
    Row(
        Modifier.clip(pill).background(Color.Black.copy(alpha = 0.3f)).border(2.dp, Color.White, pill)
            .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

@Composable
private fun WaitingPill(text: String) {
    val inf = rememberInfiniteTransition(label = "wait")
    val a by inf.animateFloat(0.45f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")
    Text(
        text,
        modifier = Modifier.graphicsLayer { alpha = a }
            .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.35f))
            .padding(horizontal = 22.dp, vertical = 12.dp),
        color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp,
    )
}

@Composable
private fun PlayerSlot(p: Player?, slot: Int, isMe: Boolean, modifier: Modifier) {
    val inf = rememberInfiniteTransition(label = "slot")
    val sway by inf.animateFloat(-9f, 9f, infiniteRepeatable(tween(2600 + slot * 200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sw")
    val pulse by inf.animateFloat(0.4f, 0.85f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pl")
    val appear by animateFloatAsState(if (p != null) 1f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "ap")
    val shape = RoundedCornerShape(22.dp)
    val bg: Brush = if (p != null) Brush.verticalGradient(listOf(Color.White, C.Cream)) else SolidColor(Color.White.copy(alpha = 0.12f))

    Box(
        modifier
            .graphicsLayer {
                rotationY = if (p != null) sway + (1f - appear) * 90f else 0f
                cameraDistance = 12f * density
                val s = 0.9f + 0.1f * appear
                scaleX = s
                scaleY = s
            }
            .shadow(if (p != null) 10.dp else 0.dp, shape)
            .clip(shape)
            .background(bg)
            .border(if (p != null) 4.dp else 2.dp, if (isMe) C.Pink else if (p != null) C.Ink else Color.White.copy(alpha = 0.5f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (p == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.graphicsLayer { alpha = pulse }) {
                Icon(Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.size(34.dp))
                Text("Esperando...", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        } else {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(p, 50.dp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(p.name, color = C.Ink, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (p.host) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, null, tint = C.Orange, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("Anfitrion", color = Color(0xFFEF6C00), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                    if (isMe) Text("TU", color = C.Pink, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.3f))
            .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(21.dp)) }
}

@Composable
private fun AnimatedBanner(message: String?, modifier: Modifier) {
    var last by remember { mutableStateOf("") }
    LaunchedEffect(message) { if (message != null) last = message }
    AnimatedVisibility(
        visible = message != null,
        modifier = modifier,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
    ) { Banner(message ?: last) }
}

// ================================================================== JUEGO

@Composable
fun GameScreen(
    state: UiState,
    onTap: (Int) -> GameViewModel.TapResult,
    onLoteria: () -> Boolean,
    onLeave: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleVoice: () -> Unit,
    onBackToLobby: () -> Unit,
) {
    val audio = LocalAudio.current
    val markedIdx = remember(state.board, state.marked) {
        state.board.mapIndexedNotNull { i, c -> if (c in state.marked) i else null }.toSet()
    }
    // Figura que todavia puedes cantar (una linea y una tabla llena por jugador).
    val claim = remember(markedIdx, state.myLine, state.myFull) { Patterns.claimable(markedIdx, state.myLine, state.myFull) }
    val winCells = remember(claim) { claim?.second?.toSet() ?: emptySet() }
    val locked = state.phase != Phase.PLAYING
    val hasWin = claim != null && !locked

    // Aviso sonoro cuando completas una figura que aun no cantas.
    LaunchedEffect(claim?.first, state.dealKey) {
        if (hasWin) audio?.play(Sfx.COIN)
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedBackground(flags = false)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Filled.Close, onLeave)
                Spacer(Modifier.width(6.dp))
                ScoreStrip(state, Modifier.weight(1f))
                Spacer(Modifier.width(6.dp))
                RoundIcon(if (state.voiceOn) Icons.Filled.RecordVoiceOver else Icons.Filled.VoiceOverOff, onToggleVoice)
                Spacer(Modifier.width(6.dp))
                RoundIcon(if (state.musicOn) Icons.Filled.MusicNote else Icons.Filled.MusicOff, onToggleMusic)
            }
            Spacer(Modifier.height(6.dp))
            CallerPanel(state, Modifier.fillMaxWidth().height(148.dp))
            Spacer(Modifier.height(4.dp))
            HistoryRow(state, Modifier.fillMaxWidth().height(44.dp))
            Spacer(Modifier.height(6.dp))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Board(state, winCells, locked, onTap, Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(4.dp))
            GoalStrip(state)
            Spacer(Modifier.height(4.dp))
            LoteriaButton(
                ready = hasWin,
                enabled = state.phase == Phase.PLAYING && state.celebration == null,
                modifier = Modifier.fillMaxWidth(0.86f),
            ) {
                if (!onLoteria()) {
                    audio?.play(Sfx.WRONG, 0.6f)
                    audio?.say("falsa", "¡Uy! Todavía no, compadre.")
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        AnimatedBanner(
            state.message ?: if (hasWin && state.celebration == null) {
                if (claim?.first == "Tabla llena") "¡Tabla llena! Grita LOTERÍA" else "¡Tienes ${claim?.first}! Grita LOTERÍA"
            } else null,
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 52.dp),
        )
        CelebrationLayer(state.celebration)
        if (state.phase == Phase.FINISHED) PodiumOverlay(state, onBackToLobby)
    }
}

/** Lo que te falta cantar: LINEA y TABLA LLENA (se palomean al cantarlas). */
@Composable
private fun GoalStrip(state: UiState) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GoalChip(Icons.Filled.Star, "LÍNEA", state.myLine)
        GoalChip(Icons.Filled.GridOn, "TABLA LLENA", state.myFull)
    }
}

@Composable
private fun GoalChip(icon: ImageVector, label: String, order: Int) {
    val done = order > 0
    val pop by animateFloatAsState(if (done) 1f else 0f, spring(Spring.DampingRatioMediumBouncy), label = "goal$label")
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .graphicsLayer { val s = 1f + 0.08f * pop; scaleX = s; scaleY = s }
            .clip(shape)
            .background(if (done) C.place(order).copy(alpha = 0.95f) else Color.Black.copy(alpha = 0.3f))
            .border(2.dp, if (done) C.Ink else Color.White.copy(alpha = 0.7f), shape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (done) C.Ink else Color.White, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            if (done) "$label  ${placeLabel(order)}" else label,
            color = if (done) C.Ink else Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp,
        )
    }
}

// ------------------------------------------------------------------ marcador superior

@Composable
private fun ScoreStrip(state: UiState, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        state.players.forEach { p ->
            ScoreChip(p, p.id == state.myId, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ScoreChip(p: Player, isMe: Boolean, modifier: Modifier) {
    var prev by remember { mutableIntStateOf(p.score) }
    var popKey by remember { mutableIntStateOf(0) }
    var popAmount by remember { mutableIntStateOf(0) }
    LaunchedEffect(p.score) {
        val d = p.score - prev
        if (d != 0) { popAmount = d; popKey++ }
        prev = p.score
    }
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                Avatar(p, 30.dp, ring = if (isMe) C.Yellow else Color.White, ringWidth = if (isMe) 3.dp else 2.dp)
                when {
                    p.place > 0 -> PlaceBadge(p.place, 15.dp, Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 3.dp))
                    p.full > 0 -> MiniMark(Icons.Filled.GridOn, Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 3.dp))
                    p.line > 0 -> MiniMark(Icons.Filled.Star, Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 3.dp))
                }
            }
            ScoreNumber(p.score, fontSize = 11.sp, color = if (isMe) C.Yellow else Color.White)
        }
        if (popKey > 0) PointsPop(popAmount, popKey, Modifier.offset(y = 2.dp), fontSize = 13.sp, rise = 22f)
    }
}

@Composable
private fun MiniMark(icon: ImageVector, modifier: Modifier) {
    Box(
        modifier.size(15.dp).clip(CircleShape).background(C.Gold).border(1.5.dp, C.Ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = C.Ink, modifier = Modifier.size(10.dp)) }
}

// ------------------------------------------------------------------ el griton

@Composable
private fun CallerPanel(state: UiState, modifier: Modifier) {
    val audio = LocalAudio.current
    var talking by remember { mutableStateOf(false) }
    val card = state.currentCard
    val name = if (card == 0) "" else Cards.name(card)

    // Intro mientras se reparten las cartas
    LaunchedEffect(state.dealKey) {
        if (card == 0) {
            talking = true
            audio?.say("intro", "¡Barajando y repartiendo! Prepárense, que ya se va y se corre.")
            delay(3400)
            talking = false
        }
    }
    // Cada carta nueva: efecto + el gritón la canta
    LaunchedEffect(card) {
        if (card == 0) return@LaunchedEffect
        audio?.play(Sfx.CARD, 0.7f)
        talking = true
        delay(250)
        val text = if (state.verse.isNotBlank()) "${state.verse}. ¡$name!" else "¡$name!"
        audio?.say(card.toString().padStart(2, '0'), text)
        delay(600L + text.length * 62L)
        talking = false
    }

    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier.clip(shape).background(Color.Black.copy(alpha = 0.3f)).border(3.dp, Color.White.copy(alpha = 0.75f), shape).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(74.dp)) {
            CallerBot(talking, Modifier.size(70.dp))
            Text("EL GRITON", color = C.Yellow, fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 1.sp)
        }
        // globo de dialogo
        Box(Modifier.weight(1f).fillMaxHeight().padding(vertical = 4.dp)) {
            val bubble = RoundedCornerShape(18.dp)
            Canvas(Modifier.size(12.dp, 18.dp).align(Alignment.CenterStart).offset(x = (-1).dp)) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width + 2f, 0f); lineTo(0f, size.height / 2f); lineTo(size.width + 2f, size.height); close()
                }
                drawPath(path, C.Cream)
            }
            Column(
                Modifier.fillMaxSize().padding(start = 10.dp).clip(bubble).background(C.Cream).border(3.dp, C.Ink, bubble)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    if (card == 0) "PREPARANDO" else "CARTA ${state.called.size} DE ${Cards.TOTAL}",
                    color = C.Pink, fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 1.sp,
                )
                if (card == 0) {
                    TypewriterText("¡Barajando y repartiendo! Prepárense, que ya se va y se corre...", fontSize = 12.sp)
                } else {
                    key(card) { TypewriterText(state.verse, fontSize = 11.sp, modifier = Modifier.weight(1f, fill = false)) }
                    key(card) { NamePop(name) }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        FlipCard(card, Modifier.fillMaxHeight().aspectRatio(Cards.ASPECT))
    }
}

@Composable
private fun NamePop(name: String) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(350)
        a.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
    }
    BubbleText(
        name, 20.sp,
        Modifier.fillMaxWidth().graphicsLayer { scaleX = a.value; scaleY = a.value; rotationX = (1f - a.value) * 70f },
        maxLines = 1,
    )
}

@Composable
private fun HistoryRow(state: UiState, modifier: Modifier) {
    val history = remember(state.called) { state.called.dropLast(1).takeLast(12).reversed() }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(state.currentCard) {
        if (state.currentCard == 0) return@LaunchedEffect
        progress.snapTo(1f)
        progress.animateTo(0f, tween(state.drawMs, easing = LinearEasing))
    }
    Column(modifier) {
        // barra: tiempo para la siguiente carta
        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.2f))) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(progress.value)
                    .background(Brush.horizontalGradient(listOf(C.Yellow, C.Orange, C.Pink))),
            )
        }
        Spacer(Modifier.height(3.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxSize()) {
            items(history, key = { it }) { id ->
                val a = remember { Animatable(0f) }
                LaunchedEffect(Unit) { a.animateTo(1f, spring(Spring.DampingRatioMediumBouncy)) }
                CardImage(id, Modifier.fillMaxHeight().aspectRatio(Cards.ASPECT).graphicsLayer { scaleX = a.value; scaleY = a.value })
            }
        }
    }
}

// ------------------------------------------------------------------ tabla con reparto animado

@Composable
private fun Board(
    state: UiState,
    winCells: Set<Int>,
    locked: Boolean,
    onTap: (Int) -> GameViewModel.TapResult,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val gap = 6.dp
        val byWidth: Dp = (maxWidth - gap * 3) / 4
        val byHeight: Dp = (maxHeight - gap * 3) / 4 * Cards.ASPECT
        val cw = if (byWidth < byHeight) byWidth else byHeight
        val ch = cw / Cards.ASPECT
        val boardW = cw * 4 + gap * 3
        val boardH = ch * 4 + gap * 3
        Box(Modifier.size(boardW, boardH)) {
            state.board.forEachIndexed { i, card ->
                val r = i / 4
                val c = i % 4
                key(state.dealKey, i) {
                    BoardCell(
                        index = i,
                        row = r,
                        col = c,
                        cardId = card,
                        called = card in state.called,
                        marked = card in state.marked,
                        highlight = i in winCells,
                        locked = locked,
                        cw = cw, ch = ch, gap = gap,
                        onTap = { onTap(card) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BoardCell(
    index: Int,
    row: Int,
    col: Int,
    cardId: Int,
    called: Boolean,
    marked: Boolean,
    highlight: Boolean,
    locked: Boolean,
    cw: Dp,
    ch: Dp,
    gap: Dp,
    onTap: () -> GameViewModel.TapResult,
) {
    val audio = LocalAudio.current
    val density = LocalDensity.current
    val travel = remember { Animatable(0f) }
    val flip = remember { Animatable(180f) }
    val shake = remember { Animatable(0f) }
    val press = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val tilt = remember { Random.nextFloat() * 50f - 25f }
    var popKey by remember { mutableIntStateOf(0) }

    // Reparto: cada carta sale del mazo (centro), vuela a su lugar y se voltea.
    LaunchedEffect(Unit) {
        delay(450L + index * 130L)
        audio?.play(Sfx.DEAL, 0.55f)
        travel.animateTo(1f, tween(430, easing = FastOutSlowInEasing))
        flip.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
    }

    val (dxPx, dyPx, stepPx) = with(density) {
        Triple(((1.5f - col) * (cw + gap)).toPx(), ((1.5f - row) * (ch + gap)).toPx(), 1.5.dp.toPx())
    }
    val t = travel.value
    val dealt = t >= 1f
    val inf = rememberInfiniteTransition(label = "cell")
    val hint by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "hint")
    val shape = RoundedCornerShape(9.dp)

    Box(
        Modifier
            .offset(x = (cw + gap) * col, y = (ch + gap) * row)
            .size(cw, ch)
            .zIndex(if (dealt) 0f else 100f - index)
            .graphicsLayer {
                val k = 1f - t
                translationX = dxPx * k + shake.value * density.density
                translationY = dyPx * k - stepPx * (16 - index) * k - hop(t) * 60f * density.density
                rotationZ = tilt * k
                rotationY = flip.value
                cameraDistance = 14f * density.density
                val s = (0.8f + 0.2f * t) * press.value
                scaleX = s
                scaleY = s
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = dealt && !locked) {
                when (onTap()) {
                    GameViewModel.TapResult.MARKED -> {
                        audio?.play(Sfx.PEBBLE)
                        popKey++
                        scope.launch {
                            press.snapTo(0.86f)
                            press.animateTo(1f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMedium))
                        }
                    }
                    GameViewModel.TapResult.NOT_CALLED -> {
                        audio?.play(Sfx.WRONG, 0.4f)
                        scope.launch {
                            repeat(3) {
                                shake.animateTo(7f, tween(45))
                                shake.animateTo(-7f, tween(45))
                            }
                            shake.animateTo(0f, tween(45))
                        }
                    }
                    else -> Unit
                }
            },
    ) {
        if (flip.value > 90f) {
            CardBack(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f })
        } else {
            CardImage(cardId, Modifier.fillMaxSize())
            if (called && !marked && !locked) {
                Box(Modifier.fillMaxSize().border(3.dp, C.Yellow.copy(alpha = hint), shape))
            }
            if (marked) {
                Box(Modifier.fillMaxSize().clip(shape).background(Color.Black.copy(alpha = 0.16f)))
                PebbleToken(Modifier.fillMaxSize(0.66f).align(Alignment.Center))
            }
            if (highlight) {
                Box(Modifier.fillMaxSize().border(3.dp, Color.White.copy(alpha = 0.5f + 0.5f * hint), shape))
                Box(Modifier.fillMaxSize().padding(3.dp).border(2.dp, C.Gold, shape))
            }
            if (popKey > 0) PointsPop(10, popKey, Modifier.align(Alignment.Center))
        }
    }
}

// ================================================================== CELEBRACION (alguien canto Loteria)

@Composable
private fun CelebrationLayer(c: Celebration?) {
    var last by remember { mutableStateOf<Celebration?>(null) }
    LaunchedEffect(c) { if (c != null) last = c }
    AnimatedVisibility(
        visible = c != null,
        enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.6f),
        exit = fadeOut(tween(350)) + scaleOut(targetScale = 1.2f),
    ) {
        (c ?: last)?.let { CelebrationCard(it) }
    }
}

@Composable
private fun CelebrationCard(c: Celebration) {
    val audio = LocalAudio.current
    val pop = remember(c.key) { Animatable(0f) }
    var bonusShown by remember(c.key) { mutableIntStateOf(0) }
    val bonusAnim by animateIntAsState(bonusShown, tween(900), label = "bonus")
    LaunchedEffect(c.key) {
        audio?.play(Sfx.LOTERIA)
        if (c.isFull) audio?.say("llena", "¡Lotería! ¡Tabla llena!") else audio?.say("linea", "¡Lotería! ¡Tenemos línea!")
        launch { pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
        delay(700)
        bonusShown = c.bonus
        delay(500)
        audio?.play(Sfx.COIN)
    }
    val inf = rememberInfiniteTransition(label = "cel")
    val wob by inf.animateFloat(-5f, 5f, infiniteRepeatable(tween(380), RepeatMode.Reverse), label = "w")

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.68f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        val col = if (c.isFull) C.Gold else C.Teal
        SunRays(Modifier.fillMaxSize(), col)
        Confetti()
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BubbleText(
                "¡LOTERÍA!", 62.sp,
                Modifier.graphicsLayer {
                    val s = pop.value
                    scaleX = s; scaleY = s
                    rotationZ = wob
                    rotationX = (1f - s) * 90f
                    cameraDistance = 12f * density
                },
                fill = listOf(Color(0xFFFFF59D), C.Pink),
                maxLines = 1,
            )
            Spacer(Modifier.height(14.dp))
            val photo = LocalPhotos.current[c.id]
            Box(contentAlignment = Alignment.BottomEnd) {
                Avatar(c.avatar, 120.dp, ring = col, ringWidth = 6.dp, photo = photo,
                    modifier = Modifier.graphicsLayer { rotationY = (1f - pop.value) * 360f; cameraDistance = 12f * density })
                Box(
                    Modifier.size(44.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(col).border(3.dp, C.Ink, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(if (c.isFull) Icons.Filled.GridOn else Icons.Filled.Star, null, tint = C.Ink, modifier = Modifier.size(26.dp)) }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (c.isMe) "¡ERES TÚ!" else c.name,
                color = Color.White, fontWeight = FontWeight.Black, fontSize = 30.sp,
            )
            val shape = RoundedCornerShape(50)
            val what = if (c.isFull) "TABLA LLENA" else "LÍNEA · ${c.pattern}"
            Text(
                "$what  ·  ${placeLabel(c.order)} en cantarla",
                modifier = Modifier.padding(top = 6.dp).clip(shape).background(col).border(3.dp, C.Ink, shape)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                color = C.Ink, fontWeight = FontWeight.Black, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            BubbleText("+$bonusAnim pts", 34.sp, fill = listOf(Color(0xFFFFF59D), Color(0xFFFFB300)), maxLines = 1)
            if (c.isMe && !c.isFull) {
                Spacer(Modifier.height(8.dp))
                Text("¡Sigue jugando! Ve por la tabla llena", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

// ================================================================== PODIO FINAL

@Composable
private fun PodiumOverlay(state: UiState, onBack: () -> Unit) {
    val audio = LocalAudio.current
    val ranking = state.ranking
    val podium = ranking.filter { it.place in 1..3 }.sortedBy { it.place }
    val rest = ranking.filter { it.place !in 1..3 }
    val me = ranking.firstOrNull { it.id == state.myId }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        shown = true
        audio?.play(Sfx.PODIUM)
        val first = podium.firstOrNull()
        if (first != null) audio?.say("podio", "¡Felicidades ${first.name}! Primer lugar con ${first.score} puntos.")
        else audio?.say("fin_cartas", "Se acabaron las cartas.")
    }
    val pop by animateFloatAsState(if (shown) 1f else 0.2f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "pop")

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        if (podium.isNotEmpty()) Confetti()
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            BubbleText(
                if (podium.isEmpty()) "SIN GANADORES" else "¡PODIO!", 46.sp,
                Modifier.graphicsLayer { scaleX = pop; scaleY = pop; rotationX = (1f - pop) * 80f },
            )
            Text(
                if (state.finishReason == "all") "Todos llenaron su tabla · ganan los puntos" else "Se acabaron las 54 cartas · ganan los puntos",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp,
            )
            Spacer(Modifier.height(12.dp))

            // 2do - 1ro - 3ro
            Row(
                Modifier.fillMaxWidth().height(270.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (place in listOf(2, 1, 3)) {
                    val p = podium.firstOrNull { it.place == place }
                    PodiumColumn(place, p, p?.id == state.myId, Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(12.dp))
            if (rest.isNotEmpty()) {
                val shape = RoundedCornerShape(18.dp)
                Column(
                    Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.12f)).border(2.dp, Color.White.copy(alpha = 0.6f), shape).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rest.forEachIndexed { i, p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${podium.size + i + 1}.", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.width(28.dp))
                            Avatar(p, 32.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(p.name, color = if (p.id == state.myId) C.Yellow else Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            ScoreNumber(p.score, fontSize = 16.sp, suffix = " pts")
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (me != null) {
                Banner(
                    if (me.place > 0) "Quedaste en ${placeLabel(me.place)} lugar con ${me.score} puntos"
                    else "Hiciste ${me.score} puntos. ¡A la proxima!",
                )
                Spacer(Modifier.height(14.dp))
            }
            if (state.isHost) {
                FloatingButton("SALA", fontSize = 28.sp, icon = null, bobDp = 4f) { onBack() }
            } else {
                WaitingPill("Esperando al anfitrion...")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PodiumColumn(place: Int, p: Player?, isMe: Boolean, modifier: Modifier) {
    val target = when (place) { 1 -> 150.dp; 2 -> 110.dp; else -> 80.dp }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(when (place) { 3 -> 200L; 2 -> 700L; else -> 1200L })
        grow.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
    }
    val inf = rememberInfiniteTransition(label = "pod$place")
    val bounce by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(600 + place * 120, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
    val col = C.place(place)
    val shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        if (p != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = grow.value.coerceIn(0f, 1f)
                    translationY = -bounce * (if (place == 1) 10f else 5f) * density
                },
            ) {
                if (place == 1) Icon(Icons.Filled.EmojiEvents, null, tint = C.Gold, modifier = Modifier.size(34.dp))
                Avatar(p, if (place == 1) 66.dp else 54.dp, ring = if (isMe) C.Yellow else col, ringWidth = 4.dp)
                Text(p.name, color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val counted by animateIntAsState(if (grow.value > 0.3f) p.score else 0, tween(1200), label = "pts$place")
                Text("$counted pts", color = C.Yellow, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
            Spacer(Modifier.height(4.dp))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(target * grow.value.coerceAtLeast(0f))
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color.White, col, col.copy(alpha = 0.8f))))
                .border(4.dp, C.Ink, shape),
            contentAlignment = Alignment.TopCenter,
        ) {
            Text("$place", color = C.Ink, fontWeight = FontWeight.Black, fontSize = 40.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
