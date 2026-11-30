package com.loteria.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Paleta */
object C {
    val Ink = Color(0xFF2B0A3D)
    val Pink = Color(0xFFE91E63)
    val Orange = Color(0xFFFF9800)
    val Yellow = Color(0xFFFFD54F)
    val Teal = Color(0xFF00BFA5)
    val Cream = Color(0xFFFFF8E1)
    val Purple = Color(0xFF6A1B9A)
    val Gold = Color(0xFFFFC107)
    val Silver = Color(0xFFB0BEC5)
    val Bronze = Color(0xFFCD7F32)

    fun place(p: Int): Color = when (p) { 1 -> Gold; 2 -> Silver; 3 -> Bronze; else -> Color.White }
}

fun placeLabel(p: Int): String = when (p) { 1 -> "1er"; 2 -> "2do"; 3 -> "3er"; else -> "${p}o" }
fun placeSpoken(p: Int): String = when (p) { 1 -> "primer"; 2 -> "segundo"; 3 -> "tercer"; else -> "" }

// ------------------------------------------------------------------ AVATAR

/** Fotos de perfil por id de jugador (las provee App desde el estado). */
val LocalPhotos = staticCompositionLocalOf<Map<Int, ImageBitmap>> { emptyMap() }

@Composable
fun Avatar(
    index: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    ring: Color = Color.White,
    ringWidth: Dp = 3.dp,
    photo: ImageBitmap? = null,
) {
    val m = modifier
        .size(size)
        .shadow(6.dp, CircleShape)
        .clip(CircleShape)
        .background(C.Cream)
        .border(ringWidth, ring, CircleShape)
    if (photo != null) {
        Image(bitmap = photo, contentDescription = "Foto", contentScale = ContentScale.Crop, modifier = m)
    } else {
        Image(painter = painterResource(Cards.avatar(index)), contentDescription = "Avatar", contentScale = ContentScale.Crop, modifier = m)
    }
}

/** Avatar de un jugador: usa su foto si subio una. */
@Composable
fun Avatar(p: Player, size: Dp, modifier: Modifier = Modifier, ring: Color = Color.White, ringWidth: Dp = 3.dp) {
    val photo = if (p.photo) LocalPhotos.current[p.id] else null
    Avatar(p.avatar, size, modifier, ring, ringWidth, photo)
}

/** Medalla redonda con el numero de lugar. */
@Composable
fun PlaceBadge(place: Int, size: Dp, modifier: Modifier = Modifier) {
    val col = C.place(place)
    Box(
        modifier
            .size(size)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color.White, col, col.copy(red = col.red * 0.75f, green = col.green * 0.75f, blue = col.blue * 0.75f))))
            .border(2.dp, C.Ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("$place", color = C.Ink, fontWeight = FontWeight.Black, fontSize = with(LocalDensity.current) { (size * 0.55f).toSp() })
    }
}

// ------------------------------------------------------------------ FONDO

private class Bokeh(val x: Float, val y: Float, val r: Float, val phase: Float, val speed: Int)

private val flagColors = listOf(
    Color(0xFFE91E63), Color(0xFFFFD54F), Color(0xFF00BFA5),
    Color(0xFFFF9800), Color(0xFF7C4DFF), Color(0xFF2979FF),
)

private fun flagPath(x: Float, y: Float, w: Float, h: Float): Path = Path().apply {
    moveTo(x, y)
    lineTo(x + w, y)
    lineTo(x + w, y + h)
    val teeth = 4
    val tw = w / teeth
    for (k in 0 until teeth) {
        lineTo(x + w - tw * k - tw / 2f, y + h - h * 0.18f)
        lineTo(x + w - tw * (k + 1), y + h)
    }
    close()
}

