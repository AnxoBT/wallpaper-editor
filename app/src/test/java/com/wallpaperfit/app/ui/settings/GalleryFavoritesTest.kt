package com.wallpaperfit.app.ui.settings

import com.wallpaperfit.app.ui.settings.GalleryFavorites.Photo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryFavoritesTest {

    @Test
    fun `iguales no hay aviso`() {
        val photos = listOf(Photo(1, "a.jpg", true), Photo(2, "b.jpg", false))
        assertTrue(GalleryFavorites.compare(setOf("a.jpg"), photos).isEmpty)
    }

    @Test
    fun `favorita aqui y no en la galeria marca todas sus copias`() {
        val photos = listOf(Photo(1, "a.jpg", false), Photo(2, "a.jpg", false), Photo(3, "b.jpg", false))
        val diff = GalleryFavorites.compare(setOf("a.jpg"), photos)
        assertEquals(mapOf("a.jpg" to listOf(1L, 2L)), diff.appOnly)
        assertTrue(diff.galleryOnly.isEmpty())
    }

    @Test
    fun `favorita de la galeria sin etiqueta solo desmarca las favoritas`() {
        val photos = listOf(Photo(1, "a.jpg", true), Photo(2, "a.jpg", false))
        val diff = GalleryFavorites.compare(emptySet(), photos)
        assertEquals(mapOf("a.jpg" to listOf(1L)), diff.galleryOnly)
        assertTrue(diff.appOnly.isEmpty())
    }

    @Test
    fun `una copia favorita basta y las que no estan en la galeria no cuentan`() {
        val photos = listOf(Photo(1, "a.jpg", true), Photo(2, "a.jpg", false))
        assertTrue(GalleryFavorites.compare(setOf("a.jpg", "borrada.jpg"), photos).isEmpty)
    }
}
