package com.clipforge.ai

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import android.text.InputType

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 9, 10)
    private val panel = Color.rgb(23, 23, 25)
    private val red = Color.rgb(255, 52, 52)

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
        val brand = TextView(this).apply {
            text = "CLIPFORGE  AI"
            textSize = 27f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            letterSpacing = .06f
        }
        content.addView(brand)
        content.addView(TextView(this).apply {
            text = "TURN LONG VIDEOS INTO SHORTS"
            textSize = 11f; letterSpacing = .15f
            setTextColor(red); setPadding(0, 7, 0, 26)
        })
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(18, 18, 18, 18)
            setBackgroundColor(panel)
        }
        card.addView(TextView(this).apply {
            text = "Create your Shorts"; textSize = 21f
            setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        card.addView(TextView(this).apply {
            text = "Add a video you own or have permission to edit. Cloud processing will create vertical clips."
            textSize = 13f; setTextColor(Color.LTGRAY); setPadding(0, 8, 0, 16)
        })
        val url = EditText(this).apply {
            hint = "Paste YouTube link (reference only)"
            setHintTextColor(Color.GRAY); setTextColor(Color.WHITE)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setPadding(12, 12, 12, 12); setBackgroundColor(Color.rgb(38,38,40))
        }
        card.addView(url, LinearLayout.LayoutParams(-1, -2))
        val upload = Button(this).apply { text = "CHOOSE VIDEO FILE"; isAllCaps = false }
        card.addView(upload, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
        val status = TextView(this).apply {
            text = "No video selected"; textSize = 12f; setTextColor(Color.LTGRAY)
            setPadding(0, 12, 0, 4)
        }
        card.addView(status)
        upload.setOnClickListener {
            val intent = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).apply { type = "video/*" }
            startActivityForResult(intent, 41)
        }
        val create = Button(this).apply {
            text = "GENERATE SHORTS"; isAllCaps = false
            setTextColor(Color.WHITE); setBackgroundColor(red)
        }
        card.addView(create, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 })
        create.setOnClickListener {
            Toast.makeText(this, "Cloud processing isn't connected yet. The app needs its online processing service before it can generate clips.", Toast.LENGTH_LONG).show()
        }
        content.addView(card)
        content.addView(TextView(this).apply {
            text = "YOUR SHORTS\n\nYour finished 9:16 clips will appear here when cloud processing is connected."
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

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41 && resultCode == RESULT_OK) {
            Toast.makeText(this, "Video selected. Cloud processing still needs to be connected.", Toast.LENGTH_LONG).show()
        }
    }
}