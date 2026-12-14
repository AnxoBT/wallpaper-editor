package com.wallpaperfit.app.storage

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.wallpaperfit.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Abre una foto en la app de galería que elija el usuario, para hacer allí lo que la app no
 * puede, como marcarla como favorita en esa galería. La primera vez pregunta con qué app (el
 * selector de Android) y la recuerda; se puede cambiar en Ajustes.
 */
object OpenInGallery {

    private const val PREFS = "open_in_gallery"
    private const val KEY = "package"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun viewIntent(uri: Uri) = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "image/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    /** La app elegida, si sigue instalada y puede abrir fotos. */
    fun chosen(context: Context): String? {
        val pkg = prefs(context).getString(KEY, null) ?: return null
        val handles = context.packageManager.queryIntentActivities(Intent(Intent.ACTION_VIEW).setType("image/*").setPackage(pkg), 0)
        return pkg.takeIf { handles.isNotEmpty() }
    }

    /** Nombre visible de la app elegida, o null si aún no hay. */
    fun chosenLabel(context: Context): String? = chosen(context)?.let { pkg ->
        try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

    /** Olvida la app elegida: la próxima vez vuelve a preguntar. */
    fun forget(context: Context) = prefs(context).edit().remove(KEY).apply()

    internal fun remember(context: Context, pkg: String) {
        // El selector también ofrece "copiar" o "imprimir": solo se recuerda una app que abra fotos.
        if (pkg != context.packageName) {
            val handles = context.packageManager.queryIntentActivities(Intent(Intent.ACTION_VIEW).setType("image/*").setPackage(pkg), 0)
            if (handles.isNotEmpty()) prefs(context).edit().putString(KEY, pkg).apply()
        }
    }

    /** Devuelve false si no hay ninguna app que pueda abrirla. */
    suspend fun open(context: Context, uri: Uri): Boolean {
        // Las galerías entienden mejor la URI de MediaStore que la de una carpeta elegida (SAF).
        val target = withContext(Dispatchers.IO) {
            try {
                OriginalReplacer.resolve(context, uri)?.uri
            } catch (e: Exception) {
                null
            }
        } ?: uri
        chosen(context)?.let { pkg ->
            try {
                context.startActivity(viewIntent(target).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (e: ActivityNotFoundException) {
                forget(context)
            }
        }
        // Sin app elegida: el selector de Android, avisando de cuál se elige para recordarla.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        val chosenCallback = PendingIntent.getBroadcast(context, 0, Intent(context, GalleryChosenReceiver::class.java), flags)
        val chooser = Intent.createChooser(viewIntent(target), context.getString(R.string.open_in_gallery), chosenCallback.intentSender)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(chooser)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}

/** Recibe del selector de Android la app con la que el usuario ha abierto la foto. */
class GalleryChosenReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val component = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_CHOSEN_COMPONENT, ComponentName::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_CHOSEN_COMPONENT)
        }
        component?.packageName?.let { OpenInGallery.remember(context, it) }
    }
}
