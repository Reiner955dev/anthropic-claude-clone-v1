package com.orbit.store

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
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
    private lateinit var versionInput: EditText
    private lateinit var status: TextView
    private lateinit var installButton: Button
    private var activeDownloadId = -1L
    private var downloadedApk: File? = null
    private var expectedSha256: String? = null
    private val executor = Executors.newSingleThreadExecutor()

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
    }

    private fun downloadPreferences() = getSharedPreferences("orbit_download_state", Context.MODE_PRIVATE)

    private fun restoreDownloadState() {
        val prefs = downloadPreferences()
        activeDownloadId = prefs.getLong("download_id", -1L)
        expectedSha256 = prefs.getString("expected_sha256", null)
        downloadedApk = prefs.getString("file_path", null)?.let { File(it) }
    }

    private fun persistDownloadState() {
        downloadPreferences().edit()
            .putLong("download_id", activeDownloadId)
            .putString("expected_sha256", expectedSha256)
            .putString("file_path", downloadedApk?.absolutePath)
            .apply()
    }

    private fun clearDownloadState(deleteFile: Boolean) {
        if (deleteFile) downloadedApk?.delete()
        downloadPreferences().edit().clear().apply()
        activeDownloadId = -1L
        expectedSha256 = null
        downloadedApk = null
    }

    private fun resumeOrVerifySavedDownload() {
        val id = activeDownloadId
        if (id <= 0L) {
            status.text = "Estado: esperando una versión."
            return
        }
        val cursor = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager)
            .query(DownloadManager.Query().setFilterById(id))
        cursor.use {
            if (!it.moveToFirst()) {
                clearDownloadState(deleteFile = true)
                status.text = "La descarga anterior ya no está disponible. Inicia una nueva."
                return
            }
            when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_SUCCESSFUL -> verifyCompletedDownload(id)
                DownloadManager.STATUS_PENDING,
                DownloadManager.STATUS_RUNNING,
                DownloadManager.STATUS_PAUSED -> status.text = "Descarga en curso. Se verificará automáticamente al terminar."
                else -> {
                    clearDownloadState(deleteFile = true)
                    status.text = "La descarga anterior falló. Puedes intentarlo de nuevo."
                }
            }
        }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
            setBackgroundColor(0xFFF5F6FC.toInt())
        }
        root.addView(TextView(this).apply { text = "ORBIT STORE"; textSize = 13f; setTextColor(0xFF6554C0.toInt()) })
        root.addView(TextView(this).apply {
            text = "Descarga verificada"; textSize = 27f; setTextColor(0xFF17213A.toInt()); setPadding(0,12,0,8)
        })
        root.addView(TextView(this).apply {
            text = "Conecta con Orbit Cloud usando la URL de la API y el ID de una versión publicada. Se verifica SHA-256 antes de abrir el instalador oficial."
            textSize = 14f; setTextColor(0xFF5E6A82.toInt())
        })
        apiInput = field("API HTTPS, por ejemplo https://tu-dominio/api")
        versionInput = field("ID de versión de Orbit Store")
        root.addView(apiInput); root.addView(versionInput)
        root.addView(Button(this).apply {
            text = "Consultar versión, descargar y verificar"
            setOnClickListener { fetchVersionAndDownload() }
        }, matchWidth())
        status = TextView(this).apply {
            text = "Estado: esperando una versión."
            textSize = 13f; setTextColor(0xFF42506A.toInt()); setPadding(0,20,0,12)
        }
        root.addView(status)
        installButton = Button(this).apply {
            text = "Abrir instalador de Android"; isEnabled = false
            setOnClickListener { openSystemInstaller() }
        }
        root.addView(installButton, matchWidth())
        setContentView(root)
    }

    private fun field(hintText: String) = EditText(this).apply {
        hint = hintText; textSize = 14f; setSingleLine(true); setPadding(16,12,16,12)
    }
    private fun matchWidth() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin=14 }

    private fun fetchVersionAndDownload() {
        val base=apiInput.text.toString().trim().trimEnd('/')
        val versionId=versionInput.text.toString().trim()
        if(!base.startsWith("https://")) { status.text="La API debe usar HTTPS."; return }
        if(versionId.isBlank()) { status.text="Introduce el ID de versión."; return }
        installButton.isEnabled=false
        status.text="Consultando Orbit Cloud..."
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection=URL(base+"/apps/"+Uri.encode(versionId)+"/download").openConnection() as HttpURLConnection
                connection.requestMethod="GET"
                connection.connectTimeout=15000
                connection.readTimeout=20000
                connection.setRequestProperty("Accept","application/json")
                val code=connection.responseCode
                val body=(if(code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() } ?: ""
                if(code !in 200..299) throw IllegalStateException("Orbit Cloud respondió HTTP $code")
                val data=JSONObject(body)
                val url=data.getString("url")
                val hash=data.getString("sha256").lowercase(Locale.US)
                if(!url.startsWith("https://")) throw IllegalStateException("El enlace firmado no usa HTTPS.")
                if(!hash.matches(Regex("^[a-f0-9]{64}$"))) throw IllegalStateException("Orbit Cloud devolvió un SHA-256 inválido.")
                runOnUiThread {
                    expectedSha256=hash
                    enqueueDownload(url,data.optString("fileName","orbit-app.apk"))
                }
            } catch(error: Exception) {
                runOnUiThread { status.text="No se pudo obtener la versión: "+(error.message ?: "error de conexión") }
            } finally { connection?.disconnect() }
        }
    }

    private fun enqueueDownload(url:String, suggestedName:String) {
        val safeName=suggestedName.replace(Regex("[^A-Za-z0-9._-]"),"_").take(80).ifBlank { "orbit-app.apk" }
        val fileName="orbit-${System.currentTimeMillis()}-$safeName"
        downloadedApk=File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),fileName)
        val request=DownloadManager.Request(Uri.parse(url))
            .setTitle("Orbit Store")
            .setDescription("Descargando APK para verificar su integridad")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(this,Environment.DIRECTORY_DOWNLOADS,fileName)
        activeDownloadId=(getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
        persistDownloadState()
        status.text="Descarga iniciada. Se comprobará SHA-256 antes de permitir la instalación."
    }

    private fun verifyCompletedDownload(id:Long) {
        val cursor=(getSystemService(DOWNLOAD_SERVICE) as DownloadManager).query(DownloadManager.Query().setFilterById(id))
        cursor.use {
            if(!it.moveToFirst()) { status.text="No se pudo consultar la descarga."; return }
            val result=it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            if(result!=DownloadManager.STATUS_SUCCESSFUL) {
                clearDownloadState(deleteFile = true)
                status.text="La descarga no terminó correctamente. No se abrirá el instalador."
                return
            }
        }
        val file=downloadedApk
        if(file==null||!file.isFile) { clearDownloadState(deleteFile = true); status.text="No se encontró el archivo descargado."; return }
        val actual=sha256(file)
        val expected=expectedSha256
        if(expected==null||!actual.equals(expected,true)) {
            clearDownloadState(deleteFile = true)
            status.text="La huella no coincide. Archivo descartado; no se instalará."
            installButton.isEnabled=false; return
        }
        status.text="Integridad comprobada. Pulsa para abrir el instalador oficial de Android."
        installButton.isEnabled=true
    }

    private fun sha256(file:File):String {
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer=ByteArray(64*1024)
            while(true) { val count=input.read(buffer); if(count<0) break; digest.update(buffer,0,count) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun openSystemInstaller() {
        val file=downloadedApk
        if(file==null||!file.isFile) { status.text="Primero descarga y verifica un APK."; return }
        if(android.os.Build.VERSION.SDK_INT>=26&&!packageManager.canRequestPackageInstalls()) {
            status.text="Android requiere que autorices esta fuente. Activa el permiso y vuelve a pulsar el botón."
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")))
            return
        }
        val uri=FileProvider.getUriForFile(this,"$packageName.fileprovider",file)
        val intent=Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri,"application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(intent)
    }

    override fun onDestroy() {
        try { unregisterReceiver(downloadReceiver) } catch (_:IllegalArgumentException) {}
        executor.shutdownNow()
        super.onDestroy()
    }
}
