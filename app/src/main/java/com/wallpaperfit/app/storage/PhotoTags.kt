package com.wallpaperfit.app.storage

import com.wallpaperfit.app.R
import android.provider.DocumentsContract
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.text.Normalizer

/**
 * Etiquetas de las fotos ("ghibli", "series", "one piece"…), para buscarlas en el selector y
 * usarlas como fuente del fondo dinámico. Se guardan en la app, sin tocar las fotos, por nombre de
 * archivo: el nombre no cambia al reinstalar ni al pasar las fotos a otro móvil, así que entran en
 * la copia de seguridad y se pueden exportar e importar como JSON ({"foto.jpg": ["etiqueta"]}).
 *
 * Las de las fotos que se borran (desde la app o desde la galería) se quitan solas ([prune]), pero
 * solo las de fotos que este móvil ha visto: en un móvil nuevo, las etiquetas restauradas o
 * importadas esperan a que lleguen sus fotos. Lo quitado se guarda 30 días por si la foto vuelve
 * (deshacer, sacarla de la papelera de la galería).
 */
class PhotoTags private constructor(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    /** Lo que es solo de este móvil (no va en la copia de seguridad): fotos vistas y etiquetas quitadas. */
    private val device = context.getSharedPreferences(DEVICE_PREFERENCES, Context.MODE_PRIVATE)

    private val _tags = MutableStateFlow(read())

    /** Etiquetas de cada foto, por nombre de archivo. */
    val tags: StateFlow<Map<String, Set<String>>> = _tags.asStateFlow()

    private val _created = MutableStateFlow(readCreated())

    /** Etiquetas creadas a mano: existen aunque aún no las tenga ninguna foto. */
    val created: StateFlow<Set<String>> = _created.asStateFlow()

    fun of(name: String): Set<String> = _tags.value[name].orEmpty()

    /**
     * Todas las etiquetas con cuántas fotos tiene cada una, la más usada primero (las creadas sin
     * fotos, con 0). Con [present] ([presentNames]) cuenta las fotos que existen de verdad: las
     * etiquetas se guardan por nombre, y una foto borrada sigue en la lista.
     */
    fun all(present: Map<String, Int>? = null): List<Pair<String, Int>> {
        val used = if (present == null) counts(_tags.value.values) else countsIn(_tags.value, present)
        val known = used.mapTo(HashSet()) { it.first }
        return used + _created.value.filter { it !in known }.sorted().map { it to 0 }
    }

    /** Crea una etiqueta sin fotos. Si ya hay una igual (sin mirar mayúsculas ni tildes), no hace nada. */
    @Synchronized
    fun create(tag: String) {
        val clean = clean(tag)
        val wanted = fold(clean)
        if (clean.isEmpty() || all().any { fold(it.first) == wanted }) return
        saveCreated(_created.value + clean)
    }

    @Synchronized
    fun set(name: String, tags: Set<String>) {
        val clean = tags.map(::clean).filter { it.isNotEmpty() }.toSortedSet()
        save(if (clean.isEmpty()) _tags.value - name else _tags.value + (name to clean))
        if (clean.isNotEmpty()) markSeen(setOf(name)) // se está etiquetando aquí: la foto está en este móvil
    }

    /**
     * Quita las etiquetas de las fotos que este móvil ha visto y ya no están en [present] (todas las
     * fotos de la galería, por nombre), y devuelve las de las que han vuelto. Devuelve cuántas fotos
     * han perdido sus etiquetas.
     */
    @Synchronized
    fun prune(present: Map<String, Int>, now: Long = System.currentTimeMillis()): Int {
        val before = Pruned(_tags.value, readSeen(), readGone())
        val after = pruned(before, present, now)
        if (after.tags != before.tags) save(after.tags)
        if (after.seen != before.seen) device.edit().putString(KEY_SEEN, JSONArray(after.seen.sorted()).toString()).apply()
        if (after.gone != before.gone) saveGone(after.gone)
        return before.tags.keys.count { it !in after.tags }
    }

    /** Fotos con etiquetas que no están en [present], aunque este móvil no las haya visto nunca. */
    fun missing(present: Map<String, Int>): Set<String> = _tags.value.keys.filterTo(HashSet()) { (present[it] ?: 0) == 0 }

    /** Quita a mano las etiquetas de [names] (se guardan 30 días por si las fotos vuelven). Devuelve cuántas. */
    @Synchronized
    fun forget(names: Set<String>, now: Long = System.currentTimeMillis()): Int {
        val gone = _tags.value.filterKeys { it in names }
        if (gone.isEmpty()) return 0
        saveGone(readGone() + gone.mapValues { Gone(it.value, now) })
        save(_tags.value - gone.keys)
        return gone.size
    }

    private fun markSeen(names: Set<String>) {
        val seen = readSeen()
        if (!seen.containsAll(names)) device.edit().putString(KEY_SEEN, JSONArray((seen + names).sorted()).toString()).apply()
    }

    private fun readSeen(): Set<String> = try {
        readTags(JSONArray(device.getString(KEY_SEEN, "[]")))
    } catch (e: Exception) {
        emptySet()
    }

    private fun readGone(): Map<String, Gone> = try {
        val json = JSONObject(device.getString(KEY_GONE, "{}") ?: "{}")
        json.keys().asSequence().associateWith { name ->
            val entry = json.getJSONObject(name)
            Gone(readTags(entry.getJSONArray("t")), entry.getLong("d"))
        }
    } catch (e: Exception) {
        emptyMap()
    }

    private fun saveGone(value: Map<String, Gone>) {
        val json = JSONObject()
        value.toSortedMap().forEach { (name, gone) -> json.put(name, JSONObject().put("t", JSONArray(gone.tags.toList())).put("d", gone.at)) }
        device.edit().putString(KEY_GONE, json.toString()).apply()
    }

    /** Etiqueta de las favoritas ("favoritas" o "favorites", según el idioma de la app). */
    val favoriteTag: String get() = clean(context.getString(R.string.tag_favorites))

    /** Cambia el nombre de una etiqueta en todas sus fotos (si ya existe [new], se juntan). */
    @Synchronized
    fun rename(old: String, new: String) {
        val clean = clean(new)
        if (clean.isEmpty() || clean == old) return
        if (old in _created.value) saveCreated(_created.value - old + clean)
        save(_tags.value.mapValues { (_, set) -> if (old in set) (set - old + clean).toSortedSet() else set })
    }

    /** Quita una etiqueta de todas las fotos. */
    @Synchronized
    fun delete(tag: String) {
        if (tag in _created.value) saveCreated(_created.value - tag)
        save(_tags.value.mapValues { (_, set) -> set - tag }.filterValues { it.isNotEmpty() })
    }

    /** La copia guardada de una foto se queda con sus etiquetas. */
    @Synchronized
    fun copy(from: String, to: String) {
        val tags = of(from)
        if (tags.isNotEmpty()) {
            save(_tags.value + (to to (of(to) + tags).toSortedSet()))
            markSeen(setOf(to))
        }
    }

    /**
     * Fotos sin etiquetas de las carpetas donde ya hay alguna etiquetada (las nuevas que faltan
     * por etiquetar), de la más reciente a la más antigua.
     */
    suspend fun untagged(): List<Uri> = withContext(Dispatchers.IO) {
        val collection = MediaCollections.images
        val rows = ArrayList<Triple<Uri, String, String?>>()
        try {
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.BUCKET_ID),
                null,
                null,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1) ?: continue
                    rows += Triple(ContentUris.withAppendedId(collection, cursor.getLong(0)), name, cursor.getString(2))
                }
            }
        } catch (e: Exception) {
            // Sin permiso de fotos no hay nada que buscar.
        }
        val tagged = _tags.value
        val buckets = rows.filter { it.second in tagged }.mapTo(HashSet()) { it.third }
        rows.filter { it.third in buckets && it.second !in tagged }.map { it.first }
    }

    /** Fotos con la etiqueta exacta [tag] (fuente "etiqueta" del fondo dinámico). */
    fun withTag(tag: String): Set<String> = _tags.value.filterValues { tag in it }.keys

    /** Añade las etiquetas de un JSON exportado; las fotos que ya tenían etiquetas las sustituyen. Devuelve cuántas fotos. */
    @Synchronized
    fun import(input: InputStream): Int {
        val json = JSONObject(input.bufferedReader().use { it.readText() })
        readTags(json.optJSONArray(JSON_CREATED)).forEach(::create)
        val imported = json.keys().asSequence().filter { it != JSON_CREATED }.associateWith { name ->
            val array = json.optJSONArray(name) ?: JSONArray()
            (0 until array.length()).map { clean(array.getString(it)) }.filter { it.isNotEmpty() }.toSortedSet()
        }.filterValues { it.isNotEmpty() }
        save(_tags.value + imported)
        return imported.size
    }

    fun export(output: OutputStream) {
        output.bufferedWriter().use {
            val json = toJson(_tags.value)
            if (_created.value.isNotEmpty()) json.put(JSON_CREATED, JSONArray(_created.value.toList()))
            it.write(json.toString(2))
        }
    }

    private fun saveCreated(value: Set<String>) {
        _created.value = value
        prefs.edit().putString(KEY_CREATED, JSONArray(value.toList()).toString()).apply()
    }

    private fun readCreated(): Set<String> = try {
        readTags(JSONArray(prefs.getString(KEY_CREATED, "[]")))
    } catch (e: Exception) {
        emptySet()
    }

    private fun readTags(array: JSONArray?): Set<String> =
        if (array == null) emptySet() else (0 until array.length()).mapTo(sortedSetOf()) { array.getString(it) }

    private fun save(value: Map<String, Set<String>>) {
        _tags.value = value
        prefs.edit().putString(KEY_TAGS, toJson(value).toString()).apply()
    }

    private fun toJson(value: Map<String, Set<String>>) = JSONObject().apply {
        value.toSortedMap().forEach { (name, tags) -> put(name, JSONArray(tags.toList())) }
    }

    private fun read(): Map<String, Set<String>> = try {
        val json = JSONObject(prefs.getString(KEY_TAGS, "{}") ?: "{}")
        json.keys().asSequence().associateWith { name ->
            val array = json.getJSONArray(name)
            (0 until array.length()).map { array.getString(it) }.toSortedSet() as Set<String>
        }
    } catch (e: Exception) {
        emptyMap()
    }

    /**
     * Nombre de archivo de cada foto del pase. El de las fotos de carpetas sale del propio
     * documento ("primary:Pictures/Fondos/foto.jpg") sin consultar nada; el resto se pregunta.
     */
    suspend fun namesOf(uris: List<String>): Map<String, String> = withContext(Dispatchers.IO) { queryNames(uris) }

    /** Como [namesOf], en el hilo que llama (que no debe ser el principal). */
    fun queryNames(uris: List<String>): Map<String, String> =
        uris.mapNotNull { uri ->
            val parsed = Uri.parse(uri)
            // Solo los de carpetas llevan la ruta en el identificador (los del selector, "image:123").
            val name = if (parsed.authority == EXTERNAL_STORAGE_DOCUMENTS) {
                DocumentsContract.getDocumentId(parsed).substringAfterLast('/').substringAfterLast(':')
            } else {
                queryName(parsed)
            }
            name?.let { uri to it }
        }.toMap()

    /** Nombre de archivo de una foto (el de MediaStore o el del documento). */
    suspend fun nameOf(uri: Uri): String? = withContext(Dispatchers.IO) { queryName(uri) }

    private fun queryName(uri: Uri): String? =
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }

    /**
     * Cuántas fotos de la galería hay con cada nombre (copias en otra carpeta, una más). Vacío sin
     * permiso. De paso quita las etiquetas de las fotos borradas ([prune]) si se ven todas las fotos.
     */
    suspend fun presentNames(): Map<String, Int> = withContext(Dispatchers.IO) {
        val found = HashMap<String, Int>()
        val read = try {
            context.contentResolver.query(MediaCollections.images, arrayOf(MediaStore.Images.Media.DISPLAY_NAME), null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) cursor.getString(0)?.let { found[it] = (found[it] ?: 0) + 1 }
                true
            } ?: false
        } catch (e: Exception) {
            false // Sin permiso de fotos no hay nada que contar.
        }
        // Sin leer la galería entera (sin permiso, acceso parcial, error) no se quita nada: las
        // fotos que no se ven parecerían borradas.
        if (read && found.isNotEmpty() && TagPruning.ENABLED && TagPruning.fullAccess(context)) prune(found)
        found
    }

    /** Fotos de la galería que pasan el filtro, también las que no tienen etiquetas, la más reciente primero. */
    suspend fun photosMatching(filter: TagFilter, query: String): List<Uri> = withContext(Dispatchers.IO) {
        val collection = MediaCollections.images
        val tagged = _tags.value
        val found = ArrayList<Uri>()
        try {
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME),
                null,
                null,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (matches(tagged[cursor.getString(1)].orEmpty(), filter, query)) found += ContentUris.withAppendedId(collection, cursor.getLong(0))
                }
            }
        } catch (e: Exception) {
            // Sin permiso de fotos no hay nada que buscar.
        }
        found
    }

    /**
     * Fotos de la galería cuyos nombres están en [names], de la más reciente a la más antigua.
     * Si hay varias con el mismo nombre (copias), salen todas.
     */
    fun queryNamed(names: Set<String>): List<Uri> {
        if (names.isEmpty()) return emptyList()
        val collection = MediaCollections.images
        val found = ArrayList<Uri>()
        try {
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME),
                null,
                null,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(1) in names) found += ContentUris.withAppendedId(collection, cursor.getLong(0))
                }
            }
        } catch (e: Exception) {
            // Sin permiso de fotos no hay nada que buscar.
        }
        return found
    }

    /** Etiquetas de una foto borrada y cuándo se quitaron. */
    data class Gone(val tags: Set<String>, val at: Long)

    /** Etiquetas por foto, fotos vistas en este móvil y etiquetas quitadas. */
    data class Pruned(val tags: Map<String, Set<String>>, val seen: Set<String>, val gone: Map<String, Gone>)

    companion object {
        /**
         * Nombre de la carpeta para copiar las fotos de una etiqueta: la etiqueta con la primera letra
         * en mayúscula, sin separadores de carpeta ni ".." (una etiqueta importada no puede hacer que
         * la copia acabe fuera de Imágenes).
         */
        fun folderName(tag: String): String =
            tag.replace(Regex("""[\\/:*?"<>|]"""), "_").replace("..", "_").trim().trim('.')
                .ifEmpty { "_" }.replaceFirstChar { it.uppercase() }

        private const val PREFERENCES = "photo_tags"

        /** Fuera de la copia de seguridad (backup_rules / data_extraction_rules solo incluyen [PREFERENCES]). */
        private const val DEVICE_PREFERENCES = "photo_tags_device"
        private const val KEY_SEEN = "seen"
        private const val KEY_GONE = "gone"

        /** Cuánto se guardan las etiquetas de una foto borrada por si vuelve (lo que dura la papelera). */
        const val KEEP_GONE_MS = 30L * 24 * 60 * 60 * 1000
        private const val KEY_TAGS = "tags"
        private const val KEY_CREATED = "created"
        private const val EXTERNAL_STORAGE_DOCUMENTS = "com.android.externalstorage.documents"

        /** Clave de las etiquetas sin fotos en el JSON exportado (ninguna foto se llama así). */
        private const val JSON_CREATED = "#created"

        /**
         * Limpieza de [state] con las fotos que hay ([present]): las fotos con etiquetas que están
         * pasan a vistas; las vistas que ya no están pierden sus etiquetas (a [Pruned.gone]); las que
         * vuelven antes de [KEEP_GONE_MS] las recuperan. Las que este móvil nunca ha visto (etiquetas
         * restauradas o importadas de otro móvil) no se tocan.
         */
        fun pruned(state: Pruned, present: Map<String, Int>, now: Long): Pruned {
            val here = { name: String -> (present[name] ?: 0) > 0 }
            val tags = state.tags.toMutableMap()
            val gone = state.gone.filterValues { now - it.at < KEEP_GONE_MS }.toMutableMap()
            for (name in gone.keys.filter(here)) {
                val back = gone.remove(name)!!.tags
                tags[name] = (tags[name].orEmpty() + back).toSortedSet()
            }
            val seen = state.seen.filterTo(HashSet()) { it in tags }
            for ((name, set) in tags.entries.toList()) {
                when {
                    here(name) -> seen += name
                    name in seen -> {
                        gone[name] = Gone(set, now)
                        tags.remove(name)
                        seen.remove(name)
                    }
                }
            }
            return Pruned(tags, seen, gone)
        }

        /** Etiqueta guardada: en minúsculas y sin espacios de más. */
        fun clean(tag: String): String = tag.trim().replace(Regex("\\s+"), " ").lowercase()

        /**
         * Filtro de varias etiquetas a la vez: la foto tiene todas las de [selected], ninguna de
         * [excluded] y, si hay texto, alguna etiqueta que lo contiene.
         */
        fun matches(photoTags: Set<String>, selected: Set<String>, query: String, excluded: Set<String> = emptySet()): Boolean {
            if (!photoTags.containsAll(selected) || photoTags.any { it in excluded }) return false
            val wanted = fold(query)
            return wanted.isEmpty() || photoTags.any { fold(it).contains(wanted) }
        }

        fun matches(photoTags: Set<String>, filter: TagFilter, query: String): Boolean =
            matches(photoTags, filter.included, query, filter.excluded)

        /**
         * Etiquetas de [tags] (por nombre de foto) con cuántas fotos reales tiene cada una según
         * [present], la más usada primero. Las que no tienen ninguna salen con 0.
         */
        fun countsIn(tags: Map<String, Set<String>>, present: Map<String, Int>): List<Pair<String, Int>> {
            val found = HashMap<String, Int>()
            for ((name, set) in tags) {
                val photos = present[name] ?: 0
                for (tag in set) found[tag] = (found[tag] ?: 0) + photos
            }
            return found.toList().sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
        }

        /** Etiquetas de unas fotos con cuántas tiene cada una, la más usada primero. */
        fun counts(sets: Collection<Set<String>>): List<Pair<String, Int>> = sets.flatten()
            .groupingBy { it }.eachCount()
            .toList()
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })

        /**
         * Etiquetas que ofrecer al filtrar: las marcadas y excluidas primero y siempre, aunque ya no
         * quede ninguna foto con ellas (si no, no habría forma de desmarcarlas).
         */
        fun selectedFirst(counts: List<Pair<String, Int>>, selected: Set<String>, excluded: Set<String> = emptySet()): List<Pair<String, Int>> {
            val byTag = counts.toMap()
            return (selected.sorted() + excluded.sorted()).map { it to (byTag[it] ?: 0) } +
                counts.filter { it.first !in selected && it.first !in excluded }
        }

        /** Para comparar sin mayúsculas ni tildes ("Animación" = "animacion"). */
        fun fold(text: String): String =
            Normalizer.normalize(clean(text), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

        @Volatile
        private var instance: PhotoTags? = null

        fun get(context: Context): PhotoTags =
            instance ?: synchronized(this) { instance ?: PhotoTags(context.applicationContext).also { instance = it } }
    }
}
