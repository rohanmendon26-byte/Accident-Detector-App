@file:Suppress("USE_FULL_SCREEN_INTENT")
package com.example.myapplication

import android.app.*
import android.content.Intent
import android.hardware.*
import android.os.*
import androidx.core.app.NotificationCompat
import kotlin.math.sqrt
import com.google.android.gms.location.*
import android.Manifest
import android.content.pm.PackageManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.os.Handler
import android.os.Looper
import kotlin.math.abs


class MonitoringService : Service(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private lateinit var accelerometer: Sensor

    // 🔥 Gyroscope
    private lateinit var gyroscope: Sensor
    private var rotationDetected = false

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    // 🔥 Real-time GPS
    private lateinit var locationRequest: LocationRequest
    private lateinit var locationCallback: LocationCallback
    private var latestLat: Double = 0.0
    private var latestLon: Double = 0.0

    // 🔒 Anti-spam
    private var lastAlertTime = 0L

    override fun onCreate() {
        super.onCreate()

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager

        // 🔹 Accelerometer
        accelerometer =
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)!!

        // 🔹 Gyroscope
        gyroscope =
            sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)!!

        fusedLocationClient =
            LocationServices.getFusedLocationProviderClient(this)

        setupLocation()
        startForegroundServiceSafe()
        startLocationUpdates()
    }

    // 🔹 Setup real-time GPS
    private fun setupLocation() {

        locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            5000
        ).build()

        locationCallback = object : LocationCallback() {

            override fun onLocationResult(result: LocationResult) {

                for (location in result.locations) {

                    latestLat = location.latitude
                    latestLon = location.longitude
                }
            }
        }
    }

    // 🔹 Start GPS updates
    private fun startLocationUpdates() {

        if (
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            Looper.getMainLooper()
        )
    }

    // 🔹 Foreground Service
    private fun startForegroundServiceSafe() {

        val channelId = "monitoring_channel"

        // ✅ Android 8+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                channelId,
                "Accident Monitoring",
                NotificationManager.IMPORTANCE_LOW
            )

            val manager =
                getSystemService(NotificationManager::class.java)

            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Accident Detection Running")
            .setContentText("Monitoring in background...")
            .setSmallIcon(R.mipmap.ic_launcher)
            .build()

        startForeground(1, notification)

        // 🔹 Accelerometer listener
        sensorManager.registerListener(
            this,
            accelerometer,
            SensorManager.SENSOR_DELAY_NORMAL
        )

        // 🔹 Gyroscope listener
        sensorManager.registerListener(
            this,
            gyroscope,
            SensorManager.SENSOR_DELAY_NORMAL
        )
    }

    // 🔥 SMART SENSOR FILTERING
    // 🔥 SMART SENSOR FILTERING
    override fun onSensorChanged(event: SensorEvent) {

        val currentTime = System.currentTimeMillis()

        // 🔹 Accelerometer
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {

            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]

            val acceleration = sqrt(x * x + y * y + z * z)

            // ✅ Remove gravity (9.8m/s²) from total acceleration
            val impactForce = abs(acceleration - 9.8f)

            // 🚨 Trigger only if BOTH conditions match
            if (
                impactForce > 20f &&          // ✅ High impact (was 15)
                rotationDetected &&            // ✅ Must also rotate
                currentTime - lastAlertTime > 30000  // ✅ 30 sec cooldown (was 15)
            ) {
                lastAlertTime = currentTime
                sendSOSWithLiveLocation()
                rotationDetected = false
            }
        }

        // 🔹 Gyroscope
        if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {

            val rotX = event.values[0]
            val rotY = event.values[1]
            val rotZ = event.values[2]

            val rotationSpeed = sqrt(rotX * rotX + rotY * rotY + rotZ * rotZ)

            // ✅ Higher rotation threshold (was 5)
            if (rotationSpeed > 8f) {
                rotationDetected = true
            }

            // ✅ Reset rotation after 2 seconds if no crash
            if (rotationSpeed < 1f && currentTime - lastAlertTime > 2000) {
                rotationDetected = false
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // 🔹 Send LIVE GPS
    // 🔹 Send LIVE GPS — triggers SosAlertActivity via full-screen notification
    @Suppress("USE_FULL_SCREEN_INTENT")
    private fun sendSOSWithLiveLocation() {

        val intent = Intent(this, SosAlertActivity::class.java).apply {
            putExtra("lat", latestLat)
            putExtra("lon", latestLon)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }

        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = "sos_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "SOS Alert",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
                enableVibration(true)
            }
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("⚠️ Accident Detected!")
            .setContentText("Are you OK? Tap to respond.")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(pendingIntent, true)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOngoing(true)
            .build()

        getSystemService(NotificationManager::class.java).notify(2, notification)

        // ✅ Launch activity directly on main thread
        Handler(Looper.getMainLooper()).post {
            startActivity(intent)
        }
    }



    override fun onDestroy() {
        super.onDestroy()

        sensorManager.unregisterListener(this)

        fusedLocationClient.removeLocationUpdates(
            locationCallback
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null
}