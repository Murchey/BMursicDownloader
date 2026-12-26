package com.bmursic.bmusicdownloader.core.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CropGeometryTest {
    @Test
    fun `original aspect at zoom one maps to the complete source image`() {
        val rect = CropGeometry.cropRect(
            imageWidth = 1600, imageHeight = 900, viewportWidth = 1600f, viewportHeight = 900f,
            zoom = 1f, offsetX = 0f, offsetY = 0f,
        )
        assertEquals(0f, rect.left, EPSILON)
        assertEquals(0f, rect.top, EPSILON)
        assertEquals(1f, rect.right, EPSILON)
        assertEquals(1f, rect.bottom, EPSILON)
    }

    @Test
    fun `square viewport center crops a landscape cover and pan reaches the edges`() {
        val centered = CropGeometry.cropRect(
            imageWidth = 1600, imageHeight = 900, viewportWidth = 900f, viewportHeight = 900f,
            zoom = 1f, offsetX = 0f, offsetY = 0f,
        )
        assertEquals(0.21875f, centered.left, EPSILON)
        assertEquals(0.78125f, centered.right, EPSILON)
        assertEquals(0f, centered.top, EPSILON)
        assertEquals(1f, centered.bottom, EPSILON)

        val rightEdge = CropGeometry.cropRect(
            imageWidth = 1600, imageHeight = 900, viewportWidth = 900f, viewportHeight = 900f,
            zoom = 1f, offsetX = -999f, offsetY = 999f,
        )
        assertEquals(0.4375f, rightEdge.left, EPSILON)
        assertEquals(1f, rightEdge.right, EPSILON)
        assertEquals(0f, rightEdge.top, EPSILON)
        assertEquals(1f, rightEdge.bottom, EPSILON)

        val (clampedX, clampedY) = CropGeometry.clampOffset(1600, 900, 900f, 900f, 1f, -999f, 999f)
        assertEquals(-350f, clampedX, EPSILON)
        assertEquals(0f, clampedY, EPSILON)
    }

    @Test
    fun `zoom narrows the crop rectangle symmetrically around the viewport`() {
        val rect = CropGeometry.cropRect(
            imageWidth = 1600, imageHeight = 900, viewportWidth = 900f, viewportHeight = 900f,
            zoom = 2f, offsetX = 0f, offsetY = 0f,
        )
        assertEquals(0.359375f, rect.left, EPSILON)
        assertEquals(0.640625f, rect.right, EPSILON)
        assertEquals(0.25f, rect.top, EPSILON)
        assertEquals(0.75f, rect.bottom, EPSILON)
    }

    @Test
    fun `normalized crop rectangle validates bounds and positive area`() {
        assertThrows(IllegalArgumentException::class.java) { NormalizedCropRect(-0.1f, 0f, 0.5f, 1f) }
        assertThrows(IllegalArgumentException::class.java) { NormalizedCropRect(0.5f, 0f, 0.5f, 1f) }
    }

    private companion object {
        const val EPSILON = 0.0001f
    }
}

