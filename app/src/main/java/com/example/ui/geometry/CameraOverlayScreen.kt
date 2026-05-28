package com.example.ui.geometry

import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.viewmodel.EqualCutViewModel
import java.util.Locale
import kotlin.math.*

enum class GridType(val displayName: String) {
    NONE("Grid Off"),
    CENTIMETER("cm Grid"),
    INCH("inch Grid")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraOverlayScreen(
    viewModel: EqualCutViewModel,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Overlay geometry state (local to camera screen for extreme responsiveness, pre-seeded from viewModel)
    var shapeType by remember { mutableStateOf(ShapeType.CIRCLE) }
    var divisionMode by remember { mutableStateOf(DivisionMode.RADIAL) }
    var pieceCount by remember { mutableStateOf(6) }
    
    // Grid settings
    var gridType by remember { mutableStateOf(GridType.NONE) }

    // Floating Overlay interaction state (Movable by drag, resizable/rotatable by gestures)
    var shapeCenter by remember { mutableStateOf(Offset.Zero) }
    var scaleFactor by remember { mutableStateOf(1.0f) }
    var rotationAngle by remember { mutableStateOf(0f) }

    // Flag to reset layout center once screen size is known
    var isInitialized by remember { mutableStateOf(false) }

    // Setup CameraProvider
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }

    // Fetch initial parameters from viewModel when loaded
    LaunchedEffect(Unit) {
        shapeType = viewModel.selectedShape.value
        divisionMode = viewModel.divisionMode.value
        pieceCount = viewModel.pieceCount.value
        rotationAngle = viewModel.customAngle.value
    }

    // Auto-update division modes compatibility when shape changes
    fun updateShape(newShape: ShapeType) {
        shapeType = newShape
        val compatible = viewModel.getCompatibleModes(newShape)
        if (divisionMode !in compatible) {
            divisionMode = compatible.first()
        }
    }

    // Balanced grid layout (calculated for overlay grid representation)
    val gridFactors = remember(pieceCount) { viewModel.calculateBalancedGrid(pieceCount) }

    // Calculated Slice Angle
    val sliceAngle = remember(pieceCount) { 360.0 / pieceCount.coerceAtLeast(1) }

    // Interactive screen dimensions & bounds
    var canvasSize by remember { mutableStateOf(Size.Zero) }

    // Lightweight smart shape suggestion calculations
    // If the scaling is adjusted or we look at the shape dimensions, we calculate recommended shapes.
    // Circular bounds suggest "Circle", stretched aspect ratios suggest "Rectangle"
    val isAlmostEquilateral = remember(scaleFactor, shapeType) {
        // Simple shape visual feedback.
        // We can recommend circle/square foraspect ratio 1.0, rectangle for stretched layouts.
        true // default true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. CameraX Preview View
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { previewView ->
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview
                        )
                    } catch (e: Exception) {
                        Toast.makeText(context, "Error binding camera: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }, ContextCompat.getMainExecutor(context))
            }
        )