/** Degradado + burbujas flotantes + (opcional) papel picado meciendose. */
@Composable
fun AnimatedBackground(flags: Boolean, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "bg")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "t",
    )
    val bokeh = remember {
        List(16) {
            Bokeh(Random.nextFloat(), Random.nextFloat(), 12f + Random.nextFloat() * 46f, Random.nextFloat() * 6.28f, 1 + Random.nextInt(2))
        }
    }
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF2A0B4A), Color(0xFFB5175F), Color(0xFFFF7043))))
        val tt = t
        bokeh.forEach { b ->
            val cx = b.x * size.width + 22f * sin(b.phase + tt * b.speed)
            val cy = b.y * size.height + 34f * cos(b.phase + tt * b.speed)
            drawCircle(Color.White.copy(alpha = 0.09f), b.r.dp.toPx(), Offset(cx, cy))
        }
        if (flags) {
            val n = 9
            val fw = size.width / n
            val fh = 50.dp.toPx()
            val stringY = 6.dp.toPx()
            drawLine(Color.White.copy(alpha = 0.7f), Offset(0f, stringY), Offset(size.width, stringY), 3f)
            for (i in 0 until n) {
                val x = i * fw
                val sway = 6f * sin(tt + i * 0.7f)
                rotate(sway, Offset(x + fw / 2f, stringY)) {
                    drawPath(flagPath(x + 4f, stringY, fw - 8f, fh), flagColors[i % flagColors.size].copy(alpha = 0.92f))
                    drawCircle(Color.White.copy(alpha = 0.45f), 6.dp.toPx(), Offset(x + fw / 2f, stringY + fh * 0.4f))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ TEXTO BURBUJA

@Composable
fun BubbleText(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    fill: List<Color> = listOf(Color(0xFFFFF59D), C.Orange),
    maxLines: Int = 2,
) {
    val px = with(LocalDensity.current) { size.toPx() }
    val base = TextStyle(
        fontSize = size,
        lineHeight = size * 1.05f,
        fontWeight = FontWeight.Black,
        fontFamily = FontFamily.SansSerif,
        letterSpacing = 1.5.sp,
        textAlign = TextAlign.Center,
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(text, maxLines = maxLines, style = base.copy(color = C.Ink, drawStyle = Stroke(width = px * 0.30f, join = StrokeJoin.Round)))
        Text(text, maxLines = maxLines, style = base.copy(color = Color.White, drawStyle = Stroke(width = px * 0.13f, join = StrokeJoin.Round)))
        Text(text, maxLines = maxLines, style = base.copy(brush = Brush.verticalGradient(fill)))
    }
}

// ------------------------------------------------------------------ BOTON FLOTANTE

@Composable
fun FloatingButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontSize: TextUnit = 46.sp,
    icon: ImageVector? = Icons.Filled.PlayArrow,
    gradient: List<Color> = listOf(Color(0xFFFFEB3B), Color(0xFFFF9800), Color(0xFFF4511E)),
    bobDp: Float = 12f,
    emphasize: Boolean = false,
    onClick: () -> Unit,
) {
    val inf = rememberInfiniteTransition(label = "fab")
    val bob by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val pulse by inf.animateFloat(
        1f, if (emphasize) 1.14f else 1.05f,
        infiniteRepeatable(tween(if (emphasize) 450 else 900), RepeatMode.Reverse), label = "pulse",
    )
    val glow by inf.animateFloat(0.15f, 0.65f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "glow")
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.9f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "press")
    val shape = RoundedCornerShape(50)

    Box(
        modifier
            .graphicsLayer {
                translationY = -bobDp * bob * density
                val s = pulse * press
                scaleX = s
                scaleY = s
                alpha = if (enabled) 1f else 0.55f
            }
            .drawBehind {
                drawRoundRect(
                    Color.White.copy(alpha = glow * 0.55f),
                    topLeft = Offset(-12f, -12f),
                    size = Size(size.width + 24f, size.height + 24f),
                    cornerRadius = CornerRadius((size.height + 24f) / 2f),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .shadow(18.dp, shape)
                .clip(shape)
                .background(Brush.verticalGradient(gradient))
                .border(5.dp, Color.White, shape)
                .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
                .padding(horizontal = 34.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(with(LocalDensity.current) { (fontSize * 1.1f).toDp() }))
                Spacer(Modifier.width(8.dp))
            }
            BubbleText(text, fontSize, fill = listOf(Color.White, Color(0xFFFFF1C1)), maxLines = 1)
        }
    }
}

// ------------------------------------------------------------------ BOTON LOTERIA (3D)

/**
 * Boton rojo con "profundidad": la cara superior baja al presionarlo.
 * Cuando hay figura completa ([ready]) late, brilla y le pasa un destello.
 */
@Composable
fun LoteriaButton(ready: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth = 8.dp
    val press by animateDpAsState(if (pressed && enabled) depth else 0.dp, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessHigh), label = "press")
    val inf = rememberInfiniteTransition(label = "lb")
    val pulse by inf.animateFloat(1f, 1.06f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "p")
    val shine by inf.animateFloat(-0.4f, 1.4f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "s")
    val glow by inf.animateFloat(0.25f, 0.9f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "g")
    val shape = RoundedCornerShape(26.dp)
    val face = if (enabled) listOf(Color(0xFFFF7961), Color(0xFFE53935), Color(0xFFB71C1C)) else listOf(Color(0xFFBDBDBD), Color(0xFF757575))
    val base = if (enabled) Color(0xFF6D0000) else Color(0xFF424242)

    Box(
        modifier
            .height(66.dp + depth)
            .graphicsLayer { val s = if (ready && enabled) pulse else 1f; scaleX = s; scaleY = s }
            .drawBehind {
                if (ready && enabled) {
                    drawRoundRect(
                        C.Yellow.copy(alpha = glow * 0.7f),
                        topLeft = Offset(-14f, -14f),
                        size = Size(size.width + 28f, size.height + 28f),
                        cornerRadius = CornerRadius(40.dp.toPx()),
                    )
                }
            },
    ) {
        // base (sombra solida que da el efecto 3D)
        Box(Modifier.matchParentSize().padding(top = depth).clip(shape).background(base).border(4.dp, C.Ink, shape))
        // cara
        Box(
            Modifier
                .fillMaxWidth()
                .height(66.dp)
                .offset(y = press)
                .clip(shape)
                .background(Brush.verticalGradient(face))
                .border(4.dp, Color.White, shape)
                .drawWithContent {
                    drawContent()
                    drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(12.dp.toPx(), 5.dp.toPx()), Size(size.width - 24.dp.toPx(), size.height * 0.32f), CornerRadius(20.dp.toPx()))
                    if (ready && enabled) {
                        rotate(20f) {
                            drawRect(Color.White.copy(alpha = 0.35f), Offset(shine * size.width, -size.height), Size(size.width * 0.1f, size.height * 3f))
                        }
                    }
                }
                .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Campaign, null, tint = Color.White, modifier = Modifier.size(34.dp).graphicsLayer { rotationZ = -12f })
                Spacer(Modifier.width(8.dp))
                BubbleText("¡LOTERÍA!", 30.sp, fill = listOf(Color.White, Color(0xFFFFF59D)), maxLines = 1)
            }
        }
    }
}

