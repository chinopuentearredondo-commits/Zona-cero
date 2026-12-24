package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
    onOpenSettings: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // User's breathtaking Villa Seca landscape artwork as full-bleed background!
        Image(
            painter = painterResource(id = R.drawable.bg_villa_seca),
            contentDescription = "Escena horizontal post-apocalíptica",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Cinematic dark gradient scrim keeping art rich and text ultra-readable
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xD916130E), Color(0x8816130E), Color(0xB816130E))
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: Title & Action Buttons
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.widthIn(max = 360.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(HazardYellow.copy(alpha = 0.22f))
                        .border(1.dp, HazardYellow, RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text("VILLA SECA · 2D + 3D · MAX", style = MaterialTheme.typography.labelSmall, color = HazardYellow, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "ZONA CERO",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp),
                    color = GeigerGreen,
                )

                Text(
                    text = "Sobrevive en horizontal, saquea casas en 3D con linterna y no dejes solo a Max.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TacticalText,
                )

                Spacer(Modifier.height(6.dp))

                if (hasSavedGame) {
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(containerColor = GeigerGreen, contentColor = TacticalBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("continue_game_button"),
                    ) {
                        Text("CONTINUAR PARTIDA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onNewGame,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("new_game_button"),
                    ) {
                        Text("Nueva partida", style = MaterialTheme.typography.titleMedium, color = TacticalText)
                    }
                } else {
                    Button(
                        onClick = onNewGame,
                        colors = ButtonDefaults.buttonColors(containerColor = GeigerGreen, contentColor = TacticalBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_game_button"),
                    ) {
                        Text("JUGAR AHORA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }

                Text(
                    "⚪⚫🟢🔵🟣 Rarezas · 5 Zonas · Purificador Portátil",
                    style = MaterialTheme.typography.labelSmall,
                    color = GeigerAmber,
                )
            }

            // Right: Hero + Max portrait badge
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(TacticalSurface.copy(alpha = 0.72f))
                    .border(1.5.dp, TacticalBorder, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.art_hero_max),
                    contentDescription = "Sobreviviente y Max",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                )
            }
        }

        // Top-right discreet audio settings button on portada
        Surface(
            color = TacticalSurface.copy(alpha = 0.78f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(14.dp)
                .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp)),
        ) {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("title_settings_button"),
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = "Configuración de audio",
                    tint = GeigerGreen,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
