package com.evglukhov.twobrotherschess.ui.screens.board

import android.opengl.Matrix
import androidx.compose.ui.geometry.Offset
import com.google.android.filament.Camera
import io.github.sceneview.node.ModelNode
import kotlin.math.abs

/** Projected left and right edges of one rank boundary, in screen pixels. */
internal data class RankEdge(val left: Float, val right: Float, val y: Float) {
    fun point(file: Int) = Offset(left + (right - left) * file / 8f, y)
}

internal class BoardProjection(val edges: List<RankEdge>, val flipped: Boolean) {
    fun square(point: Offset): String? {
        val row = (0..7).firstOrNull { point.y >= edges[it].y && point.y < edges[it + 1].y } ?: return null
        val top = edges[row]
        val bottom = edges[row + 1]
        val t = (point.y - top.y) / (bottom.y - top.y)
        val left = top.left + (bottom.left - top.left) * t
        val right = top.right + (bottom.right - top.right) * t
        if (point.x < left || point.x >= right) return null
        return squareAt(row, ((point.x - left) * 8 / (right - left)).toInt().coerceIn(0, 7), flipped)
    }
}

internal fun ModelNode.squareCenter(square: String): FloatArray {
    val node = renderableNodes.first { it.name == "Square_${square}_glb" }
    val manager = engine.transformManager
    val world = FloatArray(16)
    manager.getWorldTransform(manager.getInstance(node.entity), world)
    return floatArrayOf(world[12], world[13], world[14])
}

// The camera stays centred on the file axis, so all rank boundaries are horizontal.
internal fun ModelNode.projectBoard(camera: Camera, width: Int, height: Int, flipped: Boolean): BoardProjection? {
    val a1 = squareCenter("A1")
    val h8 = squareCenter("H8")
    val cell = abs(a1[0] - h8[0]) / 7f
    val y = a1[1] + cell * .004f / SQUARE
    val view = camera.getViewMatrix(DoubleArray(16))
    val lens = camera.getProjectionMatrix(DoubleArray(16))
    val vp = FloatArray(16)
    Matrix.multiplyMM(vp, 0, FloatArray(16) { lens[it].toFloat() }, 0, FloatArray(16) { view[it].toFloat() }, 0)
    val edges = (0..8).map { row ->
        val z = (a1[2] + h8[2]) / 2 + (row - 4) * cell * (if (flipped == (a1[2] < h8[2])) 1 else -1)
        val clip = FloatArray(4)
        Matrix.multiplyMV(clip, 0, vp, 0, floatArrayOf((a1[0] + h8[0]) / 2 + 4 * cell, y, z, 1f), 0)
        if (clip[3] <= 0f) return null
        val extent = abs(clip[0] / clip[3]) * width / 2
        RankEdge(width / 2f - extent, width / 2f + extent, (1 - clip[1] / clip[3]) * height / 2)
    }
    if (edges.zipWithNext().any { (a, b) -> b.y <= a.y }) return null
    return BoardProjection(edges, flipped)
}

private val meshNames = mapOf("king" to 'k', "queen" to 'q', "rook" to 'r',
    "bishop" to 'b', "knight" to 'n', "pawn" to 'p')

internal fun meshSymbol(name: String): Char? {
    val symbol = meshNames[name.substringBefore(' ').lowercase()] ?: return null
    return when {
        " white" in name -> symbol.uppercaseChar()
        " black" in name -> symbol
        else -> null
    }
}

// Centre of the walnut strip between the brass inlay and the outer edge of the GLB.
private const val LABEL_RAIL = (.2754f + .2992f) / 2f
private const val FILE_CENTER = 3.5f
private const val RANK_CENTER = 4.5f

// Translation components of a 4x4 transform matrix.
private const val TX = 12
private const val TZ = 14

