package com.example.myapplication

import android.content.SharedPreferences
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit

class ContactsActivity : AppCompatActivity() {

    lateinit var nameInput: EditText
    lateinit var phoneInput: EditText
    lateinit var saveBtn: Button

    lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_contacts)

        nameInput = findViewById(R.id.nameInput)
        phoneInput = findViewById(R.id.phoneInput)
        saveBtn = findViewById(R.id.saveBtn)

        prefs = getSharedPreferences("contacts", MODE_PRIVATE)

        saveBtn.setOnClickListener {

            val name = nameInput.text.toString().trim()
            val phone = phoneInput.text.toString().trim()

            if (name.isNotEmpty() && phone.isNotEmpty()) {

                val oldData = prefs.getString("list", "") ?: ""
                val newData = "$oldData$name:$phone;"

                // ✅ KTX cleaner version
                prefs.edit {
                    putString("list", newData)
                }

                Toast.makeText(this, "Saved!", Toast.LENGTH_SHORT).show()

                // Clear inputs
                nameInput.text.clear()
                phoneInput.text.clear()

            } else {
                Toast.makeText(this, "Enter details", Toast.LENGTH_SHORT).show()
            }
        }
    }
}