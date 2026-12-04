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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldMint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AnimatedSplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Coordinated collaborative stage animatables
    val logoScale = remember { Animatable(0.35f) }
    val logoAlpha = remember { Animatable(0f) }
    val word1Progress = remember { Animatable(0f) }
    val word2Progress = remember { Animatable(0f) }
    val word3Progress = remember { Animatable(0f) }
    val dividerProgress = remember { Animatable(0f) }
    val badgeAlpha = remember { Animatable(0f) }
    val progressAnim = remember { Animatable(0f) }
    val exitZoom = remember { Animatable(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "collaborative_splash")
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
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_orbit"
    )
    val innerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_orbit"
    )
    val particlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )

    LaunchedEffect(Unit) {
        // Stage 1: Emblem collaborative spring entry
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
            delay(260L)
            word1Progress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            delay(410L)
            word2Progress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            delay(560L)
            word3Progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }

        // Stage 3: Ornamental gradient underline, pill badge, and progress bar sync
        launch {
            delay(760L)
            dividerProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
        launch {
            delay(880L)
            badgeAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        }
        launch {
            delay(200L)
            progressAnim.animateTo(1f, tween(1850, easing = FastOutSlowInEasing))
        }

        delay(2100L)
        exitZoom.animateTo(1.06f, tween(220, easing = FastOutSlowInEasing))
        onSplashFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF030D19))
            .scale(exitZoom.value),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_ultra_bg_1796391034547),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.55f)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            CyanElectric.copy(alpha = 0.16f),
                            Color(0xCC030D19),
                            Color(0xFF030D19)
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
            // Collaborative Multi-Ring Energy Aura + 3D Dustbin Brand Emblem
            Box(
                modifier = Modifier
                    .size(236.dp)
                    .alpha(logoAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxR = size.minDimension / 2f

                    // Pulsing luminous backdrop aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CyanElectric.copy(alpha = 0.30f),
                                EmeraldMint.copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = maxR * pulseScale
                        ),
                        radius = maxR * pulseScale,
                        center = center
                    )

                    // Orbiting glowing cleaner particles
                    for (i in 0 until 6) {
                        val angleRad = Math.toRadians(((i * 60f) + particlePhase * 360f).toDouble())
                        val orbitRadius = maxR * (0.82f + 0.06f * sin(particlePhase * Math.PI * 2 + i).toFloat())
                        val px = center.x + (orbitRadius * cos(angleRad)).toFloat()
                        val py = center.y + (orbitRadius * sin(angleRad)).toFloat()
                        drawCircle(
                            color = if (i % 2 == 0) CyanElectric.copy(alpha = 0.85f) else EmeraldMint.copy(alpha = 0.85f),
                            radius = if (i % 2 == 0) 3.5.dp.toPx() else 2.5.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }

                    // Outer clockwise cyan sweep arc
                    rotate(degrees = outerOrbitAngle, pivot = center) {
                        val arcInset = maxR * 0.10f
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    CyanElectric,
                                    Color.White.copy(alpha = 0.9f),
                                    Color.Transparent
                                )
                            ),
                            startAngle = 0f,
                            sweepAngle = 195f,
                            useCenter = false,
                            topLeft = Offset(arcInset, arcInset),
                            size = Size(size.width - arcInset * 2f, size.height - arcInset * 2f),
                            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Inner counter-clockwise emerald arc
                    rotate(degrees = innerOrbitAngle, pivot = center) {
                        val innerInset = maxR * 0.18f
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    EmeraldMint,
                                    CyanElectric.copy(alpha = 0.8f),
                                    Color.Transparent
                                )
                            ),
                            startAngle = 45f,
                            sweepAngle = 175f,
                            useCenter = false,
                            topLeft = Offset(innerInset, innerInset),
                            size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(146.dp)
                        .scale(logoScale.value),
                    shape = CircleShape,
                    color = Color(0xFF030D19),
                    border = BorderStroke(
                        2.dp,
                        Brush.linearGradient(listOf(CyanElectric, EmeraldMint))
                    ),
                    shadowElevation = 24.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_dustbin_logo_1796393802102),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Decorated Staggered Title: "One Find Clear"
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
                    brush = Brush.linearGradient(listOf(Color.White, Color(0xFFD6EEFF)))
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
                    brush = Brush.linearGradient(listOf(Color(0xFFD6EEFF), CyanElectric))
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
                    brush = Brush.linearGradient(listOf(CyanElectric, EmeraldMint))
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Ornamental expanding gradient accent bar
            Box(
                modifier = Modifier
                    .width((156f * dividerProgress.value).dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(CyanElectric, EmeraldMint)))
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                modifier = Modifier.alpha(badgeAlpha.value),
                shape = RoundedCornerShape(50),
                color = CyanElectric.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "SMART CLEANER • AUTO CACHE • BOOST",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanElectric,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(30.dp))

            LinearProgressIndicator(
                progress = { progressAnim.value },
                modifier = Modifier
                    .width(192.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = EmeraldMint,
                trackColor = Color.White.copy(alpha = 0.12f)
            )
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
