package com.xx.wishyouwere.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardMode
import com.xx.wishyouwere.game.CustomPostcardItem
import com.xx.wishyouwere.game.DeepLinkRouter
import com.xx.wishyouwere.game.GeoMath
import com.xx.wishyouwere.game.LatLon
import com.xx.wishyouwere.game.PostcardShareRenderer
import com.xx.wishyouwere.game.Scoring
import com.xx.wishyouwere.ui.components.WorldMapCanvas
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.OnAccentLight
import com.xx.wishyouwere.ui.theme.StampTerracotta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun CustomPostcardCreatorScreen(
    savedPostcards: List<CustomPostcardItem>,
    onSave: (CustomPostcardItem) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var title by remember { mutableStateOf("") }
    var clue by remember { mutableStateOf("") }
    var selectedPin by remember { mutableStateOf<LatLon?>(null) }
    var selectedPhotoUri by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            selectedPhotoUri = uri.toString()
        }
    }

    LaunchedEffect(selectedPhotoUri) {
        val raw = selectedPhotoUri ?: run {
            previewBitmap = null
            return@LaunchedEffect
        }
        previewBitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(raw))?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.onBackground)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Create Custom Postcard",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Pick a photo, drop a pin & send a playable link",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Photo Picker Preview Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    }
                    .testTag("custom_postcard_pick_photo"),
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.2.dp, colors.outline),
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Selected postcard photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = "Pick photo",
                            tint = colors.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap to Pick a Photo",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Text(
                            text = "Uses Android Photo Picker (no storage permission needed)",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(50) },
                label = { Text("Destination Title (e.g. Lake Tahoe Sunset)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_postcard_title_input"),
            )

            OutlinedTextField(
                value = clue,
                onValueChange = { clue = it.take(140) },
                label = { Text("Mystery Clue for Your Friend (optional)") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_postcard_clue_input"),
            )

            // Map Pin Dropper
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Drop Secret Location Pin",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground,
                    )
                    Text(
                        text = selectedPin?.let { GeoMath.formatLatLon(it.lat, it.lon) } ?: "Tap map",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondary,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(GeoMath.MAP_ASPECT_RATIO),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, colors.outline),
                ) {
                    WorldMapCanvas(
                        interactive = true,
                        fitWorldInitially = true,
                        guessPin = selectedPin,
                        onDropPin = { selectedPin = it },
                    )
                }
            }

            val canSave = title.trim().isNotEmpty() && selectedPin != null
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val pin = selectedPin ?: return@OutlinedButton
                        val cleanTitle = title.trim()
                        val item = CustomPostcardItem(
                            id = "custom_${System.currentTimeMillis()}",
                            title = cleanTitle,
                            clue = clue.trim(),
                            lat = pin.lat,
                            lon = pin.lon,
                            photoUri = selectedPhotoUri,
                            createdDate = LocalDate.now().toString(),
                        )
                        onSave(item)
                        Toast.makeText(context, "Saved to your custom postcards!", Toast.LENGTH_SHORT).show()
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, colors.secondary),
                ) {
                    Icon(Icons.Filled.Place, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save", color = colors.secondary, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Button(
                    onClick = {
                        val pin = selectedPin ?: return@Button
                        val cleanTitle = title.trim()
                        val cleanClue = clue.trim()
                        val item = CustomPostcardItem(
                            id = "custom_${System.currentTimeMillis()}",
                            title = cleanTitle,
                            clue = cleanClue,
                            lat = pin.lat,
                            lon = pin.lon,
                            photoUri = selectedPhotoUri,
                            createdDate = LocalDate.now().toString(),
                        )
                        onSave(item)
                        val fakeEntry = PostcardEntry(
                            id = item.id,
                            city = cleanTitle,
                            country = "Custom Postcard",
                            iso2 = "YOU",
                            lat = pin.lat,
                            lon = pin.lon,
                            continent = "Custom",
                            hint = cleanClue,
                            fact = cleanClue.ifBlank { "Can you guess where I snapped this WishYouWere postcard?" },
                        )
                        val link = DeepLinkRouter.customPostcardUrl(cleanTitle, cleanClue, pin.lat, pin.lon)
                        val caption = buildString {
                            appendLine("💌 I made a WishYouWere postcard for you!")
                            if (cleanClue.isNotBlank()) appendLine("Clue: $cleanClue")
                            appendLine("Guess the exact pin: $link")
                            append("Get WishYouWere on Google Play: ${Scoring.PLAY_STORE_URL}")
                        }
                        scope.launch {
                            PostcardShareRenderer.shareRenderedPostcard(
                                context = context,
                                card = fakeEntry,
                                mode = PostcardMode.CARTOON,
                                score = null,
                                distanceKm = null,
                                useMiles = false,
                                customPhotoUri = selectedPhotoUri,
                                captionText = caption,
                                subject = "WishYouWere Custom Postcard: $cleanTitle",
                            )
                        }
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("custom_postcard_send_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StampTerracotta,
                        contentColor = OnAccentLight,
                    ),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Postcard", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (savedPostcards.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = colors.outline)
                Text(
                    text = "MY SENT POSTCARDS (${savedPostcards.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
                savedPostcards.forEach { item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${GeoMath.formatLatLon(item.lat, item.lon)} · ${item.createdDate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        val entry = PostcardEntry(
                                            id = item.id,
                                            city = item.title,
                                            country = "Custom Postcard",
                                            iso2 = "YOU",
                                            lat = item.lat,
                                            lon = item.lon,
                                            continent = "Custom",
                                            hint = item.clue,
                                            fact = item.clue.ifBlank { "Can you guess where I snapped this postcard?" },
                                        )
                                        val link = DeepLinkRouter.customPostcardUrl(item.title, item.clue, item.lat, item.lon)
                                        val caption = "💌 WishYouWere Custom Postcard!\nGuess the pin: $link\n${Scoring.PLAY_STORE_URL}"
                                        scope.launch {
                                            PostcardShareRenderer.shareRenderedPostcard(
                                                context = context,
                                                card = entry,
                                                mode = PostcardMode.CARTOON,
                                                score = null,
                                                distanceKm = null,
                                                useMiles = false,
                                                customPhotoUri = item.photoUri,
                                                captionText = caption,
                                                subject = "WishYouWere Custom Postcard: ${item.title}",
                                            )
                                        }
                                    },
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "Reshare", tint = ForestGreen, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDelete(item.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = colors.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
