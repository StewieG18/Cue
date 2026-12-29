package com.jhouanese.cue.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageViewportTest {
    private val frame = IntSize(400, 800)
    private val portrait = IntSize(1000, 2000)

    @Test fun keepsThePointUnderTheFingersStable() {
        val zoomed = ImageViewport().transform(frame, portrait, 2f, focalPoint = Offset(50f, -80f))
        assertEquals(Offset(-50f, 80f), zoomed.translation)
        assertEquals(2f, zoomed.zoom)
    }

    @Test fun boundsPanningToTheVisiblePhotoIncludingLetterboxing() {
        val landscape = IntSize(2000, 1000)
        val zoomed = ImageViewport().transform(frame, landscape, 2f, pan = Offset(-900f, 350f))
        assertEquals(Offset(-200f, 0f), zoomed.translation)
    }

    @Test fun zoomOutRecentersAndZoomInIsBounded() {
        val zoomed = ImageViewport().transform(frame, portrait, 50f, pan = Offset(100f, 350f))
        assertEquals(6f, zoomed.zoom)
        assertEquals(ImageViewport(), zoomed.transform(frame, portrait, 0.01f))
    }
}
