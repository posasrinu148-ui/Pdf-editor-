package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.RecentFile
import com.example.data.RecentFileRepository
import com.example.model.PdfTextBlock
import com.example.service.PdfAnalysisService
import com.example.service.PdfStorageService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface EditorUiState {
    object Idle : EditorUiState
    data class Analyzing(val progressPercent: Int, val status: String) : EditorUiState
    object Success : EditorUiState
    data class Error(val message: String) : EditorUiState
}

class PdfViewModel(private val repository: RecentFileRepository) : ViewModel() {

    private val pdfAnalysisService = PdfAnalysisService()
    private val pdfStorageService = PdfStorageService()

    // Recent files flow
    val recentFiles: StateFlow<List<RecentFile>> = repository.recentFiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // UI state
    private val _uiState = MutableStateFlow<EditorUiState>(EditorUiState.Idle)
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    // Loaded document properties
    private val _currentFileName = MutableStateFlow("")
    val currentFileName: StateFlow<String> = _currentFileName.asStateFlow()

    private val _currentFileUri = MutableStateFlow<String?>(null)
    val currentFileUri: StateFlow<String?> = _currentFileUri.asStateFlow()

    private val _pageCount = MutableStateFlow(0)
    val pageCount: StateFlow<Int> = _pageCount.asStateFlow()

    private val _currentPageIndex = MutableStateFlow(0)
    val currentPageIndex: StateFlow<Int> = _currentPageIndex.asStateFlow()

    // Rendered high quality page bitmaps
    private val _pageBitmaps = MutableStateFlow<List<Bitmap>>(emptyList())
    val pageBitmaps: StateFlow<List<Bitmap>> = _pageBitmaps.asStateFlow()

    // Page text layers: Key is Page Index
    private val _textLayers = MutableStateFlow<Map<Int, List<PdfTextBlock>>>(emptyMap())
    val textLayers: StateFlow<Map<Int, List<PdfTextBlock>>> = _textLayers.asStateFlow()

    // Editing states
    private val _selectedBlockId = MutableStateFlow<String?>(null)
    val selectedBlockId: StateFlow<String?> = _selectedBlockId.asStateFlow()

    private val _rotationDegrees = MutableStateFlow(0) // 0, 90, 180, 270
    val rotationDegrees: StateFlow<Int> = _rotationDegrees.asStateFlow()

    // Zoom and pan
    private val _zoomScale = MutableStateFlow(1.0f)
    val zoomScale: StateFlow<Float> = _zoomScale.asStateFlow()

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResultsCount = MutableStateFlow(0)
    val searchResultsCount: StateFlow<Int> = _searchResultsCount.asStateFlow()

    // Snack messages
    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    // Temp file representing the opened PDF (for saving/rendering)
    private var openedTempFile: File? = null