// ------------------------------------------------------------------ PIEDRITA

@Composable
fun PebbleToken(modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val pScale by animateFloatAsState(if (shown) 1f else 3.2f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "ps")
    val pAlpha by animateFloatAsState(if (shown) 1f else 0f, tween(180), label = "pa")
    val pRot by animateFloatAsState(if (shown) -18f else 140f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow), label = "pr")
    val ring by animateFloatAsState(if (shown) 1f else 0f, tween(750), label = "ring")

    Canvas(modifier.graphicsLayer { scaleX = pScale; scaleY = pScale; alpha = pAlpha }) {
        val w = size.width
        val h = size.height
        drawCircle(Color.White.copy(alpha = (1f - ring) * 0.85f), radius = w * 0.22f + w * 0.38f * ring, style = Stroke(3.dp.toPx()))
        drawOval(Color.Black.copy(alpha = 0.32f), Offset(w * 0.16f, h * 0.42f), Size(w * 0.72f, h * 0.44f))
        rotate(pRot, Offset(w / 2f, h / 2f)) {
            drawOval(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFCFD8DC), Color(0xFF607D8B), Color(0xFF263238)),
                    center = Offset(w * 0.4f, h * 0.36f),
                    radius = w * 0.62f,
                ),
                topLeft = Offset(w * 0.1f, h * 0.2f),
                size = Size(w * 0.8f, h * 0.58f),
            )
            drawOval(Color.White.copy(alpha = 0.55f), Offset(w * 0.28f, h * 0.28f), Size(w * 0.24f, h * 0.1f))
            drawCircle(Color(0xFF37474F), w * 0.025f, Offset(w * 0.6f, h * 0.55f))
            drawCircle(Color(0xFF37474F), w * 0.018f, Offset(w * 0.45f, h * 0.62f))
            drawCircle(Color(0xFF455A64), w * 0.02f, Offset(w * 0.7f, h * 0.4f))
        }
    }
}

