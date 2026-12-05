package com.example.livingroomarena

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.livingroomarena.ui.theme.LivingRoomArenaTheme

private val ArenaBgDark = Color(0xFF0B0E1A)
private val ArenaSurface = Color(0xFF161B30)
private val NeonCyan = Color(0xFF00F5D4)
private val NeonMagenta = Color(0xFFFF2A85)
private val NeonGold = Color(0xFFFFBE0B)
private val NeonPurple = Color(0xFF8338EC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LivingRoomArenaTheme {
                var loggedInUser by remember { mutableStateOf<String?>(null) }
                var playerName by remember { mutableStateOf("") }
                var players by remember { mutableStateOf(listOf("Player 1")) }
                var inArena by remember { mutableStateOf(false) }

                val presetDurations = listOf(
                    "30s" to 30,
                    "1m" to 60,
                    "2m" to 120,
                    "5m" to 300,
                    "10m" to 600
                )
                var selectedDurationSeconds by remember { mutableIntStateOf(30) }
                var customMinutes by remember { mutableStateOf("") }
                var customSeconds by remember { mutableStateOf("") }

                when {
                    loggedInUser == null -> {
                        LoginScreen(
                            onLoginSuccess = { name ->
                                loggedInUser = name
                                players = listOf(name)
                            }
                        )
                    }
                    inArena -> {
                        ArenaScreen(
                            players = players,
                            durationSeconds = selectedDurationSeconds,
                            onEndMatch = { inArena = false }
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xFF1A103C), ArenaBgDark, Color(0xFF091426))
                                    )
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                                    .verticalScroll(rememberScrollState())
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Top User Bar with Logout Button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Hi, $loggedInUser",
                                        color = NeonCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Surface(
                                        color = NeonMagenta.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .border(1.dp, NeonMagenta.copy(alpha = 0.5f), RoundedCornerShape(50))
                                            .clickable {
                                                loggedInUser = null
                                                inArena = false
                                            }
                                    ) {
                                        Text(
                                            text = "LOGOUT",
                                            color = NeonMagenta,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                // Glowing Arcade Header Banner
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Surface(
                                        color = NeonPurple.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(50))
                                    ) {
                                        Text(
                                            text = "⚡ MOTION FITNESS & PARTY ARENA",
                                            color = NeonCyan,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.2.sp,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "LIVING ROOM ARENA",
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        letterSpacing = 1.sp
                                    )
                                }

                                // Player Registration Card
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(ArenaSurface)
                                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "PLAYERS (${players.size})",
                                        color = NeonGold,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        letterSpacing = 1.sp
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = playerName,
                                            onValueChange = { playerName = it },
                                            placeholder = { Text("Enter challenger name...", color = Color.Gray) },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = NeonCyan,
                                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                                cursorColor = NeonCyan
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f)
                                        )

                                        Button(
                                            onClick = {
                                                if (playerName.isNotBlank()) {
                                                    players = players + playerName.trim()
                                                    playerName = ""
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
                                        ) {
                                            Text("+ ADD", color = ArenaBgDark, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }

                                    val avatarColors = listOf(NeonCyan, NeonMagenta, NeonGold, NeonPurple, Color(0xFF00E676))
                                    players.forEachIndexed { index, name ->
                                        val badgeColor = avatarColors[index % avatarColors.size]
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.White.copy(alpha = 0.05f))
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .background(badgeColor),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = name.take(1).uppercase(),
                                                        color = ArenaBgDark,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text(
                                                    text = name,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 16.sp
                                                )
                                            }
                                            if (players.size > 1) {
                                                Text(
                                                    text = "✕",
                                                    color = NeonMagenta,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clickable {
                                                            players = players.filterIndexed { i, _ -> i != index }
                                                        }
                                                        .padding(4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Match Timer Card
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(ArenaSurface)
                                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "MATCH TIMER",
                                            color = NeonCyan,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            letterSpacing = 1.sp
                                        )
                                        Text(
                                            text = formatTime(selectedDurationSeconds),
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 20.sp
                                        )
                                    }

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(presetDurations) { (label, seconds) ->
                                            val isSelected = selectedDurationSeconds == seconds &&
                                                    customMinutes.isEmpty() && customSeconds.isEmpty()
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isSelected) NeonMagenta else Color.White.copy(alpha = 0.08f),
                                                modifier = Modifier
                                                    .border(
                                                        1.dp,
                                                        if (isSelected) NeonMagenta else Color.White.copy(alpha = 0.15f),
                                                        RoundedCornerShape(12.dp)
                                                    )
                                                    .clickable {
                                                        selectedDurationSeconds = seconds
                                                        customMinutes = ""
                                                        customSeconds = ""
                                                    }
                                            ) {
                                                Text(
                                                    text = label,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = customMinutes,
                                            onValueChange = { input ->
                                                val clean = input.filter { it.isDigit() }.take(3)
                                                customMinutes = clean
                                                val total = (clean.toIntOrNull() ?: 0) * 60 +
                                                        (customSeconds.toIntOrNull() ?: 0)
                                                if (total > 0) selectedDurationSeconds = total
                                            },
                                            label = { Text("Min", color = Color.LightGray) },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = NeonMagenta,
                                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                                            ),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = customSeconds,
                                            onValueChange = { input ->
                                                val clean = input.filter { it.isDigit() }.take(2)
                                                customSeconds = clean
                                                val total = (customMinutes.toIntOrNull() ?: 0) * 60 +
                                                        (clean.toIntOrNull() ?: 0)
                                                if (total > 0) selectedDurationSeconds = total
                                            },
                                            label = { Text("Sec", color = Color.LightGray) },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = NeonMagenta,
                                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                                            ),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Gradient Launch Button
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(NeonMagenta, NeonPurple, NeonCyan)
                                            )
                                        )
                                        .clickable { inArena = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "🚀 START ARENA (${formatTime(selectedDurationSeconds)})",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 17.sp,
                                        letterSpacing = 1.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatTime(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "%02d:%02d".format(mins, secs)
}