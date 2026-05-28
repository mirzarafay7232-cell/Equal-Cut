package com.example.ui.geometry

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Comprehensive pastel colors for segment shading
val PastelColors = listOf(
    Color(0xFFFFD1DC), // Soft Pink
    Color(0xFFE8F5E9), // Clean Light Green
    Color(0xFFE3F2FD), // Sky Blue
    Color(0xFFFFF9C4), // Lemongrass Yellow
    Color(0xFFF3E5F5), // Lilac Purple
    Color(0xFFFFE0B2), // Light Peach
    Color(0xFFE0F2F1), // Soft Mint Aqua
    Color(0xFFFFF0F5), // Lavender Blush
    Color(0xFFEDE7F6), // Light Indigo
    Color(0xFFFFEbee)  // Cream Rose
)

@Composable
fun GeometryCanvas(
    shapeType: ShapeType,
    divisionMode: DivisionMode,
    pieceCount: Int,
    customAngle: Float,
    fillOpacity: Float,
    is3D: Boolean,
    zoomFactor: Float,
    panOffset: Offset,
    onZoomChange: (Float) -> Unit,
    onPanChange: (Offset) -> Unit,
    gridCols: Int,
    gridRows: Int,
    modifier: Modifier = Modifier
) {
    // Retain configuration change helpers
    val textPaint = remember {
        Paint().apply {
            color = android.graphics.Color.DKGRAY
            textSize = 34f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
    }

    val shadowPaint = remember {
        Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 34f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
            setShadowLayer(4f, 2f, 2f, android.graphics.Color.WHITE)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    onZoomChange(zoomFactor * zoom)
                    onPanChange(panOffset + pan)
                }
            }
    ) {
        val canvasWidth = size.width
        val canvasHeight = size.height
        val centerX = canvasWidth / 2f
        val centerY = canvasHeight / 2f

        // Ensure responsive dimensions with comfortable margins
        val maxDim = minOf(canvasWidth, canvasHeight) * 0.65f
        val r = maxDim / 2f

        // Apply visual transformation matrix: Pan & Zoom Scale
        translate(panOffset.x, panOffset.y) {
            scale(zoomFactor, zoomFactor, pivot = Offset(centerX, centerY)) {
                
                // Set Up Isometric 3D scaling transformations if enabled
                val topScaleY = if (is3D) 0.58f else 1.0f
                val depth = if (is3D) 55f else 0f

                // Draw shape 3D depth walls (Prism/Extrusion sides)
                if (is3D && depth > 0) {
                    for (d in depth.toInt() downTo 1 step 2) {
                        withTransform({
                            translate(0f, d.toFloat())
                            scale(1f, topScaleY, pivot = Offset(centerX, centerY))
                        }) {
                            val sidePath = getShapePath(shapeType, centerX, centerY, r)
                            drawPath(
                                path = sidePath,
                                color = Color(0xFF6F7D91).copy(alpha = 0.5f),
                                style = Stroke(width = 8f)
                            )
                            drawPath(
                                path = sidePath,
                                color = Color(0xFF9AA7B6).copy(alpha = 0.2f)
                            )
                        }
                    }
                }

                // Main Top Surface Representation
                withTransform({
                    scale(1f, topScaleY, pivot = Offset(centerX, centerY))
                }) {
                    val shapePath = getShapePath(shapeType, centerX, centerY, r)

                    // 1. Clip geometry division segments & coloring behind the outline
                    clipPath(shapePath) {
                        // All division visual rendering is rotated by custom Angle Mode
                        withTransform({
                            rotate(customAngle, Offset(centerX, centerY))
                        }) {
                            // Render colored segments & calculate their centroid markers
                            drawSegmentFillsAndGetCentroids(
                                shapeType = shapeType,
                                divisionMode = divisionMode,
                                pieceCount = pieceCount,
                                gridCols = gridCols,
                                gridRows = gridRows,
                                centerX = centerX,
                                centerY = centerY,
                                radius = r,
                                fillOpacity = fillOpacity
                            ).forEachIndexed { index, centroid ->
                                // Project rotated point back for correct text placement
                                val angleRad = Math.toRadians(customAngle.toDouble())
                                val dx = centroid.x - centerX
                                val dy = centroid.y - centerY
                                val rx = dx * cos(angleRad) - dy * sin(angleRad)
                                val ry = dx * sin(angleRad) + dy * cos(angleRad)
                                
                                val textX = centerX + rx
                                val textY = centerY + ry

                                // Apply Squashed Y projection for 3D Text alignment
                                val finalOffsetY = if (is3D) centerY + (textY - centerY) * topScaleY else textY

                                drawContext.canvas.nativeCanvas.drawText(
                                    (index + 1).toString(),
                                    textX.toFloat(),
                                    finalOffsetY.toFloat() + 12f,
                                    shadowPaint
                                )
                                drawContext.canvas.nativeCanvas.drawText(
                                    (index + 1).toString(),
                                    textX.toFloat(),
                                    finalOffsetY.toFloat() + 12f,
                                    textPaint
                                )
                            }
                        }
                    }

                    // 2. Clear Outer Stroke for Outline crispness
                    drawPath(
                        path = shapePath,
                        color = Color(0xFF37474F),
                        style = Stroke(width = 10f)
                    )

                    // Draw subtle concentric guidance line
                    drawPath(
                        path = shapePath,
                        color = Color(0xFFFFFFFF).copy(alpha = 0.4f),
                        style = Stroke(width = 3f)
                    )
                }
            }
        }
    }
}

