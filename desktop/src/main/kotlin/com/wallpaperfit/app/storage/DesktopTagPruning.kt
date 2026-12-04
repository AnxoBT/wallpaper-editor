package com.wallpaperfit.app.storage

import android.content.Context

/** En Windows las etiquetas no se quitan solas: la galería son las carpetas elegidas, no todas las fotos. */
object TagPruning {
    const val ENABLED = false

    @Suppress("UNUSED_PARAMETER")
    fun fullAccess(context: Context): Boolean = false
}
