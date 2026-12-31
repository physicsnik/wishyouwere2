package com.xx.wishyouwere.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.data.ONLINE_ROOM_REACTIONS
import com.xx.wishyouwere.data.OnlineRoom
import com.xx.wishyouwere.data.PostcardMode
import com.xx.wishyouwere.game.Scoring
import com.xx.wishyouwere.ui.components.PostcardModeToggle
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.OnAccentLight
import com.xx.wishyouwere.ui.theme.StampTerracotta

@Composable
fun CreateRoomScreen(
    selectedMode: PostcardMode,
    defaultName: String,
    isBusy: Boolean = false,
    errorMsg: String? = null,
    onSelectMode: (PostcardMode) -> Unit,
    onCreateRoom: (String) -> Unit,
    onSwitchToJoin: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var hostName by remember(defaultName) { mutableStateOf(defaultName) }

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
            Text("Create Online Room", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
        }

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Wifi, contentDescription = null, tint = colors.secondary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Host Live Online Game", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Up to 8 friends can join with your 4-digit PIN and race on the exact same 5-postcard deck in real time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = hostName,
                    onValueChange = { hostName = it.take(32) },
                    label = { Text("Your Name") },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("host_name_input"),
                )

                Spacer(modifier = Modifier.height(20.dp))
                Text("Postcard Mode", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Spacer(modifier = Modifier.height(8.dp))
                PostcardModeToggle(selectedMode = selectedMode, onSelectMode = onSelectMode)

                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = { onCreateRoom(hostName.trim().ifBlank { "Host" }) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("create_room_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestGreen,
                        contentColor = OnAccentLight,
                    ),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = OnAccentLight, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Creating Room...", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(Icons.Filled.Wifi, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Live Room PIN", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    onClick = onSwitchToJoin,
                    enabled = !isBusy,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.Filled.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Have a friend's PIN? Join Room")
                }
            }
        }
    }
}

@Composable
fun JoinRoomScreen(
    defaultName: String,
    initialPin: String = "",
    isBusy: Boolean = false,
    errorMsg: String? = null,
    onJoinRoom: (String, String) -> Unit,
    onSwitchToCreate: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var playerName by remember(defaultName) { mutableStateOf(defaultName) }
    var roomPinInput by remember(initialPin) { mutableStateOf(initialPin.filter { it.isLetterOrDigit() }.take(8)) }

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
            Text("Join Online Room", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
        }

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Enter Room PIN", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Ask your friend for their 4-digit room code:", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)

                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = roomPinInput,
                    onValueChange = { roomPinInput = it.filter { ch -> ch.isLetterOrDigit() }.take(8) },
                    label = { Text("Room PIN (e.g. 4829)") },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_pin_input"),
                )

                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = playerName,
                    onValueChange = { playerName = it.take(32) },
                    label = { Text("Your Name") },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_player_name_input"),
                )

                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (roomPinInput.isNotBlank()) {
                            onJoinRoom(roomPinInput.trim(), playerName.trim().ifBlank { "Explorer" })
                        }
                    },
                    enabled = !isBusy && roomPinInput.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("join_room_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestGreen,
                        contentColor = OnAccentLight,
                    ),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = OnAccentLight, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Joining...", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Text("Join Live Room", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    onClick = onSwitchToCreate,
                    enabled = !isBusy,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("Want to host instead? Create Room")
                }
            }
        }
    }
}