// Generate mathematically path outline based on shape selected
private fun getShapePath(shapeType: ShapeType, cx: Float, cy: Float, r: Float): Path {
    val path = Path()
    when (shapeType) {
        ShapeType.CIRCLE -> {
            path.addOval(Rect(cx - r, cy - r, cx + r, cy + r))
        }
        ShapeType.SQUARE -> {
            path.addRect(Rect(cx - r, cy - r, cx + r, cy + r))
        }
        ShapeType.RECTANGLE -> {
            path.addRect(Rect(cx - r * 1.3f, cy - r * 0.8f, cx + r * 1.3f, cy + r * 0.8f))
        }
        ShapeType.TRIANGLE -> {
            path.moveTo(cx, cy - r)
            path.lineTo(cx + r * 1.1f, cy + r * 0.9f)
            path.lineTo(cx - r * 1.1f, cy + r * 0.9f)
            path.close()
        }
        ShapeType.POLYGON -> {
            // Pentagram standard 5 sided shape
            val sides = 5
            for (i in 0 until sides) {
                val angle = i * (2 * PI / sides) - PI / 2
                val px = cx + r * cos(angle).toFloat()
                val py = cy + r * sin(angle).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
        }
        ShapeType.HEXAGON -> {
            val sides = 6
            for (i in 0 until sides) {
                val angle = i * (2 * PI / sides) - PI / 2
                val px = cx + r * cos(angle).toFloat()
                val py = cy + r * sin(angle).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
        }
        ShapeType.OVAL -> {
            path.addOval(Rect(cx - r * 1.3f, cy - r * 0.8f, cx + r * 1.3f, cy + r * 0.8f))
        }
    }
    return path
}

// Color segments internally and returns list of centroids
private fun DrawScope.drawSegmentFillsAndGetCentroids(
    shapeType: ShapeType,
    divisionMode: DivisionMode,
    pieceCount: Int,
    gridCols: Int,
    gridRows: Int,
    centerX: Float,
    centerY: Float,
    radius: Float,
    fillOpacity: Float
): List<Offset> {
    val centroids = mutableListOf<Offset>()
    val actualCount = pieceCount.coerceAtLeast(1)

    // Compute bounding rectangles of base shapes
    val rectLeft: Float
    val rectRight: Float
    val rectTop: Float
    val rectBottom: Float

    if (shapeType == ShapeType.RECTANGLE || shapeType == ShapeType.OVAL) {
        rectLeft = centerX - radius * 1.3f
        rectRight = centerX + radius * 1.3f
        rectTop = centerY - radius * 0.8f
        rectBottom = centerY + radius * 0.8f
    } else {
        rectLeft = centerX - radius
        rectRight = centerX + radius
        rectTop = centerY - radius
        rectBottom = centerY + radius
    }
    val rectWidth = rectRight - rectLeft
    val rectHeight = rectBottom - rectTop

    when (divisionMode) {
        DivisionMode.RADIAL -> {
            // Center outwards wedges
            val dAngle = 360f / actualCount
            for (i in 0 until actualCount) {
                val startAngle = i * dAngle - 90f
                val wedgePath = Path().apply {
                    moveTo(centerX, centerY)
                    // Construct an outward wedge encompassing beyond bounding box safely
                    val radMultiplier = radius * 3f
                    val a1 = Math.toRadians((startAngle).toDouble())
                    val a2 = Math.toRadians((startAngle + dAngle).toDouble())
                    lineTo(centerX + radMultiplier * cos(a1).toFloat(), centerY + radMultiplier * sin(a1).toFloat())
                    lineTo(centerX + radMultiplier * cos(a2).toFloat(), centerY + radMultiplier * sin(a2).toFloat())
                    close()
                }

                // Draw Slice Color Shading
                val color = PastelColors[i % PastelColors.size]
                drawPath(path = wedgePath, color = color.copy(alpha = fillOpacity))
                
                // Draw Slicing line vectors
                val limitAngle = Math.toRadians((startAngle).toDouble())
                drawLine(
                    color = Color.DarkGray,
                    start = Offset(centerX, centerY),
                    end = Offset(centerX + radius * 1.5f * cos(limitAngle).toFloat(), centerY + radius * 1.5f * sin(limitAngle).toFloat()),
                    strokeWidth = 4f
                )

                // Retrieve centroid mathematically inside the geometric bounds
                val midAngle = Math.toRadians((startAngle + dAngle / 2f).toDouble())
                val rFactor = when (shapeType) {
                    ShapeType.CIRCLE -> radius * 0.58f
                    ShapeType.TRIANGLE -> radius * 0.42f
                    else -> {
                        // Estimate distance bounding box
                        val tx = absMax(rectWidth / 2.3f / cos(midAngle).toFloat())
                        val ty = absMax(rectHeight / 2.3f / sin(midAngle).toFloat())
                        minOf(tx, ty).coerceAtMost(radius * 0.62f)
                    }
                }
                centroids.add(Offset(centerX + rFactor * cos(midAngle).toFloat(), centerY + rFactor * sin(midAngle).toFloat()))
            }
        }

        DivisionMode.VERTICAL -> {
            val step = rectWidth / actualCount
            for (i in 0 until actualCount) {
                val sliceLeft = rectLeft + i * step
                val sliceRight = sliceLeft + step
                val stripPath = Path().apply {
                    addRect(Rect(sliceLeft, centerY - radius * 2.5f, sliceRight, centerY + radius * 2.5f))
                }

                val color = PastelColors[i % PastelColors.size]
                drawPath(path = stripPath, color = color.copy(alpha = fillOpacity))

                // Divider line vectors
                if (i > 0) {
                    drawLine(
                        color = Color.DarkGray,
                        start = Offset(sliceLeft, centerY - radius * 1.5f),
                        end = Offset(sliceLeft, centerY + radius * 1.5f),
                        strokeWidth = 4f
                    )
                }

                // Centroid coordinates placement
                val cx = (sliceLeft + sliceRight) / 2f
                val cy = getVerticalCentroidOffset(shapeType, cx, centerY, radius)
                centroids.add(Offset(cx, cy))
            }
        }

        DivisionMode.HORIZONTAL -> {
            val step = rectHeight / actualCount
            for (i in 0 until actualCount) {
                val sliceTop = rectTop + i * step
                val sliceBottom = sliceTop + step
                val stripPath = Path().apply {
                    addRect(Rect(centerX - radius * 2.5f, sliceTop, centerX + radius * 2.5f, sliceBottom))
                }

                val color = PastelColors[i % PastelColors.size]
                drawPath(path = stripPath, color = color.copy(alpha = fillOpacity))

                // Divider line
                if (i > 0) {
                    drawLine(
                        color = Color.DarkGray,
                        start = Offset(centerX - radius * 1.5f, sliceTop),
                        end = Offset(centerX + radius * 1.5f, sliceTop),
                        strokeWidth = 4f
                    )
                }

                val cy = (sliceTop + sliceBottom) / 2f
                val cx = getHorizontalCentroidOffset(shapeType, cy, centerX, radius)
                centroids.add(Offset(cx, cy))
            }
        }

        DivisionMode.GRID -> {
            val colStep = rectWidth / gridCols.coerceAtLeast(1)
            val rowStep = rectHeight / gridRows.coerceAtLeast(1)
            var index = 0
            for (r in 0 until gridRows) {
                for (c in 0 until gridCols) {
                    val cellLeft = rectLeft + c * colStep
                    val cellRight = cellLeft + colStep
                    val cellTop = rectTop + r * rowStep
                    val cellBottom = cellTop + rowStep

                    val cellPath = Path().apply {
                        addRect(Rect(cellLeft, cellTop, cellRight, cellBottom))
                    }

                    val color = PastelColors[index % PastelColors.size]
                    drawPath(path = cellPath, color = color.copy(alpha = fillOpacity))

                    val cx = (cellLeft + cellRight) / 2f
                    val cy = (cellTop + cellBottom) / 2f
                    centroids.add(Offset(cx, cy))
                    index++
                }
            }

            // Draw grid line vectors overlaying
            for (c in 1 until gridCols) {
                val lx = rectLeft + c * colStep
                drawLine(
                    color = Color.DarkGray,
                    start = Offset(lx, rectTop),
                    end = Offset(lx, rectBottom),
                    strokeWidth = 4f
                )
            }
            for (r in 1 until gridRows) {
                val ly = rectTop + r * rowStep
                drawLine(
                    color = Color.DarkGray,
                    start = Offset(rectLeft, ly),
                    end = Offset(rectRight, ly),
                    strokeWidth = 4f
                )
            }
        }

        DivisionMode.CUSTOM_ANGLE -> {
            // Vertical divisions offset by manual Custom Angle (rotates inside withTransform coordinate)
            val step = rectWidth / actualCount
            for (i in 0 until actualCount) {
                val sliceLeft = rectLeft + i * step
                val sliceRight = sliceLeft + step
                val stripPath = Path().apply {
                    addRect(Rect(sliceLeft, centerY - radius * 2.5f, sliceRight, centerY + radius * 2.5f))
                }

                val color = PastelColors[i % PastelColors.size]
                drawPath(path = stripPath, color = color.copy(alpha = fillOpacity))

                if (i > 0) {
                    drawLine(
                        color = Color.DarkGray,
                        start = Offset(sliceLeft, centerY - radius * 2f),
                        end = Offset(sliceLeft, centerY + radius * 2f),
                        strokeWidth = 4f
                    )
                }

                val cx = (sliceLeft + sliceRight) / 2f
                val cy = getVerticalCentroidOffset(shapeType, cx, centerY, radius)
                centroids.add(Offset(cx, cy))
            }
        }
    }
    return centroids
}

// Ensure non-zero absolute divisors for layout estimations
private fun absMax(value: Float): Float {
    return if (kotlin.math.abs(value) < 0.0001f) 1000f else kotlin.math.abs(value)
}

// Retrieve vertical offsets to stay inside shapes
private fun getVerticalCentroidOffset(shapeType: ShapeType, cx: Float, centerY: Float, radius: Float): Float {
    return when (shapeType) {
        ShapeType.TRIANGLE -> centerY + radius * 0.35f
        else -> centerY
    }
}

// Retrieve horizontal offsets to stay inside shapes
private fun getHorizontalCentroidOffset(shapeType: ShapeType, cy: Float, centerX: Float, radius: Float): Float {
    return centerX
}
