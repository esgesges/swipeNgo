package com.swipengo

import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ProfileActivity : AppCompatActivity() {

    private lateinit var prefsEditor: android.content.SharedPreferences.Editor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        val prefs = getSharedPreferences("app_cache", MODE_PRIVATE)
        prefsEditor = prefs.edit()

        val logoutBtn = findViewById<Button>(R.id.logoutBtn)
        val profileName = findViewById<TextView>(R.id.profileName)
        val userData = findViewById<TextView>(R.id.userData)
        val name = prefs.getString("name", "")
        profileName.text = name
        userData.text = "Surname: ${prefs.getString("surname", "")}\nEmail: ${prefs.getString("email", "")}\nPassword: ${prefs.getString("password", "")}"

        logoutBtn.setOnClickListener {
            prefsEditor.putString("name", "")
            prefsEditor.putString("surname", "")
            prefsEditor.putString("password", "")
            prefsEditor.putString("email", "")
            prefsEditor.putBoolean("isLogged", false)
            prefsEditor.apply()
            finish()

            val fadeOptions = ActivityOptions.makeCustomAnimation(this, R.anim.fade_in, R.anim.fade_out)
            val nextPage = Intent(this, MainActivity::class.java)
            startActivity(nextPage, fadeOptions.toBundle())
        }

        val addBtn = findViewById<Button>(R.id.addBtn)
        val profileBtn = findViewById<Button>(R.id.profileBtn)
        val homeBtn = findViewById<Button>(R.id.homeBtn)
        homeBtn.setOnClickListener {
            val fadeOptions = ActivityOptions.makeCustomAnimation(this, R.anim.fade_in, R.anim.fade_out)
            val nextPage = Intent(this, MainActivity::class.java)
            startActivity(nextPage, fadeOptions.toBundle())
        }

        addBtn.setOnClickListener {
            val fadeOptions = ActivityOptions.makeCustomAnimation(this, R.anim.fade_in, R.anim.fade_out)
            val nextPage = Intent(this, addActivity::class.java)
            startActivity(nextPage, fadeOptions.toBundle())
        }

        profileBtn.setOnClickListener {
            val fadeOptions = ActivityOptions.makeCustomAnimation(this, R.anim.fade_in, R.anim.fade_out)
            val nextPage = Intent(this, ProfileActivity::class.java)
            startActivity(nextPage, fadeOptions.toBundle())
        }
    }
}