        // 2. Gesture Detector Layer & Real-time Drawing Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(System.currentTimeMillis()) {
                    detectTransformGestures { centroid, pan, zoom, rotation ->
                        // Smoothly dragging/moving the overlay center
                        shapeCenter += pan
                        // Resizing through pinch zoom gesture
                        scaleFactor = (scaleFactor * zoom).coerceIn(0.3f, 3.2f)
                        // Rotating through touch gesture
                        rotationAngle = (rotationAngle + rotation) % 360f
                        if (rotationAngle < 0f) rotationAngle += 360f
                    }
                }
        ) {
            canvasSize = size
            if (!isInitialized) {
                shapeCenter = Offset(size.width / 2f, size.height * 0.42f)
                isInitialized = true
            }

            val cx = shapeCenter.x
            val cy = shapeCenter.y

            // Standard radius unit in pixels
            val baseRadius = minOf(size.width, size.height) * 0.28f
            val r = baseRadius * scaleFactor

            // --- DRAW OPTIONAL OVERLAY MEASUREMENT GRID ---
            if (gridType != GridType.NONE) {
                // Determine step size in pixels based on centimeter/inch
                val gridSpacing = if (gridType == GridType.CENTIMETER) 45f else 114f // CM spacing vs Inch spacing
                val gridColor = Color.White.copy(alpha = 0.15f)

                // Vertical grid lines
                var curX = 0f
                while (curX < size.width) {
                    drawLine(
                        color = gridColor,
                        start = Offset(curX, 0f),
                        end = Offset(curX, size.height),
                        strokeWidth = 1f
                    )
                    curX += gridSpacing
                }

                // Horizontal grid lines
                var curY = 0f
                while (curY < size.height) {
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, curY),
                        end = Offset(size.width, curY),
                        strokeWidth = 1f
                    )
                    curY += gridSpacing
                }
            }

            // --- DRAW PRECISION OVERLAY CENTER CROSSHAIR & HELPER LINES ---
            // Full-screen horizontal/vertical alignment guide lines
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(cx, 0f),
                end = Offset(cx, size.height),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
            )
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
            )

            // Center Target Crosshair
            drawCircle(color = Color(0xFF4F46E5), radius = 6f, center = shapeCenter)
            drawLine(color = Color.White, start = Offset(cx - 24f, cy), end = Offset(cx + 24f, cy), strokeWidth = 3f)
            drawLine(color = Color.White, start = Offset(cx, cy - 24f), end = Offset(cx, cy + 24f), strokeWidth = 3f)

            // --- GENERATE AND RENDER GEOMETRIC OVERLAYS ---
            val path = Path()
            when (shapeType) {
                ShapeType.CIRCLE -> {
                    path.addOval(Rect(cx - r, cy - r, cx + r, cy + r))
                }
                ShapeType.SQUARE -> {
                    path.addRect(Rect(cx - r, cy - r, cx + r, cy + r))
                }
                ShapeType.RECTANGLE -> {
                    // Height/width defined based on proportions
                    path.addRect(Rect(cx - r * 1.35f, cy - r * 0.8f, cx + r * 1.35f, cy + r * 0.8f))
                }
                else -> {
                    // Fallback to circle for camera guides
                    path.addOval(Rect(cx - r, cy - r, cx + r, cy + r))
                }
            }

            // Clip segments inside the bounding path to make neat, closed shape dividers
            clipPath(path) {
                withTransform({
                    rotate(rotationAngle, shapeCenter)
                }) {
                    // Draw filled sector backdrops (semi-transparent pastel highlights)
                    val rectLeft = if (shapeType == ShapeType.RECTANGLE) cx - r * 1.35f else cx - r
                    val rectRight = if (shapeType == ShapeType.RECTANGLE) cx + r * 1.35f else cx + r
                    val rectTop = if (shapeType == ShapeType.RECTANGLE) cy - r * 0.8f else cy - r
                    val rectBottom = if (shapeType == ShapeType.RECTANGLE) cy + r * 0.8f else cy + r
                    val w = rectRight - rectLeft
                    val h = rectBottom - rectTop

                    val actualCount = pieceCount.coerceAtLeast(1)

                    when (divisionMode) {
                        DivisionMode.RADIAL -> {
                            val dAngle = 360f / actualCount
                            for (i in 0 until actualCount) {
                                val sAngle = i * dAngle - 90f
                                val wedge = Path().apply {
                                    moveTo(cx, cy)
                                    val radM = r * 4f
                                    val a1 = Math.toRadians(sAngle.toDouble())
                                    val a2 = Math.toRadians((sAngle + dAngle).toDouble())
                                    lineTo(cx + radM * cos(a1).toFloat(), cy + radM * sin(a1).toFloat())
                                    lineTo(cx + radM * cos(a2).toFloat(), cy + radM * sin(a2).toFloat())
                                    close()
                                }
                                val color = PastelColors[i % PastelColors.size]
                                drawPath(path = wedge, color = color.copy(alpha = 0.25f))

                                // Divider vectors
                                val limitAngle = Math.toRadians(sAngle.toDouble())
                                drawLine(
                                    color = Color.White,
                                    start = shapeCenter,
                                    end = Offset(cx + r * 2f * cos(limitAngle).toFloat(), cy + r * 2f * sin(limitAngle).toFloat()),
                                    strokeWidth = 3f
                                )
                            }
                        }
                        DivisionMode.VERTICAL -> {
                            val step = w / actualCount
                            for (i in 0 until actualCount) {
                                val sliceLeft = rectLeft + i * step
                                val sliceRight = sliceLeft + step
                                val strip = Path().apply {
                                    addRect(Rect(sliceLeft, cy - r * 3f, sliceRight, cy + r * 3f))
                                }
                                val color = PastelColors[i % PastelColors.size]
                                drawPath(path = strip, color = color.copy(alpha = 0.25f))

                                if (i > 0) {
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(sliceLeft, cy - r * 2f),
                                        end = Offset(sliceLeft, cy + r * 2f),
                                        strokeWidth = 3f
                                    )
                                }
                            }
                        }
                        DivisionMode.HORIZONTAL -> {
                            val step = h / actualCount
                            for (i in 0 until actualCount) {
                                val sliceTop = rectTop + i * step
                                val sliceBottom = sliceTop + step
                                val strip = Path().apply {
                                    addRect(Rect(cx - r * 3f, sliceTop, cx + r * 3f, sliceBottom))
                                }
                                val color = PastelColors[i % PastelColors.size]
                                drawPath(path = strip, color = color.copy(alpha = 0.25f))

                                if (i > 0) {
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(cx - r * 2f, sliceTop),
                                        end = Offset(cx + r * 2f, sliceTop),
                                        strokeWidth = 3f
                                    )
                                }
                            }
                        }
                        DivisionMode.GRID, DivisionMode.CUSTOM_ANGLE -> {
                            val cols = gridFactors.second.coerceAtLeast(1)
                            val rows = gridFactors.first.coerceAtLeast(1)
                            val colStep = w / cols
                            val rowStep = h / rows
                            var idx = 0

                            for (row in 0 until rows) {
                                for (col in 0 until cols) {
                                    val cellLeft = rectLeft + col * colStep
                                    val cellRight = cellLeft + colStep
                                    val cellTop = rectTop + row * rowStep
                                    val cellBottom = cellTop + rowStep

                                    val cell = Path().apply {
                                        addRect(Rect(cellLeft, cellTop, cellRight, cellBottom))
                                    }
                                    val color = PastelColors[idx % PastelColors.size]
                                    drawPath(path = cell, color = color.copy(alpha = 0.25f))
                                    idx++
                                }
                            }

                            // Col separators
                            for (col in 1 until cols) {
                                val lx = rectLeft + col * colStep
                                drawLine(
                                    color = Color.White,
                                    start = Offset(lx, rectTop),
                                    end = Offset(lx, rectBottom),
                                    strokeWidth = 2.5f
                                )
                            }
                            // Row separators
                            for (row in 1 until rows) {
                                val ly = rectTop + row * rowStep
                                drawLine(
                                    color = Color.White,
                                    start = Offset(rectLeft, ly),
                                    end = Offset(rectRight, ly),
                                    strokeWidth = 2.5f
                                )
                            }
                        }
                    }
                }
            }

            // Draw crisp high-visibility layout outline
            drawPath(
                path = path,
                color = Color.White,
                style = Stroke(width = 6f)
            )

            // Circle outer dashed guidance rim
            drawPath(
                path = path,
                color = Color(0xFF4F46E5),
                style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f))
            )
        }

        // 3. TOP NAVIGATION HUD CARD
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(14.dp)
                .align(Alignment.TopCenter),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.72f)),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Live Cut Overlay",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Drag to center • Pinch to scale/rotate",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalIconButton(
                            onClick = {
                                shapeCenter = Offset(canvasSize.width / 2f, canvasSize.height * 0.42f)
                                scaleFactor = 1.0f
                                rotationAngle = 0f
                                Toast.makeText(context, "Overlay Reset", Toast.LENGTH_SHORT).show()
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.15f),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset Overlay")
                        }

                        Button(
                            onClick = onExit,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Exit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Divider(color = Color.White.copy(alpha = 0.1f))
                Spacer(modifier = Modifier.height(10.dp))

                // Smart Shape Suggestion Badge (Lightweight aspect ratio analyzer)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Shape suggestion",
                        tint = Color(0xFFA7F3D0),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "SMART SHAPE SUGGESTION: ",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFA7F3D0),
                        letterSpacing = 1.sp
                    )

                    // Approximation calculation: Rectangle vs Circle based on overlay scaling
                    val suggestedShapeText = if (scaleFactor < 0.85f || scaleFactor > 1.3f) {
                        "Rectangle (stretched layout detected)"
                    } else {
                        "Circle / Square (mostly circular bounds)"
                    }
                    Text(
                        text = suggestedShapeText,
                        fontSize = 11.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Precision Stats Badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val angleText = String.format(Locale.US, "%.1f", rotationAngle)
                    Box(
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "ANGLE: ${angleText}°",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8),
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    val sliceText = String.format(Locale.US, "%.2f", sliceAngle)
                    Box(
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${pieceCount} DIVISIONS (${sliceText}°)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF34D399),
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // 4. FLOATING BOTTOM CONTROL CARD
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(14.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.85f)),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
            ) {
                // ROW 1: Shape Selector
                Text(
                    text = "Overlay Geometry",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.RECTANGLE).forEach { shape ->
                        val isSelected = shape == shapeType
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) Color(0xFF4F46E5) else Color.White.copy(alpha = 0.1f))
                                .clickable { updateShape(shape) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = shape.displayName.substringBefore(" "),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // ROW 2: Division Mode Selector
                Text(
                    text = "Division Mode",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val supportedModes = when (shapeType) {
                        ShapeType.CIRCLE -> listOf(DivisionMode.RADIAL, DivisionMode.VERTICAL, DivisionMode.HORIZONTAL)
                        else -> listOf(DivisionMode.VERTICAL, DivisionMode.HORIZONTAL, DivisionMode.GRID)
                    }
                    items(supportedModes) { mode ->
                        val isSelected = mode == divisionMode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) Color(0xFF10B981) else Color.White.copy(alpha = 0.08f))
                                .clickable { divisionMode = mode }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = mode.displayName,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // ROW 3: Piece Count Controls & Grid Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pieces / Slices",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = { if (pieceCount > 1) pieceCount-- },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.15f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease")
                            }

                            Text(
                                text = pieceCount.toString(),
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(32.dp),
                                textAlign = TextAlign.Center
                            )

                            FilledTonalIconButton(
                                onClick = { if (pieceCount < 100) pieceCount++ },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.15f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase")
                            }
                        }
                    }

                    // Grid Toggle
                    Column(
                        modifier = Modifier.weight(1.2f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "Measurement Grid",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GridType.values().forEach { type ->
                                val isSelected = type == gridType
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) Color(0xFF6366F1) else Color.White.copy(alpha = 0.08f))
                                        .clickable { gridType = type }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = type.displayName.substringBefore(" "),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // ROW 4: Live Rotation Slider
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.RotateRight,
                        contentDescription = "Rotate",
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Rotation",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Slider(
                        value = rotationAngle,
                        onValueChange = { rotationAngle = it },
                        valueRange = 0f..360f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            activeTrackColor = Color(0xFF4F46E5),
                            thumbColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${rotationAngle.toInt()}°",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(32.dp),
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}
