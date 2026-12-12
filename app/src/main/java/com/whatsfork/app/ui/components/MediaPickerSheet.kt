package com.whatsfork.app.ui.components

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.whatsfork.app.ui.theme.GoogleMessagesMotion
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeviceMediaItem(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val durationMs: Long,
    val dateAddedSec: Long,
    val monthLabel: String
)

data class SelectedMediaItem(
    val uri: Uri,
    val isVideo: Boolean
)

private object VideoThumbCache {
    private val cache = object : LruCache<Long, Bitmap>(64) {}
    fun get(id: Long): Bitmap? = cache.get(id)
    fun put(id: Long, bmp: Bitmap) {
        cache.put(id, bmp)
    }
}

/**
 * Full-screen edge-to-edge Google Messages Camera + Gallery Picker:
 * - True edge-to-edge full-screen Dialog (zero top gap, zero bottom black bar cutoff)
 * - Top edge-to-edge CameraX viewfinder with Close, Flash, 0.5/1.0/2.0 zoom, centered double-ring shutter, Flip & Photo/Video pill
 * - Swipe-up expandable bottom gallery sheet with tight 3-column grid, month headers, real decoded video thumbnails, and multi-select
 * - Transitions into the ambient-blurred Caption + HD Preview screen before sending
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppMediaPickerSheet(
    recipientName: String,
    onDismiss: () -> Unit,
    onSendMediaItems: (items: List<SelectedMediaItem>, caption: String, hd: Boolean) -> Unit
) {
    val context = LocalContext.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMediaPermission by remember {
        mutableStateOf(checkMediaReadPermission(context))
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    val mediaPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasMediaPermission = results.values.any { it } || checkMediaReadPermission(context)
    }

    val systemPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val mapped = uris.map { uri ->
                val mime = context.contentResolver.getType(uri).orEmpty()
                SelectedMediaItem(uri = uri, isVideo = mime.startsWith("video/"))
            }
            onSendMediaItems(mapped, "", false)
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasMediaPermission) {
            mediaPermLauncher.launch(requiredMediaPermissions())
        }
    }

    var filterTab by remember { mutableStateOf("All") } // "All" | "Photos" | "Videos"
    var isGalleryExpanded by remember { mutableStateOf(false) }
    var mediaItems by remember { mutableStateOf<List<DeviceMediaItem>>(emptyList()) }
    var isLoadingMedia by remember { mutableStateOf(true) }
    val selectedItems = remember { mutableStateListOf<SelectedMediaItem>() }
    var previewMode by remember { mutableStateOf(false) }

    LaunchedEffect(hasMediaPermission, filterTab) {
        if (!hasMediaPermission) {
            isLoadingMedia = false
            return@LaunchedEffect
        }
        isLoadingMedia = true
        mediaItems = withContext(Dispatchers.IO) {
            loadDeviceMedia(context, filterTab)
        }
        isLoadingMedia = false
    }

    if (previewMode && selectedItems.isNotEmpty()) {
        MediaCaptionPreviewDialog(
            recipientName = recipientName,
            items = selectedItems.toList(),
            onRemoveItem = { item ->
                selectedItems.remove(item)
                if (selectedItems.isEmpty()) previewMode = false
            },
            onBack = { previewMode = false },
            onSend = { caption, hd ->
                onSendMediaItems(selectedItems.toList(), caption, hd)
                onDismiss()
            }
        )
        return
    }

    val entranceOffset = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        entranceOffset.animateTo(0f, animationSpec = GoogleMessagesMotion.enterSpec(340))
    }

    val cameraFraction by animateFloatAsState(
        targetValue = if (isGalleryExpanded) 0f else 0.54f,
        animationSpec = GoogleMessagesMotion.spatialSpring(),
        label = "cameraSheetFraction"
    )
    val sheetCornerRadius by animateDpAsState(
        targetValue = if (isGalleryExpanded) 0.dp else 24.dp,
        animationSpec = GoogleMessagesMotion.spatialSpring(),
        label = "sheetCornerRadius"
    )

    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .graphicsLayer {
                    translationY = entranceOffset.value * size.height * 0.14f
                    alpha = 1f - (entranceOffset.value * 0.35f)
                }
        ) {
            val totalHeight = maxHeight
            val cameraHeight = totalHeight * cameraFraction

            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Edge-to-Edge Live Camera Viewfinder (collapses smoothly when gallery is swiped up)
                if (cameraFraction > 0.02f) {
                    LiveCameraPreviewCard(
                        hasPermission = hasCameraPermission,
                        onClose = onDismiss,
                        onRequestPermission = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                        onPhotoCaptured = { uri ->
                            selectedItems.clear()
                            selectedItems.add(SelectedMediaItem(uri, isVideo = false))
                            previewMode = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cameraHeight)
                    )
                }

                // 2. Bottom Expandable Gallery Sheet (swipes up smoothly into full-screen dark picker)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(topStart = sheetCornerRadius, topEnd = sheetCornerRadius),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = Color.White
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (isGalleryExpanded) Modifier.statusBarsPadding() else Modifier)
                        ) {
                            // Drag handle / expanded top header
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(isGalleryExpanded) {
                                        var cumulativeDrag = 0f
                                        detectVerticalDragGestures(
                                            onDragStart = { cumulativeDrag = 0f },
                                            onVerticalDrag = { _, dragAmount ->
                                                cumulativeDrag += dragAmount
                                            },
                                            onDragEnd = {
                                                if (!isGalleryExpanded && cumulativeDrag < -48f) {
                                                    isGalleryExpanded = true
                                                } else if (isGalleryExpanded && cumulativeDrag > 56f) {
                                                    isGalleryExpanded = false
                                                } else if (!isGalleryExpanded && cumulativeDrag > 120f) {
                                                    onDismiss()
                                                }
                                            }
                                        )
                                    }
                            ) {
                                if (!isGalleryExpanded) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { isGalleryExpanded = true }
                                            .padding(top = 10.dp, bottom = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(36.dp)
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.28f))
                                        )
                                    }
                                } else {
                                    // Expanded 1:1 Google Messages header: ← To <recipient>
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { isGalleryExpanded = false }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Collapse gallery",
                                                tint = Color.White
                                            )
                                        }
                                        Text(
                                            text = "To $recipientName",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    // 1:1 Google Messages 2-segment Photos | Collections pill bar
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 4.dp)
                                            .padding(bottom = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            modifier = Modifier.weight(1f).height(42.dp),
                                            shape = RoundedCornerShape(
                                                topStart = 22.dp, bottomStart = 22.dp,
                                                topEnd = 6.dp, bottomEnd = 6.dp
                                            ),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            onClick = { filterTab = "All" }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.PhotoLibrary,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "Photos",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier.weight(1f).height(42.dp),
                                            shape = RoundedCornerShape(
                                                topStart = 6.dp, bottomStart = 6.dp,
                                                topEnd = 22.dp, bottomEnd = 22.dp
                                            ),
                                            color = Color.White.copy(alpha = 0.10f),
                                            onClick = {
                                                systemPickerLauncher.launch(
                                                    PickVisualMediaRequest(
                                                        ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                                    )
                                                )
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Collections,
                                                    contentDescription = null,
                                                    tint = Color.White.copy(alpha = 0.9f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "Collections",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color.White.copy(alpha = 0.9f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3-Column Edge-to-Edge Media Grid (true edge-to-edge bottom!)
                            when {
                                !hasMediaPermission -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PhotoLibrary,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.72f),
                                                modifier = Modifier.size(38.dp)
                                            )
                                            Text(
                                                text = "Allow photo & video access for quick picker",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White.copy(alpha = 0.82f)
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                FilledTonalButton(
                                                    onClick = { mediaPermLauncher.launch(requiredMediaPermissions()) },
                                                    shape = CircleShape
                                                ) {
                                                    Text("Allow")
                                                }
                                                FilledTonalButton(
                                                    onClick = {
                                                        systemPickerLauncher.launch(
                                                            PickVisualMediaRequest(
                                                                ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                                            )
                                                        )
                                                    },
                                                    shape = CircleShape
                                                ) {
                                                    Text("Collections")
                                                }
                                            }
                                        }
                                    }
                                }
                                isLoadingMedia -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            strokeWidth = 2.5.dp
                                        )
                                    }
                                }
                                mediaItems.isEmpty() -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "No ${filterTab.lowercase(Locale.US)} found on device",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.65f)
                                        )
                                    }
                                }
                                else -> {
                                    val groupedByMonth = remember(mediaItems, isGalleryExpanded) {
                                        if (isGalleryExpanded) {
                                            mediaItems.groupBy { it.monthLabel }
                                        } else {
                                            mapOf("" to mediaItems)
                                        }
                                    }
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(3),
                                        contentPadding = PaddingValues(
                                            start = 2.dp,
                                            end = 2.dp,
                                            top = 2.dp,
                                            bottom = navBottomPadding + if (selectedItems.isNotEmpty()) 88.dp else 16.dp
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        groupedByMonth.forEach { (month, itemsInMonth) ->
                                            if (month.isNotBlank()) {
                                                item(
                                                    key = "hdr_$month",
                                                    span = { GridItemSpan(maxLineSpan) }
                                                ) {
                                                    Text(
                                                        text = month,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Medium,
                                                        color = Color.White.copy(alpha = 0.9f),
                                                        modifier = Modifier.padding(
                                                            start = 12.dp,
                                                            end = 12.dp,
                                                            top = 14.dp,
                                                            bottom = 8.dp
                                                        )
                                                    )
                                                }
                                            }
                                            items(itemsInMonth, key = { it.id }) { item ->
                                                val selIndex = selectedItems.indexOfFirst { it.uri == item.uri }
                                                GalleryTile(
                                                    item = item,
                                                    selectedIndex = if (selIndex >= 0) selIndex + 1 else null,
                                                    onClick = {
                                                        if (selIndex >= 0) {
                                                            selectedItems.removeAt(selIndex)
                                                        } else {
                                                            selectedItems.add(SelectedMediaItem(item.uri, item.isVideo))
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Floating "Next / Attach" Pill when 1+ media items are selected
                        androidx.compose.animation.AnimatedVisibility(
                            visible = selectedItems.isNotEmpty(),
                            enter = slideInVertically(GoogleMessagesMotion.enterSpec(260)) { it } +
                                fadeIn(GoogleMessagesMotion.fadeEnterSpec(180)),
                            exit = slideOutVertically(GoogleMessagesMotion.exitSpec(180)) { it } +
                                fadeOut(GoogleMessagesMotion.fadeExitSpec(120)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shadowElevation = 8.dp,
                                onClick = { previewMode = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (selectedItems.size == 1) "Add caption" else "Next (${selectedItems.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Preview",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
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

@Composable
private fun LiveCameraPreviewCard(
    hasPermission: Boolean,
    onClose: () -> Unit,
    onRequestPermission: () -> Unit,
    onPhotoCaptured: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var useFrontCamera by remember { mutableStateOf(false) }
    var selectedZoom by remember { mutableFloatStateOf(1f) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var isVideoMode by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .background(Color.Black)
    ) {
        if (!hasPermission) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .statusBarsPadding()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = "Live camera viewfinder",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
                FilledTonalButton(onClick = onRequestPermission, shape = CircleShape) {
                    Text("Enable camera")
                }
            }
            // Top-left close button even without camera permission
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(8.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
            return
        }

        val previewView = remember {
            PreviewView(context).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
        }

        DisposableEffect(lifecycleOwner, useFrontCamera) {
            val providerFuture = ProcessCameraProvider.getInstance(context)
            val mainExecutor = ContextCompat.getMainExecutor(context)
            var provider: ProcessCameraProvider? = null
            val listener = Runnable {
                runCatching {
                    val p = providerFuture.get()
                    provider = p
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(flashMode)
                        .build()
                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    p.unbindAll()
                    val cam = p.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                    boundCamera = cam
                    imageCapture = capture
                }
            }
            providerFuture.addListener(listener, mainExecutor)
            onDispose {
                runCatching { provider?.unbindAll() }
            }
        }

        LaunchedEffect(boundCamera, selectedZoom) {
            val cam = boundCamera ?: return@LaunchedEffect
            val zState = cam.cameraInfo.zoomState.value
            val minZ = zState?.minZoomRatio ?: 1f
            val maxZ = zState?.maxZoomRatio ?: 4f
            cam.cameraControl.setZoomRatio(selectedZoom.coerceIn(minZ, maxZ))
        }

        LaunchedEffect(imageCapture, flashMode) {
            imageCapture?.flashMode = flashMode
        }

        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle top & bottom gradient scrims for icon legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.48f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                    )
                )
        )

        // Top Bar: Close (left) + Flash toggle (right)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close camera",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            IconButton(
                onClick = {
                    flashMode = when (flashMode) {
                        ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                        ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                        else -> ImageCapture.FLASH_MODE_OFF
                    }
                }
            ) {
                Icon(
                    imageVector = when (flashMode) {
                        ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn
                        ImageCapture.FLASH_MODE_AUTO -> Icons.Rounded.FlashAuto
                        else -> Icons.Rounded.FlashOff
                    },
                    contentDescription = "Flash mode",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Bottom Google Messages Camera Controls: Zoom pill | Centered Shutter + Right Flip | Photo/Video pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Zoom Pill (0.5 | 1.0 | 2.0)
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(0.5f to "0.5", 1f to "1.0", 2f to "2.0").forEach { (zoomVal, label) ->
                        val active = selectedZoom == zoomVal
                        Surface(
                            shape = CircleShape,
                            color = if (active) Color.White else Color.Transparent,
                            onClick = { selectedZoom = zoomVal }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.Black else Color.White,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Centered Double-Ring Shutter + Flip Camera to its Right (1:1 Google Messages)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                // Centered double-ring shutter
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(72.dp)
                        .clip(CircleShape)
                        .border(3.dp, Color.White, CircleShape)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(
                            if (isVideoMode) Color(0xFFE53935)
                            else if (isCapturing) Color.White.copy(alpha = 0.6f)
                            else Color.White
                        )
                        .clickable(enabled = !isCapturing) {
                            val capture = imageCapture ?: return@clickable
                            isCapturing = true
                            val outFile = File(context.cacheDir, "wf_cam_${System.currentTimeMillis()}.jpg")
                            val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
                            capture.takePicture(
                                opts,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                        isCapturing = false
                                        onPhotoCaptured(Uri.fromFile(outFile))
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isCapturing = false
                                    }
                                }
                            )
                        }
                )

                // Flip camera button to the right of shutter
                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 28.dp)
                        .size(46.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    onClick = { useFrontCamera = !useFrontCamera }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = "Flip camera",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Photo / Video mode pill
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(false to "Photo", true to "Video").forEach { (videoTab, label) ->
                    val active = isVideoMode == videoTab
                    Surface(
                        shape = CircleShape,
                        color = if (active) Color.White.copy(alpha = 0.24f) else Color.Transparent,
                        onClick = { isVideoMode = videoTab }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) Color.White else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryTile(
    item: DeviceMediaItem,
    selectedIndex: Int?,
    onClick: () -> Unit
) {
    val isSelected = selectedIndex != null
    val context = LocalContext.current
    val insetPadding by animateDpAsState(
        targetValue = if (isSelected) 6.dp else 0.dp,
        animationSpec = GoogleMessagesMotion.snappySpring(),
        label = "tileInset"
    )
    val tileCorner by animateDpAsState(
        targetValue = if (isSelected) 12.dp else 2.dp,
        animationSpec = GoogleMessagesMotion.snappySpring(),
        label = "tileCorner"
    )

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
    ) {
        if (item.isVideo) {
            val videoThumb by produceState<Bitmap?>(
                initialValue = VideoThumbCache.get(item.id),
                key1 = item.id
            ) {
                if (value == null) {
                    val decoded = withContext(Dispatchers.IO) {
                        loadVideoThumbnailBitmap(context, item.id, item.uri)
                    }
                    if (decoded != null) {
                        VideoThumbCache.put(item.id, decoded)
                        value = decoded
                    }
                }
            }
            if (videoThumb != null) {
                Image(
                    bitmap = videoThumb!!.asImageBitmap(),
                    contentDescription = "Video",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(insetPadding)
                        .clip(RoundedCornerShape(tileCorner))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.32f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        } else {
            AsyncImage(
                model = item.uri,
                contentDescription = "Photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(insetPadding)
                    .clip(RoundedCornerShape(tileCorner))
            )
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.20f))
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(24.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.5.dp, Color.White)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = selectedIndex.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        if (item.isVideo) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.64f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = formatVideoDuration(item.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White
                    )
                }
            }
        }
    }
}

private fun loadVideoThumbnailBitmap(context: Context, id: Long, uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val loaded = runCatching {
            context.contentResolver.loadThumbnail(uri, Size(360, 360), null)
        }.getOrNull()
        if (loaded != null) return loaded
    }
    return runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()
}

@Composable
private fun MediaCaptionPreviewDialog(
    recipientName: String,
    items: List<SelectedMediaItem>,
    onRemoveItem: (SelectedMediaItem) -> Unit,
    onBack: () -> Unit,
    onSend: (caption: String, hd: Boolean) -> Unit
) {
    var caption by remember { mutableStateOf("") }
    var isHd by remember { mutableStateOf(false) }
    var activeIndex by remember(items.size) { mutableStateOf(0.coerceAtMost((items.size - 1).coerceAtLeast(0))) }
    val activeItem = items.getOrNull(activeIndex) ?: return

    val hdBg by animateColorAsState(
        targetValue = if (isHd) MaterialTheme.colorScheme.primaryContainer else Color.White.copy(alpha = 0.14f),
        label = "hdBg"
    )
    val hdFg by animateColorAsState(
        targetValue = if (isHd) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
        label = "hdFg"
    )

    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .imePadding()
        ) {
            // Subtle ambient blurred background of the active photo
            AsyncImage(
                model = activeItem.uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(56.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f))
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar: Back | To <Recipient> | HD toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "To $recipientName",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = { isHd = !isHd },
                        shape = CircleShape,
                        color = hdBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hd,
                                contentDescription = "Toggle HD",
                                tint = hdFg,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isHd) "HD On" else "HD",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = hdFg
                            )
                        }
                    }
                }

                // Main Rounded Media Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        AsyncImage(
                            model = activeItem.uri,
                            contentDescription = "Selected media preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            onClick = { onRemoveItem(activeItem) },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.56f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove item",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Multi-selection thumbnail strip if >1 item
                if (items.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items) { item ->
                            val idx = items.indexOf(item)
                            val isCurrent = idx == activeIndex
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (isCurrent) 2.dp else 0.dp,
                                        color = if (isCurrent) Color.White else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { activeIndex = idx }
                            ) {
                                AsyncImage(
                                    model = item.uri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                // Bottom Floating Caption Pill + Send Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (caption.isEmpty()) {
                                Text(
                                    text = "Write a caption",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White.copy(alpha = 0.6f)
                                )
                            }
                            BasicTextField(
                                value = caption,
                                onValueChange = { caption = it },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Surface(
                        onClick = { onSend(caption.trim(), isHd) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send media",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun checkMediaReadPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED)
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }
}

private fun requiredMediaPermissions(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}

private fun formatVideoDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(Locale.US, mins, secs)
}

private fun loadDeviceMedia(context: Context, filterTab: String): List<DeviceMediaItem> {
    val result = mutableListOf<DeviceMediaItem>()
    val projection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.Files.FileColumns.DATE_ADDED,
        MediaStore.Video.Media.DURATION
    )
    val selection = when (filterTab) {
        "Photos" -> "${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        "Videos" -> "${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        else -> "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
    }
    val selectionArgs = when (filterTab) {
        "Photos" -> arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString())
        "Videos" -> arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString())
        else -> arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )
    }
    val collection = MediaStore.Files.getContentUri("external")
    val sortOrder = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
    val monthFmt = SimpleDateFormat("MMMM", Locale.getDefault())
    runCatching {
        context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val typeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val dateCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_ADDED)
            val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
            while (cursor.moveToNext() && result.size < 120) {
                val id = cursor.getLong(idCol)
                val mediaType = cursor.getInt(typeCol)
                val isVid = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val contentUri = ContentUris.withAppendedId(
                    if (isVid) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val dateSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                val duration = if (isVid && durCol >= 0) cursor.getLong(durCol) else 0L
                val month = if (dateSec > 0L) monthFmt.format(Date(dateSec * 1000L)) else "Recent"
                result.add(
                    DeviceMediaItem(
                        id = id,
                        uri = contentUri,
                        isVideo = isVid,
                        durationMs = duration,
                        dateAddedSec = dateSec,
                        monthLabel = month
                    )
                )
            }
        }
    }
    return result
}
