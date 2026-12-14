package com.wallpaperfit.app.ui.settings

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wallpaperfit.app.R
import com.wallpaperfit.app.storage.MediaCollections
import com.wallpaperfit.app.storage.OpenInGallery
import com.wallpaperfit.app.storage.PhotoTags
import com.wallpaperfit.app.ui.wallpapers.UriImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Compara las favoritas de la app (la etiqueta [PhotoTags.favoriteTag]) con las de la galería
 * (IS_FAVORITE de MediaStore, Android 11+) en las fotos que la app ve y enseña las que no
 * cuadran. Cada una se abre en la galería elegida ([OpenInGallery]) para cambiarla allí a mano:
 * la app no toca las favoritas de la galería.
 * En Windows no existe (otra versión, vacía).
 */
object GalleryFavorites {

    /** Una foto de la galería: su id en MediaStore, su nombre y si es favorita allí. */
    data class Photo(val id: Long, val name: String, val favorite: Boolean)

    /**
     * Diferencias, por nombre de archivo (como las etiquetas): [appOnly], favoritas aquí que no lo
     * son en la galería (con las fotos que habría que marcar allí); [galleryOnly], favoritas de la
     * galería sin la etiqueta aquí (con las fotos que lo son allí).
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

    fun uri(id: Long) = ContentUris.withAppendedId(MediaCollections.images, id)

}

/**
 * Aviso discreto en Ajustes > Etiquetas, solo si las favoritas de aquí y las de la galería no
 * coinciden. Tocarlo enseña esas fotos; cada una se abre en la galería para tocar su corazón.
 */
@Composable
fun GalleryFavoritesRow(tags: PhotoTags, snackbar: SnackbarHostState) {
    if (!GalleryFavorites.supported) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tagged by tags.tags.collectAsStateWithLifecycle()
    // Se vuelve a mirar al volver a la app (al volver de la galería, por ejemplo).
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val favoriteTag = tags.favoriteTag
    var mismatch by remember { mutableStateOf<GalleryFavorites.Mismatch?>(null) }
    LaunchedEffect(tagged, refresh) {
        val photos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) GalleryFavorites.photos(context) else emptyList()
        mismatch = GalleryFavorites.compare(tagged.filterValues { favoriteTag in it }.keys, photos)
    }
    var open by remember { mutableStateOf(false) }
    val diff = mismatch ?: return
    if (diff.isEmpty) return

    val appCount = diff.appOnly.size
    val galleryCount = diff.galleryOnly.size
    val parts = listOfNotNull(
        appCount.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.favorites_sync_app_only, it, it) },
        galleryCount.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.favorites_sync_gallery_only, it, it) },
    )
    LinkRow(Icons.Outlined.SyncProblem, stringResource(R.string.favorites_sync_title), parts.joinToString(" · ")) { open = true }

    if (!open) return
    fun show(id: Long) {
        scope.launch {
            if (!OpenInGallery.open(context, GalleryFavorites.uri(id))) snackbar.showSnackbar(context.getString(R.string.favorites_sync_failed))
        }
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.favorites_sync_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
            ) {
                Text(
                    stringResource(R.string.favorites_sync_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (appCount > 0) {
                    Header(pluralStringResource(R.plurals.favorites_sync_mark, appCount, appCount))
                    diff.appOnly.values.forEach { ids -> PhotoRow(ids.first()) { show(ids.first()) } }
                }
                if (galleryCount > 0) {
                    Header(pluralStringResource(R.plurals.favorites_sync_unmark, galleryCount, galleryCount))
                    diff.galleryOnly.values.forEach { ids -> PhotoRow(ids.first()) { show(ids.first()) } }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_close)) } },
    )
}

@Composable
private fun Header(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
}

/** Miniatura de la foto y «Abrir en la galería». */
@Composable
private fun PhotoRow(id: Long, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(4.dp),
    ) {
        UriImage(GalleryFavorites.uri(id).toString(), Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)), side = 160)
        Text(stringResource(R.string.favorites_sync_open), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
    }
}

/** Ajustes > Etiquetas: con qué app se abren las fotos. Tocarla la olvida y se vuelve a preguntar. */
@Composable
fun OpenWithRow(snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val label = remember(refresh) { OpenInGallery.chosenLabel(context) }
    LinkRow(
        Icons.AutoMirrored.Outlined.OpenInNew,
        stringResource(R.string.open_with_title),
        label?.let { stringResource(R.string.open_with_chosen, it) } ?: stringResource(R.string.open_with_none),
    ) {
        if (label != null) {
            OpenInGallery.forget(context)
            refresh++
            scope.launch { snackbar.showSnackbar(context.getString(R.string.open_with_forgotten)) }
        } else {
            scope.launch { snackbar.showSnackbar(context.getString(R.string.open_with_none)) }
        }
    }
}
