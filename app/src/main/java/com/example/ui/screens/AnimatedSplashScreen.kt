package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DustbinAuroraMint
import com.example.ui.theme.DustbinCoreIce
import com.example.ui.theme.DustbinCyanEdge
import com.example.ui.theme.DustbinDeepMidnight
import com.example.ui.theme.DustbinVioletGlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AnimatedSplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Coordinated collaborative stage animatables
    val logoScale = remember { Animatable(0.32f) }
    val logoAlpha = remember { Animatable(0f) }
    val word1Progress = remember { Animatable(0f) }
    val word2Progress = remember { Animatable(0f) }
    val word3Progress = remember { Animatable(0f) }
    val dividerProgress = remember { Animatable(0f) }
    val badgeAlpha = remember { Animatable(0f) }
    val progressAnim = remember { Animatable(0f) }
    val exitZoom = remember { Animatable(1f) }
    val exitPortalProgress = remember { Animatable(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "collaborative_dustbin_splash")

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val outerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1750, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_orbit"
    )
    val innerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_orbit"
    )
    val particlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1550, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )
    val innerVortexPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dustbin_inner_vortex"
    )
    val shimmerSweep by infiniteTransition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dustbin_shimmer"
    )

    LaunchedEffect(Unit) {
        // Stage 1: Dustbin emblem collaborative spring entry
        launch {
            logoAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }

        // Stage 2: Staggered wordmark choreography ("One" -> "Find" -> "Clear")
        launch {
            delay(250L)
            word1Progress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            delay(400L)
            word2Progress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            delay(550L)
            word3Progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }

        // Stage 3: Gradient accent divider, pill badge, and synchronized progress
        launch {
            delay(740L)
            dividerProgress.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        }
        launch {
            delay(860L)
            badgeAlpha.animateTo(1f, tween(440, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180L)
            progressAnim.animateTo(1f, tween(1880, easing = FastOutSlowInEasing))
        }

        delay(2080L)
        // Collaborative color-matched portal burst entering into the app
        launch {
            exitZoom.animateTo(1.09f, tween(320, easing = FastOutSlowInEasing))
        }
        exitPortalProgress.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
        onSplashFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DustbinDeepMidnight)
            .scale(exitZoom.value),
        contentAlignment = Alignment.Center
    ) {
        // Ambient textured depth blended gently into the dustbin's exact midnight hue
        Image(
            painter = painterResource(id = R.drawable.img_ultra_bg_1796391034547),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.32f)
        )

        // Color-matched radial aura in the dustbin's Electric Cyan + Neon Violet palette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            DustbinVioletGlow.copy(alpha = 0.22f),
                            DustbinCyanEdge.copy(alpha = 0.12f),
                            DustbinDeepMidnight.copy(alpha = 0.90f),
                            DustbinDeepMidnight
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Collaborative Multi-Ring Aura + Animated Unique Smart Dustbin Emblem
            Box(
                modifier = Modifier
                    .size(244.dp)
                    .alpha(logoAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxR = size.minDimension / 2f

                    // Pulsing luminous backdrop aura matched to Dustbin Cyan + Violet + Mint
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                DustbinCyanEdge.copy(alpha = 0.30f),
                                DustbinVioletGlow.copy(alpha = 0.22f),
                                DustbinAuroraMint.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = maxR * pulseScale
                        ),
                        radius = maxR * pulseScale,
                        center = center
                    )

                    // Orbiting glowing cleaner particles cycling across the dustbin palette
                    for (i in 0 until 8) {
                        val angleRad = (((i * 45f) + particlePhase * 360f) * PI / 180.0)
                        val orbitRadius = maxR * (0.81f + 0.06f * sin(particlePhase * PI * 2 + i).toFloat())
                        val px = center.x + (orbitRadius * cos(angleRad)).toFloat()
                        val py = center.y + (orbitRadius * sin(angleRad)).toFloat()
                        val particleColor = when (i % 3) {
                            0 -> DustbinCyanEdge
                            1 -> DustbinVioletGlow
                            else -> DustbinAuroraMint
                        }
                        drawCircle(
                            color = particleColor.copy(alpha = 0.35f),
                            radius = 6.dp.toPx(),
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = particleColor.copy(alpha = 0.92f),
                            radius = if (i % 2 == 0) 3.4.dp.toPx() else 2.5.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }

                    // Outer clockwise sweep arc (Cyan -> Ice White -> Violet)
                    rotate(degrees = outerOrbitAngle, pivot = center) {
                        val arcInset = maxR * 0.10f
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    DustbinCyanEdge,
                                    DustbinCoreIce.copy(alpha = 0.95f),
                                    DustbinVioletGlow,
                                    Color.Transparent
                                )
                            ),
                            startAngle = 0f,
                            sweepAngle = 215f,
                            useCenter = false,
                            topLeft = Offset(arcInset, arcInset),
                            size = Size(size.width - arcInset * 2f, size.height - arcInset * 2f),
                            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Inner counter-clockwise arc (Violet -> Aurora Mint -> Cyan)
                    rotate(degrees = innerOrbitAngle, pivot = center) {
                        val innerInset = maxR * 0.175f
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    DustbinVioletGlow,
                                    DustbinAuroraMint,
                                    DustbinCyanEdge.copy(alpha = 0.85f),
                                    Color.Transparent
                                )
                            ),
                            startAngle = 40f,
                            sweepAngle = 190f,
                            useCenter = false,
                            topLeft = Offset(innerInset, innerInset),
                            size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                // Dustbin Emblem Container with Live Animation INSIDE the Dustbin
                Surface(
                    modifier = Modifier
                        .size(154.dp)
                        .scale(logoScale.value),
                    shape = CircleShape,
                    color = DustbinDeepMidnight,
                    border = BorderStroke(
                        2.2.dp,
                        Brush.linearGradient(
                            listOf(DustbinCyanEdge, DustbinVioletGlow, DustbinAuroraMint)
                        )
                    ),
                    shadowElevation = 26.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_dustbin_unique_1796472746717),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Live Animation Inside & Across the Sculpted Dustbin
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            // 1) Breathing & swirling clean-energy core inside the open bin mouth
                            val mouthCenter = Offset(w * 0.50f, h * 0.365f)
                            val corePulse = 0.88f + 0.18f * sin(innerVortexPhase * PI * 2).toFloat()
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        DustbinCoreIce.copy(alpha = 0.55f),
                                        DustbinCyanEdge.copy(alpha = 0.42f),
                                        DustbinVioletGlow.copy(alpha = 0.25f),
                                        Color.Transparent
                                    ),
                                    center = mouthCenter,
                                    radius = w * 0.26f * corePulse
                                ),
                                topLeft = Offset(mouthCenter.x - w * 0.24f, mouthCenter.y - h * 0.08f),
                                size = Size(w * 0.48f, h * 0.16f),
                                blendMode = BlendMode.Plus
                            )

                            // Swirling inner rim energy arcs inside the dustbin opening
                            rotate(degrees = innerVortexPhase * 360f, pivot = mouthCenter) {
                                drawOval(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            DustbinCyanEdge.copy(alpha = 0.85f),
                                            DustbinCoreIce.copy(alpha = 0.9f),
                                            DustbinVioletGlow.copy(alpha = 0.75f),
                                            Color.Transparent
                                        ),
                                        center = mouthCenter
                                    ),
                                    topLeft = Offset(mouthCenter.x - w * 0.18f, mouthCenter.y - h * 0.055f),
                                    size = Size(w * 0.36f, h * 0.11f),
                                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
                                    blendMode = BlendMode.Plus
                                )
                            }

                            // 2) Animated clean-energy motes spiraling down into the open dustbin
                            for (p in 0 until 8) {
                                val t = (innerVortexPhase + p * 0.125f) % 1f
                                val angle = (p * 0.9f + t * 4.5f)
                                val spreadX = (1f - t) * w * 0.16f * cos(angle)
                                val startY = h * 0.23f
                                val endY = h * 0.38f
                                val py = startY + (endY - startY) * t
                                val px = mouthCenter.x + spreadX
                                val moteAlpha = sin(t * PI).toFloat().coerceIn(0f, 1f)
                                val moteColor = when (p % 3) {
                                    0 -> DustbinCyanEdge
                                    1 -> DustbinAuroraMint
                                    else -> DustbinVioletGlow
                                }
                                drawCircle(
                                    color = moteColor.copy(alpha = moteAlpha * 0.92f),
                                    radius = (2.6.dp.toPx() * (1f - 0.4f * t)),
                                    center = Offset(px, py),
                                    blendMode = BlendMode.Plus
                                )
                            }

                            // 3) Rhythmic sparkle pulse on the front recycle star emblem
                            val recycleCenter = Offset(w * 0.50f, h * 0.655f)
                            val starPulse = 0.7f + 0.55f * (0.5f + 0.5f * sin(innerVortexPhase * PI * 2).toFloat())
                            val starRadius = w * 0.065f * starPulse
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        DustbinAuroraMint.copy(alpha = 0.45f),
                                        DustbinVioletGlow.copy(alpha = 0.22f),
                                        Color.Transparent
                                    ),
                                    center = recycleCenter,
                                    radius = starRadius * 2.1f
                                ),
                                radius = starRadius * 2.1f,
                                center = recycleCenter,
                                blendMode = BlendMode.Plus
                            )
                            val sparklePath = Path().apply {
                                moveTo(recycleCenter.x, recycleCenter.y - starRadius)
                                lineTo(recycleCenter.x + starRadius * 0.28f, recycleCenter.y - starRadius * 0.28f)
                                lineTo(recycleCenter.x + starRadius, recycleCenter.y)
                                lineTo(recycleCenter.x + starRadius * 0.28f, recycleCenter.y + starRadius * 0.28f)
                                lineTo(recycleCenter.x, recycleCenter.y + starRadius)
                                lineTo(recycleCenter.x - starRadius * 0.28f, recycleCenter.y + starRadius * 0.28f)
                                lineTo(recycleCenter.x - starRadius, recycleCenter.y)
                                lineTo(recycleCenter.x - starRadius * 0.28f, recycleCenter.y - starRadius * 0.28f)
                                close()
                            }
                            drawPath(
                                path = sparklePath,
                                color = DustbinCoreIce.copy(alpha = 0.65f * starPulse),
                                blendMode = BlendMode.Plus
                            )

                            // 4) Diagonal glass light shimmer sweeping softly inside the dustbin silhouette
                            val sweepCenter = Offset(w * shimmerSweep, h * shimmerSweep)
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        DustbinCyanEdge.copy(alpha = 0.14f),
                                        DustbinCoreIce.copy(alpha = 0.20f),
                                        DustbinVioletGlow.copy(alpha = 0.12f),
                                        Color.Transparent
                                    ),
                                    start = sweepCenter - Offset(w * 0.35f, h * 0.35f),
                                    end = sweepCenter + Offset(w * 0.35f, h * 0.35f)
                                ),
                                blendMode = BlendMode.Plus
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Decorated Staggered Title: "One Find Clear" matched to Dustbin Palette
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedTitleWord(
                    word = "One",
                    progress = word1Progress.value,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        letterSpacing = 0.5.sp
                    ),
                    brush = Brush.linearGradient(listOf(Color.White, DustbinCoreIce))
                )
                Spacer(modifier = Modifier.width(8.dp))
                AnimatedTitleWord(
                    word = "Find",
                    progress = word2Progress.value,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        letterSpacing = 0.5.sp
                    ),
                    brush = Brush.linearGradient(listOf(DustbinCoreIce, DustbinCyanEdge))
                )
                Spacer(modifier = Modifier.width(8.dp))
                AnimatedTitleWord(
                    word = "Clear",
                    progress = word3Progress.value,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 32.sp,
                        letterSpacing = 0.5.sp
                    ),
                    brush = Brush.linearGradient(
                        listOf(DustbinCyanEdge, DustbinVioletGlow, DustbinAuroraMint)
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Ornamental expanding gradient accent bar
            Box(
                modifier = Modifier
                    .width((164f * dividerProgress.value).dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            listOf(DustbinCyanEdge, DustbinVioletGlow, DustbinAuroraMint)
                        )
                    )
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                modifier = Modifier.alpha(badgeAlpha.value),
                shape = RoundedCornerShape(50),
                color = DustbinVioletGlow.copy(alpha = 0.16f),
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(
                            DustbinCyanEdge.copy(alpha = 0.55f),
                            DustbinVioletGlow.copy(alpha = 0.55f)
                        )
                    )
                )
            ) {
                Text(
                    text = "SMART CLEANER • AUTO CACHE • BOOST",
                    style = MaterialTheme.typography.labelSmall,
                    color = DustbinCoreIce,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(30.dp))

            // Custom Color-Synchronized Gradient Progress Track
            Box(
                modifier = Modifier
                    .width(204.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressAnim.value.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(DustbinCyanEdge, DustbinVioletGlow, DustbinAuroraMint)
                            )
                        )
                )
            }
        }

        // Color-Matched Portal Entry Ring & Light Sweep when entering the app
        if (exitPortalProgress.value > 0f) {
            val portal = exitPortalProgress.value
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height * 0.44f)
                val maxRadius = size.maxDimension * 0.95f
                val ringRadius = (maxRadius * portal).coerceAtLeast(1f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            DustbinCyanEdge.copy(alpha = 0.28f * (1f - portal * 0.65f)),
                            DustbinVioletGlow.copy(alpha = 0.34f * (1f - portal * 0.5f)),
                            DustbinAuroraMint.copy(alpha = 0.16f * (1f - portal)),
                            Color.Transparent
                        ),
                        center = center,
                        radius = ringRadius
                    ),
                    radius = ringRadius,
                    center = center
                )

                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            DustbinCyanEdge.copy(alpha = (1f - portal) * 0.9f),
                            DustbinVioletGlow.copy(alpha = (1f - portal) * 0.9f),
                            DustbinAuroraMint.copy(alpha = (1f - portal) * 0.9f),
                            DustbinCyanEdge.copy(alpha = (1f - portal) * 0.9f)
                        ),
                        center = center
                    ),
                    radius = ringRadius * 0.72f,
                    center = center,
                    style = Stroke(width = (10.dp.toPx() * (1f - portal)).coerceAtLeast(1.dp.toPx()))
                )

                // Soft rounded glow flash bridging cleanly into the home dashboard
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            DustbinVioletGlow.copy(alpha = 0.22f * portal),
                            DustbinCyanEdge.copy(alpha = 0.16f * portal)
                        )
                    ),
                    cornerRadius = CornerRadius.Zero
                )
            }
        }
    }
}

@Composable
private fun AnimatedTitleWord(
    word: String,
    progress: Float,
    style: TextStyle,
    brush: Brush
) {
    val offsetY = ((1f - progress) * 26f).roundToInt()
    val wordScale = 0.82f + (0.18f * progress)
    Text(
        text = word,
        style = style.copy(brush = brush),
        modifier = Modifier
            .offset { IntOffset(0, offsetY) }
            .alpha(progress)
            .scale(wordScale)
    )
}
