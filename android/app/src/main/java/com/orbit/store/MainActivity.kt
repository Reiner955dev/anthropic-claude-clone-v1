package com.orbit.store

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.HorizontalScrollView
import android.text.Editable
import android.text.TextWatcher
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var apiInput: EditText
    private lateinit var status: TextView
    private lateinit var catalog: LinearLayout
    private lateinit var searchInput: EditText
    private lateinit var categoryBar: LinearLayout
    private var selectedCategory = "Todas"
    private lateinit var connectButton: Button
    private lateinit var installButton: Button
    private var activeDownloadId = -1L
    private var downloadedApk: File? = null
    private var expectedSha256: String? = null
    private val executor = Executors.newSingleThreadExecutor()
    private val apps = mutableListOf<JSONObject>()
    private val prefs by lazy { getSharedPreferences("orbit_store", Context.MODE_PRIVATE) }

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id == activeDownloadId) verifyCompletedDownload(id)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        restoreDownloadState()
        buildScreen()
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(downloadReceiver, filter)
        resumeOrVerifySavedDownload()
        val savedApi = prefs.getString("api_base", "") ?: ""
        if (savedApi.isNotBlank()) {
            apiInput.setText(savedApi)
            loadCatalog()
        }
    }

    private fun restoreDownloadState() {
        activeDownloadId = prefs.getLong("download_id", -1L)
        expectedSha256 = prefs.getString("expected_sha256", null)
        downloadedApk = prefs.getString("file_path", null)?.let { File(it) }
    }

    private fun persistDownloadState() {
        prefs.edit().putLong("download_id", activeDownloadId)
            .putString("expected_sha256", expectedSha256)
            .putString("file_path", downloadedApk?.absolutePath).apply()
    }

    private fun clearDownloadState(deleteFile: Boolean) {
        if (deleteFile) downloadedApk?.delete()
        prefs.edit().remove("download_id").remove("expected_sha256").remove("file_path").apply()
        activeDownloadId = -1L
        expectedSha256 = null
        downloadedApk = null
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun params(width: Int = ViewGroup.LayoutParams.MATCH_PARENT, height: Int = ViewGroup.LayoutParams.WRAP_CONTENT) =
        LinearLayout.LayoutParams(width, height)

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFF6F7FC.toInt())
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(24))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF211B45.toInt(), 0xFF493A86.toInt(), 0xFF6755C8.toInt())
            ).apply { cornerRadius = dp(24).toFloat() }
            elevation = dp(3).toFloat()
        }
        val brandRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brandMark = TextView(this).apply {
            text = "O"; textSize = 17f; setTypeface(typeface, Typeface.BOLD)
            setTextColor(0xFF2B225A.toInt()); gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFFFFFFFF.toInt()); cornerRadius = dp(12).toFloat()
            }
        }
        brandRow.addView(brandMark, params(dp(38), dp(38)))
        brandRow.addView(text("ORBIT STORE", 13f, 0xFFE6E0FF.toInt(), true).apply {
            setPadding(dp(10), 0, 0, 0)
        })
        hero.addView(brandRow)
        hero.addView(text("Descubre tu\npróxima app favorita", 28f, 0xFFFFFFFF.toInt(), true).apply {
            setPadding(0, dp(22), 0, dp(8))
        })
        hero.addView(text("Aplicaciones seleccionadas, descargas seguras y versiones verificadas.", 14f, 0xFFE5E1F7.toInt()))
        content.addView(hero, params().apply { bottomMargin = dp(18) })

        val cloudCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFFFFFFFF.toInt()); cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0xFFE8E9F2.toInt())
            }
            elevation = dp(1).toFloat()
        }
        val cloudTitle = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        cloudTitle.addView(text("Conexión a Orbit Cloud", 16f, 0xFF20243A.toInt(), true), LinearLayout.LayoutParams(0, -2, 1f))
        cloudTitle.addView(text("HTTPS", 10f, 0xFF4D3AA7.toInt(), true).apply {
            setPadding(dp(9), dp(5), dp(9), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFFF0EDFF.toInt()); cornerRadius = dp(20).toFloat()
            }
        })
        cloudCard.addView(cloudTitle)
        cloudCard.addView(text("Conecta con el servidor para cargar el catálogo.", 12f, 0xFF777B8E.toInt()).apply {
            setPadding(0, dp(5), 0, dp(12))
        })
        val connection = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        apiInput = EditText(this).apply {
            hint = "https://tu-servidor.com"
            textSize = 13f
            setSingleLine(true)
            setTextColor(0xFF20243A.toInt())
            setHintTextColor(0xFF9296A6.toInt())
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFFF8F9FD.toInt()); cornerRadius = dp(12).toFloat()
                setStroke(dp(1), 0xFFE2E4EF.toInt())
            }
        }
        connection.addView(apiInput, LinearLayout.LayoutParams(0, dp(48), 1f))
        connectButton = Button(this).apply {
            text = "Conectar"; textSize = 12f; isAllCaps = false
            setTextColor(0xFFFFFFFF.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF5948B7.toInt()); cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { loadCatalog() }
        }
        connection.addView(connectButton, params(dp(104), dp(48)).apply { leftMargin = dp(8) })
        cloudCard.addView(connection)
        status = text("Sin conexión al servidor", 12f, 0xFF777B8E.toInt()).apply {
            setPadding(0, dp(12), 0, 0)
        }
        cloudCard.addView(status)
        content.addView(cloudCard, params().apply { bottomMargin = dp(22) })

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(12))
        }
        val titleStack = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleStack.addView(text("Explora aplicaciones", 20f, 0xFF20243A.toInt(), true))
        titleStack.addView(text("Catálogo de Orbit Store", 12f, 0xFF85899A.toInt()).apply {
            setPadding(0, dp(3), 0, 0)
        })
        titleRow.addView(titleStack, LinearLayout.LayoutParams(0, -2, 1f))
        titleRow.addView(Button(this).apply {
            text = "Actualizar"; textSize = 11f; isAllCaps = false
            setTextColor(0xFF4D3AA7.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFFEDEAFF.toInt()); cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { loadCatalog() }
        }, params(dp(104), dp(42)))
        content.addView(titleRow)

        searchInput = EditText(this).apply {
            hint = "Buscar aplicaciones..."
            textSize = 14f
            setSingleLine(true)
            setTextColor(0xFF20243A.toInt())
            setHintTextColor(0xFF9296A6.toInt())
            setPadding(dp(15), dp(10), dp(15), dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFFFFFFFF.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), 0xFFE5E6EF.toInt())
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderCatalog() }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        content.addView(searchInput, params().apply { bottomMargin = dp(10) })

        val categoryScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        categoryBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        categoryScroll.addView(categoryBar)
        content.addView(categoryScroll, params().apply { bottomMargin = dp(12) })

        catalog = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(12))
        }
        content.addView(catalog, params())
        scroll.addView(content)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        installButton = Button(this).apply {
            text = "Abrir instalador de Android"
            isAllCaps = false
            isEnabled = false
            setTextColor(0xFFFFFFFF.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFFB8B5C8.toInt()); cornerRadius = dp(14).toFloat()
            }
            setOnClickListener { openSystemInstaller() }
        }
        page.addView(installButton, params().apply { setMargins(dp(18), dp(8), dp(18), dp(14)) })
        setContentView(page)
        renderEmpty("Conecta Orbit Cloud para descubrir las aplicaciones disponibles.")
    }

    private fun apiBase(base: String): String = base.trimEnd('/').let { if (it.endsWith("/api")) it else "$it/api" }

    private fun loadCatalog() {
        val base = apiInput.text.toString().trim().trimEnd('/')
        if (!base.startsWith("https://")) {
            status.text = "La dirección de Orbit Cloud debe comenzar con HTTPS."
            return
        }
        prefs.edit().putString("api_base", base).apply()
        connectButton.isEnabled = false
        status.text = "Conectando y cargando aplicaciones..."
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = URL("${apiBase(base)}/apps").openConnection() as HttpURLConnection
                connection.connectTimeout = 15000
                connection.readTimeout = 20000
                connection.setRequestProperty("Accept", "application/json")
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() } ?: ""
                if (code !in 200..299) throw IllegalStateException("Orbit Cloud respondió HTTP $code")
                val result = JSONObject(body).optJSONArray("apps")
                    ?: throw IllegalStateException("La respuesta no contiene el catálogo.")
                val loaded = mutableListOf<JSONObject>()
                for (i in 0 until result.length()) loaded.add(result.getJSONObject(i))
                runOnUiThread {
                    apps.clear()
                    apps.addAll(loaded)
                    status.text = if (apps.isEmpty()) "Todavía no hay aplicaciones publicadas." else "${apps.size} aplicación(es) disponibles."
                    renderCatalog()
                    connectButton.isEnabled = true
                }
            } catch (error: Exception) {
                runOnUiThread {
                    status.text = "No se pudo cargar el catálogo: ${error.message ?: "error de conexión"}"
                    renderEmpty("Revisa la URL y vuelve a conectar.")
                    connectButton.isEnabled = true
                }
            } finally { connection?.disconnect() }
        }
    }

    private fun renderEmpty(message: String) {
        catalog.removeAllViews()
        val empty = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(28), dp(22), dp(28))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFFFFFFFF.toInt()); cornerRadius = dp(18).toFloat()
                setStroke(dp(1), 0xFFE8E9F2.toInt())
            }
        }
        val symbol = TextView(this).apply {
            text = "✦"; textSize = 28f; setTextColor(0xFF6958C5.toInt()); gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFFF0EDFF.toInt()); cornerRadius = dp(20).toFloat()
            }
        }
        empty.addView(symbol, params(dp(58), dp(58)))
        empty.addView(text("Tu catálogo te espera", 16f, 0xFF30334A.toInt(), true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(5))
        })
        empty.addView(text(message, 13f, 0xFF777B8E.toInt()).apply {
            gravity = Gravity.CENTER
        })
        catalog.addView(empty, params().apply { topMargin = dp(4) })
    }

    private fun renderCategories() {
        categoryBar.removeAllViews()
        val categories = listOf("Todas") + apps.map { it.optString("category", "Aplicación").ifBlank { "Aplicación" } }.distinct().sorted()
        categories.forEach { category ->
            val selected = selectedCategory == category
            val chip = Button(this).apply {
                text = category
                textSize = 11f
                isAllCaps = false
                minHeight = dp(36)
                minimumHeight = dp(36)
                setPadding(dp(14), 0, dp(14), 0)
                setTextColor(if (selected) 0xFFFFFFFF.toInt() else 0xFF514A70.toInt())
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(if (selected) 0xFF5948B7.toInt() else 0xFFFFFFFF.toInt())
                    cornerRadius = dp(20).toFloat()
                    if (!selected) setStroke(dp(1), 0xFFE6E4EF.toInt())
                }
                setOnClickListener {
                    selectedCategory = category
                    renderCatalog()
                }
            }
            categoryBar.addView(chip, params().apply { rightMargin = dp(7) })
        }
    }

    private fun renderCatalog() {
        catalog.removeAllViews()
        renderCategories()
        if (apps.isEmpty()) {
            renderEmpty("No hay aplicaciones publicadas por ahora. Vuelve a revisar más tarde.")
            return
        }
        val query = searchInput.text.toString().trim()
        val visibleApps = apps.filter { app ->
            val category = app.optString("category", "Aplicación").ifBlank { "Aplicación" }
            val matchesCategory = selectedCategory == "Todas" || category == selectedCategory
            val searchable = listOf(app.optString("title"), app.optString("description"), category, app.optString("package_name"))
                .joinToString(" ").lowercase(Locale.getDefault())
            matchesCategory && (query.isBlank() || searchable.contains(query.lowercase(Locale.getDefault())))
        }
        if (visibleApps.isEmpty()) {
            renderEmpty("No encontramos aplicaciones con esos filtros. Prueba otra búsqueda o categoría.")
            return
        }
        visibleApps.forEach { app ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(16), dp(16), dp(14))
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(0xFFFFFFFF.toInt())
                    cornerRadius = dp(18).toFloat()
                    setStroke(dp(1), 0xFFE7E8F1.toInt())
                }
                elevation = dp(1).toFloat()
            }
            val heading = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val icon = TextView(this).apply {
                text = app.optString("title", "A").take(1).uppercase(Locale.getDefault())
                textSize = 21f; setTypeface(typeface, Typeface.BOLD); setTextColor(0xFFFFFFFF.toInt())
                gravity = Gravity.CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(0xFF6755C8.toInt()); cornerRadius = dp(14).toFloat()
                }
            }
            heading.addView(icon, params(dp(52), dp(52)))
            val names = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, 0, 0)
            }
            names.addView(text(app.optString("title", "Aplicación"), 16f, 0xFF20243A.toInt(), true))
            names.addView(text(app.optString("category", "Aplicación") + "  ·  v" + app.optString("version_name", "—"), 12f, 0xFF85899A.toInt()).apply {
                setPadding(0, dp(4), 0, 0)
            })
            heading.addView(names, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(heading)
            val description = app.optString("description", "").ifBlank { "Aplicación publicada en Orbit Store." }
            card.addView(text(description, 13f, 0xFF596076.toInt()).apply {
                setPadding(0, dp(14), 0, dp(12))
            })
            val download = Button(this).apply {
                text = "Descargar y verificar  ↓"
                textSize = 12f; isAllCaps = false
                setTextColor(0xFFFFFFFF.toInt())
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(0xFF5948B7.toInt()); cornerRadius = dp(12).toFloat()
                }
                setOnClickListener { fetchVersionAndDownload(app) }
            }
            card.addView(download, params().apply { topMargin = dp(2) })
            catalog.addView(card, params().apply { bottomMargin = dp(12) })
        }
    }

    private fun fetchVersionAndDownload(app: JSONObject) {
        val base = apiInput.text.toString().trim().trimEnd('/')
        val versionId = app.optString("version_id", "")
        if (versionId.isBlank()) {
            status.text = "Esta aplicación no tiene una versión publicada válida."
            return
        }
        status.text = "Consultando versión de ${app.optString("title", "la aplicación")}..."
        installButton.isEnabled = false
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = URL("${apiBase(base)}/apps/" + Uri.encode(versionId) + "/download").openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 20000
                connection.setRequestProperty("Accept", "application/json")
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() } ?: ""
                if (code !in 200..299) throw IllegalStateException("Orbit Cloud respondió HTTP $code")
                val data = JSONObject(body)
                val url = data.getString("url")
                val hash = data.getString("sha256").lowercase(Locale.US)
                if (!url.startsWith("https://")) throw IllegalStateException("El enlace firmado no usa HTTPS.")
                if (!hash.matches(Regex("^[a-f0-9]{64}$"))) throw IllegalStateException("SHA-256 inválido.")
                runOnUiThread {
                    expectedSha256 = hash
                    enqueueDownload(url, data.optString("fileName", "orbit-app.apk"))
                }
            } catch (error: Exception) {
                runOnUiThread { status.text = "No se pudo iniciar la descarga: ${error.message ?: "error"}" }
            } finally { connection?.disconnect() }
        }
    }

    private fun enqueueDownload(url: String, suggestedName: String) {
        val safeName = suggestedName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "orbit-app.apk" }
        val fileName = "orbit-${System.currentTimeMillis()}-$safeName"
        downloadedApk = File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName)
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("Orbit Store")
            .setDescription("Descargando APK para verificar su integridad")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, fileName)
        activeDownloadId = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
        persistDownloadState()
        status.text = "Descarga iniciada. SHA-256 se comprobará automáticamente."
    }

    private fun resumeOrVerifySavedDownload() {
        if (activeDownloadId <= 0L) return
        val cursor = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager)
            .query(DownloadManager.Query().setFilterById(activeDownloadId))
        cursor.use {
            if (!it.moveToFirst()) {
                clearDownloadState(true)
                return
            }
            when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_SUCCESSFUL -> verifyCompletedDownload(activeDownloadId)
                DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED ->
                    statusOrLater("Descarga en curso; se verificará al terminar.")
                else -> {
                    clearDownloadState(true)
                    statusOrLater("La descarga anterior falló. Puedes volver a intentarlo.")
                }
            }
        }
    }

    private fun statusOrLater(message: String) {
        if (::status.isInitialized) status.text = message
    }

    private fun verifyCompletedDownload(id: Long) {
        val cursor = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).query(DownloadManager.Query().setFilterById(id))
        cursor.use {
            if (!it.moveToFirst() || it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) != DownloadManager.STATUS_SUCCESSFUL) {
                clearDownloadState(true)
                status.text = "La descarga no terminó correctamente. No se abrirá el instalador."
                return
            }
        }
        val file = downloadedApk
        if (file == null || !file.isFile) {
            clearDownloadState(true); status.text = "No se encontró el archivo descargado."; return
        }
        val actual = sha256(file)
        if (expectedSha256 == null || !actual.equals(expectedSha256, true)) {
            clearDownloadState(true)
            status.text = "La huella no coincide. Archivo descartado; no se instalará."
            installButton.isEnabled = false
            return
        }
        status.text = "Integridad comprobada. Ya puedes abrir el instalador oficial de Android."
        installButton.isEnabled = true
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun openSystemInstaller() {
        val file = downloadedApk
        if (file == null || !file.isFile) { status.text = "Primero descarga y verifica un APK."; return }
        if (android.os.Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            status.text = "Android requiere autorizar esta fuente antes de continuar."
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
    }

    override fun onDestroy() {
        try { unregisterReceiver(downloadReceiver) } catch (_: IllegalArgumentException) {}
        executor.shutdownNow()
        super.onDestroy()
    }
}