// ------------------------------------------------------------------ PUNTOS

/** "+N" que sube y se desvanece cada vez que cambia [key]. */
@Composable
fun PointsPop(amount: Int, key: Any, modifier: Modifier = Modifier, fontSize: TextUnit = 18.sp, rise: Float = 46f) {
    val anim = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { anim.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    val p = anim.value
    if (p < 1f && amount != 0) {
        BubbleText(
            (if (amount > 0) "+" else "") + amount,
            fontSize,
            modifier.graphicsLayer {
                translationY = -rise * p * density
                alpha = 1f - p * p
                val s = 0.5f + 0.7f * min(1f, p * 4f)
                scaleX = s
                scaleY = s
            },
            fill = listOf(Color(0xFFFFF59D), Color(0xFFFFB300)),
            maxLines = 1,
        )
    }
}

/** Numero que cuenta hacia el valor nuevo y da un "brinquito". */
@Composable
fun ScoreNumber(score: Int, modifier: Modifier = Modifier, fontSize: TextUnit = 13.sp, color: Color = Color.White, suffix: String = "") {
    val shown by animateIntAsState(score, tween(650), label = "score")
    val bump = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(score) {
        if (first) { first = false; return@LaunchedEffect }
        bump.snapTo(1.45f)
        bump.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
    }
    Text(
        "$shown$suffix",
        modifier = modifier.graphicsLayer { scaleX = bump.value; scaleY = bump.value },
        color = color, fontWeight = FontWeight.Black, fontSize = fontSize, maxLines = 1,
    )
}

// ------------------------------------------------------------------ CONFETI

private class Piece(val x: Float, val phase: Float, val speed: Int, val color: Color)

@Composable
fun Confetti(modifier: Modifier = Modifier, count: Int = 60) {
    val inf = rememberInfiniteTransition(label = "conf")
    val p by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(4500, easing = LinearEasing)), label = "p")
    val pieces = remember {
        val colors = listOf(Color(0xFFE91E63), Color(0xFFFFD54F), Color(0xFF00BFA5), Color(0xFFFF9800), Color(0xFF7C4DFF), Color(0xFF2979FF))
        List(count) { Piece(Random.nextFloat(), Random.nextFloat(), 1 + Random.nextInt(2), colors[Random.nextInt(colors.size)]) }
    }
    Canvas(modifier.fillMaxSize()) {
        val pp = p
        pieces.forEach { pc ->
            val k = (pp * pc.speed + pc.phase) % 1f
            val y = k * size.height
            val x = pc.x * size.width + 20f * sin(k * 12.56f)
            rotate(pp * 360f * pc.speed, Offset(x, y)) {
                drawRect(pc.color, Offset(x - 6f, y - 10f), Size(12f, 20f))
            }
        }
    }
}

/** Rayos girando (fondo de celebraciones). */
@Composable
fun SunRays(modifier: Modifier = Modifier, color: Color = C.Yellow) {
    val inf = rememberInfiniteTransition(label = "rays")
    val r by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(12000, easing = LinearEasing)), label = "r")
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val len = size.minDimension
        rotate(r, c) {
            for (i in 0 until 16) {
                val a0 = (i * 2 * PI / 16).toFloat()
                val a1 = a0 + (PI / 16).toFloat()
                val path = Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x + len * cos(a0), c.y + len * sin(a0))
                    lineTo(c.x + len * cos(a1), c.y + len * sin(a1))
                    close()
                }
                drawPath(path, Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), c, len))
            }
        }
    }
}

// ------------------------------------------------------------------ EL GRITON (bot que canta las cartas)

/**
 * Personaje dibujado a mano: sombrero de charro, bigote, ojos que parpadean y boca que se mueve
 * mientras [talking] es true.
 */
