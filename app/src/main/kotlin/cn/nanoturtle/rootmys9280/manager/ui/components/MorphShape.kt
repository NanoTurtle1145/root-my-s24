package cn.nanoturtle.rootmys9280.manager.ui.components

import androidx.compose.material3.toPath
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph

/**
 * A [Shape] that rasterises a [Morph] at a progress read from a lambda.
 *
 * `Morph` itself has no `Shape`, and material3's `RoundedPolygon.toShape()` only holds one static
 * polygon, so morphing is the one piece of glue the library leaves to callers. The polygon space
 * is normalised to a unit square, which is why the path is scaled by the layout size and then
 * re-centred — exactly what `toShape()` does for a static polygon.
 *
 * Extracted from the debug Expressive demo so production screens can use the same shape language.
 */
class MorphShape(
    private val morph: Morph,
    private val progress: () -> Float,
) : Shape {
    private val polygonPath = Path()
    private val workPath = Path()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        polygonPath.rewind()
        morph.toPath(progress().coerceIn(0f, 1f), polygonPath)
        workPath.rewind()
        workPath.addPath(polygonPath)
        workPath.transform(Matrix().apply { scale(size.width, size.height) })
        workPath.translate(size.center - workPath.getBounds().center)
        return Outline.Generic(workPath)
    }
}
