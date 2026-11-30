package com.melodia.app.ui.options

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.melodia.app.R
import com.melodia.app.Str
import com.melodia.app.ui.components.accentColor
import com.melodia.app.ui.theme.ink

/**
 * Lo nuevo de cada versión, de forma simplificada: solo lo que cambió o se agregó. Lo que se agregó y
 * luego se quitó no aparece. Las versiones de solo correcciones van juntas con la anterior.
 */
private class Release(val version: String, val es: List<String>, val en: List<String>)

private val RELEASES = listOf(
    Release(
        "2.11.0 – 2.11.1",
        listOf(
            "Ecualizador: cada punto tiene modo de mezcla, como las capas de Photoshop (Sumar, Restar, Multiplicar, Encima, Máximo y Mínimo), con opacidad y orden de capa.",
            "Nuevo modo Pluma: dibuja la línea del sonido como en Illustrator, con puntos de esquina, suaves o libres y manijas para curvarla.",
            "Las curvas que no se pueden hacer con filtros simples se imitan con 18 filtros ajustados automáticamente; la curva real se ve punteada.",
            "Los perfiles, el ecualizador global y la copia de seguridad guardan los modos nuevos.",
            "Ecualizador global: la música de Luna ya no se queda sin ecualizar en equipos como el FiiO M21. Mientras suena Luna se usa su propio ecualizador y el global se pausa; al pausar, vuelve a actuar en las demás apps."
        ),
        listOf(
            "Equalizer: each point has a blend mode, like Photoshop layers (Add, Subtract, Multiply, Over, Max and Min), with opacity and layer order.",
            "New Pen mode: draw the sound line like in Illustrator, with corner, smooth or free points and handles to curve it.",
            "Curves that simple filters can't make are recreated with 18 automatically fitted filters; the real curve is shown dotted.",
            "Profiles, the global equalizer and backups keep the new modes.",
            "Global equalizer: Luna\'s music no longer loses its EQ on devices like the FiiO M21. While Luna plays it uses its own equalizer and the global one pauses; when you pause, it works on other apps again."
        )
    ),
    Release(
        "2.10.0 – 2.10.6",
        listOf(
            "Letras: nuevo botón junto a la luna. La letra aparece sobre la carátula, sigue a la canción sola y la línea actual crece mientras suena; el resto del reproductor se atenúa.",
            "Toca una línea para saltar a ese momento. Si deslizas, el seguimiento se pausa y vuelve solo a los 3 s.",
            "Letra completa: amplía la letra hasta la línea de tiempo, con ajuste fino de ±0,5 s por canción.",
            "Lee archivos .lrc junto a la canción, la letra guardada dentro del archivo (MP3, FLAC, M4A) y la de Navidrome.",
            "Las letras flotan sin recuadro: una sombra suave sin bordes y la carátula se difumina detrás. Al ampliarlas, todo el reproductor se oscurece un poco.",
            "Transición de las letras más suave (sin cuadros) y botones de luna y letras centrados juntos bajo la onda.",
            "Al abrir o cerrar el reproductor con las letras activas, la carátula y las letras aparecen y se van poco a poco con él, sin cuadros ni cortes.",
            "Con letras, la carátula se disuelve por completo (primero se desenfoca y luego se desvanece), también al minimizar el reproductor: ya no queda un cuadro flotando.",
            "Nueva animación de las letras: nacen de un punto en el centro de la carátula y se expanden en círculo, con borde difuso, hasta llenar el reproductor. Al minimizar, bajan con la carátula y se desvanecen con el resto.",
            "El oscurecido de las letras va dentro del reproductor: al minimizar baja y se encoge con él, sin franjas ni bordes."
        ),
        listOf(
            "Lyrics: new button next to the moon. Lyrics appear over the artwork, follow the song by themselves and the current line grows as it plays; the rest of the player dims.",
            "Tap a line to jump there. If you scroll, following pauses and comes back after 3 s.",
            "Full lyrics: expands the lyrics down to the timeline, with ±0.5 s fine-tuning per song.",
            "Reads .lrc files next to the song, lyrics stored inside the file (MP3, FLAC, M4A) and Navidrome lyrics.",
            "Lyrics float with no box: a soft edgeless shadow and the artwork blurs behind them. When expanded, the whole player dims slightly.",
            "Smoother lyrics transition (no boxes) and moon and lyrics buttons centred together under the waveform.",
            "Opening or closing the player with lyrics on, the artwork and lyrics fade in and out gradually with it, with no boxes or cuts.",
            "With lyrics on, the artwork fully dissolves (first blurs, then fades), also when minimizing the player: no more floating box.",
            "New lyrics animation: they grow from a point in the centre of the artwork in a soft-edged circle until they fill the player. When minimizing, they move down with the artwork and fade with the rest.",
            "The lyrics dimming is part of the player: when minimizing it moves down and shrinks with it, with no strips or edges."
        )
    ),
    Release(
        "2.9.0 – 2.9.1",
        listOf(
            "Ocultar canciones, álbumes, artistas y carpetas: mantenlos presionados y elige \"Ocultar\". Dejan de aparecer en la biblioteca, Inicio, búsquedas y mezclas, sin borrar nada.",
            "Nuevo apartado Ajustes → Ocultos para ver todo lo oculto y volver a mostrarlo (uno por uno o todo).",
            "La copia de seguridad ahora también guarda lo oculto, el historial de escuchas y el modo DAP. Nunca incluye contraseñas ni datos de conexión.",
            "Los álbumes se ordenan por su número de disco y pista (metadatos), no alfabéticamente. También en la música del servidor y dentro de las carpetas."
        ),
        listOf(
            "Hide songs, albums, artists and folders: long-press them and choose \"Hide\". They disappear from the library, Home, search and shuffles, without deleting anything.",
            "New Settings → Hidden section to see everything hidden and show it again (one by one or all at once).",
            "Backups now also include hidden items, listening history and DAP mode. They never include passwords or connection details.",
            "Albums are ordered by their disc and track number (metadata), not alphabetically. Also for server music and inside folders."
        )
    ),
    Release(
        "2.8.1",
        listOf(
            "Notificación del ecualizador global siempre visible en la barra de estado; solo se quita con la ✕ (que también lo apaga).",
            "Música del servidor: menos cortes. La onda ya no le quita conexión al audio y, tras un corte por red lenta, se junta más colchón antes de seguir.",
            "Saltar a la mitad de una canción de la nube (también con el Modo Luna) carga mucho más rápido.",
            "Onda mucho más rápida, sobre todo en DAPs: se analizan 96 trozos cortos en lugar de la canción entera.",
            "La marca de carga ya no aparece en canciones que ya están completas en el teléfono.",
            "Mezclar toda la biblioteca: la cola ya no se limita a 400 canciones.",
            "Pantallas bajas (DAPs de 720p): carátula más grande en el reproductor."
        ),
        listOf(
            "Global equalizer notification always visible in the status bar; it only goes away with the ✕ (which also turns it off).",
            "Server music: fewer dropouts. The waveform no longer takes bandwidth from the audio and, after a slow-network gap, a bigger buffer is built before resuming.",
            "Jumping to the middle of a cloud song (also with Luna mode) loads much faster.",
            "Much faster waveform, especially on DAPs: 96 short slices are analysed instead of the whole song.",
            "The loading mark no longer shows on songs that are already fully stored on the phone.",
            "Shuffle the whole library: the queue is no longer capped at 400 songs.",
            "Short screens (720p DAPs): bigger cover in the player."
        )
    ),
    Release(
        "2.8.0",
        listOf(
            "Modo DAP (bit-perfect) en Ajustes: apaga los efectos propios para que el audio salga sin procesar hacia el DAC.",
            "Pensado para DAPs: los efectos apagados ya no pasan por la cadena de audio y, si alguno falla, la música sigue sin él.",
            "Menos batería y calor: con la pantalla apagada se detienen las animaciones y los gestos de Inicio.",
            "Botones físicos de reproducción: despiertan la música incluso con la app cerrada."
        ),
        listOf(
            "DAP mode (bit-perfect) in Settings: turns off the app's own effects so audio goes out unprocessed to the DAC.",
            "Made for DAPs: idle effects no longer sit in the audio chain and, if one fails, the music keeps playing without it.",
            "Less battery and heat: with the screen off, animations and Home gestures stop.",
            "Physical playback buttons: they wake the music even with the app closed."
        )
    ),
    Release(
        "2.7.2",
        listOf(
            "Last.fm en Inicio carga mucho más rápido, muestra al instante lo último que vio y reintenta solo si falla.",
            "Inicio con vida: de vez en cuando un cuadro hace un movimiento sutil y los deslizables avanzan solos (se puede apagar en Ajustes)."
        ),
        listOf(
            "Last.fm on Home loads much faster, shows the last data instantly and retries by itself if it fails.",
            "A livelier Home: now and then a tile makes a subtle move and the scrollable ones advance by themselves (can be turned off in Settings)."
        )
    ),
    Release(
        "2.7.1",
        listOf(
            "Perfiles del ecualizador: vista previa de la curva junto a cada uno.",
            "Mantén presionado un perfil para cambiarle el nombre, duplicarlo o exportarlo.",
            "Al guardar un perfil, el nombre sugerido es el del dispositivo que está sonando.",
            "Agujero negro: al mantenerlo presionado, el menú se abre solo en algo más de un segundo."
        ),
        listOf(
            "Equalizer profiles: a preview of the curve next to each one.",
            "Hold a profile to rename, duplicate or export it.",
            "When saving a profile, the suggested name is the device that is playing.",
            "Black hole: when held, its menu opens by itself in just over a second."
        )
    ),
    Release(
        "2.7.0",
        listOf(
            "Información técnica: toca la etiqueta de formato en el reproductor para ver el archivo a fondo (frecuencia, bits, canales, compresión, ReplayGain, conversión, procesamiento y salida).",
            "Ecualizador: botón de encendido junto al perfil, con animación al encender; autoguardado sobre la gráfica y el ecualizador global al final.",
            "Estrellas con partículas: cuanto más alta la puntuación, más estrellas saltan.",
            "Aviso del agujero negro más suave."
        ),
        listOf(
            "Technical info: tap the format label in the player to see the file in depth (sample rate, bits, channels, compression, ReplayGain, conversion, processing and output).",
            "Equalizer: power button next to the profile, with a turn-on animation; auto-save above the graph and the global equalizer at the end.",
            "Star particles: the higher the rating, the more stars burst out.",
            "Softer black hole hint."
        )
    ),
    Release(
        "2.6.9",
        listOf(
            "Ecualizador reordenado: perfil arriba, luego el ecualizador global y después los puntos con el interruptor.",
            "El interruptor del ecualizador dice «Activado» o «Desactivado».",
            "Vista general a todo el ancho y con bordes continuos; nada tapa las etiquetas de la gráfica."
        ),
        listOf(
            "Reordered equalizer: profile on top, then the global equalizer, then the points with the switch.",
            "The equalizer switch now says “On” or “Off”.",
            "Full-width overview with continuous edges; nothing covers the graph labels."
        )
    ),
    Release(
        "2.6.8",
        listOf(
            "Buscador con filtros: busca solo en canciones, artistas, álbumes, géneros o carpetas.",
            "Ordena los resultados por estrellas o con tus me gusta primero."
        ),
        listOf(
            "Search filters: look only in songs, artists, albums, genres or folders.",
            "Sort the results by stars or with your likes first."
        )
    ),
    Release(
        "2.6.7",
        listOf(
            "Novedades: este apartado, con los cambios de cada versión.",
            "Slow + Reverb empieza en 0.85× y −3.5 st.",
            "Nuevo interruptor para mover juntos velocidad y tono (activado).",
            "Agujero negro: al mantenerlo presionado aparece un agujero que crece sobre el dedo; al soltar se abre su menú.",
            "Línea de reproducción más limpia y con una carga más suave."
        ),
        listOf(
            "What's new: this section, with the changes of each version.",
            "Slow + Reverb starts at 0.85× and −3.5 st.",
            "New switch to move speed and pitch together (on).",
            "Black hole: hold it and a growing black hole appears above your finger; release to open its menu.",
            "Cleaner playback line with a smoother loading animation."
        )
    ),
    Release(
        "2.6.6",
        listOf(
            "Partículas al dar me gusta y al poner estrellas; corazón roto al quitar el me gusta.",
            "Botón «Cerrar» en la notificación del ecualizador global.",
            "El botón de reproducir responde aunque la canción esté cargando, y se reintenta solo si se corta la red.",
            "Duración exacta en las canciones del servidor.",
            "Las canciones nuevas del teléfono aparecen al volver a la app.",
            "Más seguridad: la contraseña del servidor ya no queda en lo que se guarda.",
            "Menos batería y menos datos."
        ),
        listOf(
            "Particles when you like a song or rate it; a broken heart when you unlike it.",
            "“Close” button on the global equalizer notification.",
            "Play responds even while a song is loading, and retries by itself if the network drops.",
            "Exact duration for server songs.",
            "New songs on the phone show up when you return to the app.",
            "Safer: the server password is no longer kept in saved data.",
            "Less battery and data use."
        )
    ),
    Release(
        "2.6.5",
        listOf(
            "Vista general de la curva justo debajo del ecualizador.",
            "La frecuencia de cada punto se ajusta arrastrándolo en la gráfica."
        ),
        listOf(
            "Overview of the whole curve right below the equalizer.",
            "Each point's frequency is set by dragging it on the graph."
        )
    ),
    Release(
        "2.6.4",
        listOf(
            "Gráfica del ecualizador al doble de ancho, con deslizamiento.",
            "Guardado automático del perfil del ecualizador.",
            "Volumen extra y limitador opcional."
        ),
        listOf(
            "Equalizer graph twice as wide, with scrolling.",
            "Automatic saving of the equalizer profile.",
            "Extra volume and optional limiter."
        )
    ),
    Release(
        "2.6.3",
        listOf("Widget del teléfono: un diseño para cada tamaño, sin botones cortados y con la carátula más grande."),
        listOf("Phone widget: a layout for every size, no cut-off buttons and a bigger cover.")
    ),
    Release(
        "2.6.2",
        listOf(
            "En las canciones del servidor, lo que falta descargar se ve más tenue en la línea de reproducción.",
            "Las listas cargan de forma uniforme al deslizar rápido.",
            "Doble toque a un lado de la carátula: ahora se ve un número grande, sin bordes.",
            "Widget con carátula más grande, estrellas y más controles.",
            "Arreglos: botón de ajustes en la biblioteca y esquinas del cuadro aleatorio."
        ),
        listOf(
            "For server songs, the part not yet downloaded looks dimmer on the playback line.",
            "Lists load evenly when scrolling fast.",
            "Double tap beside the cover: now shows a big number, with no edges.",
            "Widget with a bigger cover, stars and more controls.",
            "Fixes: settings button in the library and corners of the shuffle tile."
        )
    ),
    Release(
        "2.6.1",
        listOf("Widget de Luna player para la pantalla principal del teléfono."),
        listOf("Luna player widget for the phone's home screen.")
    ),
    Release(
        "2.6.0",
        listOf(
            "14 cuadros nuevos en Inicio: Top 5 de la semana, Álbum del mes, Racha, Estantería de 5 estrellas, Por estrellas, Ahora suena bien, Mejores partes, Por colores, Línea del tiempo, Seguir escuchando, Recientes, Nuevo en Navidrome, Last.fm y Fijar una lista.",
            "Los cuadros cambian de tamaño y se acomodan solos."
        ),
        listOf(
            "14 new Home tiles: Weekly top 5, Album of the month, Streak, 5-star shelf, By stars, Sounds good now, Best parts, By colors, Timeline, Keep listening, Recent, New on Navidrome, Last.fm and Pin a playlist.",
            "Tiles can be resized and arrange themselves."
        )
    ),
    Release(
        "2.5.3",
        listOf(
            "Me gusta y estrellas para álbumes, sincronizados con el servidor.",
            "Añadir un álbum completo a la cola o a continuación."
        ),
        listOf(
            "Likes and stars for albums, synced with the server.",
            "Add a whole album to the queue or play it next."
        )
    ),
    Release(
        "2.5.2",
        listOf("Ajustes → Servidor muestra cuándo fue la última sincronización."),
        listOf("Settings → Server shows when the last sync happened.")
    ),
    Release(
        "2.5.0 – 2.5.1",
        listOf(
            "Last.fm: scrobbles, me gusta como Loved y tus estadísticas.",
            "Copia de seguridad: exporta e importa tus datos y ajustes.",
            "Biblioteca: elige ver todo, solo el teléfono o solo el servidor."
        ),
        listOf(
            "Last.fm: scrobbles, likes as Loved and your stats.",
            "Backup: export and import your data and settings.",
            "Library: choose to see everything, only the phone or only the server."
        )
    ),
    Release(
        "2.4.0 – 2.4.1",
        listOf("Listas, me gusta y estrellas iguales en todos tus dispositivos, a través de tu servidor."),
        listOf("Playlists, likes and stars kept the same on all your devices, through your server.")
    ),
    Release(
        "2.3.0",
        listOf(
            "Ecualizador global: se aplica a todo lo que suena en el dispositivo.",
            "Asigna un perfil del ecualizador a un dispositivo (auriculares, Bluetooth…) y se pone solo al conectarlo."
        ),
        listOf(
            "Global equalizer: applies to everything playing on the device.",
            "Assign an equalizer profile to a device (headphones, Bluetooth…) and it turns on by itself when connected."
        )
    ),
    Release(
        "2.2.0 – 2.2.2",
        listOf("Cuadros nuevos en Inicio: Reloj, Álbum sorpresa, Redescubre y Toda mi música al azar."),
        listOf("New Home tiles: Clock, Surprise album, Rediscover and All my music shuffled.")
    ),
    Release(
        "2.0.7 – 2.1.5",
        listOf(
            "Pantalla dividida en horizontal: navegador a la izquierda y reproductor a la derecha (activa en tablets).",
            "Mejoras de diseño, fluidez y correcciones."
        ),
        listOf(
            "Split screen in landscape: browser on the left and player on the right (on by default on tablets).",
            "Design, smoothness and bug fixes."
        )
    ),
    Release(
        "2.0.6",
        listOf("Ayuda con el botón «!» junto a cada opción."),
        listOf("Help behind the “!” button next to each option.")
    ),
    Release(
        "2.0.4 – 2.0.5",
        listOf("Edita la información de una canción: título, artista, álbum y género."),
        listOf("Edit a song's info: title, artist, album and genre.")
    ),
    Release(
        "2.0.3",
        listOf("Cuadro «Me gusta» en Inicio."),
        listOf("“Likes” tile on Home.")
    ),
    Release(
        "2.0.2",
        listOf("Añade los cuadros que quieras a Inicio."),
        listOf("Add the tiles you want to Home.")
    ),
    Release(
        "2.0.0 – 2.0.1",
        listOf("Buscador de canciones desde Inicio."),
        listOf("Song search from Home.")
    ),
    Release(
        "1.10.0",
        listOf(
            "Pantalla de Inicio editable con cuadros: Quick picks, álbumes, artistas y géneros.",
            "Fija canciones, álbumes y artistas en Inicio."
        ),
        listOf(
            "Editable Home screen with tiles: Quick picks, albums, artists and genres.",
            "Pin songs, albums and artists to Home."
        )
    ),
    Release(
        "1.9.11 – 1.9.12",
        listOf(
            "Música del teléfono y de tu servidor Navidrome/Subsonic: canciones, álbumes, artistas, carpetas y listas.",
            "Me gusta y estrellas de 0 a 5.",
            "Ecualizador paramétrico con perfiles.",
            "Slow + Reverb con ajustes guardados.",
            "Modo luna: marca la mejor parte de cada canción.",
            "Español e inglés."
        ),
        listOf(
            "Music from your phone and your Navidrome/Subsonic server: songs, albums, artists, folders and playlists.",
            "Likes and 0 to 5 stars.",
            "Parametric equalizer with profiles.",
            "Slow + Reverb with saved settings.",
            "Moon mode: mark the best part of each song.",
            "Spanish and English."
        )
    )
)

/** Pantalla de Ajustes → Novedades. */
@Composable
fun ChangelogScreen(onBack: () -> Unit) {
    val accent = accentColor
    val english = Str.get(R.string.changelog_lang) == "en"
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 140.dp)
    ) {
        SettingsHeader(title = Str.get(R.string.changelog_title), onBack = onBack)
        RELEASES.forEachIndexed { index, r ->
            Spacer(Modifier.height(if (index == 0) 4.dp else 10.dp))
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.version, style = MaterialTheme.typography.titleLarge, color = if (index == 0) accent else ink)
                    if (index == 0) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            Str.get(R.string.changelog_current),
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            modifier = Modifier
                                .background(accent.copy(alpha = 0.16f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                for (line in if (english) r.en else r.es) {
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text("•", style = MaterialTheme.typography.bodyMedium, color = accent)
                        Spacer(Modifier.width(8.dp))
                        Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
