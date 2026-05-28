package com.example.viewmodel

import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import com.example.ui.geometry.DivisionMode
import com.example.ui.geometry.MeasurementUnit
import com.example.ui.geometry.SavedPreset
import com.example.ui.geometry.ShapeType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sqrt

class EqualCutViewModel : ViewModel() {

    // --- Core UI State ---
    private val _selectedShape = MutableStateFlow(ShapeType.CIRCLE)
    val selectedShape: StateFlow<ShapeType> = _selectedShape.asStateFlow()

    private val _divisionMode = MutableStateFlow(DivisionMode.RADIAL)
    val divisionMode: StateFlow<DivisionMode> = _divisionMode.asStateFlow()

    private val _pieceCount = MutableStateFlow(6)
    val pieceCount: StateFlow<Int> = _pieceCount.asStateFlow()

    // Dimensions
    private val _radius = MutableStateFlow(6f) // e.g. 6 inches
    val radius: StateFlow<Float> = _radius.asStateFlow()

    private val _width = MutableStateFlow(12f)
    val width: StateFlow<Float> = _width.asStateFlow()

    private val _height = MutableStateFlow(8f)
    val height: StateFlow<Float> = _height.asStateFlow()

    private val _unit = MutableStateFlow(MeasurementUnit.INCHES)
    val unit: StateFlow<MeasurementUnit> = _unit.asStateFlow()

    // Canvas interactivity
    private val _customAngle = MutableStateFlow(0f) // Rotation slider (0 - 360)
    val customAngle: StateFlow<Float> = _customAngle.asStateFlow()

    private val _zoomFactor = MutableStateFlow(1f) // Custom zoom
    val zoomFactor: StateFlow<Float> = _zoomFactor.asStateFlow()

    private val _panOffset = MutableStateFlow(Offset.Zero) // Custom pan
    val panOffset: StateFlow<Offset> = _panOffset.asStateFlow()

    private val _fillOpacity = MutableStateFlow(0.35f) // Piece background alpha
    val fillOpacity: StateFlow<Float> = _fillOpacity.asStateFlow()

    private val _is3DEnabled = MutableStateFlow(false) // Dynamic 3D isometric representation
    val is3DEnabled: StateFlow<Boolean> = _is3DEnabled.asStateFlow()

    // Preset list (starts with some built-ins, persists during app session)
    private val _savedPresets = MutableStateFlow<List<SavedPreset>>(
        listOf(
            SavedPreset(
                id = "builtin-1",
                name = "12\" Pizza Slice (8 pcs)",
                shapeType = ShapeType.CIRCLE,
                divisionMode = DivisionMode.RADIAL,
                pieceCount = 8,
                unit = MeasurementUnit.INCHES,
                radius = 6f,
                width = 12f,
                height = 12f,
                customAngle = 0f,
                fillOpacity = 0.4f,
                is3D = false
            ),
            SavedPreset(
                id = "builtin-2",
                name = "Contractor Grid (16 pcs)",
                shapeType = ShapeType.SQUARE,
                divisionMode = DivisionMode.GRID,
                pieceCount = 16,
                unit = MeasurementUnit.CENTIMETERS,
                radius = 10f,
                width = 30f,
                height = 30f,
                customAngle = 15f,
                fillOpacity = 0.3f,
                is3D = true
            )
        )
    )
    val savedPresets: StateFlow<List<SavedPreset>> = _savedPresets.asStateFlow()

    // --- State setters ---
    fun selectShape(shape: ShapeType) {
        _selectedShape.value = shape
        // Ensure division mode is compatible
        val compatible = getCompatibleModes(shape)
        if (_divisionMode.value !in compatible) {
            _divisionMode.value = compatible.first()
        }
    }

    fun selectDivisionMode(mode: DivisionMode) {
        _divisionMode.value = mode
    }

    fun setPieceCount(count: Int) {
        val validated = count.coerceIn(1, 100)
        _pieceCount.value = validated
    }

    fun setRadius(r: Float) {
        _radius.value = r.coerceAtLeast(0.1f)
    }

    fun setWidth(w: Float) {
        _width.value = w.coerceAtLeast(0.1f)
    }

    fun setHeight(h: Float) {
        _height.value = h.coerceAtLeast(0.1f)
    }

    fun setUnit(u: MeasurementUnit) {
        _unit.value = u
    }

    fun setCustomAngle(angle: Float) {
        _customAngle.value = angle.coerceIn(0f, 360f)
    }

    fun setZoomFactor(scale: Float) {
        _zoomFactor.value = scale.coerceIn(0.5f, 3f)
    }

    fun setPanOffset(offset: Offset) {
        _panOffset.value = offset
    }

    fun setFillOpacity(opacity: Float) {
        _fillOpacity.value = opacity.coerceIn(0f, 1f)
    }

    fun toggle3D(enabled: Boolean) {
        _is3DEnabled.value = enabled
    }

    // --- Helpers / Mathematical formulas ---

