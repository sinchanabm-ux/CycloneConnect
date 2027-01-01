package com.example.cycloneconnect.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cycloneconnect.R
import com.example.cycloneconnect.ui.theme.LocalReduceAnimations
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import com.example.cycloneconnect.ui.theme.inkBlack
import com.example.cycloneconnect.ui.theme.pureWhite
import com.example.cycloneconnect.ui.theme.brightSkyBlue
import com.example.cycloneconnect.ui.theme.launch


@Composable
fun SplashScreen(
    onSplashFinished: (logoRotation: Float, logoScale: Float) -> Unit,
    logoModifier: Modifier = Modifier
) {
    val reduceAnimations = LocalReduceAnimations.current

    val appName = "CycloneConnect"

    var displayedCharacters by remember {
        mutableIntStateOf(
            if (reduceAnimations) appName.length else 0
        )
    }

    var showTagline by remember {
        mutableStateOf(reduceAnimations)
    }

    // Name and tagline fade out as the logo takes off.
    val textAlpha = remember { Animatable(1f) }

    // The logo's current pose, handed to Home so the flight starts from it.
    var logoRotation by remember { mutableFloatStateOf(0f) }
    var logoScale by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(reduceAnimations) {
        if (reduceAnimations) {
            displayedCharacters = appName.length
            showTagline = true

            delay(1500.milliseconds)
            onSplashFinished(0f, 1f)
        } else {
            delay(500.milliseconds)

            while (displayedCharacters < appName.length) {
                displayedCharacters++
                delay(100.milliseconds)
            }

            delay(300.milliseconds)
            showTagline = true

            delay(1500.milliseconds)
            // Not awaited: the text fades while the navy clears and the logo
            // takes off, so there is never an empty navy screen in between.
            launch { textAlpha.animateTo(0f, tween(250)) }
            onSplashFinished(logoRotation, logoScale)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(launch),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            if (reduceAnimations) {
                // Static logo when reduced animations are enabled.
                Image(
                    painter = painterResource(
                        id = R.drawable.cyclone_connect_logo
                    ),
                    contentDescription = "CycloneConnect Logo",
                    modifier = logoModifier.size(190.dp)
                )
            } else {
                // Existing logo rotation and pulse animations.
                val infiniteTransition = rememberInfiniteTransition(
                    label = "logo_animation"
                )

                val rotation by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = 12000,
                            easing = FastOutSlowInEasing
                        ),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "logo_rotation"
                )

                val pulse by infiniteTransition.animateFloat(
                    initialValue = 0.96f,
                    targetValue = 1.04f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = 1800,
                            easing = FastOutSlowInEasing
                        ),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "logo_pulse"
                )

                Image(
                    painter = painterResource(
                        id = R.drawable.cyclone_connect_logo
                    ),
                    contentDescription = "CycloneConnect Logo",
                    // logoModifier must come before size.
                    modifier = logoModifier
                        .size(190.dp)
                        .graphicsLayer {
                            logoRotation = rotation
                            logoScale = pulse
                            rotationZ = rotation
                            scaleX = pulse
                            scaleY = pulse
                        }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Box(
                modifier = Modifier
                    .height(38.dp)
                    .graphicsLayer { alpha = textAlpha.value },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = appName.take(displayedCharacters),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = pureWhite
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .height(20.dp)
                    .graphicsLayer { alpha = textAlpha.value },
                contentAlignment = Alignment.Center
            ) {

                if (reduceAnimations) {
                    Text(
                        text = "STAY INFORMED. STAY SAFE.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp,
                        color = brightSkyBlue
                    )
                } else if (showTagline) {
                    Text(
                        text = "STAY INFORMED. STAY SAFE.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp,
                        color = brightSkyBlue
                    )
                }
            }
        }
    }
}