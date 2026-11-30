package com.melodia.app.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Guarda los ajustes del ecualizador, los envía al procesador de audio y
 * los recuerda entre sesiones.
 */
class EqualizerEngine(private val context: Context) {

    val processor = EqualizerAudioProcessor()

    private val prefs = context.getSharedPreferences("equalizer", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())

    private val _settings = MutableStateFlow(decode(prefs.getString(KEY, null)))
    val settings: StateFlow<EqSettings> = _settings.asStateFlow()

    private val _autoSave = MutableStateFlow(prefs.getBoolean(KEY_AUTOSAVE, true))
    /** Si está activo, los cambios se guardan solos en el perfil propio que esté en uso. */
    val autoSave: StateFlow<Boolean> = _autoSave.asStateFlow()

    fun setAutoSave(on: Boolean) {
        _autoSave.value = on
        prefs.edit().putBoolean(KEY_AUTOSAVE, on).apply()
        if (on) scheduleSave()
    }

    /** Con autoguardado y un perfil propio en uso, el nombre se mantiene; si no, pasa a "Personalizado". */
    private fun nameAfterEdit(s: EqSettings): String =
        if (_autoSave.value && _profiles.value.any { it.preset == s.preset }) s.preset else CUSTOM

    // --- Ecualizador global (todo el dispositivo) ---------------------------

    private val globalEq = GlobalEq()
    private val _global = MutableStateFlow(false)
    /** Verdadero si el ecualizador está actuando sobre todo el dispositivo. */
    val global: StateFlow<Boolean> = _global.asStateFlow()

    /** Activa o desactiva el modo global. Devuelve falso si este dispositivo no lo permite. */
    fun setGlobal(on: Boolean): Boolean {
        if (on) {
            if (DapMode.active) return false
            globalEq.setSuspended(appPlaying)
            if (!globalEq.start(_settings.value)) return false
            runCatching {
                context.startForegroundService(android.content.Intent(context, GlobalEqService::class.java))
            }
        } else {
            globalEq.stop()
            runCatching { context.stopService(android.content.Intent(context, GlobalEqService::class.java)) }
        }
        _global.value = on
        prefs.edit().putBoolean(KEY_GLOBAL, on).apply()
        push(_settings.value)
        return true
    }

    // La música de Luna siempre pasa por su propio ecualizador (más preciso y con todos los modos), también
    // con el global activo: hay equipos, como algunos DAP FiiO, que no aplican el ecualizador del sistema
    // al audio de las apps. Para que no suene ecualizada dos veces, el global se pausa mientras Luna suena
    // y vuelve a actuar sobre las demás apps al pausar.
    private fun forProcessor(s: EqSettings) = s

    @Volatile private var appPlaying = false

    /** Lo avisa el servicio de reproducción al empezar o dejar de sonar. */
    fun setAppPlaying(playing: Boolean) {
        if (appPlaying == playing) return
        appPlaying = playing
        handler.post { globalEq.setSuspended(playing) }
    }

    // --- Filtros que suenan ----------------------------------------------------
    // Paramétrico sumando: los puntos tal cual (como siempre). Mezclas o pluma: la curva se imita con
    // un juego de filtros, calculado aparte para no trabar la interfaz mientras se arrastra.

