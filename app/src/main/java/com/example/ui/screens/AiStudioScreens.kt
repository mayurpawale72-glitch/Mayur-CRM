package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiGeneration
import com.example.data.AppRoute
import com.example.data.Business
import com.example.ui.AiTaskState
import com.example.ui.UiState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.NoBusinessBanner
import com.example.ui.components.StatusBadge
import com.example.ui.components.parseColorSafe
import com.example.ui.theme.BrandBluePrimary
import com.example.ui.theme.BrandEmerald
import java.io.File

private fun saveBitmapToDeviceGallery(context: Context, bitmap: Bitmap, title: String): Boolean {
    return try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "${title}_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BizGrowAICRM")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        true
    } catch (_: Exception) {
        false
    }
}

@Composable
fun AiImageStudioScreen(
    activeBusiness: Business?,
    aiImageState: AiTaskState,
    savedGenerationsState: UiState<List<AiGeneration>>,
    onGeneratePoster: (Context, String, String, String, String, String) -> Unit,
    onNotify: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val context = LocalContext.current
    val templates = listOf(
        "Business Poster", "Festival Poster", "Product Advertisement",
        "Service Advertisement", "Promotional Offer", "Facebook Post",
        "Instagram Post", "WhatsApp Marketing"
    )
    val ratios = listOf("1:1", "4:5", "9:16", "16:9")
    val styles = listOf("Modern Minimal", "Luxury Dark", "Festive Vibrant", "Corporate Clean")
    val langs = listOf("English", "Marathi", "Hindi")

    var selectedTemplate by remember { mutableStateOf(templates.first()) }
    var selectedRatio by remember { mutableStateOf("1:1") }
    var selectedStyle by remember { mutableStateOf(styles.first()) }
    var selectedLang by remember { mutableStateOf("English") }
    var offerDetails by remember { mutableStateOf("") }
    var showBrandingFooter by remember { mutableStateOf(true) }

    val savedImages = (savedGenerationsState as? UiState.Success)?.data.orEmpty()
        .filter { it.type == "IMAGE" && !it.localImagePath.isNullOrBlank() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (activeBusiness == null) {
            item { NoBusinessBanner("Create a business to use AI Studio", "Create Business") { onNavigate(AppRoute.BUSINESSES) } }
        } else {
            item {
                Text("AI Image & Creative Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Powered by Gemini Image Generation (gemini-nano-banana-2.1) for ${activeBusiness.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Template", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            templates.forEach { t ->
                                FilterChip(selected = selectedTemplate == t, onClick = { selectedTemplate = t }, label = { Text(t) })
                            }
                        }

                        Text("Aspect Ratio & Language", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ratios.forEach { r ->
                                FilterChip(selected = selectedRatio == r, onClick = { selectedRatio = r }, label = { Text(r) })
                            }
                            langs.forEach { l ->
                                FilterChip(selected = selectedLang == l, onClick = { selectedLang = l }, label = { Text(l) })
                            }
                        }

                        Text("Design Style", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            styles.forEach { st ->
                                FilterChip(selected = selectedStyle == st, onClick = { selectedStyle = st }, label = { Text(st) })
                            }
                        }

                        OutlinedTextField(
                            value = offerDetails,
                            onValueChange = { offerDetails = it },
                            label = { Text("Offer / Product / Campaign Prompt *") },
                            placeholder = { Text("e.g., Diwali 25% OFF on Pune-Goa Luxury Tour Packages") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("ai_image_prompt_input")
                        )

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Include Business Contact Footer", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = showBrandingFooter, onCheckedChange = { showBrandingFooter = it })
                        }

                        Button(
                            onClick = {
                                onGeneratePoster(context, selectedTemplate, offerDetails, selectedStyle, selectedRatio, selectedLang)
                            },
                            enabled = offerDetails.isNotBlank() && aiImageState !is AiTaskState.Loading,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_ai_image_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (aiImageState is AiTaskState.ImageSuccess) "Regenerate Creative" else "Generate Creative")
                        }
                    }
                }
            }

            item {
                when (aiImageState) {
                    is AiTaskState.Loading -> {
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(12.dp))
                                Text("Synthesizing creative with Gemini (30-60s)...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    is AiTaskState.Error -> {
                        ErrorBanner(aiImageState.message)
                    }
                    is AiTaskState.ImageSuccess -> {
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Image(
                                    bitmap = aiImageState.bitmap.asImageBitmap(),
                                    contentDescription = "Generated Marketing Poster",
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Fit
                                )
                                if (showBrandingFooter) {
                                    Surface(
                                        color = parseColorSafe(activeBusiness.brandColorHex, BrandBluePrimary),
                                        shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(activeBusiness.name, color = Color.White, fontWeight = FontWeight.Bold)
                                            Text(activeBusiness.phone ?: activeBusiness.email.orEmpty(), color = Color.White, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            val ok = saveBitmapToDeviceGallery(context, aiImageState.bitmap, activeBusiness.name.replace(" ", "_"))
                                            onNotify(if (ok) "Saved to Pictures/BizGrowAICRM" else "Failed to export image")
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Download to Gallery")
                                    }
                                }
                            }
                        }
                    }
                    else -> {}
                }
            }

            if (savedImages.isNotEmpty()) {
                item {
                    Text("Business Creative Gallery (${savedImages.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                items(savedImages, key = { it.id }) { item ->
                    val bmp = remember(item.localImagePath) {
                        val file = File(item.localImagePath.orEmpty())
                        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                    }
                    if (bmp != null) {
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    StatusBadge(item.category, BrandBluePrimary)
                                    StatusBadge(item.aspectRatio ?: "1:1", BrandEmerald)
                                }
                                Spacer(Modifier.height(8.dp))
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = item.category,
                                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiContentWriterScreen(
    activeBusiness: Business?,
    aiContentState: AiTaskState,
    savedGenerationsState: UiState<List<AiGeneration>>,
    onGenerateContent: (String, String, String) -> Unit,
    onSaveContent: (String, String, String, String) -> Unit,
    onNotify: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val categories = listOf(
        "WhatsApp Promotional Message", "Instagram Caption", "Facebook Caption",
        "Facebook Ad Copy", "Google Ad Headlines", "Product Description",
        "Festival Greeting", "Business Introduction", "Marketing Offer", "Hashtags"
    )
    val languages = listOf("English", "Marathi", "Hindi")

    var selectedCat by remember { mutableStateOf(categories.first()) }
    var selectedLang by remember { mutableStateOf("Marathi") }
    var details by remember { mutableStateOf("") }
    var editableOutput by remember { mutableStateOf("") }

    LaunchedEffect(aiContentState) {
        when (aiContentState) {
            is AiTaskState.Streaming -> editableOutput = aiContentState.text
            is AiTaskState.TextSuccess -> editableOutput = aiContentState.text
            else -> {}
        }
    }

    val savedTexts = (savedGenerationsState as? UiState.Success)?.data.orEmpty().filter { it.type == "CONTENT" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (activeBusiness == null) {
            item { NoBusinessBanner("Create a business first", "Create Business") { onNavigate(AppRoute.BUSINESSES) } }
        } else {
            item {
                Text("AI Content Writer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Marathi • Hindi • English streaming marketing copy via Gemini", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Content Format", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            categories.forEach { cat ->
                                FilterChip(selected = selectedCat == cat, onClick = { selectedCat = cat }, label = { Text(cat) })
                            }
                        }

                        Text("Output Language", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            languages.forEach { l ->
                                FilterChip(selected = selectedLang == l, onClick = { selectedLang = l }, label = { Text(l) })
                            }
                        }

                        OutlinedTextField(
                            value = details,
                            onValueChange = { details = it },
                            label = { Text("Product / Offer / Topic Details *") },
                            placeholder = { Text("e.g., Monsoon Special Konkan Tour ₹6,999 with breakfast & stay") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("ai_writer_prompt_input")
                        )

                        Button(
                            onClick = { onGenerateContent(selectedCat, selectedLang, details) },
                            enabled = details.isNotBlank() && aiContentState !is AiTaskState.Loading,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_ai_content_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Generate / Regenerate Copy")
                        }
                    }
                }
            }

            if (aiContentState is AiTaskState.Loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        Text("Writing $selectedLang copy with Gemini...")
                    }
                }
            } else if (aiContentState is AiTaskState.Error) {
                item { ErrorBanner(aiContentState.message) }
            }

            if (editableOutput.isNotBlank()) {
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editableOutput,
                                onValueChange = { editableOutput = it },
                                label = { Text("Generated Output (Editable)") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 5
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(editableOutput))
                                        onNotify("Copied to clipboard")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy")
                                }
                                Button(
                                    onClick = { onSaveContent(selectedCat, selectedLang, details, editableOutput) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save")
                                }
                            }
                        }
                    }
                }
            }

            if (savedTexts.isNotEmpty()) {
                item {
                    Text("Saved AI Library (${savedTexts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                items(savedTexts, key = { it.id }) { gen ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge(gen.category, BrandBluePrimary)
                                StatusBadge(gen.language ?: "English", BrandEmerald)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(gen.outputText.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
