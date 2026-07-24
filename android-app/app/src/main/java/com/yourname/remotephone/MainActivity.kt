package com.yourname.remotephoneScreenCaptureService.mediaProjection =
       projectionManager.getMediaProjection(result.resultCode, result.data!!)

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val projectionManager by lazy {
        getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            ScreenCaptureService.permissionResultData = result.data
            startForegroundService(Intent(this, ScreenCaptureService::class.java))
        } else {
            Toast.makeText(this, "Screen capture permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main) // simple layout: two EditTexts + one Button

        val prefs = getSharedPreferences("remote_phone", MODE_PRIVATE)
        val relayInput = findViewById<EditText>(R.id.relayUrlInput)
        val tokenInput = findViewById<EditText>(R.id.tokenInput)
        val startBtn = findViewById<Button>(R.id.startBtn)

        // Restore last-used relay URL/token so boot-time relaunch only needs one tap.
        relayInput.setText(prefs.getString("relay_url", ""))
        tokenInput.setText(prefs.getString("pair_token", ""))

        startBtn.setOnClickListener {
            val url = relayInput.text.toString().trim()
            val token = tokenInput.text.toString().trim()
            if (url.isEmpty() || token.isEmpty()) {
                Toast.makeText(this, "Enter relay URL and token", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit().putString("relay_url", url).putString("pair_token", token).apply()
            ScreenCaptureService.relayUrl = url
            ScreenCaptureService.pairToken = token
            screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
        }

        // If launched by BootReceiver and we already have saved credentials,
        // surface the start button prominently - Android still requires an
        // explicit tap for the MediaProjection consent dialog, this can't be
        // skipped, but we avoid making you re-type the URL/token.
        if (intent.getBooleanExtra("auto_resume_after_boot", false)) {
            Toast.makeText(this, "Phone restarted - tap Start to resume remote control", Toast.LENGTH_LONG).show()
        }
    }
}

/*
 * res/layout/activity_main.xml (create this file):
 *
 * <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
 *     android:orientation="vertical" android:layout_width="match_parent"
 *     android:layout_height="match_parent" android:padding="24dp">
 *   <EditText android:id="@+id/relayUrlInput" android:hint="wss://your-vps/relay"
 *       android:layout_width="match_parent" android:layout_height="wrap_content" />
 *   <EditText android:id="@+id/tokenInput" android:hint="pairing token"
 *       android:inputType="textPassword"
 *       android:layout_width="match_parent" android:layout_height="wrap_content" />
 *   <Button android:id="@+id/startBtn" android:text="Start remote control"
 *       android:layout_width="wrap_content" android:layout_height="wrap_content" />
 * </LinearLayout>
 */