    fun loadPdf(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.value = EditorUiState.Analyzing(0, "Opening PDF file...")
            _selectedBlockId.value = null
            _rotationDegrees.value = 0
            _zoomScale.value = 1.0f
            _searchQuery.value = ""

            try {
                // Copy URI contents to a temp cache file
                val tempFile = pdfStorageService.copyUriToCache(context, uri)
                if (tempFile == null) {
                    _uiState.value = EditorUiState.Error("Could not copy file contents.")
                    return@launch
                }
                openedTempFile = tempFile

                val fileName = pdfStorageService.getFileNameFromUri(context, uri)
                val fileSize = pdfStorageService.getFileSizeFromUri(context, uri)
                _currentFileName.value = fileName
                _currentFileUri.value = uri.toString()

                // Render page bitmaps
                _uiState.value = EditorUiState.Analyzing(15, "Rendering PDF pages...")
                val bitmaps = renderPdfPages(context, tempFile)
                _pageBitmaps.value = bitmaps
                val totalPages = bitmaps.size
                _pageCount.value = totalPages
                _currentPageIndex.value = 0

                if (totalPages == 0) {
                    _uiState.value = EditorUiState.Error("The selected PDF file has no pages or is corrupted.")
                    return@launch
                }

                // Analyze all pages automatically (as requested)
                val detectedLayers = mutableMapOf<Int, List<PdfTextBlock>>()
                for (i in 0 until totalPages) {
                    val progress = 30 + ((i + 1) * 70 / totalPages)
                    _uiState.value = EditorUiState.Analyzing(
                        progress,
                        "Analyzing Page ${i + 1} of $totalPages using AI OCR..."
                    )

                    val blocks = pdfAnalysisService.analyzePage(bitmaps[i], i)
                    detectedLayers[i] = blocks
                }

                _textLayers.value = detectedLayers
                _uiState.value = EditorUiState.Success

                // Add to Room Recents
                repository.insert(
                    RecentFile(
                        uri = uri.toString(),
                        name = fileName,
                        fileSize = fileSize,
                        pageCount = totalPages
                    )
                )

                _toastMessage.emit("Successfully loaded and analyzed PDF!")

            } catch (e: Exception) {
                Log.e("PdfViewModel", "Error loading PDF: ${e.message}", e)
                _uiState.value = EditorUiState.Error(e.message ?: "Unknown error loading PDF.")
            }
        }
    }

    private suspend fun renderPdfPages(context: Context, file: File): List<Bitmap> = withContext(Dispatchers.IO) {
        val bitmaps = mutableListOf<Bitmap>()
        var parcelFd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            parcelFd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(parcelFd)
            val count = renderer.pageCount
            for (i in 0 until count) {
                val page = renderer.openPage(i)
                val w = page.width
                val h = page.height

                // Cap resolution at 1200px max dimension for memory-safe high performance
                val maxDim = 1200f
                val scale = if (w > maxDim || h > maxDim) {
                    maxDim / maxOf(w, h).toFloat()
                } else {
                    1.5f // scale up standard pdf points slightly
                }
                val renderW = (w * scale).toInt()
                val renderH = (h * scale).toInt()

                val bitmap = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmaps.add(bitmap)
                page.close()
            }
        } catch (e: Exception) {
            Log.e("PdfViewModel", "Failed to render pages: ${e.message}")
        } finally {
            renderer?.close()
            parcelFd?.close()
        }
        bitmaps
    }

    fun selectPage(index: Int) {
        if (index in 0 until _pageCount.value) {
            _currentPageIndex.value = index
            _selectedBlockId.value = null // clear block selection on page swipe
        }
    }

    fun selectTextBlock(id: String?) {
        _selectedBlockId.value = id
    }

    fun updateSelectedBlock(
        text: String,
        fontSize: Float,
        fontFamily: String,
        colorHex: String,
        isBold: Boolean,
        isItalic: Boolean,
        isUnderline: Boolean,
        alignment: String,
        letterSpacing: Float,
        lineHeight: Float
    ) {
        val currentSelectedId = _selectedBlockId.value ?: return
        val currentPg = _currentPageIndex.value
        val layers = _textLayers.value.toMutableMap()
        val blocks = layers[currentPg]?.toMutableList() ?: return

        val index = blocks.indexOfFirst { it.id == currentSelectedId }
        if (index != -1) {
            val original = blocks[index]
            // Update block text or visual configuration
            blocks[index] = original.copy(
                text = text,
                fontSize = fontSize,
                fontFamily = fontFamily,
                colorHex = colorHex,
                isBold = isBold,
                isItalic = isItalic,
                isUnderline = isUnderline,
                alignment = alignment,
                letterSpacing = letterSpacing,
                lineHeight = lineHeight
            )
            layers[currentPg] = blocks
            _textLayers.value = layers
        }
    }

    fun deleteSelectedBlock() {
        val currentSelectedId = _selectedBlockId.value ?: return
        val currentPg = _currentPageIndex.value
        val layers = _textLayers.value.toMutableMap()
        val blocks = layers[currentPg]?.toMutableList() ?: return

        val index = blocks.indexOfFirst { it.id == currentSelectedId }
        if (index != -1) {
            blocks.removeAt(index)
            layers[currentPg] = blocks
            _textLayers.value = layers
            _selectedBlockId.value = null
            viewModelScope.launch {
                _toastMessage.emit("Deleted text block.")
            }
        }
    }

    fun addNewTextBlock() {
        val currentPg = _currentPageIndex.value
        val layers = _textLayers.value.toMutableMap()
        val blocks = layers[currentPg]?.toMutableList() ?: mutableListOf()

        val newBlock = PdfTextBlock(
            id = UUID.randomUUID().toString(),
            text = "Tap twice to write",
            xPercentage = 0.3f,
            yPercentage = 0.4f,
            widthPercentage = 0.4f,
            heightPercentage = 0.08f,
            fontSize = 16f,
            colorHex = "#2196F3",
            isBold = true,
            alignment = "Center"
        )

        blocks.add(newBlock)
        layers[currentPg] = blocks
        _textLayers.value = layers
        _selectedBlockId.value = newBlock.id

        viewModelScope.launch {
            _toastMessage.emit("Added new text layer! Drag/align or edit.")
        }
    }

    fun setPageRotation() {
        _rotationDegrees.value = (_rotationDegrees.value + 90) % 360
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        // Simple search highlighting
        if (query.isEmpty()) {
            _searchResultsCount.value = 0
            return
        }
        var count = 0
        _textLayers.value.values.forEach { blocks ->
            blocks.forEach { block ->
                if (block.text.contains(query, ignoreCase = true)) {
                    count++
                }
            }
        }
        _searchResultsCount.value = count
    }

    fun saveDocument(context: Context, saveAsNew: Boolean = true, customName: String? = null) {
        viewModelScope.launch {
            _uiState.value = EditorUiState.Analyzing(20, "Compiling edits...")
            try {
                val originalUri = if (saveAsNew) null else _currentFileUri.value
                val editedFile = pdfStorageService.saveEditedPdf(
                    context = context,
                    originalUri = originalUri,
                    totalPages = _pageCount.value,
                    editedTextLayers = _textLayers.value,
                    fallbackBitmaps = _pageBitmaps.value
                )

                if (editedFile == null) {
                    _uiState.value = EditorUiState.Success
                    _toastMessage.emit("Failed to build PDF. Please check file access.")
                    return@launch
                }

                // Download to Public downloads directory
                val targetName = customName ?: _currentFileName.value.let {
                    if (it.endsWith(".pdf")) {
                        it.replace(".pdf", "_edited.pdf")
                    } else {
                        "${it}_edited.pdf"
                    }
                }

                _uiState.value = EditorUiState.Analyzing(70, "Exporting to Downloads folder...")
                val publicUri = pdfStorageService.downloadPdfToPublicFolder(context, editedFile, targetName)

                _uiState.value = EditorUiState.Success
                if (publicUri != null) {
                    _toastMessage.emit("Saved successfully: Downloads/PDFEditor/$targetName")
                } else {
                    _toastMessage.emit("Saved to internal cache: ${editedFile.name}")
                }
            } catch (e: Exception) {
                Log.e("PdfViewModel", "Failed to save: ${e.message}", e)
                _uiState.value = EditorUiState.Success
                _toastMessage.emit("Error saving PDF: ${e.message}")
            }
        }
    }

    fun shareDocument(context: Context) {
        viewModelScope.launch {
            _uiState.value = EditorUiState.Analyzing(30, "Compiling PDF for share...")
            try {
                val editedFile = pdfStorageService.saveEditedPdf(
                    context = context,
                    originalUri = null,
                    totalPages = _pageCount.value,
                    editedTextLayers = _textLayers.value,
                    fallbackBitmaps = _pageBitmaps.value
                )

                _uiState.value = EditorUiState.Success
                if (editedFile != null) {
                    pdfStorageService.sharePdf(context, editedFile, _currentFileName.value)
                } else {
                    _toastMessage.emit("Failed to create shareable file.")
                }
            } catch (e: Exception) {
                Log.e("PdfViewModel", "Failed to share: ${e.message}", e)
                _uiState.value = EditorUiState.Success
                _toastMessage.emit("Error sharing file: ${e.message}")
            }
        }
    }

    fun updateZoomScale(scale: Float) {
        _zoomScale.value = scale.coerceIn(0.5f, 5.0f)
    }

    fun deleteRecentFileByUri(uri: String) {
        viewModelScope.launch {
            repository.deleteByUri(uri)
            _toastMessage.emit("File removed from recents.")
        }
    }

    fun clearAllRecentFiles() {
        viewModelScope.launch {
            repository.clearAll()
            _toastMessage.emit("Cleared all recent files.")
        }
    }
}

class PdfViewModelFactory(private val repository: RecentFileRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PdfViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PdfViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
