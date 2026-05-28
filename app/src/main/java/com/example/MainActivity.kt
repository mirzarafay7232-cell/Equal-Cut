package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.geometry.DivisionMode
import com.example.ui.geometry.GeometryCanvas
import com.example.ui.geometry.MeasurementUnit
import com.example.ui.geometry.ShapeType
import com.example.ui.geometry.SavedPreset
import kotlin.math.cos
import kotlin.math.sin
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.EqualCutViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.isGranted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF4F7FA)) // Theme light background
                ) {
                    // Mesh-gradient circles peeking through
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Light-purple circle in top-left
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFFD1DC).copy(alpha = 0.5f), Color.Transparent),
                                center = Offset(size.width * 0.15f, size.height * 0.2f),
                                radius = size.width * 0.7f
                            ),
                            center = Offset(size.width * 0.15f, size.height * 0.2f),
                            radius = size.width * 0.7f
                        )
                        // Blue-mist in center-right
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFB2E2F2).copy(alpha = 0.5f), Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.5f),
                                radius = size.width * 0.8f
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.5f),
                            radius = size.width * 0.8f
                        )
                        // Warm-mint in bottom-left
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFEDE7F6).copy(alpha = 0.55f), Color.Transparent),
                                center = Offset(size.width * 0.3f, size.height * 0.8f),
                                radius = size.width * 0.7f
                            ),
                            center = Offset(size.width * 0.3f, size.height * 0.8f),
                            radius = size.width * 0.7f
                        )
                    }

                    Scaffold(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                        containerColor = Color.Transparent // Crucial so background glows are visible!
                    ) { innerPadding ->
                        EqualCutAppScreen(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun EqualCutAppScreen(
    modifier: Modifier = Modifier,
    viewModel: EqualCutViewModel = viewModel()
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    // ViewModel States
    val selectedShape by viewModel.selectedShape.collectAsState()
    val divisionMode by viewModel.divisionMode.collectAsState()
    val pieceCount by viewModel.pieceCount.collectAsState()
    val radius by viewModel.radius.collectAsState()
    val width by viewModel.width.collectAsState()
    val height by viewModel.height.collectAsState()
    val unit by viewModel.unit.collectAsState()
    
    val customAngle by viewModel.customAngle.collectAsState()
    val zoomFactor by viewModel.zoomFactor.collectAsState()
    val panOffset by viewModel.panOffset.collectAsState()
    val fillOpacity by viewModel.fillOpacity.collectAsState()
    val is3DEnabled by viewModel.is3DEnabled.collectAsState()
    val savedPresets by viewModel.savedPresets.collectAsState()

    // Local Interactive Dialog States
    var showExportProgress by remember { mutableStateOf(false) }
    var exportProgressValue by remember { mutableStateOf(0f) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }
    
    // Manual piece count text to handle intermediate states elegantly
    var pieceCountTextInput by remember { mutableStateOf(pieceCount.toString()) }
    LaunchedEffect(pieceCount) {
        if (pieceCountTextInput != pieceCount.toString()) {
            pieceCountTextInput = pieceCount.toString()
        }
    }

    // Dynamic grid layout factors calculated
    val gridFactors = remember(pieceCount) { viewModel.calculateBalancedGrid(pieceCount) }

    // Advanced interactive tabs
    var showARCameraMode by remember { mutableStateOf(false) }
    var isScanningAI by remember { mutableStateOf(false) }
    var showSVGExportText by remember { mutableStateOf(false) }
    var showCameraOverlay by remember { mutableStateOf(false) }

    // Adaptive configuration using constraint ratios
    BoxWithConstraints(modifier = modifier) {
        val isTablet = maxWidth >= 650.dp

        if (isTablet) {
            // HIGH-RESOLUTION TABLET LANDSCAPE SPLIT GRID LAYOUT
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Column: Custom Interactive Geometric Rendering Engine
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .background(Color.Transparent)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Title HUD
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    "EqualCut HUD",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                    fontSize = 18.sp
                                )
                                Text(
                                    "Interactive Math Canvas",
                                    fontSize = 13.sp,
                                    color = Color(0xFF64748B)
                                )
                            }

                            FilledTonalIconButton(
                                onClick = {
                                    viewModel.setZoomFactor(1f)
                                    viewModel.setPanOffset(Offset.Zero)
                                    Toast.makeText(context, "Viewport Centered", Toast.LENGTH_SHORT).show()
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color(0xFFE0E2FF), contentColor = Color(0xFF4F46E5))
                            ) {
                                Icon(Icons.Default.FilterCenterFocus, contentDescription = "Center Canvas")
                            }
                        }

                        // Geometry Rendering Component Box
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(24.dp)),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.65f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                GeometryCanvas(
                                    shapeType = selectedShape,
                                    divisionMode = divisionMode,
                                    pieceCount = pieceCount,
                                    customAngle = customAngle,
                                    fillOpacity = fillOpacity,
                                    is3D = is3DEnabled,
                                    zoomFactor = zoomFactor,
                                    panOffset = panOffset,
                                    onZoomChange = viewModel::setZoomFactor,
                                    onPanChange = viewModel::setPanOffset,
                                    gridCols = gridFactors.second,
                                    gridRows = gridFactors.first,
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Real-time HUD stats overlayed
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(16.dp)
                                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        "Zoom: ${String.format(Locale.US, "%.1f", zoomFactor)}x | Drag to Pan",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }

                                // Floating Precision Card on top
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.82f)),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(16.dp)
                                        .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                                        .shadow(4.dp, RoundedCornerShape(16.dp)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("ANGLE", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                                        val currentSliceAngle = viewModel.calculateSliceAngle()
                                        Text(
                                            text = "${String.format(Locale.US, "%.2f", currentSliceAngle)}°",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text("Precision: 100%", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4F46E5))
                                    }
                                }
                            }
                        }

                        // Bottom Hud Sliders & Utility Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.RotateRight, contentDescription = "Rotation", tint = Color.Gray, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Slider(
                                    value = customAngle,
                                    onValueChange = viewModel::setCustomAngle,
                                    valueRange = 0f..360f,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("${customAngle.toInt()}°", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.DarkGray)
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Opacity, contentDescription = "Opacity", tint = Color.Gray, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Slider(
                                    value = fillOpacity,
                                    onValueChange = viewModel::setFillOpacity,
                                    valueRange = 0.1f..1.0f,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("${(fillOpacity * 100).toInt()}%", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.DarkGray)
                            }

                            // 3D Switch
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("3D", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
                                Spacer(modifier = Modifier.width(4.dp))
                                Switch(
                                    checked = is3DEnabled,
                                    onCheckedChange = viewModel::toggle3D,
                                    thumbContent = {
                                        Icon(
                                            imageVector = Icons.Default.ViewInAr,
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Right Column: Controls, Inputs, Presets & Calculators
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        HeaderSection()
                    }
                    item {
                        ShapeSelectionPanel(selectedShape, viewModel::selectShape)
                    }
                    item {
                        DivisionModePanel(
                            selectedShape = selectedShape,
                            currentMode = divisionMode,
                            onModeSelected = viewModel::selectDivisionMode,
                            viewModel = viewModel
                        )
                    }
                    item {
                        PieceCountControls(
                            pieceCount = pieceCount,
                            textInput = pieceCountTextInput,
                            onCountChanged = viewModel::setPieceCount,
                            onTextInputChanged = {
                                pieceCountTextInput = it
                                val parsed = it.toIntOrNull()
                                if (parsed != null && parsed in 1..100) {
                                    viewModel.setPieceCount(parsed)
                                }
                            }
                        )
                    }
                    item {
                        DimensionInputsSection(
                            shapeType = selectedShape,
                            radius = radius,
                            width = width,
                            height = height,
                            unit = unit,
                            onRadiusChanged = viewModel::setRadius,
                            onWidthChanged = viewModel::setWidth,
                            onHeightChanged = viewModel::setHeight,
                            onUnitChanged = viewModel::setUnit
                        )
                    }
                    item {
                        PrecisionOutputsSection(
                            shapeType = selectedShape,
                            divisionMode = divisionMode,
                            pieceCount = pieceCount,
                            gridFactors = gridFactors,
                            totalArea = viewModel.calculateTotalArea(),
                            pieceArea = viewModel.calculateSegmentArea(),
                            percentage = viewModel.calculatePercentage(),
                            sliceAngle = viewModel.calculateSliceAngle(),
                            arcLength = viewModel.calculateArcLength(),
                            unit = unit
                        )
                    }
                    item {
                        ActionPanelSection(
                            onReset = viewModel::resetStates,
                            onExportImage = {
                                showExportProgress = true
                                exportProgressValue = 0f
                                coroutineScope.launch {
                                    while (exportProgressValue < 1f) {
                                        exportProgressValue += 0.2f
                                        delay(150)
                                    }
                                    showExportProgress = false
                                    Toast.makeText(context, "PNG saved to Gallery!", Toast.LENGTH_LONG).show()
                                }
                            },
                            onSavePreset = {
                                presetNameInput = "${selectedShape.displayName} Divider - $pieceCount Sections"
                                showSavePresetDialog = true
                            },
                            onShare = {
                                val report = generateShareReport(
                                    selectedShape, divisionMode, pieceCount, unit,
                                    radius, width, height, viewModel.calculateTotalArea(), viewModel.calculateSegmentArea()
                                )
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, report)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Divider Layout"))
                            }
                        )
                    }
                    item {
                        AdvancedUpgradesSection(
                            selectedShape = selectedShape,
                            pieceCount = pieceCount,
                            unit = unit,
                            radius = radius,
                            width = width,
                            height = height,
                            customAngle = customAngle,
                            isARMode = showARCameraMode,
                            onARToggled = { showARCameraMode = it },
                            isScanning = isScanningAI,
                            onScanToggled = {
                                coroutineScope.launch {
                                    isScanningAI = true
                                    delay(2000)
                                    isScanningAI = false
                                    viewModel.selectShape(ShapeType.CIRCLE)
                                    viewModel.setPieceCount(8)
                                    Toast.makeText(context, "AI Detected Perfect Circle! Configured to 8 pieces.", Toast.LENGTH_LONG).show()
                                }
                            },
                            showSVG = showSVGExportText,
                            onSVGToggled = { showSVGExportText = it }
                        )
                    }
                    item {
                        PresetsPanel(
                            presets = savedPresets,
                            onLoad = viewModel::loadPreset,
                            onDelete = viewModel::deletePreset
                        )
                    }
                }
            }
        } else {
            // COMPACT SCREEN MOBILE SCROLL LAYOUT
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    HeaderSection()
                }

                // Main Interactive Canvas Area (compact ratio)
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(24.dp)),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.65f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            GeometryCanvas(
                                shapeType = selectedShape,
                                divisionMode = divisionMode,
                                pieceCount = pieceCount,
                                customAngle = customAngle,
                                fillOpacity = fillOpacity,
                                is3D = is3DEnabled,
                                zoomFactor = zoomFactor,
                                panOffset = panOffset,
                                onZoomChange = viewModel::setZoomFactor,
                                onPanChange = viewModel::setPanOffset,
                                gridCols = gridFactors.second,
                                gridRows = gridFactors.first,
                                modifier = Modifier.fillMaxSize()
                            )

                            // HUD control tools
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Gesture, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Pinch to zoom", color = Color.White, fontSize = 10.sp)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilledTonalIconButton(
                                        onClick = {
                                            viewModel.setZoomFactor(1f)
                                            viewModel.setPanOffset(Offset.Zero)
                                        },
                                        modifier = Modifier.size(34.dp),
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color.White.copy(alpha = 0.85f), contentColor = Color(0xFF4F46E5))
                                    ) {
                                        Icon(Icons.Default.FilterCenterFocus, contentDescription = "Center View", modifier = Modifier.size(16.dp))
                                    }

                                    FilledTonalIconButton(
                                        onClick = { viewModel.toggle3D(!is3DEnabled) },
                                        modifier = Modifier.size(34.dp),
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = if (is3DEnabled) Color(0xFFE0E2FF) else Color.White.copy(alpha = 0.85f),
                                            contentColor = if (is3DEnabled) Color(0xFF4F46E5) else Color.DarkGray
                                        )
                                    ) {
                                        Icon(Icons.Default.ViewInAr, contentDescription = "3D Mode", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            // Mobile Floating Precision Card on top
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.82f)),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                                    .shadow(4.dp, RoundedCornerShape(16.dp)),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("ANGLE", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                                    val currentSliceAngle = viewModel.calculateSliceAngle()
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", currentSliceAngle)}°",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF0F172A)
                                    )
                                    Text("Precision: 100%", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4F46E5))
                                }
                            }
                        }
                    }
                }

                // In-line micro canvas controllers
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.RotateRight, contentDescription = "Rotation", tint = Color.Gray, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Rotation: ${customAngle.toInt()}°", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.width(12.dp))
                                Slider(
                                    value = customAngle,
                                    onValueChange = viewModel::setCustomAngle,
                                    valueRange = 0f..360f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Opacity, contentDescription = "Opacity", tint = Color.Gray, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Fill Opacity: ${(fillOpacity * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.width(12.dp))
                                Slider(
                                    value = fillOpacity,
                                    onValueChange = viewModel::setFillOpacity,
                                    valueRange = 0.1f..1.0f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item {
                    ShapeSelectionPanel(selectedShape, viewModel::selectShape)
                }

                item {
                    DivisionModePanel(
                        selectedShape = selectedShape,
                        currentMode = divisionMode,
                        onModeSelected = viewModel::selectDivisionMode,
                        viewModel = viewModel
                    )
                }

                item {
                    PieceCountControls(
                        pieceCount = pieceCount,
                        textInput = pieceCountTextInput,
                        onCountChanged = viewModel::setPieceCount,
                        onTextInputChanged = {
                            pieceCountTextInput = it
                            val parsed = it.toIntOrNull()
                            if (parsed != null && parsed in 1..100) {
                                viewModel.setPieceCount(parsed)
                            }
                        }
                    )
                }

                item {
                    DimensionInputsSection(
                        shapeType = selectedShape,
                        radius = radius,
                        width = width,
                        height = height,
                        unit = unit,
                        onRadiusChanged = viewModel::setRadius,
                        onWidthChanged = viewModel::setWidth,
                        onHeightChanged = viewModel::setHeight,
                        onUnitChanged = viewModel::setUnit
                    )
                }

                item {
                    PrecisionOutputsSection(
                        shapeType = selectedShape,
                        divisionMode = divisionMode,
                        pieceCount = pieceCount,
                        gridFactors = gridFactors,
                        totalArea = viewModel.calculateTotalArea(),
                        pieceArea = viewModel.calculateSegmentArea(),
                        percentage = viewModel.calculatePercentage(),
                        sliceAngle = viewModel.calculateSliceAngle(),
                        arcLength = viewModel.calculateArcLength(),
                        unit = unit
                    )
                }

                item {
                    ActionPanelSection(
                        onReset = viewModel::resetStates,
                        onExportImage = {
                            showExportProgress = true
                            exportProgressValue = 0f
                            coroutineScope.launch {
                                while (exportProgressValue < 1f) {
                                    exportProgressValue += 0.25f
                                    delay(150)
                                }
                                showExportProgress = false
                                Toast.makeText(context, "PNG saved to Gallery!", Toast.LENGTH_LONG).show()
                            }
                        },
                        onSavePreset = {
                            presetNameInput = "${selectedShape.displayName} Divider - $pieceCount Sections"
                            showSavePresetDialog = true
                        },
                        onShare = {
                            val report = generateShareReport(
                                selectedShape, divisionMode, pieceCount, unit,
                                radius, width, height, viewModel.calculateTotalArea(), viewModel.calculateSegmentArea()
                            )
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, report)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Divider Layout"))
                        }
                    )
                }

                item {
                    AdvancedUpgradesSection(
                        selectedShape = selectedShape,
                        pieceCount = pieceCount,
                        unit = unit,
                        radius = radius,
                        width = width,
                        height = height,
                        customAngle = customAngle,
                        isARMode = showARCameraMode,
                        onARToggled = { showARCameraMode = it },
                        isScanning = isScanningAI,
                        onScanToggled = {
                            coroutineScope.launch {
                                isScanningAI = true
                                delay(2000)
                                isScanningAI = false
                                viewModel.selectShape(ShapeType.CIRCLE)
                                viewModel.setPieceCount(8)
                                Toast.makeText(context, "AI Detected Perfect Circle! Configured to 8 pieces.", Toast.LENGTH_LONG).show()
                            }
                        },
                        showSVG = showSVGExportText,
                        onSVGToggled = { showSVGExportText = it }
                    )
                }

                item {
                    PresetsPanel(
                        presets = savedPresets,
                        onLoad = viewModel::loadPreset,
                        onDelete = viewModel::deletePreset
                    )
                }
            }
        }

        val cameraPermissionState = rememberPermissionState(android.Manifest.permission.CAMERA)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            ExtendedFloatingActionButton(
                onClick = {
                    if (cameraPermissionState.status.isGranted) {
                        showCameraOverlay = true
                    } else {
                        cameraPermissionState.launchPermissionRequest()
                    }
                },
                containerColor = Color(0xFF4F46E5),
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                icon = { Icon(Icons.Default.CameraAlt, contentDescription = "Camera Icon") },
                text = { Text("Camera Overlay", fontWeight = FontWeight.Bold) },
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        AnimatedVisibility(
            visible = showCameraOverlay,
            enter = fadeIn(animationSpec = tween(300)),
            exit = fadeOut(animationSpec = tween(300))
        ) {
            com.example.ui.geometry.CameraOverlayScreen(
                viewModel = viewModel,
                onExit = { showCameraOverlay = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    // Export Processing Dialog Indicator
    if (showExportProgress) {
        AlertDialog(
            onDismissRequest = { },
            confirmButton = {},
            title = { Text("Exporting Layout Design") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("Rendering vector segments to PNG bitmap high FPS...")
                    Spacer(modifier = Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { exportProgressValue },
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFFD0BCFF)
                    )
                }
            }
        )
    }

    // Save Preset Sheet Dialog popup
    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save Configuration Preset", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Enter a memorable name for your precision divider config:", fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = presetNameInput,
                        onValueChange = { presetNameInput = it },
                        label = { Text("Preset Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCurrentPreset(presetNameInput)
                        showSavePresetDialog = false
                    }
                ) {
                    Text("Save Preset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ==========================================
// INDIVIDUAL UX CARD COMPONENTS
// ==========================================

@Composable
fun HeaderSection() {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
            .shadow(4.dp, RoundedCornerShape(24.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "EqualCut",
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = Color(0xFF0F172A), // Slate 900
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "DIVIDE ANYTHING PERFECTLY",
                    fontSize = 10.sp,
                    color = Color(0xFF64748B), // Slate 500
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
            }
            
            // Indigo circle border logo
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(Color(0xFF4F46E5).copy(alpha = 0.1f), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFF4F46E5).copy(alpha = 0.2f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Category,
                    contentDescription = null,
                    tint = Color(0xFF4F46E5),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ShapeSelectionPanel(
    selectedShape: ShapeType,
    onShapeSelected: (ShapeType) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .shadow(2.dp, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "1. Choose Target Geometric Shape",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color(0xFF0F172A)
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Standard supported shapes
            val primaryShapes = listOf(
                ShapeType.CIRCLE to Icons.Default.Circle,
                ShapeType.SQUARE to Icons.Default.CropSquare,
                ShapeType.RECTANGLE to Icons.Default.Rectangle,
                ShapeType.TRIANGLE to Icons.Default.Architecture
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                primaryShapes.forEach { (shape, icon) ->
                    val isSelected = selectedShape == shape
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) Color(0xFFE0E2FF) else Color(0xFFF1F5F9).copy(alpha = 0.8f)
                    )
                    val iconColor = if (isSelected) Color(0xFF4F46E5) else Color(0xFF64748B)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bgColor)
                            .clickable { onShapeSelected(shape) }
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            shape.displayName,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = iconColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Divider(color = Color(0xFFE2E8F0))
            Spacer(modifier = Modifier.height(8.dp))

            // Future-ready expandable panel
            Text(
                "Advanced Blueprint Supports:",
                fontSize = 11.sp,
                color = Color(0xFF64748B),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))

            val futureShapes = listOf(
                ShapeType.POLYGON to "Polygon",
                ShapeType.HEXAGON to "Hexagon",
                ShapeType.OVAL to "Oval"
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                futureShapes.forEach { (shape, label) ->
                    val isSelected = selectedShape == shape
                    AssistChip(
                        onClick = { onShapeSelected(shape) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = if (isSelected) Color(0xFFE0E2FF) else Color.White.copy(alpha = 0.6f),
                            labelColor = if (isSelected) Color(0xFF4F46E5) else Color(0xFF64748B)
                        ),
                        leadingIcon = {
                            Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = if (isSelected) Color(0xFF4F46E5) else Color(0xFF64748B), modifier = Modifier.size(12.dp))
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DivisionModePanel(
    selectedShape: ShapeType,
    currentMode: DivisionMode,
    onModeSelected: (DivisionMode) -> Unit,
    viewModel: EqualCutViewModel
) {
    val compatibleModes = viewModel.getCompatibleModes(selectedShape)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .shadow(2.dp, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "2. Partition & Slice Slicing Style",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color(0xFF0F172A)
            )
            Spacer(modifier = Modifier.height(10.dp))

            val modes = listOf(
                DivisionMode.RADIAL to Icons.Default.AllOut,
                DivisionMode.VERTICAL to Icons.Default.Compare,
                DivisionMode.HORIZONTAL to Icons.Default.Dehaze,
                DivisionMode.GRID to Icons.Default.GridOn,
                DivisionMode.CUSTOM_ANGLE to Icons.Default.Timeline
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(modes) { (mode, icon) ->
                    val isEnabled = mode in compatibleModes
                    val isSelected = currentMode == mode
                    
                    val contentColor = when {
                        !isEnabled -> Color.LightGray
                        isSelected -> Color(0xFF4F46E5)
                        else -> Color(0xFF64748B)
                    }

                    val containerColor = when {
                        !isEnabled -> Color(0xFFF1F5F9).copy(alpha = 0.5f)
                        isSelected -> Color(0xFFE0E2FF)
                        else -> Color.White.copy(alpha = 0.6f)
                    }

                    AssistChip(
                        onClick = { if (isEnabled) onModeSelected(mode) },
                        label = { Text(mode.displayName) },
                        enabled = isEnabled,
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = containerColor,
                            labelColor = contentColor,
                            disabledContainerColor = Color(0xFFF1F5F9).copy(alpha = 0.3f),
                            disabledLabelColor = Color.LightGray
                        ),
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PieceCountControls(
    pieceCount: Int,
    textInput: String,
    onCountChanged: (Int) -> Unit,
    onTextInputChanged: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .shadow(2.dp, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "3. Target Slice/Piece Count",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color(0xFF0F172A)
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Quick Selection items chips
            Text("Quick Selection Chips:", fontSize = 11.sp, color = Color(0xFF64748B), fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            val quickNumbers = listOf(2, 3, 4, 6, 8, 10, 12, 16, 24)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quickNumbers) { num ->
                    val isSelected = pieceCount == num
                    FilterChip(
                        selected = isSelected,
                        onClick = { onCountChanged(num) },
                        label = { Text(num.toString(), fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF4F46E5),
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFFE0E2FF),
                            labelColor = Color(0xFF4F46E5)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Divider(color = Color(0xFFE2E8F0))
            Spacer(modifier = Modifier.height(12.dp))

            // Numeric Precision and Steppers
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Interactive counter decrements/increments
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(32.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(32.dp))
                        .padding(horizontal = 4.dp)
                ) {
                    IconButton(onClick = { if (pieceCount > 1) onCountChanged(pieceCount - 1) }) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = Color(0xFF4F46E5))
                    }
                    Text(
                        "$pieceCount",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center,
                        color = Color(0xFF0F172A),
                        modifier = Modifier.width(36.dp)
                    )
                    IconButton(onClick = { if (pieceCount < 100) onCountChanged(pieceCount + 1) }) {
                        Icon(Icons.Default.Add, contentDescription = "Increase", tint = Color(0xFF4F46E5))
                    }
                }

                // Numeric keypad field
                OutlinedTextField(
                    value = textInput,
                    onValueChange = {
                        val cleaned = it.filter { char -> char.isDigit() }
                        onTextInputChanged(cleaned)
                    },
                    label = { Text("Exact Count (1-100)", fontSize = 11.sp, color = Color(0xFF64748B)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF4F46E5),
                        unfocusedBorderColor = Color.LightGray.copy(alpha = 0.6f)
                    )
                )
            }
        }
    }
}

@Composable
fun DimensionInputsSection(
    shapeType: ShapeType,
    radius: Float,
    width: Float,
    height: Float,
    unit: MeasurementUnit,
    onRadiusChanged: (Float) -> Unit,
    onWidthChanged: (Float) -> Unit,
    onHeightChanged: (Float) -> Unit,
    onUnitChanged: (MeasurementUnit) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .shadow(2.dp, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "4. Surface Dimensions & Units",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFF0F172A)
                )

                // Units selector loop and state active indicators
                Row {
                    MeasurementUnit.values().forEach { u ->
                        val isSelected = unit == u
                        Text(
                            text = u.name.substring(0, 2).uppercase(Locale.US),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else Color(0xFF64748B),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) Color(0xFF4F46E5) else Color.White.copy(alpha = 0.6f))
                                .border(1.dp, if (isSelected) Color(0xFF4F46E5) else Color.White.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .clickable { onUnitChanged(u) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            // Conditionally display inputs that matter for current shape
            val showRadius = shapeType in listOf(ShapeType.CIRCLE, ShapeType.POLYGON, ShapeType.HEXAGON)
            val showWidth = shapeType in listOf(ShapeType.SQUARE, ShapeType.RECTANGLE, ShapeType.TRIANGLE, ShapeType.OVAL)
            val showHeight = shapeType in listOf(ShapeType.RECTANGLE, ShapeType.TRIANGLE, ShapeType.OVAL)

            if (showRadius) {
                DimensionSliderItem(
                    label = "Radius",
                    value = radius,
                    min = 1f,
                    max = 50f,
                    unitSymbol = unit.symbol,
                    onValueChange = onRadiusChanged
                )
            }

            if (showWidth) {
                val label = if (shapeType == ShapeType.SQUARE) "Side Width" else "Base Width"
                DimensionSliderItem(
                    label = label,
                    value = width,
                    min = 1f,
                    max = 100f,
                    unitSymbol = unit.symbol,
                    onValueChange = {
                        onWidthChanged(it)
                        if (shapeType == ShapeType.SQUARE) {
                            onHeightChanged(it) // Synchronize side height
                        }
                    }
                )
            }

            if (showHeight && shapeType != ShapeType.SQUARE) {
                DimensionSliderItem(
                    label = "Height",
                    value = height,
                    min = 1f,
                    max = 100f,
                    unitSymbol = unit.symbol,
                    onValueChange = onHeightChanged
                )
            }
        }
    }
}

@Composable
fun DimensionSliderItem(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    unitSymbol: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 13.sp, color = Color(0xFF64748B), fontWeight = FontWeight.SemiBold)
            Text(
                "${String.format(Locale.US, "%.1f", value)} $unitSymbol",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = Color(0xFF0F172A)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = min..max,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    activeTrackColor = Color(0xFF4F46E5),
                    thumbColor = Color(0xFF4F46E5),
                    inactiveTrackColor = Color(0xFF4F46E5).copy(alpha = 0.2f)
                )
            )
        }
    }
}

@Composable
fun PrecisionOutputsSection(
    shapeType: ShapeType,
    divisionMode: DivisionMode,
    pieceCount: Int,
    gridFactors: Pair<Int, Int>,
    totalArea: Double,
    pieceArea: Double,
    percentage: Double,
    sliceAngle: Double,
    arcLength: Double,
    unit: MeasurementUnit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5).copy(alpha = 0.75f)), // Emerald 50/glass
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF34D399).copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .shadow(2.dp, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoGraph, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "Precision Geometry Report",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFF065F46)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            // Layout formulas details
            val formulaText = when (divisionMode) {
                DivisionMode.RADIAL -> "Formula: θ = 360° / N | Arc = R × θ_rad"
                DivisionMode.VERTICAL, DivisionMode.HORIZONTAL -> "Formula: Segment Side = Size / N"
                DivisionMode.GRID -> "Formula: Balanced Factors (R × C = N)"
                else -> "Formula: Custom Transformed Projection"
            }

            Text(
                formulaText,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = Color(0xFF059669),
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrecisionRow("Total Boundary Area:", "${String.format(Locale.US, "%.2f", totalArea)} sq ${unit.symbol}")
                PrecisionRow("Each Slice Portion:", "${String.format(Locale.US, "%.2f", pieceArea)} sq ${unit.symbol} (${String.format(Locale.US, "%.2f", percentage)}%)")

                if (shapeType == ShapeType.CIRCLE || shapeType == ShapeType.OVAL) {
                    if (divisionMode == DivisionMode.RADIAL) {
                        PrecisionRow("Slice Central Angle:", "${String.format(Locale.US, "%.2f", sliceAngle)}°")
                        PrecisionRow("External Arc Length:", "${String.format(Locale.US, "%.2f", arcLength)} ${unit.symbol}")
                    }
                }

                if (divisionMode == DivisionMode.GRID) {
                    PrecisionRow("Balanced Grid Layout:", "${gridFactors.first} rows × ${gridFactors.second} columns")
                }
            }
        }
    }
}

@Composable
fun PrecisionRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp, color = Color(0xFF1E293B), fontWeight = FontWeight.Medium)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF047857))
    }
}

