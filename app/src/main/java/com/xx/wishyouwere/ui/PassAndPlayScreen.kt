package com.xx.wishyouwere.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.xx.wishyouwere.data.CardGuessResult
import com.xx.wishyouwere.game.Scoring
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.OnAccentLight
import com.xx.wishyouwere.ui.theme.StampTerracotta

data class PlayerScore(
    val playerName: String,
    val totalScore: Int,
    val results: List<CardGuessResult>,
)

@Composable
fun PassAndPlaySetupScreen(
    onStartGame: (List<String>) -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var playerCount by remember { mutableIntStateOf(2) }
    var name1 by remember { mutableStateOf("Player 1") }
    var name2 by remember { mutableStateOf("Player 2") }
    var name3 by remember { mutableStateOf("Player 3") }
    var name4 by remember { mutableStateOf("Player 4") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.onBackground)
            }
            Text("Pass & Play Setup", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Group, contentDescription = null, tint = colors.primary)
                    Text("Number of Players", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                }
                Spacer(modifier = Modifier.height(12.dp))
                androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val narrow = this.maxWidth < 310.dp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (count in 2..4) {
                            OutlinedButton(
                                onClick = { playerCount = count },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                                border = BorderStroke(1.dp, if (playerCount == count) colors.primary else colors.outline),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (playerCount == count) colors.primary.copy(alpha = 0.14f) else colors.surface,
                                ),
                            ) {
                                Text(
                                    text = if (narrow) "${count}P" else "$count Players",
                                    color = if (playerCount == count) colors.primary else colors.onSurface,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                Text("Player Names", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = name1,
                    onValueChange = { name1 = it },
                    label = { Text("Player 1") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = name2,
                    onValueChange = { name2 = it },
                    label = { Text("Player 2") },
                    modifier = Modifier.fillMaxWidth(),
                )

                if (playerCount >= 3) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = name3,
                        onValueChange = { name3 = it },
                        label = { Text("Player 3") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (playerCount >= 4) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = name4,
                        onValueChange = { name4 = it },
                        label = { Text("Player 4") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        val names = when (playerCount) {
                            2 -> listOf(name1.ifBlank { "Player 1" }, name2.ifBlank { "Player 2" })
                            3 -> listOf(name1.ifBlank { "Player 1" }, name2.ifBlank { "Player 2" }, name3.ifBlank { "Player 3" })
                            else -> listOf(name1.ifBlank { "Player 1" }, name2.ifBlank { "Player 2" }, name3.ifBlank { "Player 3" }, name4.ifBlank { "Player 4" })
                        }
                        onStartGame(names)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestGreen,
                        contentColor = OnAccentLight,
                    ),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start Party Game", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun PassAndPlayHandoffScreen(
    playerName: String,
    playerIndex: Int,
    totalPlayers: Int,
    onReady: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = StampTerracotta,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Group, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text("Pass the Phone to", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        Text(playerName, style = MaterialTheme.typography.displaySmall, color = colors.onBackground, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text("Player ${playerIndex + 1} of $totalPlayers", style = MaterialTheme.typography.bodyMedium, color = colors.secondary)

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onReady,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ForestGreen,
                contentColor = OnAccentLight,
            ),
        ) {
            Text("I'm Ready!", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun PassAndPlaySummaryScreen(
    scores: List<PlayerScore>,
    useMiles: Boolean,
    onPlayAgain: () -> Unit,
    onHome: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val ranked = scores.sortedByDescending { it.totalScore }
    val winner = ranked.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onHome) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Home", tint = colors.onBackground)
            }
            Text("Party Leaderboard", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
            Spacer(modifier = Modifier.width(48.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (winner != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.2.dp, AmberGold),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = AmberGold, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("PARTY WINNER", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                    Text(winner.playerName, style = MaterialTheme.typography.headlineMedium, color = colors.onSurface)
                    Text("${winner.totalScore} pts", style = MaterialTheme.typography.titleLarge, color = colors.secondary)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ranked.forEachIndexed { idx, ps ->
                val medal = when (idx) {
                    0 -> "🥇"
                    1 -> "🥈"
                    2 -> "🥉"
                    else -> "#${idx + 1}"
                }
                val avgDist = if (ps.results.isNotEmpty()) ps.results.map { it.distanceKm }.average() else 0.0
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(medal, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(end = 12.dp))
                            Column {
                                Text(ps.playerName, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                                Text("Avg error: ${Scoring.formatDistance(avgDist, useMiles)}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                        }
                        Text("${ps.totalScore} pts", style = MaterialTheme.typography.titleMedium, color = colors.secondary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onHome,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.outline),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
            ) {
                Text("Home", color = colors.onSurface)
            }
            Button(
                onClick = onPlayAgain,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestGreen,
                    contentColor = OnAccentLight,
                ),
            ) {
                Text("Play Again")
            }
        }
    }
}