    fun getCompatibleModes(shape: ShapeType): List<DivisionMode> {
        return when (shape) {
            ShapeType.CIRCLE, ShapeType.OVAL -> listOf(
                DivisionMode.RADIAL,
                DivisionMode.VERTICAL,
                DivisionMode.HORIZONTAL,
                DivisionMode.CUSTOM_ANGLE
            )
            ShapeType.SQUARE, ShapeType.RECTANGLE -> listOf(
                DivisionMode.VERTICAL,
                DivisionMode.HORIZONTAL,
                DivisionMode.GRID,
                DivisionMode.RADIAL,
                DivisionMode.CUSTOM_ANGLE
            )
            ShapeType.TRIANGLE, ShapeType.POLYGON, ShapeType.HEXAGON -> listOf(
                DivisionMode.VERTICAL,
                DivisionMode.HORIZONTAL,
                DivisionMode.RADIAL,
                DivisionMode.CUSTOM_ANGLE
            )
        }
    }

    // Balanced grid factors algorithm:
    // Finds (rows, cols) for a positive integer where rows * cols = pieces, or closest
    fun calculateBalancedGrid(pieces: Int): Pair<Int, Int> {
        if (pieces <= 1) return Pair(1, 1)
        val limit = sqrt(pieces.toDouble()).toInt()
        for (i in limit downTo 1) {
            if (pieces % i == 0) {
                val cols = i
                val rows = pieces / i
                // Return rows x cols (ensure taller than wide or standard format)
                return if (rows >= cols) Pair(rows, cols) else Pair(cols, rows)
            }
        }
        // If prime, fall back to layout closest to square approximation or pieces x 1 based on user preference
        return Pair(pieces, 1)
    }

    // Precise Area Calculation (using standard formulas)
    fun calculateTotalArea(): Double {
        return (when (_selectedShape.value) {
            ShapeType.CIRCLE -> PI * _radius.value * _radius.value
            ShapeType.SQUARE -> _width.value * _width.value
            ShapeType.RECTANGLE -> _width.value * _height.value
            ShapeType.TRIANGLE -> 0.5 * _width.value * _height.value
            ShapeType.POLYGON -> 1.72048 * _radius.value * _radius.value
            ShapeType.HEXAGON -> 2.598076 * _radius.value * _radius.value
            ShapeType.OVAL -> PI * (_width.value / 2f) * (_height.value / 2f)
        }).toDouble()
    }

    fun calculateSegmentArea(): Double {
        return calculateTotalArea() / _pieceCount.value.coerceAtLeast(1)
    }

    fun calculatePercentage(): Double {
        return 100.0 / _pieceCount.value.coerceAtLeast(1)
    }

    // Arc length for circle: (360/n) in degrees = theta radian * Radius
    fun calculateArcLength(): Double {
        val angleRad = (2 * PI) / _pieceCount.value.coerceAtLeast(1)
        return angleRad * _radius.value
    }

    fun calculateSliceAngle(): Double {
        return 360.0 / _pieceCount.value.coerceAtLeast(1)
    }

    // --- Action Button Logic ---
    fun resetStates() {
        _selectedShape.value = ShapeType.CIRCLE
        _divisionMode.value = DivisionMode.RADIAL
        _pieceCount.value = 6
        _radius.value = 6f
        _width.value = 12f
        _height.value = 8f
        _unit.value = MeasurementUnit.INCHES
        _customAngle.value = 0f
        _zoomFactor.value = 1f
        _panOffset.value = Offset.Zero
        _fillOpacity.value = 0.35f
        _is3DEnabled.value = false
    }

    fun saveCurrentPreset(customName: String? = null) {
        val shape = _selectedShape.value
        val mode = _divisionMode.value
        val pieces = _pieceCount.value
        val u = _unit.value

        val name = customName ?: "${shape.displayName} $pieces pcs (${u.symbol})"
        val newPreset = SavedPreset(
            id = UUID.randomUUID().toString(),
            name = name,
            shapeType = shape,
            divisionMode = mode,
            pieceCount = pieces,
            unit = u,
            radius = _radius.value,
            width = _width.value,
            height = _height.value,
            customAngle = _customAngle.value,
            fillOpacity = _fillOpacity.value,
            is3D = _is3DEnabled.value
        )
        _savedPresets.value = listOf(newPreset) + _savedPresets.value
    }

    fun deletePreset(id: String) {
        _savedPresets.value = _savedPresets.value.filter { it.id != id }
    }

    fun loadPreset(preset: SavedPreset) {
        _selectedShape.value = preset.shapeType
        _divisionMode.value = preset.divisionMode
        _pieceCount.value = preset.pieceCount
        _unit.value = preset.unit
        _radius.value = preset.radius
        _width.value = preset.width
        _height.value = preset.height
        _customAngle.value = preset.customAngle
        _fillOpacity.value = preset.fillOpacity
        _is3DEnabled.value = preset.is3D
    }
}