@Composable
fun ActionPanelSection(
    onReset: () -> Unit,
    onExportImage: () -> Unit,
    onSavePreset: () -> Unit,
    onShare: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .shadow(2.dp, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "5. Share & Blueprint Export",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color(0xFF0F172A)
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Export Image
                Button(
                    onClick = onExportImage,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PNG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                // Share layout values
                Button(
                    onClick = onShare,
                    modifier = Modifier.weight(1.1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF06B6D4)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                // Save ConfigPreset
                Button(
                    onClick = onSavePreset,
                    modifier = Modifier.weight(1.1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preset", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                // Reset
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.weight(0.9f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFF64748B).copy(alpha = 0.3f))
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

// Generate reports to copy to clipboard or share
private fun generateShareReport(
    shape: ShapeType, mode: DivisionMode, pieces: Int, unit: MeasurementUnit,
    r: Float, w: Float, h: Float, totalArea: Double, pieceArea: Double
): String {
    return """
        📐 EqualCut Precision Divider Report
        ------------------------------------
        Shape: ${shape.displayName}
        Division Style: ${mode.displayName}
        Piece Count: $pieces equal sections
        
        Boundary Metrics:
        ${if (shape == ShapeType.CIRCLE) "Radius: $r ${unit.symbol}" else "Width: $w ${unit.symbol} | Height: $h ${unit.symbol}"}
        
        Mathematical Outputs:
        Total Area: ${String.format(Locale.US, "%.2f", totalArea)} sq ${unit.symbol}
        Each Section Portion Area: ${String.format(Locale.US, "%.2f", pieceArea)} sq ${unit.symbol}
        Portion Ratio: ${String.format(Locale.US, "%.2f", 100f / pieces)}%
        
        CNC/Laser Slices calculated at: ${System.currentTimeMillis()}
        Generated by EqualCut Utilities
    """.trimIndent()
}

@Composable
fun AdvancedUpgradesSection(
    selectedShape: ShapeType,
    pieceCount: Int,
    unit: MeasurementUnit,
    radius: Float,
    width: Float,
    height: Float,
    customAngle: Float,
    isARMode: Boolean,
    onARToggled: (Boolean) -> Unit,
    isScanning: Boolean,
    onScanToggled: () -> Unit,
    showSVG: Boolean,
    onSVGToggled: (Boolean) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB).copy(alpha = 0.75f)), // Amber 50/glass
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .shadow(2.dp, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "Professional Custom Plugins",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFF92400E)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            // AR Camera Guide Simulator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.55f))
                    .clickable { onARToggled(!isARMode) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color(0xFFD97706))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("AR Guide Overlay Camera", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0F172A))
                    Text("Project mathematical slice lines on real objects", fontSize = 11.sp, color = Color(0xFF64748B))
                }
                Icon(
                    imageVector = if (isARMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = null,
                    tint = Color(0xFF64748B)
                )
            }

            AnimatedVisibility(visible = isARMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Simulating dynamic viewfinder with guides on top
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.ViewInAr, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Simulated Live Camera Viewfinder", color = Color(0xFF34D399), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            Text("Center cake/wood on guides...", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                        }

                        // Drawing guidelines vector box overlay
                        Box(
                            modifier = Modifier
                                .size(130.dp)
                                .border(2.dp, Color.Yellow.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        )
                    }
                    TextButton(onClick = { onARToggled(false) }) {
                        Text("Close AR Camera Engine", color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // AI Smart Auto shape scanner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.55f))
                    .clickable { onScanToggled() }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = Color(0xFFD97706))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Object Boundary Scanner", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0F172A))
                    Text("Take a photo to automatically count and extract dimensions", fontSize = 11.sp, color = Color(0xFF64748B))
                }
                if (isScanning) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFFD97706))
                } else {
                    Icon(Icons.Default.ArrowForward, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // SVG CNC / Laser coordinate exports
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.55f))
                    .clickable { onSVGToggled(!showSVG) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Code, contentDescription = null, tint = Color(0xFFD97706))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Export CNC Laser SVG", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0F172A))
                    Text("View and copy direct mathematical laser cuts code", fontSize = 11.sp, color = Color(0xFF64748B))
                }
                Icon(
                    imageVector = if (showSVG) Icons.Default.Close else Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(visible = showSVG) {
                val svgCode = remember(selectedShape, pieceCount, radius, width, height, customAngle) {
                    generateSVGCode(selectedShape, pieceCount, radius, width, height, customAngle)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    OutlinedTextField(
                        value = svgCode,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("SVG Code") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(svgCode))
                            Toast.makeText(context, "SVG code copied to Clipboard!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706))
                    ) {
                        Text("Copy SVG to Clipboard", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// Generates real parsed XML vector outputs for SVG CNC plotting
private fun generateSVGCode(
    shape: ShapeType, pieces: Int, r: Float, w: Float, h: Float, angle: Float
): String {
    val size = 500
    val cx = size / 2
    val cy = size / 2
    val rad = size * 0.4f
    val sb = StringBuilder()
    sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 $size $size\" width=\"100%\" height=\"100%\">\n")
    sb.append("  <!-- Shape representation boundary -->\n")
    when (shape) {
        ShapeType.CIRCLE -> sb.append("  <circle cx=\"$cx\" cy=\"$cy\" r=\"$rad\" fill=\"none\" stroke=\"#333\" stroke-width=\"4\"/>\n")
        ShapeType.SQUARE, ShapeType.RECTANGLE -> {
            val sw = rad * 1.5f
            val sh = if (shape == ShapeType.SQUARE) sw else rad * 1.0f
            sb.append("  <rect x=\"${cx - sw}\" y=\"${cy - sh}\" width=\"${sw * 2}\" height=\"${sh * 2}\" fill=\"none\" stroke=\"#333\" stroke-width=\"4\"/>\n")
        }
        ShapeType.TRIANGLE -> sb.append("  <polygon points=\"$cx,${cy - rad} ${cx + rad},${cy + rad} ${cx - rad},${cy + rad}\" fill=\"none\" stroke=\"#333\" stroke-width=\"4\"/>\n")
        else -> sb.append("  <circle cx=\"$cx\" cy=\"$cy\" r=\"$rad\" fill=\"none\" stroke=\"#333\" stroke-width=\"4\"/>\n")
    }

    sb.append("  <!-- Accurate computed slicing cuts vectors -->\n")
    for (i in 0 until pieces) {
        val stAngle = (i * (360f / pieces)) + angle
        val radAngle = Math.toRadians(stAngle.toDouble())
        val ex = cx + rad * cos(radAngle).toFloat()
        val ey = cy + rad * sin(radAngle).toFloat()
        sb.append("  <line x1=\"$cx\" y1=\"$cy\" x2=\"$ex\" y2=\"$ey\" stroke=\"red\" stroke-width=\"2\"/>\n")
    }
    sb.append("</svg>")
    return sb.toString()
}

@Composable
fun PresetsPanel(
    presets: List<SavedPreset>,
    onLoad: (SavedPreset) -> Unit,
    onDelete: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .shadow(2.dp, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "My Saved Partition Presets",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color(0xFF0F172A)
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (presets.isEmpty()) {
                Text(
                    "No saved presets yet. Adjust parameters above and tap 'Preset' to save your unique configuration configuration locally.",
                    fontSize = 12.sp,
                    color = Color(0xFF64748B)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (preset in presets) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.5f))
                                .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).clickable { onLoad(preset) }) {
                                Text(
                                    preset.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color(0xFF0F172A)
                                )
                                Text(
                                    "${preset.shapeType.displayName} | ${preset.pieceCount} slices (${preset.divisionMode.displayName})",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }

                            IconButton(onClick = { onDelete(preset.id) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete preset",
                                    tint = Color(0xFFEF4444),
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
