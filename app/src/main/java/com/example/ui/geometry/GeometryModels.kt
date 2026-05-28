package com.example.ui.geometry

enum class ShapeType(val displayName: String) {
    CIRCLE("Circle"),
    SQUARE("Square"),
    RECTANGLE("Rectangle"),
    TRIANGLE("Triangle"),
    POLYGON("Polygon (Future)"),
    HEXAGON("Hexagon (Future)"),
    OVAL("Oval (Future)")
}

enum class DivisionMode(val displayName: String) {
    RADIAL("Radial Slice"),
    VERTICAL("Vertical Strips"),
    HORIZONTAL("Horizontal Strips"),
    GRID("Grid Matrix"),
    CUSTOM_ANGLE("Custom Angle")
}

enum class MeasurementUnit(val symbol: String) {
    INCHES("in"),
    CENTIMETERS("cm"),
    MILLIMETERS("mm")
}

data class SavedPreset(
    val id: String,
    val name: String,
    val shapeType: ShapeType,
    val divisionMode: DivisionMode,
    val pieceCount: Int,
    val unit: MeasurementUnit,
    val radius: Float,
    val width: Float,
    val height: Float,
    val customAngle: Float,
    val fillOpacity: Float,
    val is3D: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
