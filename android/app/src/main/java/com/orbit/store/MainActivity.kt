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
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import androidx.core.content.FileProvider

class MainActivity : Activity() {
    private lateinit var urlInput: EditText
    private lateinit var hashInput: EditText
    private lateinit var status: TextView
    private lateinit var installButton: Button
    private var activeDownloadId = -1L
    private var downloadedApk: File? = null

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id == activeDownloadId) verifyCompletedDownload(id)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(downloadReceiver, filter, RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(downloadReceiver, filter)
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
            text = "Introduce el enlace HTTPS de un APK y el SHA-256 publicado por Orbit Store. Android siempre pedirá confirmar la instalación."
            textSize = 14f; setTextColor(0xFF5E6A82.toInt())
        })
        urlInput = field("URL HTTPS del APK")
        hashInput = field("SHA-256 esperado (64 caracteres)")
        root.addView(urlInput); root.addView(hashInput)
        root.addView(Button(this).apply { text = "Descargar y verificar"; setOnClickListener { startVerifiedDownload() } }, matchWidth())
        status = TextView(this).apply { text = "Estado: esperando un enlace."; textSize = 13f; setTextColor(0xFF42506A.toInt()); setPadding(0,20,0,12) }
        root.addView(status)
        installButton = Button(this).apply {
            text = "Abrir instalador de Android"; isEnabled = false
            setOnClickListener { openSystemInstaller() }
        }
        root.addView(installButton, matchWidth())
        setContentView(root)
    }

    private fun field(hintText: String) = EditText(this).apply {
        hint = hintText; textSize = 14f; singleLine = true; setPadding(16,12,16,12)
    }
    private fun matchWidth() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin=14 }

    private fun startVerifiedDownload() {
        val url=urlInput.text.toString().trim()
        val expected=hashInput.text.toString().trim().lowercase(Locale.US)
        if(!url.startsWith("https://")) { status.text="Solo se permiten enlaces HTTPS."; return }
        if(!expected.matches(Regex("^[a-f0-9]{64}$"))) { status.text="Introduce un SHA-256 válido de 64 caracteres."; return }
        val fileName="orbit-\${System.currentTimeMillis()}.apk"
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
        installButton.isEnabled=false
        status.text="Descarga iniciada. Se comprobará SHA-256 antes de abrir el instalador."
    }

    private fun verifyCompletedDownload(id:Long) {
        val cursor=(getSystemService(DOWNLOAD_SERVICE) as DownloadManager).query(DownloadManager.Query().setFilterById(id))
        cursor.use {
            if(!it.moveToFirst()) { status.text="No se pudo consultar la descarga."; return }
            val result=it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            if(result!=DownloadManager.STATUS_SUCCESSFUL) {
                status.text="La descarga no terminó correctamente. No se abrirá el instalador."
                downloadedApk?.delete(); return
            }
        }
        val file=downloadedApk
        if(file==null||!file.isFile) { status.text="No se encontró el archivo descargado."; return }
        val actual=sha256(file)
        val expected=hashInput.text.toString().trim().lowercase(Locale.US)
        if(!actual.equals(expected,true)) {
            file.delete(); status.text="La huella no coincide. Archivo descartado; no se instalará."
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
        val uri=FileProvider.getUriForFile(this,"\$packageName.fileprovider",file)
        val intent=Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri,"application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(intent)
    }

    override fun onDestroy() {
        try { unregisterReceiver(downloadReceiver) } catch (_:IllegalArgumentException) {}
        super.onDestroy()
    }
}