    private val fitExec = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "luna-eq-fit").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }
    }
    private val fitVersion = java.util.concurrent.atomic.AtomicInteger()
    private val _fitted = MutableStateFlow<List<EqBand>?>(null)
    /** Filtros que imitan la curva (null si se usan los puntos tal cual). Para dibujar la curva real. */
    val fitted: StateFlow<List<EqBand>?> = _fitted.asStateFlow()

    private fun push(s: EqSettings) {
        val v = fitVersion.incrementAndGet()
        if (EqMath.isExact(s)) {
            processor.setSettings(forProcessor(s), EqMath.exactFilters(s))
            _fitted.value = null
            return
        }
        fitExec.execute {
            if (v != fitVersion.get()) return@execute
            val f = runCatching { EqFit.fit(s) }.getOrDefault(emptyList())
            if (v != fitVersion.get()) return@execute
            processor.setSettings(forProcessor(s), f)
            _fitted.value = f
        }
    }

    init {
        push(_settings.value)
        // Con el modo DAP encendido no se engancha el ecualizador global (la app no toca el audio).
        // Si estaba activado la última vez, se vuelve a enganchar al arrancar.
        if (prefs.getBoolean(KEY_GLOBAL, false) && !DapMode.active) setGlobal(true)
    }

    private fun update(transform: (EqSettings) -> EqSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        push(next)
        if (_global.value) globalEq.apply(next)
        scheduleSave()
    }

    private fun EqSettings.withBand(index: Int, change: (EqBand) -> EqBand): EqSettings =
        copy(
            bands = bands.mapIndexed { i, b -> if (i == index) change(b) else b },
            preset = nameAfterEdit(this)
        )

    fun setEnabled(enabled: Boolean) = update { it.copy(enabled = enabled) }

    fun setBoost(db: Float) =
        update { it.copy(boostDb = db.coerceIn(0f, BOOST_MAX_DB)) }

    fun setLimiter(on: Boolean) = update { it.copy(limiter = on) }

    fun setPreamp(db: Float) =
        update { it.copy(preampDb = db.coerceIn(PREAMP_MIN_DB, PREAMP_MAX_DB)) }

    fun setGain(index: Int, db: Float) =
        update { s -> s.withBand(index) { it.copy(gainDb = db.coerceIn(EQ_MIN_DB, EQ_MAX_DB)) } }

    fun setFrequency(index: Int, hz: Float) =
        update { s -> s.withBand(index) { it.copy(freqHz = hz.coerceIn(FREQ_MIN, FREQ_MAX)) } }

    fun setQ(index: Int, q: Float) =
        update { s -> s.withBand(index) { it.copy(q = q.coerceIn(Q_MIN, Q_MAX)) } }

    /** Cambia el comportamiento de la curva del punto (y le pone el Q natural de ese tipo). */
    fun setType(index: Int, type: FilterType) =
        update { s -> s.withBand(index) { it.copy(type = type, q = type.defaultQ) } }

    /** Mueve un punto desde la gráfica: frecuencia y ganancia a la vez (la ganancia solo si el tipo la usa). */
    fun setFrequencyAndGain(index: Int, hz: Float, db: Float) {
        update { s ->
            s.withBand(index) {
                it.copy(
                    freqHz = hz.coerceIn(FREQ_MIN, FREQ_MAX),
                    gainDb = if (it.type.usesGain) db.coerceIn(EQ_MIN_DB, EQ_MAX_DB) else it.gainDb
                )
            }
        }
    }

    // --- Mezcla por capas ------------------------------------------------------

    fun setBlend(index: Int, blend: BlendMode) =
        update { s -> s.withBand(index) { it.copy(blend = blend) } }

    fun setOpacity(index: Int, opacity: Float) =
        update { s -> s.withBand(index) { it.copy(opacity = opacity.coerceIn(0f, 1f)) } }

    /** Sube (-1) o baja (+1) un punto de capa. Devuelve su nuevo índice. */
    fun moveBand(index: Int, delta: Int): Int {
        val bands = _settings.value.bands
        val to = (index + delta).coerceIn(0, bands.lastIndex)
        if (to == index || index !in bands.indices) return index
        update { s ->
            val l = s.bands.toMutableList()
            val b = l.removeAt(index); l.add(to, b)
            s.copy(bands = l, preset = nameAfterEdit(s))
        }
        return to
    }

    // --- Pluma (curva libre) ----------------------------------------------------

    fun setMode(mode: EqMode) = update { it.copy(mode = mode, preset = nameAfterEdit(it)) }

    private fun EqSettings.withPen(index: Int, change: (PenPoint) -> PenPoint): EqSettings =
        copy(pen = pen.mapIndexed { i, p -> if (i == index) change(p) else p }, preset = nameAfterEdit(this))

    /** Añade un punto a la línea. Devuelve su índice (o -1 si ya hay demasiados o choca con otro). */
    fun addPenPoint(hz: Float, db: Float): Int {
        val s = _settings.value
        if (s.pen.size >= PEN_MAX_POINTS) return -1
        val f = hz.coerceIn(FREQ_MIN, FREQ_MAX)
        if (s.pen.any { kotlin.math.abs(ln(it.freqHz / f)) < PEN_MIN_GAP }) return -1
        val p = PenPoint(f, db.coerceIn(EQ_MIN_DB, EQ_MAX_DB))
        val list = (s.pen + p).sortedBy { it.freqHz }
        update { it.copy(pen = list, preset = nameAfterEdit(it)) }
        return list.indexOf(p)
    }

    /** Mueve un punto de la línea; no puede pasar a sus vecinos (así el orden se mantiene). */
    fun movePenPoint(index: Int, hz: Float, db: Float) = update { s ->
        val lo = s.pen.getOrNull(index - 1)?.freqHz?.let { it * kotlin.math.exp(PEN_MIN_GAP).toFloat() } ?: FREQ_MIN
        val hi = s.pen.getOrNull(index + 1)?.freqHz?.let { it / kotlin.math.exp(PEN_MIN_GAP).toFloat() } ?: FREQ_MAX
        s.withPen(index) { it.copy(freqHz = hz.coerceIn(lo, maxOf(lo, hi)), gainDb = db.coerceIn(EQ_MIN_DB, EQ_MAX_DB)) }
    }

    /** Mueve una manija ([out] = la de la derecha). En un punto suave, la otra se mueve en espejo. */
    fun setPenHandle(index: Int, out: Boolean, dxOct: Float, dyDb: Float) = update { s ->
        s.withPen(index) { p ->
            val dx = if (out) dxOct.coerceIn(0.02f, 4f) else dxOct.coerceIn(-4f, -0.02f)
            val dy = dyDb.coerceIn(-40f, 40f)
            when {
                p.kind == PenKind.SMOOTH && out -> p.copy(outDx = dx, outDy = dy, inDx = -dx, inDy = -dy)
                p.kind == PenKind.SMOOTH -> p.copy(inDx = dx, inDy = dy, outDx = -dx, outDy = -dy)
                out -> p.copy(outDx = dx, outDy = dy, kind = PenKind.FREE)
                else -> p.copy(inDx = dx, inDy = dy, kind = PenKind.FREE)
            }
        }
    }

    fun setPenKind(index: Int, kind: PenKind) = update { s ->
        s.withPen(index) { p ->
            when (kind) {
                // Al pasar a suave, las manijas quedan alineadas (en espejo de la de salida).
                PenKind.SMOOTH -> {
                    val dx = if (p.outDx > 0.02f) p.outDx else PEN_HANDLE_OCT
                    p.copy(kind = kind, outDx = dx, outDy = p.outDy, inDx = -dx, inDy = -p.outDy)
                }
                else -> p.copy(kind = kind)
            }
        }
    }

    fun removePenPoint(index: Int) = update { s ->
        s.copy(pen = s.pen.filterIndexed { i, _ -> i != index }, preset = nameAfterEdit(s))
    }

    fun clearPen() = update { it.copy(pen = emptyList(), preset = nameAfterEdit(it)) }

    /** Pasa la curva paramétrica actual a la pluma, como punto de partida para dibujar. */
    fun penFromParametric() = update { s ->
        val freqs = doubleArrayOf(30.0, 80.0, 200.0, 500.0, 1200.0, 3000.0, 7000.0, 16000.0)
        val c = EqMath.layeredCurve(s.bands, freqs)
        s.copy(
            mode = EqMode.PEN,
            pen = freqs.indices.map { PenPoint(freqs[it].toFloat(), c[it].toFloat().coerceIn(EQ_MIN_DB, EQ_MAX_DB)) },
            preset = nameAfterEdit(s)
        )
    }

    /** Añade un punto (máximo 7) en el hueco más grande de la curva. Devuelve su índice o -1. */
    fun addBand(): Int {
        val current = _settings.value
        if (current.bands.size >= EQ_BANDS) return -1
        val sorted = (current.bands.map { it.freqHz } + listOf(GRAPH_MIN_HZ.toFloat(), GRAPH_MAX_HZ.toFloat()))
            .sorted()
        var bestMid = 1000f
        var bestGap = -1.0
        for (i in 0 until sorted.size - 1) {
            val gap = ln(sorted[i + 1].toDouble() / sorted[i].toDouble())
            if (gap > bestGap) {
                bestGap = gap
                bestMid = kotlin.math.sqrt(sorted[i].toDouble() * sorted[i + 1].toDouble()).toFloat()
            }
        }
        val hz = bestMid.coerceIn(FREQ_MIN, FREQ_MAX).let { if (it < 1000f) it.roundToInt().toFloat() else (it / 10f).roundToInt() * 10f }
        update { it.copy(bands = it.bands + EqBand(hz, 0f, 1.0f), preset = nameAfterEdit(it)) }
        return _settings.value.bands.size - 1
    }

    /** Quita un punto (se puede dejar en 0). */
    fun removeBand(index: Int) {
        if (_settings.value.bands.size <= EQ_MIN_BANDS) return
        update { s ->
            s.copy(bands = s.bands.filterIndexed { i, _ -> i != index }, preset = nameAfterEdit(s))
        }
    }

    fun applyPreset(preset: EqPreset) =
        update { it.copy(bands = defaultBands(preset.gains), preset = preset.name, mode = EqMode.PARAMETRIC) }

    // --- Perfiles propios ------------------------------------------------------

    private val _profiles = MutableStateFlow(loadProfiles())
    /** Perfiles guardados por el usuario (bandas, frecuencias, Q y ganancia previa). */
    val profiles: StateFlow<List<EqSettings>> = _profiles.asStateFlow()

    /**
     * Guarda el ajuste actual como un perfil con nombre (reemplaza si ya existe).
     * Si se indica un [device], el perfil se pondrá solo cada vez que ese dispositivo se conecte.
     */
    fun saveProfile(name: String, device: OutputDevice? = null) {
        val clean = name.trim().replace(";", "").replace("|", "").replace("=", "").ifBlank { return }
        val profile = _settings.value.copy(enabled = true, preset = clean)
        _profiles.value = _profiles.value.filterNot { it.preset == clean } + profile
        storeProfiles()
        if (device != null) assign(device, clean)
        update { it.copy(preset = clean) }
    }

    /** "Nombre", o "Nombre (1)", "Nombre (2)"… si ya existe un perfil con ese nombre. */
    fun uniqueName(base: String): String {
        val clean = base.trim().replace(";", "").replace("|", "").replace("=", "")
        val taken = _profiles.value.map { it.preset }.toSet()
        if (clean !in taken) return clean
        var n = 1
        while ("$clean ($n)" in taken) n++
        return "$clean ($n)"
    }

    /**
     * El dispositivo por el que suena ahora. Android no lo dice directamente, pero sigue un orden fijo:
     * USB, luego auriculares con cable, luego Bluetooth y si no, el altavoz.
     */
    fun activeDevice(): OutputDevice? {
        fun rank(t: Int) = when (t) {
            android.media.AudioDeviceInfo.TYPE_USB_HEADSET, android.media.AudioDeviceInfo.TYPE_USB_DEVICE,
            android.media.AudioDeviceInfo.TYPE_USB_ACCESSORY -> 0
            android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET, android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            android.media.AudioDeviceInfo.TYPE_LINE_ANALOG -> 1
            android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, android.media.AudioDeviceInfo.TYPE_BLE_HEADSET,
            android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER, android.media.AudioDeviceInfo.TYPE_HEARING_AID -> 2
            android.media.AudioDeviceInfo.TYPE_HDMI -> 3
            else -> 4
        }
        return _devices.value.minByOrNull { rank(it.type) }
    }

    /** Cambia el nombre de un perfil (y de su asignación a un dispositivo, si la tiene). */
    fun renameProfile(old: String, newName: String) {
        val clean = newName.trim().replace(";", "").replace("|", "").replace("=", "")
        if (clean.isBlank() || clean == old || _profiles.value.any { it.preset == clean }) return
        _profiles.value = _profiles.value.map { if (it.preset == old) it.copy(preset = clean) else it }
        storeProfiles()
        _assignments.value = _assignments.value.mapValues { (_, a) -> if (a.profile == old) a.copy(profile = clean) else a }
        storeAssignments()
        if (_settings.value.preset == old) update { it.copy(preset = clean) }
    }

    /** Copia de un perfil con el siguiente nombre libre ("Nombre (1)"…). */
    fun duplicateProfile(name: String): String? {
        val p = _profiles.value.firstOrNull { it.preset == name } ?: return null
        val copy = uniqueName(name)
        _profiles.value = _profiles.value + p.copy(preset = copy)
        storeProfiles()
        return copy
    }

    /** Perfil en JSON legible, para guardarlo como archivo o compartirlo. */
    fun exportProfile(name: String): String? {
        val p = _profiles.value.firstOrNull { it.preset == name } ?: return null
        val bands = org.json.JSONArray()
        p.bands.forEach { b ->
            bands.put(
                org.json.JSONObject()
                    .put("type", b.type.name).put("frequencyHz", b.freqHz.toDouble())
                    .put("gainDb", b.gainDb.toDouble()).put("q", b.q.toDouble())
            )
        }
        return org.json.JSONObject()
            .put("app", "Luna player").put("kind", "equalizer-profile").put("version", 1)
            .put("name", p.preset)
            .put("preampDb", p.preampDb.toDouble())
            .put("extraVolumeDb", p.boostDb.toDouble())
            .put("limiter", p.limiter)
            .put("bands", bands)
            .toString(2)
    }

    fun applyProfile(profile: EqSettings) = update {
        profile.copy(enabled = it.enabled)
    }

    fun deleteProfile(name: String) {
        _profiles.value = _profiles.value.filterNot { it.preset == name }
        storeProfiles()
        _assignments.value = _assignments.value.filterValues { it.profile != name }
        storeAssignments()
    }

    // --- Perfiles por dispositivo ---------------------------------------------

    private val audioManager = context.getSystemService(android.media.AudioManager::class.java)

    private val _devices = MutableStateFlow(currentDevices())
    /** Dispositivos de salida conectados ahora (altavoz, auriculares, Bluetooth, USB…). */
    val devices: StateFlow<List<OutputDevice>> = _devices.asStateFlow()

    private val _assignments = MutableStateFlow(loadAssignments())
    /** Qué perfil se pone al conectar cada dispositivo (clave del dispositivo → asignación). */
    val assignments: StateFlow<Map<String, Assignment>> = _assignments.asStateFlow()

    data class Assignment(val profile: String, val deviceName: String)

    private fun assign(device: OutputDevice, profile: String) {
        // Un dispositivo solo tiene un perfil: el nuevo reemplaza al anterior.
        _assignments.value = _assignments.value + (device.key to Assignment(profile, device.name))
        storeAssignments()
    }

    fun unassign(profile: String) {
        _assignments.value = _assignments.value.filterValues { it.profile != profile }
        storeAssignments()
    }

    /** Dispositivo asignado a un perfil, si lo hay. */
    fun deviceOf(profile: String): String? =
        _assignments.value.values.firstOrNull { it.profile == profile }?.deviceName

    private fun currentDevices(): List<OutputDevice> =
        audioManager.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)
            .mapNotNull { OutputDevice.from(it) }
            .distinctBy { it.key }

    private fun registerDeviceWatcher() {
        audioManager.registerAudioDeviceCallback(object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out android.media.AudioDeviceInfo>) {
                val before = _devices.value.map { it.key }.toSet()
                _devices.value = currentDevices()
                for (d in added) {
                    val dev = OutputDevice.from(d) ?: continue
                    if (dev.key in before) continue
                    val a = _assignments.value[dev.key] ?: continue
                    _profiles.value.firstOrNull { it.preset == a.profile }?.let { applyProfile(it) }
                    break
                }
            }

            override fun onAudioDevicesRemoved(removed: Array<out android.media.AudioDeviceInfo>) {
                _devices.value = currentDevices()
            }
        }, handler)
    }

    private fun storeAssignments() {
        prefs.edit().putString(
            KEY_ASSIGN,
            _assignments.value.entries.joinToString("\n") { (k, v) ->
                listOf(k, v.profile, v.deviceName).joinToString("=")
            }
        ).apply()
    }

    private fun loadAssignments(): Map<String, Assignment> =
        prefs.getString(KEY_ASSIGN, null).orEmpty().split('\n').mapNotNull { line ->
            val p = line.split('=')
            if (p.size == 3) p[0] to Assignment(p[1], p[2]) else null
        }.toMap()

    init {
        registerDeviceWatcher()
    }

    private fun storeProfiles() {
        prefs.edit().putString(KEY_PROFILES, _profiles.value.joinToString("\n") { encode(it) }).apply()
    }

    private fun loadProfiles(): List<EqSettings> =
        prefs.getString(KEY_PROFILES, null).orEmpty()
            .split('\n').filter { it.isNotBlank() }
            .map { decode(it) }

    fun resetBand(index: Int) = update { s ->
        s.withBand(index) { band -> EqBand(DEFAULT_FREQS.getOrElse(index) { _ -> band.freqHz }, 0f, 1.0f) }
    }

    fun resetAll() = update {
        EqSettings(enabled = it.enabled, preampDb = 0f, bands = defaultBands(), preset = "Plano", boostDb = 0f, limiter = it.limiter, mode = it.mode)
    }

    // --- Persistencia -------------------------------------------------------

    private fun scheduleSave() {
        handler.removeCallbacks(saveRunnable)
        handler.postDelayed(saveRunnable, 400)
    }

    private val saveRunnable = Runnable {
        val s = _settings.value
        prefs.edit().putString(KEY, encode(s)).apply()
        // Autoguardado: si hay un perfil propio en uso, se actualiza con lo que se ve ahora.
        if (_autoSave.value && _profiles.value.any { it.preset == s.preset }) {
            val updated = s.copy(enabled = true)
            _profiles.value = _profiles.value.map { if (it.preset == s.preset) updated else it }
            storeProfiles()
        }
    }

    private fun encode(s: EqSettings): String = buildString {
        append(if (s.enabled) "1" else "0").append(';')
        append(s.preampDb).append(';')
        append(s.preset.replace(";", "").replace("|", "")).append(';')
        append(s.bands.joinToString("|") { "${it.freqHz},${it.gainDb},${it.q},${it.type.name},${it.blend.name},${it.opacity}" }).append(';')
        append(s.boostDb).append(';')
        append(if (s.limiter) "1" else "0").append(';')
        append(s.mode.name).append(';')
        append(s.pen.joinToString("|") { "${it.freqHz},${it.gainDb},${it.kind.name},${it.inDx},${it.inDy},${it.outDx},${it.outDy}" })
    }

    private fun decode(raw: String?): EqSettings {
        if (raw.isNullOrBlank()) return EqSettings()
        return runCatching {
            val parts = raw.split(';')
            val bandsText = parts.getOrNull(3).orEmpty()
            val bands = if (bandsText.isBlank()) emptyList() else bandsText.split('|').map { text ->
                val v = text.split(',')
                EqBand(
                    freqHz = v[0].toFloat().coerceIn(FREQ_MIN, FREQ_MAX),
                    gainDb = v[1].toFloat().coerceIn(EQ_MIN_DB, EQ_MAX_DB),
                    q = v[2].toFloat().coerceIn(Q_MIN, Q_MAX),
                    type = v.getOrNull(3)?.let { n -> runCatching { FilterType.valueOf(n) }.getOrNull() }
                        ?: FilterType.PEAK,
                    blend = v.getOrNull(4)?.let { n -> runCatching { BlendMode.valueOf(n) }.getOrNull() }
                        ?: BlendMode.ADD,
                    opacity = v.getOrNull(5)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
                )
            }
            val penText = parts.getOrNull(7).orEmpty()
            val pen = if (penText.isBlank()) emptyList() else penText.split('|').mapNotNull { text ->
                val v = text.split(',')
                runCatching {
                    PenPoint(
                        freqHz = v[0].toFloat().coerceIn(FREQ_MIN, FREQ_MAX),
                        gainDb = v[1].toFloat().coerceIn(EQ_MIN_DB, EQ_MAX_DB),
                        kind = runCatching { PenKind.valueOf(v[2]) }.getOrDefault(PenKind.SMOOTH),
                        inDx = v[3].toFloat(), inDy = v[4].toFloat(), outDx = v[5].toFloat(), outDy = v[6].toFloat()
                    )
                }.getOrNull()
            }.sortedBy { it.freqHz }.take(PEN_MAX_POINTS)
            require(bands.size in EQ_MIN_BANDS..EQ_BANDS)
            EqSettings(
                enabled = parts[0] == "1",
                preampDb = parts[1].toFloat().coerceIn(PREAMP_MIN_DB, PREAMP_MAX_DB),
                bands = bands,
                preset = parts[2].ifBlank { CUSTOM },
                boostDb = parts.getOrNull(4)?.toFloatOrNull()?.coerceIn(0f, BOOST_MAX_DB) ?: 0f,
                limiter = parts.getOrNull(5) != "0",
                mode = parts.getOrNull(6)?.let { n -> runCatching { EqMode.valueOf(n) }.getOrNull() } ?: EqMode.PARAMETRIC,
                pen = pen
            )
        }.getOrElse { EqSettings() }
    }

    private companion object {
        const val FREQ_MIN = 20f
        const val FREQ_MAX = 20000f
        const val KEY = "settings_v1"
        const val KEY_PROFILES = "profiles_v1"
        const val KEY_GLOBAL = "global_v1"
        const val KEY_ASSIGN = "assign_v1"
        const val KEY_AUTOSAVE = "autosave_v1"
        const val CUSTOM = "Personalizado"
        /** Separación mínima entre puntos de la pluma (en logaritmo natural de la frecuencia, ~1/12 de octava). */
        const val PEN_MIN_GAP = 0.058
    }
}

