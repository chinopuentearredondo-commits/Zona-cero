package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.GeigerAmber
import com.example.ui.theme.GeigerGreen
import com.example.ui.theme.HazardYellow
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalText
import com.example.ui.theme.TacticalTextMuted

@Composable
fun TitleScreen(
    hasSavedGame: Boolean,
    onNewGame: () -> Unit,
    onContinue: () -> Unit,
) {
    val inf = rememberInfiniteTransition(label = "title_dust")
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "drift")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF10171B), Color(0xFF1B2420), TacticalBg)
                )
            ),
    ) {
        // Subtle drifting radiation dust particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (i in 0 until 26) {
                val x = ((i * 83 + drift * size.width * 0.45f) % size.width)
                val y = ((i * 127 + drift * size.height * 0.6f) % size.height)
                drawCircle(GeigerGreen.copy(alpha = 0.2f), radius = (i % 3 + 2).toFloat(), center = Offset(x, y))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top tactical hazard strip
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(HazardYellow.copy(alpha = 0.16f))
                        .border(1.dp, HazardYellow, RoundedCornerShape(4.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text("SUPERVIVENCIA · RADIACIÓN · MAX", style = MaterialTheme.typography.labelSmall, color = HazardYellow, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "ZONA CERO",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp),
                    color = GeigerGreen,
                )
                Text(
                    text = "Explora en 2D, saquea en 3D y no dejes solo a Max.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TacticalTextMuted,
                    textAlign = TextAlign.Center,
                )
            }

            // Centerpiece: User's exact attached protagonist + Max pixel art!
            Box(
                modifier = Modifier
                    .size(265.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(TacticalSurface.copy(alpha = 0.55f))
                    .border(1.5.dp, TacticalBorder, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.art_hero_max),
                    contentDescription = "Sobreviviente y Max",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                )
            }

            // Action Buttons & Region legend
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
            ) {
                if (hasSavedGame) {
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(containerColor = GeigerGreen, contentColor = TacticalBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("continue_game_button"),
                    ) {
                        Text("CONTINUAR PARTIDA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onNewGame,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("new_game_button"),
                    ) {
                        Text("Nueva partida", style = MaterialTheme.typography.titleMedium, color = TacticalText)
                    }
                } else {
                    Button(
                        onClick = onNewGame,
                        colors = ButtonDefaults.buttonColors(containerColor = GeigerGreen, contentColor = TacticalBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("start_game_button"),
                    ) {
                        Text("JUGAR AHORA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("⚪⚫🟢🔵🟣 Rarezas", style = MaterialTheme.typography.labelSmall, color = TacticalTextMuted)
                    Text("·", color = TacticalTextMuted)
                    Text("5 Zonas", style = MaterialTheme.typography.labelSmall, color = GeigerAmber)
                }
            }
        }
    }
}