@Composable
fun CallerBot(talking: Boolean, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "bot")
    val mouthOsc by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(130), RepeatMode.Reverse), label = "m")
    val bob by inf.animateFloat(-1f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
    val blink by inf.animateFloat(
        1f, 1f,
        infiniteRepeatable(keyframes {
            durationMillis = 3400
            1f at 3000
            0.08f at 3080
            1f at 3180
        }),
        label = "blink",
    )
    val open = if (talking) 0.25f + 0.75f * mouthOsc else 0.12f

    Canvas(modifier.graphicsLayer {
        translationY = bob * (if (talking) 3f else 1.5f) * density
        rotationZ = if (talking) bob * 4f else bob * 1.5f
    }) {
        val w = size.width
        val h = size.height
        val skin = Color(0xFFE6A26B)
        val hair = Color(0xFF3E2723)

        // cuerpo / chaqueta
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF1A237E), Color(0xFF0D1340))), Offset(w * 0.2f, h * 0.84f), Size(w * 0.6f, h * 0.3f), CornerRadius(w * 0.2f))
        // moño
        val bow = Path().apply {
            moveTo(w * 0.5f, h * 0.88f); lineTo(w * 0.38f, h * 0.83f); lineTo(w * 0.38f, h * 0.94f); close()
            moveTo(w * 0.5f, h * 0.88f); lineTo(w * 0.62f, h * 0.83f); lineTo(w * 0.62f, h * 0.94f); close()
        }
        drawPath(bow, Color(0xFFE53935))
        drawCircle(Color(0xFFB71C1C), w * 0.03f, Offset(w * 0.5f, h * 0.885f))

        // orejas + cara
        drawCircle(skin, w * 0.06f, Offset(w * 0.24f, h * 0.6f))
        drawCircle(skin, w * 0.06f, Offset(w * 0.76f, h * 0.6f))
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFF3BE8C), skin, Color(0xFFC9814D)), Offset(w * 0.44f, h * 0.52f), w * 0.36f),
            w * 0.27f, Offset(w * 0.5f, h * 0.6f),
        )
        // cachetes
        drawCircle(Color(0xFFFF7043).copy(alpha = 0.35f), w * 0.05f, Offset(w * 0.34f, h * 0.68f))
        drawCircle(Color(0xFFFF7043).copy(alpha = 0.35f), w * 0.05f, Offset(w * 0.66f, h * 0.68f))

        // ojos
        val eyeH = h * 0.075f * blink
        for (ex in listOf(0.4f, 0.6f)) {
            drawOval(Color.White, Offset(w * ex - w * 0.045f, h * 0.56f - eyeH / 2f), Size(w * 0.09f, eyeH))
            if (blink > 0.4f) drawCircle(hair, w * 0.025f, Offset(w * ex + w * 0.008f, h * 0.565f))
        }
        // cejas
        val browUp = if (talking) mouthOsc * h * 0.012f else 0f
        drawLine(hair, Offset(w * 0.34f, h * 0.5f - browUp), Offset(w * 0.45f, h * 0.49f - browUp), w * 0.025f, StrokeCap.Round)
        drawLine(hair, Offset(w * 0.55f, h * 0.49f - browUp), Offset(w * 0.66f, h * 0.5f - browUp), w * 0.025f, StrokeCap.Round)
        // nariz
        drawOval(Color(0xFFC9814D), Offset(w * 0.46f, h * 0.6f), Size(w * 0.08f, h * 0.07f))

        // boca
        val mouthH = h * 0.11f * open
        drawOval(Color(0xFF5D1010), Offset(w * 0.42f, h * 0.73f), Size(w * 0.16f, mouthH.coerceAtLeast(h * 0.012f)))
        if (open > 0.4f) drawOval(Color(0xFFE57373), Offset(w * 0.45f, h * 0.73f + mouthH * 0.55f), Size(w * 0.1f, mouthH * 0.4f))

        // bigote
        val stache = Path().apply {
            moveTo(w * 0.5f, h * 0.675f)
            cubicTo(w * 0.42f, h * 0.64f, w * 0.3f, h * 0.68f, w * 0.27f, h * 0.76f)
            cubicTo(w * 0.33f, h * 0.73f, w * 0.42f, h * 0.73f, w * 0.5f, h * 0.715f)
            cubicTo(w * 0.58f, h * 0.73f, w * 0.67f, h * 0.73f, w * 0.73f, h * 0.76f)
            cubicTo(w * 0.7f, h * 0.68f, w * 0.58f, h * 0.64f, w * 0.5f, h * 0.675f)
            close()
        }
        drawPath(stache, hair)

        // sombrero de charro: copa + ala + cinta dorada
        val crown = Path().apply {
            moveTo(w * 0.3f, h * 0.4f)
            cubicTo(w * 0.3f, h * 0.12f, w * 0.42f, h * 0.04f, w * 0.5f, h * 0.04f)
            cubicTo(w * 0.58f, h * 0.04f, w * 0.7f, h * 0.12f, w * 0.7f, h * 0.4f)
            close()
        }
        drawPath(crown, Brush.verticalGradient(listOf(Color(0xFF5D4037), Color(0xFF3E2723)), 0f, h * 0.4f))
        drawRect(C.Gold, Offset(w * 0.31f, h * 0.3f), Size(w * 0.38f, h * 0.045f))
        drawOval(Brush.verticalGradient(listOf(Color(0xFF6D4C41), Color(0xFF3E2723)), h * 0.34f, h * 0.48f), Offset(w * 0.02f, h * 0.34f), Size(w * 0.96f, h * 0.14f))
        drawOval(C.Gold, Offset(w * 0.02f, h * 0.34f), Size(w * 0.96f, h * 0.14f), style = Stroke(w * 0.018f))
        for (k in 0 until 7) {
            val a = (PI * (0.15 + 0.7 * k / 6.0)).toFloat()
            drawCircle(C.Gold, w * 0.016f, Offset(w * 0.5f - cos(a) * w * 0.4f, h * 0.41f + sin(a) * h * 0.035f))
        }
    }
}

