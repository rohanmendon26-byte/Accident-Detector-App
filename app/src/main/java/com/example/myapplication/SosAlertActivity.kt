package com.example.myapplication

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.telephony.SmsManager
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri

class SosAlertActivity : AppCompatActivity() {

    private lateinit var countdownText: TextView
    private lateinit var yesBtn: Button
    private lateinit var noBtn: Button

    private var timer: CountDownTimer? = null

    private var lat: Double = 0.0
    private var lon: Double = 0.0

    private var mediaPlayer: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private var vibrator: android.os.Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_sos_alert)

        // ✅ Use alarm audio stream
        volumeControlStream = AudioManager.STREAM_ALARM

        countdownText = findViewById(R.id.countdownText)
        yesBtn = findViewById(R.id.yesBtn)
        noBtn = findViewById(R.id.noBtn)

        lat = intent.getDoubleExtra("lat", 0.0)
        lon = intent.getDoubleExtra("lon", 0.0)

        // ✅ Start siren + vibration immediately
        startSiren()
        startVibration()

        // ✅ Request SMS permission
        if (
            checkSelfPermission(Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.SEND_SMS),
                1
            )
        }

        // ✅ Start 20second countdown
        timer = object : CountDownTimer(20000, 1000) {

            override fun onTick(millisUntilFinished: Long) {

                val seconds = millisUntilFinished / 1000

                countdownText.text =
                    getString(
                        R.string.countdown_format,
                        seconds
                    )
            }

            override fun onFinish() {

                stopSiren()
                stopVibration()

                sendSOS(lat, lon)
            }

        }.start()

        // ✅ User is SAFE
        yesBtn.setOnClickListener {

            timer?.cancel()

            stopSiren()
            stopVibration()

            finish()
        }

        // ✅ User is NOT OK
        noBtn.setOnClickListener {

            timer?.cancel()

            stopSiren()
            stopVibration()

            sendSOS(lat, lon)
        }
    }

    // ✅ Send SOS
    private fun sendSOS(lat: Double, lon: Double) {

        val message =
            if (lat != 0.0 && lon != 0.0) {

                "🚨 Emergency! Accident detected. " +
                        "Location: https://maps.google.com/?q=$lat,$lon"

            } else {

                "🚨 Emergency! Accident detected. Location unavailable."
            }

        val prefs =
            getSharedPreferences("contacts", MODE_PRIVATE)

        val data =
            prefs.getString("list", "") ?: ""

        Log.d("SOS_DEBUG", "Raw contacts data: $data")

        val contacts =
            data.split(";")
                .filter { it.contains(":") }

        Log.d(
            "SOS_DEBUG",
            "Total contacts found: ${contacts.size}"
        )

        if (contacts.isEmpty()) {

            Toast.makeText(
                this,
                "No contacts saved!",
                Toast.LENGTH_SHORT
            ).show()

            finish()
            return
        }

        Toast.makeText(
            this,
            "Sending to ${contacts.size} contacts...",
            Toast.LENGTH_LONG
        ).show()

        // ✅ Send SMS to ALL contacts
        if (
            checkSelfPermission(Manifest.permission.SEND_SMS)
            == PackageManager.PERMISSION_GRANTED
        ) {

            val smsManager =
                getSystemService(SmsManager::class.java)

            for (c in contacts) {

                val partsSplit = c.split(":")

                if (partsSplit.size >= 2) {

                    val phone =
                        partsSplit[1].trim()

                    Log.d(
                        "SOS_DEBUG",
                        "Sending SMS to: $phone"
                    )

                    try {

                        val parts =
                            smsManager.divideMessage(message)

                        smsManager.sendMultipartTextMessage(
                            phone,
                            null,
                            parts,
                            null,
                            null
                        )

                        Log.d(
                            "SOS_DEBUG",
                            "SMS sent to $phone ✅"
                        )

                        Toast.makeText(
                            this,
                            "SMS sent to $phone",
                            Toast.LENGTH_SHORT
                        ).show()

                    } catch (e: Exception) {

                        Log.e(
                            "SOS_DEBUG",
                            "SMS failed to $phone: ${e.message}"
                        )

                        Toast.makeText(
                            this,
                            "SMS failed: $phone",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }

        // ✅ Open WhatsApp for ALL contacts
        for (c in contacts) {

            val partsSplit = c.split(":")

            if (partsSplit.size >= 2) {

                val phone =
                    partsSplit[1].trim()

                try {

                    val url =
                        "https://wa.me/91$phone?text=${Uri.encode(message)}"

                    val intent =
                        Intent(
                            Intent.ACTION_VIEW,
                            url.toUri()
                        )

                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

                    startActivity(intent)

                    Thread.sleep(500)

                } catch (e: Exception) {

                    Log.e(
                        "SOS_DEBUG",
                        "WhatsApp failed to $phone: ${e.message}"
                    )
                }
            }
        }

        finish()
    }

    // ✅ Professional siren
    private fun startSiren() {

        try {

            // ✅ Set maximum alarm volume
            val audioManager =
                getSystemService(AUDIO_SERVICE) as AudioManager

            val maxVolume =
                audioManager.getStreamMaxVolume(
                    AudioManager.STREAM_ALARM
                )

            audioManager.setStreamVolume(
                AudioManager.STREAM_ALARM,
                maxVolume,
                0
            )

            // ✅ Play siren from raw folder
            mediaPlayer =
                MediaPlayer.create(this, R.raw.siren)
            mediaPlayer?.apply {

                isLooping = true

                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )

                start()
            }

        } catch (_: Exception) {

            // ✅ Fallback ringtone
            try {

                val alarmUri: Uri =
                    RingtoneManager.getDefaultUri(
                        RingtoneManager.TYPE_ALARM
                    )
                        ?: RingtoneManager.getDefaultUri(
                            RingtoneManager.TYPE_RINGTONE
                        )

                ringtone =
                    RingtoneManager.getRingtone(
                        applicationContext,
                        alarmUri
                    )

                ringtone?.audioAttributes =
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(
                            AudioAttributes.CONTENT_TYPE_SONIFICATION
                        )
                        .build()

                ringtone?.play()

            } catch (e2: Exception) {

                e2.printStackTrace()
            }
        }
    }

    // ✅ Stop siren
    private fun stopSiren() {

        try {

            mediaPlayer?.apply {

                if (isPlaying)
                    stop()

                release()
            }

            mediaPlayer = null

            ringtone?.stop()

        } catch (e: Exception) {

            e.printStackTrace()
        }
    }

    // ✅ Professional vibration
    private fun startVibration() {

        vibrator =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager =
                    getSystemService(android.os.VibratorManager::class.java)

                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as android.os.Vibrator
            }
    }

    // ✅ Stop vibration
    private fun stopVibration() {
        vibrator?.cancel()
    }

    override fun onDestroy() {

        super.onDestroy()

        timer?.cancel()

        stopSiren()
        stopVibration()
    }
}