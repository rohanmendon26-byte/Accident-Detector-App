package com.example.myapplication

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.net.toUri
import com.google.android.gms.location.*
import com.google.android.material.bottomnavigation.BottomNavigationView
import android.app.NotificationManager
import android.location.Location
import android.net.Uri

class MainActivity : AppCompatActivity() {

    lateinit var fusedLocationClient: FusedLocationProviderClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        // ✅ Permissions
        if (checkSelfPermission(Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.SEND_SMS), 1)
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 100)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 300)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val notifManager = getSystemService(NotificationManager::class.java)
            if (!notifManager.canUseFullScreenIntent()) {
                val intent = Intent(
                    android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    "package:$packageName".toUri()
                )
                startActivity(intent)
            }
        }

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        val contentArea = findViewById<FrameLayout>(R.id.contentArea)

        // ✅ Load monitor tab by default
        loadMonitorFragment(contentArea)

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_monitor -> loadMonitorFragment(contentArea)
                R.id.nav_contacts -> loadContactsFragment(contentArea)
                R.id.nav_settings -> loadSettingsFragment(contentArea)
            }
            true
        }
    }

    // ── MONITOR TAB ──
    private fun loadMonitorFragment(container: FrameLayout) {
        container.removeAllViews()
        val view = LayoutInflater.from(this).inflate(R.layout.fragment_monitor, container, false)

        val statusText = view.findViewById<TextView>(R.id.statusText)
        val startBtn = view.findViewById<Button>(R.id.startBtn)
        val stopBtn = view.findViewById<Button>(R.id.stopBtn)
        val panicBtn = view.findViewById<LinearLayout>(R.id.panicBtn)

        startBtn.setOnClickListener {
            startForegroundService(Intent(this, MonitoringService::class.java))
            statusText.text = getString(R.string.status_monitoring_on)
            statusText.setTextColor(android.graphics.Color.parseColor("#00F2EA"))
        }

        stopBtn.setOnClickListener {
            stopService(Intent(this, MonitoringService::class.java))
            statusText.text = getString(R.string.status_monitoring_off)
            statusText.setTextColor(android.graphics.Color.parseColor("#FF3B30"))
        }

        panicBtn.setOnClickListener {
            statusText.text = getString(R.string.status_sos_triggered)
            statusText.setTextColor(android.graphics.Color.parseColor("#FF3B30"))
            getLocationAndSendSOS()
        }

        container.addView(view)
    }

    // ── CONTACTS TAB ──
    // ── CONTACTS TAB ──
    private fun loadContactsFragment(container: FrameLayout) {
        container.removeAllViews()
        val view = LayoutInflater.from(this).inflate(R.layout.fragment_contacts, container, false)

        val nameInput = view.findViewById<EditText>(R.id.nameInput)
        val phoneInput = view.findViewById<EditText>(R.id.phoneInput)
        val saveBtn = view.findViewById<Button>(R.id.saveBtn)
        val contactsList = view.findViewById<ListView>(R.id.contactsList)

        // ✅ Load and display contacts
        fun refreshContacts() {
            val prefs = getSharedPreferences("contacts", MODE_PRIVATE)
            val data = prefs.getString("list", "") ?: ""
            val list = mutableListOf<String>()
            for (c in data.split(";")) {
                if (c.contains(":")) {
                    val parts = c.split(":")
                    list.add("${parts[0]}  |  ${parts[1]}")
                }
            }

            // ✅ Styled list adapter
            contactsList.adapter = object : ArrayAdapter<String>(
                this, android.R.layout.simple_list_item_1, list) {
                override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                    val v = super.getView(position, convertView, parent)
                    (v as TextView).apply {
                        setTextColor(android.graphics.Color.parseColor("#E5E5E5"))
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        textSize = 13f
                        typeface = android.graphics.Typeface.MONOSPACE
                        setPadding(8, 16, 8, 16)
                    }
                    return v
                }
            }

            // ✅ Long press to delete contact
            contactsList.setOnItemLongClickListener { _, _, position, _ ->
                val prefs = getSharedPreferences("contacts", MODE_PRIVATE)
                val data = prefs.getString("list", "") ?: ""
                val contacts = data.split(";").filter { it.contains(":") }
                val contactName = contacts[position].split(":")[0]

                // ✅ Show confirmation dialog
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Delete Contact")
                    .setMessage("Delete $contactName?")
                    .setPositiveButton("DELETE") { _, _ ->
                        val newList = contacts.toMutableList()
                        newList.removeAt(position)
                        val newData = newList.joinToString(";") + ";"
                        prefs.edit { putString("list", newData) }
                        Toast.makeText(this, "$contactName deleted!", Toast.LENGTH_SHORT).show()
                        refreshContacts()
                    }
                    .setNegativeButton("CANCEL", null)
                    .show()
                true
            }
        }

        refreshContacts()

        saveBtn.setOnClickListener {
            val name = nameInput.text.toString().trim()
            val phone = phoneInput.text.toString().trim()
            if (name.isNotEmpty() && phone.isNotEmpty()) {
                val prefs = getSharedPreferences("contacts", MODE_PRIVATE)
                val old = prefs.getString("list", "") ?: ""
                prefs.edit { putString("list", "$old$name:$phone;") }
                Toast.makeText(this, "Contact saved!", Toast.LENGTH_SHORT).show()
                nameInput.text.clear()
                phoneInput.text.clear()
                refreshContacts()
            } else {
                Toast.makeText(this, "Enter all details", Toast.LENGTH_SHORT).show()
            }
        }

        container.addView(view)
    }

    // ── SETTINGS TAB ──
    private fun loadSettingsFragment(container: FrameLayout) {
        container.removeAllViews()
        val view = LayoutInflater.from(this).inflate(R.layout.fragment_settings, container, false)

        val usernameText = view.findViewById<TextView>(R.id.usernameText)
        val logoutBtn = view.findViewById<Button>(R.id.logoutBtn)

        // ✅ Only fetch username
        val prefs = getSharedPreferences("user_data", MODE_PRIVATE)
        val username = prefs.getString("username", "UNKNOWN") ?: "UNKNOWN"
        usernameText.text = getString(R.string.user_prefix, username)

        logoutBtn.setOnClickListener {
            prefs.edit { clear() }
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        container.addView(view)
    }

    // ── SOS HELPERS ──
    private fun getLocationAndSendSOS() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) return
        fusedLocationClient.lastLocation.addOnSuccessListener { location: Location? ->
            val message = if (location != null) {
                "🚨 Emergency! Accident detected. Location: https://maps.google.com/?q=${location.latitude},${location.longitude}"
            } else {
                "🚨 Emergency! Accident detected. Location unavailable."
            }
            sendSOS(message)
        }
    }

    private fun sendSOS(message: String) {
        val prefs = getSharedPreferences("contacts", MODE_PRIVATE)
        val data = prefs.getString("list", "") ?: ""
        val contacts = data.split(";").filter { it.contains(":") }

        if (contacts.isEmpty()) {
            Toast.makeText(this, "No contacts saved!", Toast.LENGTH_SHORT).show()
            return
        }

        // ✅ Send SMS to ALL contacts
        if (checkSelfPermission(Manifest.permission.SEND_SMS)
            == PackageManager.PERMISSION_GRANTED) {

            val smsManager = getSystemService(android.telephony.SmsManager::class.java)

            for (c in contacts) {
                val partsSplit = c.split(":")
                if (partsSplit.size >= 2) {
                    val phone = partsSplit[1].trim()
                    try {
                        val parts = smsManager.divideMessage(message)
                        smsManager.sendMultipartTextMessage(
                            phone, null, parts, null, null
                        )
                        Toast.makeText(this, "SMS sent to $phone", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(this, "SMS failed: $phone", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        } else {
            Toast.makeText(this, "SMS permission denied!", Toast.LENGTH_SHORT).show()
        }

        // ✅ WhatsApp to ALL contacts
        for (c in contacts) {
            val partsSplit = c.split(":")
            if (partsSplit.size >= 2) {
                val phone = partsSplit[1].trim()
                try {
                    val url = "https://wa.me/91$phone?text=${Uri.encode(message)}"
                    val intent = Intent(Intent.ACTION_VIEW, url.toUri())
                    startActivity(intent)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}