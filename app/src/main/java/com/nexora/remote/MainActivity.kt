package com.nexora.remote

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {
    private val client by lazy { RokuClient(this) }
    private val ui = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val prefs by lazy { getSharedPreferences("nexora_device", Context.MODE_PRIVATE) }
    private var device: RokuClient.RokuDevice? = null
    private lateinit var statusText: TextView
    private lateinit var deviceNameText: TextView
    private lateinit var deviceMetaText: TextView
    private lateinit var searchButton: TextView
    private lateinit var page: LinearLayout
    private val voiceRequestCode = 7401

    private val bg = Color.rgb(10, 10, 15)
    private val surface = Color.rgb(22, 22, 31)
    private val surfaceRaised = Color.rgb(31, 30, 42)
    private val surfaceSoft = Color.rgb(40, 38, 53)
    private val purple = Color.rgb(139, 92, 246)
    private val purpleLight = Color.rgb(190, 160, 255)
    private val white = Color.rgb(248, 247, 252)
    private val muted = Color.rgb(157, 153, 174)
    private val green = Color.rgb(90, 210, 155)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.setBackgroundColor(bg)
        buildScreen()
        restoreLastDevice()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            clipToPadding = false
        }
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(30))
        }
        scroll.addView(page, android.view.ViewGroup.LayoutParams(-1, -2))
        setContentView(scroll)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandMark = TextView(this).apply {
            text = "N"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(white)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            background = rounded(purple, 17)
        }
        header.addView(brandMark, LinearLayout.LayoutParams(dp(48), dp(48)))
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
            addView(text("NEXORA", 21, white, true))
            addView(text("REMOTE CONTROL", 9, purpleLight, true))
        }
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        searchButton = pill("BUSCAR TV", purple) { discoverDevices() }
        header.addView(searchButton)
        page.addView(header)
        page.addView(space(20))

        buildDeviceCard()
        page.addView(space(22))
        sectionTitle("CONTROLE REMOTO", "Comandos essenciais da sua Roku")
        page.addView(space(10))
        buildTopKeys()
        page.addView(space(12))
        buildDirectionalPad()
        page.addView(space(12))
        buildVolumeAndChannels()
        page.addView(space(12))
        buildMediaControls()
        page.addView(space(22))
        sectionTitle("FERRAMENTAS", "Atalhos e recursos compatíveis")
        page.addView(space(10))
        buildTools()
        page.addView(space(22))
        sectionTitle("ENTRADAS DA TV", "Disponível em modelos Roku TV compatíveis")
        page.addView(space(10))
        buildInputs()
        page.addView(space(24))
        val footer = text("NEXORA  •  CONTROLE LOCAL WI-FI", 9, muted, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.08f
        }
        page.addView(footer)
    }

    private fun buildDeviceCard() {
        val card = card()
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val indicator = View(this).apply { background = rounded(green, 20) }
        top.addView(indicator, LinearLayout.LayoutParams(dp(8), dp(8)))
        top.addView(text("DISPOSITIVO", 10, muted, true).apply { setPadding(dp(8), 0, 0, 0) })
        val settings = pill("⚙", surfaceSoft) { showDeviceDetails() }
        top.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        top.addView(settings, LinearLayout.LayoutParams(dp(42), dp(38)))
        card.addView(top)
        card.addView(space(10))
        deviceNameText = text("Nenhuma TV conectada", 17, white, true)
        deviceMetaText = text("Conecte celular e Roku à mesma rede Wi-Fi", 11, muted)
        statusText = text("Pronto para conectar", 11, purpleLight)
        card.addView(deviceNameText)
        card.addView(space(4))
        card.addView(deviceMetaText)
        card.addView(space(8))
        card.addView(statusText)
        card.addView(space(12))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        actions.addView(pill("CONECTAR POR IP", surfaceSoft) { connectByIp() }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(spaceWidth(8))
        actions.addView(pill("ESQUECER TV", surfaceRaised) { forgetDevice() })
        card.addView(actions)
        page.addView(card)
    }

    private fun buildTopKeys() {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row.addView(remoteButton("⏻", "Energia", surfaceRaised) { sendKey("PowerOff") })
        row.addView(remoteButton("⌂", "Início", surfaceRaised) { sendKey("Home") })
        row.addView(remoteButton("↶", "Voltar", surfaceRaised) { sendKey("Back") })
        row.addView(remoteButton("⋯", "Opções", surfaceRaised) { sendKey("Info") })
        page.addView(row)
    }

    private fun buildDirectionalPad() {
        val panel = card().apply { gravity = Gravity.CENTER; setPadding(dp(12), dp(16), dp(12), dp(16)) }
        val pad = GridLayout(this).apply {
            columnCount = 3
            rowCount = 3
            useDefaultMargins = false
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }
        val cells = listOf(
            Triple("", "", false), Triple("▲", "Up", false), Triple("", "", false),
            Triple("◀", "Left", false), Triple("OK", "Select", true), Triple("▶", "Right", false),
            Triple("", "", false), Triple("▼", "Down", false), Triple("", "", false)
        )
        cells.forEachIndexed { index, cell ->
            val view = if (cell.second.isBlank()) View(this) else remoteButton(
                cell.first,
                if (cell.third) "Selecionar" else "",
                if (cell.third) purple else surfaceRaised,
                holdKey = cell.second
            ) { }
            val params = GridLayout.LayoutParams().apply {
                width = dp(84)
                height = dp(72)
                setMargins(dp(4), dp(4), dp(4), dp(4))
                rowSpec = GridLayout.spec(index / 3)
                columnSpec = GridLayout.spec(index % 3)
            }
            pad.addView(view, params)
        }
        panel.addView(pad)
        panel.addView(text("TOQUE PARA NAVEGAR  •  SEGURE PARA REPETIR", 8, muted, true).apply { gravity = Gravity.CENTER })
        page.addView(panel)
    }

    private fun buildVolumeAndChannels() {
        val panel = card()
        panel.addView(text("VOLUME", 10, muted, true))
        panel.addView(space(8))
        val volume = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        volume.addView(remoteButton("−", "Diminuir", surfaceRaised) { sendKey("VolumeDown") })
        volume.addView(remoteButton("◖", "Mudo", surfaceRaised) { sendKey("VolumeMute") })
        volume.addView(remoteButton("+", "Aumentar", surfaceRaised) { sendKey("VolumeUp") })
        panel.addView(volume)
        panel.addView(space(12))
        panel.addView(text("CANAIS", 10, muted, true))
        panel.addView(space(8))
        val channels = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        channels.addView(wideButton("CANAL ANTERIOR", "ChannelDown") { sendKey("ChannelDown") }, LinearLayout.LayoutParams(0, dp(48), 1f))
        channels.addView(spaceWidth(8))
        channels.addView(wideButton("PRÓXIMO CANAL", "ChannelUp") { sendKey("ChannelUp") }, LinearLayout.LayoutParams(0, dp(48), 1f))
        panel.addView(channels)
        page.addView(panel)
    }

    private fun buildMediaControls() {
        val panel = card()
        panel.addView(text("REPRODUÇÃO", 10, muted, true))
        panel.addView(space(8))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row.addView(remoteButton("⏪", "Retroceder", surfaceRaised) { sendKey("Rev") })
        row.addView(remoteButton("▶Ⅱ", "Play / Pause", purple) { sendKey("Play") })
        row.addView(remoteButton("⏩", "Avançar", surfaceRaised) { sendKey("Fwd") })
        row.addView(remoteButton("↻", "Replay", surfaceRaised) { sendKey("InstantReplay") })
        panel.addView(row)
        page.addView(panel)
    }

    private fun buildTools() {
        val grid = GridLayout(this).apply { columnCount = 2; useDefaultMargins = false }
        val items = listOf(
            "⌨" to "Teclado" to { showKeyboard() },
            "🎙" to "Entrada por voz" to { startVoiceInput() },
            "▦" to "Aplicativos da TV" to { showApps() },
            "⌖" to "Touchpad por gestos" to { showTouchpad() },
            "⌁" to "Localizar controle" to { findRemote() },
            "ⓘ" to "Informações do dispositivo" to { showDeviceDetails() }
        )
        items.forEach { item ->
            val (iconAndName, action) = item
            val (symbol, name) = iconAndName
            val button = toolButton(symbol, name, action)
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(62)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            grid.addView(button, params)
        }
        page.addView(grid)
    }

    private fun buildInputs() {
        val panel = card()
        val grid = GridLayout(this).apply { columnCount = 2; useDefaultMargins = false }
        val inputs = listOf(
            "HDMI 1" to "InputHDMI1", "HDMI 2" to "InputHDMI2",
            "HDMI 3" to "InputHDMI3", "HDMI 4" to "InputHDMI4",
            "TV / Antena" to "InputTuner", "AV" to "InputAV1"
        )
        inputs.forEach { (label, key) ->
            val button = pill(label, surfaceRaised) { sendKey(key) }
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(48)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            grid.addView(button, params)
        }
        panel.addView(grid)
        page.addView(panel)
    }

    private fun sectionTitle(title: String, subtitle: String) {
        page.addView(text(title, 11, purpleLight, true))
        page.addView(space(3))
        page.addView(text(subtitle, 11, muted))
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(14), dp(14), dp(14))
        background = rounded(surface, 20)
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }

    private fun pill(value: String, color: Int, action: () -> Unit): TextView = TextView(this).apply {
        text = value
        textSize = 10f
        gravity = Gravity.CENTER
        setTextColor(white)
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        letterSpacing = 0.035f
        setPadding(dp(12), dp(12), dp(12), dp(12))
        background = rounded(color, 13)
        isClickable = true
        isFocusable = true
        setOnClickListener { action() }
    }

    private fun remoteButton(
        symbol: String,
        caption: String,
        color: Int,
        holdKey: String? = null,
        action: () -> Unit
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = rounded(color, 17)
        isClickable = true
        isFocusable = true
        contentDescription = caption.ifBlank { symbol }
        val glyph = text(symbol, if (symbol.length > 2) 19 else 26, white, true).apply { gravity = Gravity.CENTER }
        addView(glyph, LinearLayout.LayoutParams(-1, dp(43)))
        if (caption.isNotBlank()) addView(text(caption, 8, muted).apply { gravity = Gravity.CENTER })
        val params = LinearLayout.LayoutParams(0, dp(68), 1f).apply {
            setMargins(dp(3), dp(2), dp(3), dp(2))
        }
        layoutParams = params
        if (holdKey == null) {
            setOnClickListener { action() }
        } else {
            var held = false
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        held = true
                        ui.launch {
                            try {
                                client.keydown(requireDevice().ip, holdKey)
                                while (held) delay(60)
                            } catch (error: Exception) {
                                showFailure(error)
                            } finally {
                                withContext(NonCancellable) {
                                    runCatching { client.keyup(requireDevice().ip, holdKey) }
                                }
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        held = false
                        view.performClick()
                        true
                    }
                    else -> true
                }
            }
            setOnClickListener { /* ACTION_UP releases the held ECP key. */ }
        }
    }

    private fun wideButton(label: String, key: String, action: () -> Unit): TextView = pill(label, surfaceRaised, action).apply {
        textSize = 9f
        contentDescription = "$label ($key)"
    }

    private fun toolButton(symbol: String, label: String, action: () -> Unit): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = rounded(surfaceRaised, 15)
        isClickable = true
        isFocusable = true
        addView(text(symbol, 20, purpleLight, true))
        addView(text(label, 10, white, true).apply { setPadding(dp(10), 0, 0, 0) })
        setOnClickListener { action() }
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun space(height: Int): View = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(height)) }
    private fun spaceWidth(width: Int): View = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(width), 1) }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun restoreLastDevice() {
        val ip = prefs.getString("last_ip", null) ?: return
        deviceNameText.text = prefs.getString("last_name", "Roku salva")
        deviceMetaText.text = ip
        statusText.text = "Reconectando à última TV..."
        ui.launch {
            runCatching { withContext(Dispatchers.IO) { client.queryDevice(ip) } }
                .onSuccess { setConnectedDevice(it, false) }
                .onFailure { statusText.text = "TV salva. Toque em Buscar TV para reconectar." }
        }
    }

    private fun discoverDevices() {
        searchButton.isEnabled = false
        statusText.text = "Procurando Roku na rede Wi-Fi..."
        ui.launch {
            try {
                val devices = withContext(Dispatchers.IO) { client.discover() }
                when (devices.size) {
                    0 -> statusText.text = "Nenhuma Roku encontrada. Confira o Wi-Fi ou tente pelo IP."
                    1 -> setConnectedDevice(devices.first())
                    else -> AlertDialog.Builder(this@MainActivity)
                        .setTitle("Escolha sua Roku")
                        .setItems(devices.map { it.toString() }.toTypedArray()) { _, index -> setConnectedDevice(devices[index]) }
                        .setNegativeButton("Cancelar", null)
                        .show()
                }
            } catch (error: Exception) {
                showFailure(error)
            } finally {
                searchButton.isEnabled = true
            }
        }
    }

    private fun connectByIp() {
        val input = EditText(this).apply {
            hint = "Ex.: 192.168.1.25"
            setSingleLine(true)
            setTextColor(white)
            setHintTextColor(muted)
            inputType = android.text.InputType.TYPE_CLASS_TEXT
        }
        AlertDialog.Builder(this)
            .setTitle("Conectar à Roku por IP")
            .setMessage("Digite o endereço IP exibido nas configurações de rede da TV.")
            .setView(input)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Conectar") { _, _ ->
                val host = input.text.toString().trim()
                if (host.isNotBlank()) {
                    statusText.text = "Verificando dispositivo..."
                    ui.launch {
                        runCatching { withContext(Dispatchers.IO) { client.queryDevice(host) } }
                            .onSuccess { setConnectedDevice(it) }
                            .onFailure { showFailure(it) }
                    }
                }
            }.show()
    }

    private fun setConnectedDevice(found: RokuClient.RokuDevice, notify: Boolean = true) {
        device = found
        prefs.edit().putString("last_ip", found.ip).putString("last_name", found.name).apply()
        deviceNameText.text = found.name
        val model = found.model.ifBlank { "Dispositivo Roku" }
        deviceMetaText.text = "$model  •  ${found.ip}"
        statusText.text = "Conectado nesta rede Wi-Fi"
        if (notify) Toast.makeText(this, "Conectado a ${found.name}", Toast.LENGTH_SHORT).show()
    }

    private fun forgetDevice() {
        device = null
        prefs.edit().remove("last_ip").remove("last_name").apply()
        deviceNameText.text = "Nenhuma TV conectada"
        deviceMetaText.text = "Conecte celular e Roku à mesma rede Wi-Fi"
        statusText.text = "Dispositivo removido"
    }

    private fun requireDevice(): RokuClient.RokuDevice = device
        ?: throw IllegalStateException("Conecte uma Roku TV primeiro.")

    private fun sendKey(key: String) {
        val target = device
        if (target == null) {
            Toast.makeText(this, "Conecte uma Roku TV primeiro", Toast.LENGTH_SHORT).show()
            return
        }
        ui.launch {
            runCatching { client.keypress(target.ip, key) }
                .onFailure { showFailure(it) }
        }
    }

    private fun findRemote() {
        val target = device
        if (target == null) {
            Toast.makeText(this, "Conecte uma Roku TV primeiro", Toast.LENGTH_SHORT).show()
            return
        }
        if (!target.supportsFindRemote) {
            AlertDialog.Builder(this)
                .setTitle("Recurso não disponível")
                .setMessage("Esta Roku não informa suporte ao comando Find Remote. O Nexora não enviará um comando incompatível.")
                .setPositiveButton("Entendi", null)
                .show()
            return
        }
        sendKey("FindRemote")
    }

    private fun showKeyboard() {
        val target = device
        if (target == null) {
            Toast.makeText(this, "Conecte uma Roku TV primeiro", Toast.LENGTH_SHORT).show()
            return
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        val input = EditText(this).apply {
            hint = "Digite o texto para enviar à TV"
            setTextColor(white)
            setHintTextColor(muted)
            minLines = 2
            gravity = Gravity.TOP
        }
        content.addView(input)
        val keyRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        keyRow.addView(pill("APAGAR", surfaceRaised) { sendKey("Backspace") }, LinearLayout.LayoutParams(0, -2, 1f))
        keyRow.addView(spaceWidth(8))
        keyRow.addView(pill("ENTER", surfaceRaised) { sendKey("Enter") }, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(space(8))
        content.addView(keyRow)
        AlertDialog.Builder(this)
            .setTitle("Teclado Nexora")
            .setMessage("Deixe um campo de texto aberto na Roku antes de enviar.")
            .setView(content)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Enviar texto") { _, _ ->
                val value = input.text.toString()
                ui.launch {
                    runCatching { client.typeText(target.ip, value) }
                        .onSuccess { statusText.text = "Texto enviado" }
                        .onFailure { showFailure(it) }
                }
            }.show()
    }

    private fun startVoiceInput() {
        val target = device
        if (target == null) {
            Toast.makeText(this, "Conecte uma Roku TV primeiro", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale o texto para enviar à Roku")
        }
        try {
            startActivityForResult(intent, voiceRequestCode)
        } catch (_: Exception) {
            Toast.makeText(this, "Reconhecimento de voz indisponível neste aparelho", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Uses activity result API for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == voiceRequestCode && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            val target = device ?: return
            ui.launch {
                runCatching { client.typeText(target.ip, spoken) }
                    .onSuccess { statusText.text = "Texto reconhecido enviado" }
                    .onFailure { showFailure(it) }
            }
        }
    }

    private fun showApps() {
        val target = device
        if (target == null) {
            Toast.makeText(this, "Conecte uma Roku TV primeiro", Toast.LENGTH_SHORT).show()
            return
        }
        statusText.text = "Carregando aplicativos da TV..."
        ui.launch {
            runCatching { client.apps(target.ip) }
                .onSuccess { apps ->
                    if (apps.isEmpty()) {
                        statusText.text = "Nenhum aplicativo retornado pela TV"
                        return@onSuccess
                    }
                    statusText.text = "${apps.size} aplicativos encontrados"
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Aplicativos instalados")
                        .setItems(apps.map { it.name }.toTypedArray()) { _, index ->
                            ui.launch {
                                runCatching { client.launch(target.ip, apps[index].id) }
                                    .onSuccess { statusText.text = "Abrindo ${apps[index].name}..." }
                                    .onFailure { showFailure(it) }
                            }
                        }
                        .setNegativeButton("Fechar", null)
                        .show()
                }
                .onFailure { showFailure(it) }
        }
    }

    private fun showTouchpad() {
        val target = device
        if (target == null) {
            Toast.makeText(this, "Conecte uma Roku TV primeiro", Toast.LENGTH_SHORT).show()
            return
        }
        val pad = TextView(this).apply {
            text = "\n\n\n\n\n\n\n\n\n\n\nDESLIZE PARA NAVEGAR\nTOQUE PARA SELECIONAR\n\n\n\n\n\n\n\n\n"
            gravity = Gravity.CENTER
            textSize = 12f
            letterSpacing = 0.08f
            setTextColor(white)
            background = rounded(surfaceRaised, 22)
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        var startX = 0f
        var startY = 0f
        pad.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = event.x - startX
                    val dy = event.y - startY
                    val key = when {
                        abs(dx) < dp(22) && abs(dy) < dp(22) -> "Select"
                        abs(dx) > abs(dy) -> if (dx > 0) "Right" else "Left"
                        else -> if (dy > 0) "Down" else "Up"
                    }
                    view.performClick()
                    ui.launch { runCatching { client.keypress(target.ip, key) }.onFailure { showFailure(it) } }
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> true
            }
        }
        pad.setOnClickListener { /* Gesture handled by touch listener. */ }
        AlertDialog.Builder(this)
            .setTitle("Touchpad Nexora")
            .setView(pad)
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun showDeviceDetails() {
        val target = device
        if (target == null) {
            AlertDialog.Builder(this).setTitle("Nexora Remote Control")
                .setMessage("Nenhuma Roku conectada. Use Buscar TV ou Conectar por IP.")
                .setPositiveButton("OK", null).show()
            return
        }
        val details = buildString {
            append("Nome: ${target.name}\n")
            append("Endereço: ${target.ip}\n")
            append("Modelo: ${target.model.ifBlank { "Não informado" }}\n")
            if (target.modelNumber.isNotBlank()) append("Número do modelo: ${target.modelNumber}\n")
            if (target.serial.isNotBlank()) append("Série: ${target.serial}\n")
            if (target.softwareVersion.isNotBlank()) append("Software: ${target.softwareVersion}\n")
            append("\nRecursos informados pela TV:\n")
            append("Find Remote: ${yesNo(target.supportsFindRemote)}\n")
            append("Controle de energia: ${yesNo(target.supportsTvPower)}\n")
            append("Controle de áudio: ${yesNo(target.supportsAudioVolume)}")
        }
        AlertDialog.Builder(this)
            .setTitle("Detalhes da Roku")
            .setMessage(details)
            .setPositiveButton("Atualizar") { _, _ ->
                ui.launch {
                    runCatching { client.queryDevice(target.ip) }
                        .onSuccess { setConnectedDevice(it, false) }
                        .onFailure { showFailure(it) }
                }
            }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun yesNo(value: Boolean) = if (value) "Suportado" else "Não informado"

    private fun showFailure(error: Throwable) {
        if (error is CancellationException) return
        val message = error.message ?: "Erro de comunicação"
        statusText.text = message
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        ui.cancel()
    }
}
