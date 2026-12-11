package com.wallpaperfit.app.ui.settings

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wallpaperfit.app.R
import com.wallpaperfit.app.storage.MediaCollections
import com.wallpaperfit.app.storage.PhotoTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Compara las favoritas de la app (la etiqueta [PhotoTags.favoriteTag]) con las de la galería
 * (IS_FAVORITE de MediaStore, Android 11+) en las fotos que la app ve, y ofrece igualarlas. Solo
 * cambia la marca de favorita: las fotos no se tocan. En Windows no existe (otra versión, vacía).
 */
object GalleryFavorites {

    /** Una foto de la galería: su id en MediaStore, su nombre y si es favorita allí. */
    data class Photo(val id: Long, val name: String, val favorite: Boolean)

    /**
     * Diferencias, por nombre de archivo (como las etiquetas): [appOnly], favoritas aquí que no lo
     * son en la galería (con las fotos que habría que marcar allí); [galleryOnly], favoritas de la
     * galería sin la etiqueta aquí (con las fotos que habría que desmarcar allí).
     */
    data class Mismatch(val appOnly: Map<String, List<Long>>, val galleryOnly: Map<String, List<Long>>) {
        val isEmpty: Boolean get() = appOnly.isEmpty() && galleryOnly.isEmpty()
    }

    /**
     * Si hay copias con el mismo nombre, el nombre cuenta como favorito en la galería si lo es
     * alguna. Las favoritas de la app que no están en la galería no cuentan (no se pueden marcar).
     */
    fun compare(appFavorites: Set<String>, photos: List<Photo>): Mismatch {
        val byName = photos.groupBy { it.name }
        val appOnly = byName.filter { (name, list) -> name in appFavorites && list.none { it.favorite } }
            .mapValues { (_, list) -> list.map { it.id } }
        val galleryOnly = byName.filter { (name, list) -> name !in appFavorites && list.any { it.favorite } }
            .mapValues { (_, list) -> list.filter { it.favorite }.map { it.id } }
        return Mismatch(appOnly, galleryOnly)
    }

    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    /** Fotos de la galería con su marca de favorita. Vacío sin permiso. */
    @RequiresApi(Build.VERSION_CODES.R)
    suspend fun photos(context: Context): List<Photo> = withContext(Dispatchers.IO) {
        val found = ArrayList<Photo>()
        try {
            context.contentResolver.query(
                MediaCollections.images,
                arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.MediaColumns.IS_FAVORITE),
                null,
                null,
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1) ?: continue
                    found += Photo(cursor.getLong(0), name, cursor.getInt(2) != 0)
                }
            }
        } catch (e: Exception) {
            // Sin permiso de fotos no hay nada que comparar.
        }
        found
    }

    /** Petición del sistema (con su propia confirmación) para marcar o desmarcar [ids] como favoritas. */
    @RequiresApi(Build.VERSION_CODES.R)
    fun request(context: Context, ids: Collection<Long>, favorite: Boolean) = try {
        // Siempre sobre la colección de imágenes: la petición rechaza las URI genéricas ".../file/ID".
        val uris = ids.map { ContentUris.withAppendedId(MediaCollections.images, it) }
        MediaStore.createFavoriteRequest(context.contentResolver, uris, favorite).intentSender
    } catch (e: Exception) {
        null
    }
}

/**
 * Aviso discreto en Ajustes > Etiquetas, solo si las favoritas de aquí y las de la galería no
 * coinciden. Tocarlo abre las formas de igualarlas.
 */
@Composable
fun GalleryFavoritesRow(tags: PhotoTags, snackbar: SnackbarHostState) {
    if (!GalleryFavorites.supported) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tagged by tags.tags.collectAsStateWithLifecycle()
    // Se vuelve a mirar al volver a la app (puede que se hayan cambiado en la galería).
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val favoriteTag = tags.favoriteTag
    val mismatch by produceState<GalleryFavorites.Mismatch?>(null, tagged, refresh) {
        val photos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) GalleryFavorites.photos(context) else emptyList()
        value = GalleryFavorites.compare(tagged.filterValues { favoriteTag in it }.keys, photos)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) scope.launch { snackbar.showSnackbar(context.getString(R.string.favorites_sync_done)) }
        refresh++
    }
    var open by remember { mutableStateOf(false) }
    val diff = mismatch ?: return
    if (diff.isEmpty) return

    val parts = listOfNotNull(
        diff.appOnly.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.favorites_sync_app_only, it, it) },
        diff.galleryOnly.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.favorites_sync_gallery_only, it, it) },
    )
    LinkRow(Icons.Outlined.SyncProblem, stringResource(R.string.favorites_sync_title), parts.joinToString(" · ")) { open = true }

    if (!open) return
    fun ask(ids: Collection<Long>, favorite: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val sender = GalleryFavorites.request(context, ids, favorite)
        if (sender != null) {
            launcher.launch(IntentSenderRequest.Builder(sender).build())
        } else {
            scope.launch { snackbar.showSnackbar(context.getString(R.string.favorites_sync_failed)) }
        }
        open = false
    }
    val appCount = diff.appOnly.size
    val galleryCount = diff.galleryOnly.size
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.favorites_sync_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.favorites_sync_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (appCount > 0) {
                    TextButton(onClick = { ask(diff.appOnly.values.flatten(), favorite = true) }) {
                        Text(pluralStringResource(R.plurals.favorites_sync_mark, appCount, appCount))
                    }
                }
                if (galleryCount > 0) {
                    TextButton(
                        onClick = {
                            diff.galleryOnly.keys.forEach { name -> tags.set(name, tags.of(name) + favoriteTag) }
                            open = false
                            scope.launch { snackbar.showSnackbar(context.getString(R.string.favorites_sync_imported, galleryCount)) }
                        },
                    ) {
                        Text(pluralStringResource(R.plurals.favorites_sync_import, galleryCount, galleryCount))
                    }
                    TextButton(onClick = { ask(diff.galleryOnly.values.flatten(), favorite = false) }) {
                        Text(pluralStringResource(R.plurals.favorites_sync_unmark, galleryCount, galleryCount))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_close)) } },
    )
}