/** Texto que se va escribiendo letra por letra. */
@Composable
fun TypewriterText(text: String, modifier: Modifier = Modifier, color: Color = C.Ink, fontSize: TextUnit = 12.sp) {
    var shown by remember(text) { mutableIntStateOf(0) }
    LaunchedEffect(text) {
        for (i in 1..text.length) { shown = i; delay(26) }
    }
    Text(
        text.take(shown),
        modifier = modifier,
        color = color, fontSize = fontSize, fontWeight = FontWeight.Bold,
        lineHeight = fontSize * 1.15f, maxLines = 3,
    )
}

// ------------------------------------------------------------------ CARTAS

@Composable
fun CardImage(id: Int, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(Cards.res(id)),
        contentDescription = Cards.name(id),
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}

@Composable
fun CardBack(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(C.Purple, C.Pink, C.Orange)))
            .border(3.dp, C.Ink, shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 18.dp.toPx()
            var x = -size.height
            while (x < size.width) {
                drawLine(Color.White.copy(alpha = 0.16f), Offset(x, 0f), Offset(x + size.height, size.height), 3f)
                drawLine(Color.White.copy(alpha = 0.16f), Offset(x + size.height, 0f), Offset(x, size.height), 3f)
                x += step
            }
        }
        Icon(Icons.Filled.Star, null, tint = C.Yellow, modifier = Modifier.fillMaxWidth(0.5f).aspectRatio(1f))
    }
}

/** Carta cantada: gira en 3D (con un pequeño salto) cada vez que cambia. */
@Composable
fun FlipCard(cardId: Int, modifier: Modifier = Modifier) {
    val rot = remember { Animatable(180f) }
    val lift = remember { Animatable(0f) }
    LaunchedEffect(cardId) {
        if (cardId == 0) return@LaunchedEffect
        rot.snapTo(180f)
        lift.snapTo(1f)
        coroutineScope {
            launch { rot.animateTo(0f, tween(850, easing = FastOutSlowInEasing)) }
            launch { lift.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
        }
    }
    val r = rot.value
    Box(
        modifier.graphicsLayer {
            rotationY = r
            cameraDistance = 14f * density
            val s = 1f + 0.12f * lift.value
            scaleX = s
            scaleY = s
            translationY = -10f * lift.value * density
        },
    ) {
        if (cardId == 0 || r > 90f) {
            CardBack(Modifier.fillMaxSize().graphicsLayer { rotationY = if (cardId == 0) 0f else 180f })
        } else {
            CardImage(cardId, Modifier.fillMaxSize())
        }
    }
}

/** Utilidad: |sin| para animaciones de "salto" */
fun hop(p: Float): Float = abs(sin(p * PI.toFloat()))
