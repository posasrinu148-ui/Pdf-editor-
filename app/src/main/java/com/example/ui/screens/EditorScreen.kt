package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PdfTextBlock
import com.example.ui.EditorUiState
import com.example.ui.PdfViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: PdfViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Core States
    val uiState by viewModel.uiState.collectAsState()
    val fileName by viewModel.currentFileName.collectAsState()
    val pageCount by viewModel.pageCount.collectAsState()
    val currentPageIndex by viewModel.currentPageIndex.collectAsState()
    val pageBitmaps by viewModel.pageBitmaps.collectAsState()
    val textLayers by viewModel.textLayers.collectAsState()
    val selectedBlockId by viewModel.selectedBlockId.collectAsState()
    val rotationDegrees by viewModel.rotationDegrees.collectAsState()
    val zoomScale by viewModel.zoomScale.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResultsCount by viewModel.searchResultsCount.collectAsState()

    // Gestures zoom offset
    var scale by remember { mutableStateOf(1.0f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    // Sync state zoom
    LaunchedEffect(zoomScale) {
        scale = zoomScale
    }

    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        scale = (scale * zoomChange).coerceIn(0.5f, 5.0f)
        offset += offsetChange
        viewModel.updateZoomScale(scale)
    }

    val currentBlocks = textLayers[currentPageIndex] ?: emptyList()
    val selectedBlock = currentBlocks.find { it.id == selectedBlockId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = fileName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Page ${currentPageIndex + 1} of $pageCount",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.setPageRotation() }) {
                        Icon(
                            imageVector = Icons.Default.RotateRight,
                            contentDescription = "Rotate"
                        )
                    }
                    IconButton(onClick = { viewModel.addNewTextBlock() }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add text block"
                        )
                    }
                    IconButton(onClick = { viewModel.shareDocument(context) }) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share PDF"
                        )
                    }
                    IconButton(onClick = { viewModel.saveDocument(context) }) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Save PDF"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier.testTag("editor_screen")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Search Bar Layout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(
                            MaterialTheme.colorScheme.surface,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Icon",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f),
                        decorationBox = { innerTextField ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    "Search text within PDF...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                )
                            }
                            innerTextField()
                        }
                    )
                    if (searchQuery.isNotEmpty()) {
                        Text(
                            text = "$searchResultsCount matches",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 2. Interactive Zoomable PDF Page Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    // Clear current text block selection on empty canvas tap
                                    viewModel.selectTextBlock(null)
                                }
                            )
                        }
                        .transformable(state = transformState),
                    contentAlignment = Alignment.Center
                ) {
                    if (pageBitmaps.isNotEmpty() && currentPageIndex < pageBitmaps.size) {
                        val currentBitmap = pageBitmaps[currentPageIndex]

                        Box(
                            modifier = Modifier
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y,
                                    rotationZ = rotationDegrees.toFloat()
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    ),
                                    RoundedCornerShape(8.dp)
                                )
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                        ) {
                            BoxWithConstraints {
                                val canvasWidth = maxWidth
                                val canvasHeight = maxHeight
                                val parentConstraints = this.constraints

                                // Draw Background PDF Bitmap
                                Image(
                                    bitmap = currentBitmap.asImageBitmap(),
                                    contentDescription = "PDF Render Page",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                // Overlay interactive text blocks
                                currentBlocks.forEach { block ->
                                    val isSelected = block.id == selectedBlockId
                                    val containsSearch = searchQuery.isNotEmpty() &&
                                            block.text.contains(searchQuery, ignoreCase = true)

                                    Box(
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    (block.xPercentage * parentConstraints.maxWidth).toInt(),
                                                    (block.yPercentage * parentConstraints.maxHeight).toInt()
                                                )
                                            }
                                            .size(
                                                width = canvasWidth * block.widthPercentage,
                                                height = canvasHeight * block.heightPercentage
                                            )
                                            .background(
                                                if (containsSearch) Color.Yellow.copy(alpha = 0.45f)
                                                else if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(
                                                    alpha = 0.25f
                                                )
                                                else Color.Transparent
                                            )
                                            .border(
                                                width = if (isSelected) 1.5.dp else 0.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                            .clickable {
                                                viewModel.selectTextBlock(block.id)
                                            }
                                            .padding(4.dp)
                                    ) {
                                        // On-canvas interactive text field or text
                                        if (isSelected) {
                                            BasicTextField(
                                                value = block.text,
                                                onValueChange = { newText ->
                                                    viewModel.updateSelectedBlock(
                                                        text = newText,
                                                        fontSize = block.fontSize,
                                                        fontFamily = block.fontFamily,
                                                        colorHex = block.colorHex,
                                                        isBold = block.isBold,
                                                        isItalic = block.isItalic,
                                                        isUnderline = block.isUnderline,
                                                        alignment = block.alignment,
                                                        letterSpacing = block.letterSpacing,
                                                        lineHeight = block.lineHeight
                                                    )
                                                },
                                                textStyle = getBlockTextStyle(block).copy(
                                                    fontSize = (block.fontSize * (parentConstraints.maxWidth / 950f)).sp
                                                ),
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = block.text,
                                                style = getBlockTextStyle(block).copy(
                                                    fontSize = (block.fontSize * (parentConstraints.maxWidth / 950f)).sp
                                                ),
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        CircularProgressIndicator()
                    }
                }

                // 3. Bottom Zoom Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.updateZoomScale(scale - 0.2f) }) {
                        Icon(imageVector = Icons.Default.ZoomOut, contentDescription = "Zoom out")
                    }
                    Text(
                        text = "${(scale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    IconButton(onClick = { viewModel.updateZoomScale(scale + 0.2f) }) {
                        Icon(imageVector = Icons.Default.ZoomIn, contentDescription = "Zoom in")
                    }
                }

                // 4. Page thumbnail row (navigation drawer)
                if (pageBitmaps.isNotEmpty()) {
                    PageThumbnailRow(
                        pageBitmaps = pageBitmaps,
                        currentPageIndex = currentPageIndex,
                        onPageSelect = { viewModel.selectPage(it) }
                    )
                }

                // 5. Formatting Toolbar Panel
                AnimatedVisibility(
                    visible = selectedBlock != null,
                    enter = fadeIn(animationSpec = tween(150)),
                    exit = fadeOut(animationSpec = tween(150))
                ) {
                    if (selectedBlock != null) {
                        FormattingPanel(
                            block = selectedBlock,
                            onUpdate = { updatedText, fs, ff, col, b, it, u, align, lSpac, lHeight ->
                                viewModel.updateSelectedBlock(
                                    text = updatedText,
                                    fontSize = fs,
                                    fontFamily = ff,
                                    colorHex = col,
                                    isBold = b,
                                    isItalic = it,
                                    isUnderline = u,
                                    alignment = align,
                                    letterSpacing = lSpac,
                                    lineHeight = lHeight
                                )
                            },
                            onDelete = { viewModel.deleteSelectedBlock() }
                        )
                    }
                }
            }

            // 6. Analyzing Overlay Screen
            AnimatedVisibility(
                visible = uiState is EditorUiState.Analyzing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val state = uiState
                if (state is EditorUiState.Analyzing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.82f))
                            .clickable(enabled = false) {},
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 5.dp,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = "Analyzing PDF...",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = state.status,
                                style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.7f)),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            LinearProgressIndicator(
                                progress = { state.progressPercent / 100f },
                                modifier = Modifier
                                    .width(200.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.2f),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${state.progressPercent}%",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PageThumbnailRow(
    pageBitmaps: List<Bitmap>,
    currentPageIndex: Int,
    onPageSelect: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = "Page Thumbnails",
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(pageBitmaps) { index, bitmap ->
                val isSelected = index == currentPageIndex
                Card(
                    modifier = Modifier
                        .height(72.dp)
                        .width(54.dp)
                        .clickable { onPageSelect(index) },
                    border = BorderStroke(
                        width = if (isSelected) 2.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    shape = RoundedCornerShape(6.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Thumb ${index + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormattingPanel(
    block: PdfTextBlock,
    onUpdate: (String, Float, String, String, Boolean, Boolean, Boolean, String, Float, Float) -> Unit,
    onDelete: () -> Unit
) {
    val scrollState = rememberScrollState()

    val colorsList = listOf(
        "#000000" to "Black",
        "#1E88E5" to "Blue",
        "#E53935" to "Red",
        "#43A047" to "Green",
        "#FDD835" to "Yellow",
        "#FB8C00" to "Orange",
        "#8E24AA" to "Purple",
        "#757575" to "Gray"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Drag handle pill
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        CircleShape
                    )
                    .align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
            ) {
                // Input TextField
                OutlinedTextField(
                    value = block.text,
                    onValueChange = {
                        onUpdate(it, block.fontSize, block.fontFamily, block.colorHex, block.isBold, block.isItalic, block.isUnderline, block.alignment, block.letterSpacing, block.lineHeight)
                    },
                    label = { Text("Selected Text Value") },
                    textStyle = TextStyle(fontSize = 15.sp),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Typography Controls (Font Family Selector)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.TextFields, contentDescription = "Font icon")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Font Family",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val fonts = listOf("SansSerif", "Serif", "Monospace", "Cursive")
                var fontExpanded by remember { mutableStateOf(false) }

                ExposedDropdownMenuBox(
                    expanded = fontExpanded,
                    onExpandedChange = { fontExpanded = !fontExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = block.fontFamily,
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fontExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = fontExpanded,
                        onDismissRequest = { fontExpanded = false }
                    ) {
                        fonts.forEach { font ->
                            DropdownMenuItem(
                                text = { Text(font) },
                                onClick = {
                                    onUpdate(block.text, block.fontSize, font, block.colorHex, block.isBold, block.isItalic, block.isUnderline, block.alignment, block.letterSpacing, block.lineHeight)
                                    fontExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Font Size Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.FormatSize, contentDescription = "Size Icon")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Size: ${block.fontSize.toInt()}sp",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Slider(
                    value = block.fontSize,
                    onValueChange = {
                        onUpdate(block.text, it, block.fontFamily, block.colorHex, block.isBold, block.isItalic, block.isUnderline, block.alignment, block.letterSpacing, block.lineHeight)
                    },
                    valueRange = 10f..48f,
                    steps = 38
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Letter Spacing Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.FormatLineSpacing, contentDescription = "Spacing Icon")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Character Spacing: ${String.format("%.1f", block.letterSpacing)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Slider(
                    value = block.letterSpacing,
                    onValueChange = {
                        onUpdate(block.text, block.fontSize, block.fontFamily, block.colorHex, block.isBold, block.isItalic, block.isUnderline, block.alignment, it, block.lineHeight)
                    },
                    valueRange = -2f..10f
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Line Height Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.FormatLineSpacing, contentDescription = "Spacing Icon")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Line Height: ${String.format("%.1f", block.lineHeight)}x",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Slider(
                    value = block.lineHeight,
                    onValueChange = {
                        onUpdate(block.text, block.fontSize, block.fontFamily, block.colorHex, block.isBold, block.isItalic, block.isUnderline, block.alignment, block.letterSpacing, it)
                    },
                    valueRange = 1.0f..2.5f
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Text Alignment & Styles
                Text(
                    "Styles & Alignment",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Styles triggers
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                onUpdate(block.text, block.fontSize, block.fontFamily, block.colorHex, !block.isBold, block.isItalic, block.isUnderline, block.alignment, block.letterSpacing, block.lineHeight)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (block.isBold) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatBold,
                                contentDescription = "Bold",
                                tint = if (block.isBold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(
                            onClick = {
                                onUpdate(block.text, block.fontSize, block.fontFamily, block.colorHex, block.isBold, !block.isItalic, block.isUnderline, block.alignment, block.letterSpacing, block.lineHeight)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (block.isItalic) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatItalic,
                                contentDescription = "Italic",
                                tint = if (block.isItalic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(
                            onClick = {
                                onUpdate(block.text, block.fontSize, block.fontFamily, block.colorHex, block.isBold, block.isItalic, !block.isUnderline, block.alignment, block.letterSpacing, block.lineHeight)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (block.isUnderline) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatUnderlined,
                                contentDescription = "Underline",
                                tint = if (block.isUnderline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Alignments trigger
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                onUpdate(block.text, block.fontSize, block.fontFamily, block.colorHex, block.isBold, block.isItalic, block.isUnderline, "Left", block.letterSpacing, block.lineHeight)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (block.alignment == "Left") MaterialTheme.colorScheme.secondaryContainer
                                    else Color.Transparent
                                )
                        ) {
                            Icon(imageVector = Icons.Default.FormatAlignLeft, contentDescription = "Align Left")
                        }

                        IconButton(
                            onClick = {
                                onUpdate(block.text, block.fontSize, block.fontFamily, block.colorHex, block.isBold, block.isItalic, block.isUnderline, "Center", block.letterSpacing, block.lineHeight)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (block.alignment == "Center") MaterialTheme.colorScheme.secondaryContainer
                                    else Color.Transparent
                                )
                        ) {
                            Icon(imageVector = Icons.Default.FormatAlignCenter, contentDescription = "Align Center")
                        }

                        IconButton(
                            onClick = {
                                onUpdate(block.text, block.fontSize, block.fontFamily, block.colorHex, block.isBold, block.isItalic, block.isUnderline, "Right", block.letterSpacing, block.lineHeight)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (block.alignment == "Right") MaterialTheme.colorScheme.secondaryContainer
                                    else Color.Transparent
                                )
                        ) {
                            Icon(imageVector = Icons.Default.FormatAlignRight, contentDescription = "Align Right")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Scrollable Color pills
                Text(
                    "Text Color",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(colorsList.size) { index ->
                        val item = colorsList[index]
                        val hex = item.first
                        val isSelected = block.colorHex.lowercase(Locale.ROOT) == hex.lowercase(Locale.ROOT)

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray,
                                    shape = CircleShape
                                )
                                .clickable {
                                    onUpdate(block.text, block.fontSize, block.fontFamily, hex, block.isBold, block.isItalic, block.isUnderline, block.alignment, block.letterSpacing, block.lineHeight)
                                }
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected color",
                                    tint = if (hex == "#FDD835" || hex == "#ffffff") Color.Black else Color.White,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .align(Alignment.Center)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Delete Button
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDelete() },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Icon",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Delete Selected Text Block",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

fun getBlockTextStyle(block: PdfTextBlock): TextStyle {
    val family = when (block.fontFamily) {
        "Serif" -> FontFamily.Serif
        "Monospace" -> FontFamily.Monospace
        "Cursive" -> FontFamily.Cursive
        else -> FontFamily.SansSerif
    }

    val style = if (block.isItalic) FontStyle.Italic else FontStyle.Normal
    val weight = if (block.isBold) FontWeight.Bold else FontWeight.Normal
    val decoration = if (block.isUnderline) TextDecoration.Underline else TextDecoration.None

    val align = when (block.alignment) {
        "Center" -> TextAlign.Center
        "Right" -> TextAlign.Right
        else -> TextAlign.Left
    }

    return TextStyle(
        fontFamily = family,
        fontStyle = style,
        fontWeight = weight,
        textDecoration = decoration,
        color = Color(android.graphics.Color.parseColor(block.colorHex)),
        textAlign = align,
        lineHeight = (block.fontSize * block.lineHeight).sp
    )
}
