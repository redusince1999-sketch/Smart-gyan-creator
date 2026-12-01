package com.smartcreator.studio.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.smartcreator.studio.branding.DrawingTool
import kotlin.math.hypot
import kotlin.math.max

data class StrokePoint(
    val x: Float,
    val y: Float
)

data class DrawingStroke(
    val id: String,
    val tool: DrawingTool,
    val colorHex: Long,
    val strokeWidth: Float,
    val alpha: Float,
    val points: List<StrokePoint>
)

class DrawingCanvasEngine {
    private val _strokes = mutableListOf<DrawingStroke>()
    private val _redoStack = mutableListOf<DrawingStroke>()

    val strokes: List<DrawingStroke> get() = _strokes.toList()
    val canUndo: Boolean get() = _strokes.isNotEmpty()
    val canRedo: Boolean get() = _redoStack.isNotEmpty()

    fun addStroke(stroke: DrawingStroke) {
        if (stroke.points.isEmpty()) return
        _strokes.add(stroke)
        _redoStack.clear()
    }

    fun eraseNear(point: Offset, radius: Float = 28f): Boolean {
        val removed = _strokes.removeAll { stroke ->
            stroke.points.any { pt -> hypot(pt.x - point.x, pt.y - point.y) <= max(radius, stroke.strokeWidth) }
        }
        if (removed) _redoStack.clear()
        return removed
    }

    fun undo(): Boolean {
        if (_strokes.isEmpty()) return false
        val last = _strokes.removeAt(_strokes.lastIndex)
        _redoStack.add(last)
        return true
    }

    fun redo(): Boolean {
        if (_redoStack.isEmpty()) return false
        val restored = _redoStack.removeAt(_redoStack.lastIndex)
        _strokes.add(restored)
        return true
    }

    fun clearAll() {
        _strokes.clear()
        _redoStack.clear()
    }

    fun effectiveColor(stroke: DrawingStroke): Color {
        val base = Color(stroke.colorHex)
        val effectiveAlpha = when (stroke.tool) {
            DrawingTool.HIGHLIGHTER -> stroke.alpha.coerceAtMost(0.4f)
            else -> stroke.alpha.coerceIn(0.05f, 1f)
        }
        return base.copy(alpha = effectiveAlpha)
    }
}
