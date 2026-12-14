package com.wallpaperfit.app.ui.settings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.wallpaperfit.app.storage.PhotoTags

/** En Windows no hay favoritas de la galería con las que comparar: no se muestra nada. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun GalleryFavoritesRow(tags: PhotoTags, snackbar: SnackbarHostState) = Unit

/** En Windows las fotos se enseñan en el Explorador: no hay app que elegir. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun OpenWithRow(snackbar: SnackbarHostState) = Unit
