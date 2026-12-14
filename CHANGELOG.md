# Changelog

All notable changes to Wallpaper Editor. Versions follow [Semantic Versioning](https://semver.org/):
1.0.**1** for fixes, 1.**1**.0 for new features or changes in behaviour.
[Español más abajo](#registro-de-cambios).

## v1.5.1 — 2026-12-14

- **Favorites that don't match the gallery** now only tells you which ones they are, with a thumbnail. Tap one to
  open it in your gallery and change its heart there yourself; the app no longer touches the gallery's favorites
  (some galleries keep their own and didn't show the change).
- **Open in gallery** (long-press a photo) remembers the app you choose the first time. You can change it in
  Settings › Photo tags › Open photos with.

## v1.5.0 — 2026-12-11

- **Favorites in sync with the gallery**: in Settings › Photo tags a row appears when the app's favorites and
  the gallery's don't match. From there you can mark them as favorites in the gallery (Android asks once for
  all of them), add here the ones that are only favorites in the gallery, or remove from the gallery's
  favorites the ones that aren't favorites here. Only the favorite mark changes; the photos are not modified.

## v1.4.0 — 2026-12-04

- **Tags of deleted photos are removed automatically**, whether you delete them in the app or in the
  phone's gallery. If the photo comes back within 30 days (undo, gallery trash), it gets its tags back.
- **Switching phones is safe**: only photos this phone has seen lose their tags, so tags restored from
  the backup or imported from the JSON wait for their photos. The list of seen photos is not backed up.
- **Manage tags** shows a button to remove the tags of photos that are no longer on the phone (for
  those deleted before this version), with confirmation.
- Nothing is removed without access to all photos, and on Windows tags are kept.

## v1.3.1 — 2026-11-20

- **See all** only closes when you drag it down from the top (handle or title), with the ✕, by
  tapping outside or with back. Scrolling the photos always scrolls, wherever the
  swipe starts.

## v1.3.0 — 2026-11-17

- **Clock preview closer to the real screen**: on the home screen, the page dots and a dock with the phone's
  default phone, messages, browser and camera apps (rounded icons) plus a sample folder; on the lock screen,
  the padlock and the phone and camera shortcuts.

## v1.2.1 — 2026-11-17

- **See all** no longer closes while scrolling the photos, even when the swipe starts between two
  of them. It closes from the top (handle or title), with the ✕, by tapping outside or with back.

## v1.2.0 — 2026-11-17

- **Detect text is back**: the healer finds signatures and text and removes them with on-device AI
  (MI-GAN with ML Kit), which works well for text. The AI stays only for that: by hand the healer
  fills from the surrounding texture (*Fill*), with the **Blend** and **Shuffle** brushes.
- Smaller download with the AI included: 46 MB instead of 62 MB (native libraries compressed).
- Windows, Android and iPhone always share the same version number.

## v1.1.0 — 2026-11-17

- **Much lighter app**: the Android APK goes from 62 MB to 12 MB.
- **AI healer removed**: its results were not good enough. The healer now always fills from the
  surrounding texture (the method formerly called *Classic*, now *Fill*), and the **Blend** and
  **Shuffle** brushes stay. Automatic text detection goes with it.
- The app no longer bundles the MI-GAN model, LiteRT or ML Kit.

## v1.0.0 — 2026-11-13

First stable version.

- **Editor**: frame to your screen resolution, crop, expand with a clean background or new texture,
  heal, Blend and Shuffle brushes, layers, filters, adjustments, curves, HDR, lens blur and
  selective brush. Save as a copy or replace the original keeping its date and folder position.
  See the edited photo full screen with the clock on top.
- **Tags**: tag photos and mark favourites, require or exclude tags, copy every photo with a tag
  into a new folder.
- **Live wallpaper**: folders or selected photos with their own schedules, filtered by tags;
  customisable double and triple tap, shuffle or sequential, automatic change, home or home + lock
  screen, and only dark photos at night. Undoable deletes, duplicates and photos that don't fit.
- **Clock widget**: fonts, sizes, date, 12/24 h, shadow and a colour that matches the wallpaper.
- **Settings**: English and Spanish, update notices, welcome guide and what's new after updating.
- **Windows**: the same editor and tags, and a desktop slideshow. **iPhone (test)**: the wallpaper
  part, with the Shortcuts app.
- Signed with the app's own key and licensed under GPL-3.0.

---

# Registro de cambios

Versiones con [Versionado Semántico](https://semver.org/lang/es/): 1.0.**1** para arreglos,
1.**1**.0 para funciones nuevas o cambios de comportamiento.

## v1.5.1 — 2026-12-14

- **Favoritas distintas de la galería** ahora solo te dice cuáles son, con su miniatura. Toca una para abrirla en tu
  galería y cambiar allí su corazón; la app ya no toca las favoritas de la galería (algunas guardan las suyas aparte
  y no enseñaban el cambio).
- **Abrir en la galería** (mantén pulsada una foto) recuerda la app que elijas la primera vez. Se cambia en
  Ajustes › Etiquetas de las fotos › Abrir fotos con.

## v1.5.0 — 2026-12-11

- **Favoritas iguales que en la galería**: en Ajustes › Etiquetas de las fotos sale una fila cuando las favoritas
  de la app y las de la galería no coinciden. Desde ahí puedes marcarlas como favoritas en la galería (Android
  pide confirmar una vez para todas), añadir aquí las que solo son favoritas en la galería o quitar de las
  favoritas de la galería las que aquí no lo son. Solo cambia la marca de favorita; las fotos no se tocan.

## v1.4.0 — 2026-12-04

- **Las etiquetas de las fotos borradas se quitan solas**, las borres desde la app o desde la galería
  del móvil. Si la foto vuelve antes de 30 días (deshacer, papelera de la galería), recupera sus etiquetas.
- **Cambiar de móvil es seguro**: solo pierden etiquetas las fotos que este móvil ha visto, así que las
  restauradas de la copia o importadas del JSON esperan a sus fotos. La lista de fotos vistas no va en la copia.
- **Gestionar etiquetas** tiene un botón para quitar las de fotos que ya no están en el móvil (las
  borradas antes de esta versión), con confirmación.
- Sin acceso a todas las fotos no se quita nada, y en Windows las etiquetas se quedan.

## v1.3.1 — 2026-11-20

- **Ver todas** solo se cierra arrastrándola hacia abajo desde arriba (barrita o título), con la ✕,
  tocando fuera o con atrás. Deslizar sobre las fotos siempre hace scroll, empiece donde
  empiece el gesto.

## v1.3.0 — 2026-11-17

- **Vista con el reloj más parecida a la pantalla real**: en el escritorio, los puntos de página y un dock con
  las apps predeterminadas del móvil de teléfono, mensajes, navegador y cámara (iconos redondeados) y una
  carpeta de ejemplo; en el bloqueo, el candado y los accesos de teléfono y cámara.

## v1.2.1 — 2026-11-17

- **Ver todas** ya no se cierra al deslizar las fotos, aunque el gesto empiece entre dos. Se cierra
  desde arriba (barrita o título), con la ✕, tocando fuera o con atrás.

## v1.2.0 — 2026-11-17

- **Vuelve Detectar texto**: el Corrector encuentra firmas y textos y los borra con IA en el móvil
  (MI-GAN con ML Kit), que con textos funciona bien. La IA queda solo para eso: a mano, el Corrector
  rellena con la textura de alrededor (*Rellenar*), con los pinceles **Mezclar** y **Revolver**.
- Descarga más ligera con la IA incluida: 46 MB en vez de 62 MB (librerías nativas comprimidas).
- Windows, Android e iPhone llevan siempre el mismo número de versión.

## v1.1.0 — 2026-11-17

- **App mucho más ligera**: el APK de Android pasa de 62 MB a 12 MB.
- **Se quita el Corrector con IA**: sus resultados no eran buenos. El Corrector rellena siempre con
  la textura de alrededor (el método que se llamaba *Clásico*, ahora *Rellenar*) y siguen los
  pinceles **Mezclar** y **Revolver**. Con él se va la detección automática de textos.
- La app ya no incluye el modelo MI-GAN, LiteRT ni ML Kit.

## v1.0.0 — 2026-11-13

Primera versión estable.

- **Editor**: encuadre a la resolución de tu pantalla, recortar, expandir con fondo limpio o
  textura nueva, Corrector, pinceles Mezclar y Revolver, capas, filtros, ajustes, curvas, HDR,
  desenfoque de lente y pincel selectivo. Guarda como copia o reemplaza el original conservando su
  fecha y posición en la carpeta. Mira la foto editada a pantalla completa con el reloj encima.
- **Etiquetas**: etiqueta tus fotos y marca favoritas, exige o excluye etiquetas, copia todas las
  fotos de una etiqueta a una carpeta nueva.
- **Fondo dinámico**: carpetas o fotos sueltas con su horario, filtradas por etiquetas; doble y
  triple toque personalizables, orden aleatorio o secuencial, cambio automático, escritorio o
  escritorio y bloqueo, y solo fotos oscuras de noche. Borrar se puede deshacer; busca repetidas y
  fotos que no encajan.
- **Widget de reloj**: fuentes, tamaños, fecha, 12/24 h, sombra y color que se adapta al fondo.
- **Ajustes**: inglés y español, aviso de versión nueva, guía de bienvenida y novedades al
  actualizar.
- **Windows**: el mismo editor y las etiquetas, y un pase de fotos en el escritorio. **iPhone
  (prueba)**: la parte de fondos, con la app Atajos.
- Firmada con la clave propia de la app y con licencia GPL-3.0.