@Composable
fun RoomLobbyScreen(
    room: OnlineRoom,
    myPlayerId: String,
    isBusy: Boolean = false,
    errorMsg: String? = null,
    onToggleReady: () -> Unit,
    onSendReaction: (String) -> Unit = {},
    onStartGame: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isHost = room.hostId == myPlayerId
    val me = room.players.firstOrNull { it.playerId == myPlayerId }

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
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.onBackground)
            }
            Text("Online Lobby", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
            Spacer(modifier = Modifier.width(48.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            border = BorderStroke(1.2.dp, colors.primary),
            shadowElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("LIVE ROOM PIN CODE", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                Text(
                    text = room.roomCode,
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val shareText = "Join my live WishYouWere game! Room PIN: ${room.roomCode} 🌍"
                        Scoring.shareToSocialApps(
                            context = context,
                            shareText = shareText,
                            title = "Share Room PIN via WhatsApp, WeChat, Messages...",
                        )
                    },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, colors.outline),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share PIN Code")
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Connected Players (${room.players.size}/8)", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            Text(if (room.modeKey == "cartoon") "Cartoons" else "Real Photos", style = MaterialTheme.typography.labelSmall, color = colors.secondary)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            room.players.forEach { p ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, if (p.playerId == myPlayerId) colors.secondary else colors.outline),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = if (p.hostRole) StampTerracotta else ForestGreen,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = p.playerName.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (p.playerId == myPlayerId) "${p.playerName} (You)" else p.playerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (p.reaction.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = p.reaction,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    }
                                }
                                if (p.hostRole) {
                                    Text("Host", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                                }
                            }
                        }

                        if (p.ready || p.hostRole) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ready", style = MaterialTheme.typography.labelSmall, color = colors.secondary)
                            }
                        } else {
                            Text("Waiting", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OnlineEmojiReactionBar(
            activeReaction = me?.reaction.orEmpty(),
            onSelectReaction = onSendReaction,
        )

        if (errorMsg != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(errorMsg, style = MaterialTheme.typography.bodySmall, color = colors.error)
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isHost) {
            Button(
                onClick = onStartGame,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("start_online_game_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestGreen,
                    contentColor = OnAccentLight,
                ),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Start Game for All Players", style = MaterialTheme.typography.labelLarge)
            }
        } else {
            OutlinedButton(
                onClick = onToggleReady,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("toggle_ready_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (me?.ready == true) colors.secondary else colors.primary),
            ) {
                Text(
                    text = if (me?.ready == true) "I'm Ready! (Waiting for Host)" else "Mark Myself as Ready",
                    color = if (me?.ready == true) colors.secondary else colors.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
fun OnlineRoomSummaryScreen(
    room: OnlineRoom,
    myPlayerId: String,
    useMiles: Boolean,
    onSendReaction: (String) -> Unit = {},
    onDone: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val me = room.players.firstOrNull { it.playerId == myPlayerId }
    val ranked = room.players.sortedWith(
        compareByDescending<com.xx.wishyouwere.data.PlayerRoomProgress> { it.totalScore }
            .thenBy { it.avgDistanceKm },
    )
    val winner = ranked.firstOrNull()
    val allFinished = room.players.isNotEmpty() && room.players.all { it.finished }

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
            IconButton(onClick = onDone) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Home", tint = colors.onBackground)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Online Scoreboard", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
                Text(
                    text = if (allFinished) "Room ${room.roomCode} · All Finished" else "Room ${room.roomCode} · Updating Live",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondary,
                )
            }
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
                    Text(
                        text = if (allFinished) "ONLINE ROOM WINNER" else "CURRENT LEADER",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold,
                    )
                    Text(winner.playerName, style = MaterialTheme.typography.headlineMedium, color = colors.onSurface)
                    Text("${winner.totalScore} pts", style = MaterialTheme.typography.titleLarge, color = colors.secondary)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ranked.forEachIndexed { idx, p ->
                val medal = when (idx) {
                    0 -> "🥇"
                    1 -> "🥈"
                    2 -> "🥉"
                    else -> "#${idx + 1}"
                }
                val statusTag = if (p.finished) "Finished" else "${p.cardsCompleted}/5 cards"
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, if (p.playerId == myPlayerId) colors.secondary else colors.outline),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text(medal, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(end = 12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (p.playerId == myPlayerId) "${p.playerName} (You)" else p.playerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (p.reaction.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = p.reaction,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    }
                                }
                                Text(
                                    text = "$statusTag · Avg error: ${Scoring.formatDistance(p.avgDistanceKm, useMiles)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text("${p.totalScore} pts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.secondary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OnlineEmojiReactionBar(
            activeReaction = me?.reaction.orEmpty(),
            onSelectReaction = onSendReaction,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ForestGreen,
                contentColor = OnAccentLight,
            ),
        ) {
            Text("Back to Home", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun OnlineEmojiReactionBar(
    activeReaction: String,
    onSelectReaction: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("online_emoji_reaction_bar"),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ONLINE_ROOM_REACTIONS.forEach { emoji ->
                val selected = activeReaction == emoji
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onSelectReaction(emoji) }
                        .testTag("room_reaction_$emoji"),
                    shape = CircleShape,
                    color = if (selected) AmberGold.copy(alpha = 0.25f) else Color.Transparent,
                    border = if (selected) BorderStroke(1.2.dp, AmberGold) else null,
                ) {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = emoji, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}