/** Un dispositivo de salida de audio. [key] lo identifica entre conexiones (tipo + dirección o nombre). */
data class OutputDevice(val key: String, val name: String, val type: Int) {
    companion object {
        fun from(d: android.media.AudioDeviceInfo): OutputDevice? {
            val t = d.type
            val ok = t in setOf(
                android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
                android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
                android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                android.media.AudioDeviceInfo.TYPE_USB_DEVICE,
                android.media.AudioDeviceInfo.TYPE_USB_HEADSET,
                android.media.AudioDeviceInfo.TYPE_USB_ACCESSORY,
                android.media.AudioDeviceInfo.TYPE_HDMI,
                android.media.AudioDeviceInfo.TYPE_LINE_ANALOG,
                android.media.AudioDeviceInfo.TYPE_BLE_HEADSET,
                android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER,
                android.media.AudioDeviceInfo.TYPE_HEARING_AID
            )
            if (!ok) return null
            val label = d.productName?.toString()?.trim().orEmpty()
            val id = d.address.ifBlank { label }
            val name = when {
                t == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> com.melodia.app.Str.get(com.melodia.app.R.string.eq_dev_speaker)
                label.isNotBlank() -> label
                else -> com.melodia.app.Str.get(com.melodia.app.R.string.eq_dev_wired)
            }
            return OutputDevice("$t|$id".replace("=", "").replace("\n", ""), name.replace("=", "").replace("\n", ""), t)
        }
    }
}
