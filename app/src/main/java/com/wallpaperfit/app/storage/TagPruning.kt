package com.wallpaperfit.app.storage

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Cuándo se pueden quitar solas las etiquetas de las fotos borradas. En Windows no (allí la galería
 * son solo las carpetas elegidas: quitar una carpeta no es borrar sus fotos), ni sin acceso a todas
 * las fotos (con el acceso parcial de Android 14 las no elegidas parecerían borradas).
 */
object TagPruning {
    const val ENABLED = true

    fun fullAccess(context: Context): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}
