package com.clipforge.ai

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.widget.*
import android.text.InputType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 9, 10)
    private val panel = Color.rgb(23, 23, 25)
    private val red = Color.rgb(255, 52, 52)
    private val http = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.MINUTES)
        .writeTimeout(20, TimeUnit.MINUTES)
        .build()

    private var selectedVideo: Uri? = null
    private var pendingZip: File? = null
    private lateinit var urlInput: EditText
    private lateinit var keyInput: EditText
    private lateinit var status: TextView
    private lateinit var create: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 30, 22, 24)
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(TextView(this).apply {
            text = "CLIPFORGE  AI"
            textSize = 27f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            letterSpacing = .06f
        })
        content.addView(TextView(this).apply {
            text = "TURN LONG VIDEOS INTO SHORTS"
            textSize = 11f; letterSpacing = .15f
            setTextColor(red); setPadding(0, 7, 0, 26)
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 18)
            setBackgroundColor(panel)
        }
        card.addView(TextView(this).apply {
            text = "Create your Shorts"; textSize = 21f
            setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        card.addView(TextView(this).apply {
            text = "Upload a video you own or have permission to edit. ClipForge finds the best moments, adds captions and exports vertical MP4 clips."
            textSize = 13f; setTextColor(Color.LTGRAY); setPadding(0, 8, 0, 16)
        })

        card.addView(TextView(this).apply {
            text = "PROCESSING SERVER"; textSize = 11f
            setTextColor(red); setPadding(0, 2, 0, 6)
        })
        urlInput = EditText(this).apply {
            hint = "Your Render server URL"
            setHintTextColor(Color.GRAY); setTextColor(Color.WHITE)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
            setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.rgb(38, 38, 40))
            setText(getPreferences(MODE_PRIVATE).getString("api_url", "https://clipforge-ai-api-qff7.onrender.com"))
        }
        card.addView(urlInput, LinearLayout.LayoutParams(-1, -2))

        card.addView(TextView(this).apply {
            text = "GEMINI API KEY"; textSize = 11f
            setTextColor(red); setPadding(0, 16, 0, 6)
        })
        keyInput = EditText(this).apply {
            hint = "Paste your Gemini API key"
            setHintTextColor(Color.GRAY); setTextColor(Color.WHITE)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.rgb(38, 38, 40))
            setText(getPreferences(MODE_PRIVATE).getString("gemini_key", ""))
        }
        card.addView(keyInput, LinearLayout.LayoutParams(-1, -2))
        card.addView(TextView(this).apply {
            text = "Your key is kept in this app's private storage and sent only to the processing server above over HTTPS."
            textSize = 11f; setTextColor(Color.GRAY); setPadding(2, 6, 2, 8)
        })

        val upload = Button(this).apply { text = "CHOOSE VIDEO FILE"; isAllCaps = false }
        card.addView(upload, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
        status = TextView(this).apply {
            text = "No video selected"; textSize = 12f
            setTextColor(Color.LTGRAY); setPadding(0, 12, 0, 4)
        }
        card.addView(status)
        upload.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "video/*"
            }
            startActivityForResult(intent, 41)
        }

        create = Button(this).apply {
            text = "GENERATE SHORTS"; isAllCaps = false
            setTextColor(Color.WHITE); setBackgroundColor(red)
        }
        card.addView(create, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 })
        create.setOnClickListener { generateShorts() }

        content.addView(card)
        content.addView(TextView(this).apply {
            text = "YOUR SHORTS\n\nFinished 9:16 MP4 clips will be saved as a ZIP file on your phone."
            textSize = 15f; setTextColor(Color.WHITE); setPadding(2, 28, 2, 12)
        })
        content.addView(TextView(this).apply {
            text = "Designed for mobile • 9:16 exports • MP4 downloads"
            textSize = 11f; setTextColor(Color.GRAY); gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        })
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun generateShorts() {
        val uri = selectedVideo
        val base = urlInput.text.toString().trim().trimEnd('/')
        val apiKey = keyInput.text.toString().trim()
        if (uri == null) {
            Toast.makeText(this, "Choose a video first.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!base.startsWith("https://")) {
            Toast.makeText(this, "Enter your HTTPS processing server URL first.", Toast.LENGTH_LONG).show()
            return
        }
        if (apiKey.isBlank()) {
            Toast.makeText(this, "Paste your Gemini API key first.", Toast.LENGTH_LONG).show()
            return
        }
        getPreferences(MODE_PRIVATE).edit()
            .putString("api_url", base)
            .putString("gemini_key", apiKey)
            .apply()
        create.isEnabled = false
        create.text = "UPLOADING & EDITING..."
        status.text = "Uploading video. Keep the app open while ClipForge edits it."

        Thread {
            try {
                val mime = contentResolver.getType(uri) ?: "video/mp4"
                val videoBody = object : RequestBody() {
                    override fun contentType() = mime.toMediaType()
                    override fun writeTo(sink: BufferedSink) {
                        contentResolver.openInputStream(uri).use { input ->
                            if (input == null) throw IOException("Could not read the selected video.")
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                sink.write(buffer, 0, n)
                            }
                        }
                    }
                }
                val multipart = MultipartBody.Builder().setType(MultipartBody.FORM)
                    .addFormDataPart("count", "5")
                    .addFormDataPart("duration", "45")
                    .addFormDataPart("video", "upload.mp4", videoBody)
                    .build()
                val request = Request.Builder()
                    .url("$base/api/shorts")
                    .header("X-Gemini-API-Key", apiKey)
                    .post(multipart)
                    .build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val message = response.body?.string() ?: "Server error"
                        throw IOException(message.take(350))
                    }
                    val body = response.body ?: throw IOException("The server returned an empty file.")
                    val file = File(cacheDir, "ClipForge_Shorts.zip")
                    body.byteStream().use { input -> file.outputStream().use { output -> input.copyTo(output) } }
                    pendingZip = file
                }
                runOnUiThread {
                    status.text = "Your Shorts are ready. Choose where to save the ZIP."
                    create.text = "SAVE MY SHORTS"
                    create.isEnabled = true
                    val save = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "application/zip"
                        putExtra(Intent.EXTRA_TITLE, "ClipForge_Shorts.zip")
                    }
                    startActivityForResult(save, 42)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "Could not create Shorts: ${e.message ?: "Connection error"}"
                    create.text = "TRY AGAIN"
                    create.isEnabled = true
                }
            }
        }.start()
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41 && resultCode == RESULT_OK) {
            selectedVideo = data?.data
            selectedVideo?.let { uri ->
                try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                catch (_: Exception) {}
                status.text = "Video selected: ${uri.lastPathSegment ?: "Ready to upload"}"
            }
        } else if (requestCode == 42 && resultCode == RESULT_OK) {
            val destination = data?.data
            val source = pendingZip
            if (destination != null && source != null) {
                try {
                    contentResolver.openOutputStream(destination)?.use { out ->
                        source.inputStream().use { input -> input.copyTo(out) }
                    } ?: throw IOException("Could not save the ZIP.")
                    status.text = "Saved! Open the ZIP in your Downloads/files app and extract the Shorts."
                    Toast.makeText(this, "ClipForge Shorts saved.", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    status.text = "Save failed: ${e.message}"
                }
            }
            create.text = "GENERATE SHORTS"
        }
    }
}