private fun ModelNode.placeLabels(flipped: Boolean, coordinates: Boolean) {
    val manager = engine.transformManager
    for (node in renderableNodes) {
        val name = node.name ?: continue
        val file = name.startsWith("File ")
        if (file || name.startsWith("Rank ")) {
            node.isVisible = coordinates
            if (!coordinates) continue
            val renderables = engine.renderableManager
            val center = renderables.getAxisAlignedBoundingBox(renderables.getInstance(node.entity)).center
            val instance = manager.getInstance(node.entity)
            val local = manager.getTransform(instance, FloatArray(16))
            val side = if (flipped) -1f else 1f
            val glyph = name.substringAfter(' ').first()
            if (file) {
                // All file meshes share a baseline. Centre the span from the top of f to the tail of g.
                local[0] = side * .94f
                local[10] = side * .87f
                local[12] = (glyph - 'a' - 3.5f) * SQUARE - center[0] * local[0]
                local[14] = side * (LABEL_RAIL + .0047f)
            } else {
                local[0] = side * 1.08f
                local[10] = side * 1.23f
                local[12] = -side * LABEL_RAIL - center[0] * local[0]
                local[14] = (4.5f - (glyph - '0')) * SQUARE - center[2] * local[10]
            }
            manager.setTransform(instance, local)
        }
    }
}

/** Mesh ownership lives exactly as long as the SceneView model. */
internal class BoardPlacement(val model: ModelNode) {
    private val manager = model.engine.transformManager
    private val meshes = model.renderableNodes.mapNotNull { node ->
        val symbol = meshSymbol(node.name ?: return@mapNotNull null) ?: return@mapNotNull null
        val instance = manager.getInstance(node.entity)
        Mesh(symbol, node.entity, manager.getTransform(instance, FloatArray(16))) { node.isVisible = it }
    }
    private var labels: Boolean? = null
    private var flipped = false
    private var position: Map<String, Char>? = null
    private var extra = emptyMap<String, Char>()

    private class Mesh(
        val symbol: Char,
        val entity: Int,
        val local: FloatArray,
        val visible: (Boolean) -> Unit,
    ) {
        var square: String? = null
        var animating = false
    }

    fun labels(reverse: Boolean, coordinates: Boolean) {
        if (labels == coordinates && flipped == reverse) return
        model.placeLabels(reverse, coordinates)
        labels = coordinates
        flipped = reverse
    }

    fun place(pieces: Map<String, Char>): Map<String, Char> {
        if (position == pieces && meshes.none { it.animating }) return extra
        val remaining = pieces.toMutableMap()
        reserveStationary(pieces, remaining)
        for (mesh in meshes) move(mesh, pieces, remaining)
        position = pieces
        extra = remaining
        return extra
    }

    // Reserve stationary meshes first, even if the engine reordered identical pieces.
    private fun reserveStationary(pieces: Map<String, Char>, remaining: MutableMap<String, Char>) {
        for (mesh in meshes) {
            val square = mesh.square ?: continue
            if (pieces[square] == mesh.symbol) remaining.remove(square)
        }
    }

    private fun move(mesh: Mesh, pieces: Map<String, Char>, remaining: MutableMap<String, Char>) {
        val old = mesh.square
        val square = if (old != null && pieces[old] == mesh.symbol) old
            else remaining.entries.firstOrNull { it.value == mesh.symbol }?.key
        if (square != null) remaining.remove(square)
        if (position != null && old == square && !mesh.animating) return
        mesh.animating = false
        mesh.square = square
        if (position == null || old == null || square == null) mesh.visible(square != null)
        if (square == null) return
        mesh.local[TX] = (square[0] - 'a' - FILE_CENTER) * SQUARE
        mesh.local[TZ] = (RANK_CENTER - (square[1] - '0')) * SQUARE
        applyTransform(mesh)
    }

    private fun applyTransform(mesh: Mesh) {
        // Filament can compact transform slots between frames. Only the entity is stable.
        val instance = manager.getInstance(mesh.entity)
        if (instance != 0) manager.setTransform(instance, mesh.local)
    }

    fun movers(destinations: Map<String, String>): List<(Float) -> Unit> = meshes.mapNotNull { mesh ->
        val from = mesh.square ?: return@mapNotNull null
        val to = destinations[from] ?: return@mapNotNull null
        mesh.animating = true
        val x = mesh.local[TX]
        val z = mesh.local[TZ]
        val dx = (to[0] - from[0]) * SQUARE
        val dz = (from[1] - to[1]) * SQUARE
        val move: (Float) -> Unit = { progress ->
            mesh.local[TX] = x + dx * progress
            mesh.local[TZ] = z + dz * progress
            applyTransform(mesh)
        }
        move
    }
}
