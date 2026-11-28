package com.swipengo

import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class LoginActivity : AppCompatActivity() {

    private lateinit var prefsEditor: android.content.SharedPreferences.Editor
    private lateinit var loginBtn: Button
    private lateinit var signupBtn: Button
    private lateinit var passField: EditText
    private lateinit var nameField: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val prefs = getSharedPreferences("app_cache", MODE_PRIVATE)
        prefsEditor = prefs.edit()

        loginBtn = findViewById(R.id.loginBtn)
        signupBtn = findViewById(R.id.signupBtn)
        passField = findViewById(R.id.passField)
        nameField = findViewById(R.id.nameField)

        signupBtn.setOnClickListener {
            val fadeOptions = ActivityOptions.makeCustomAnimation(this@LoginActivity, R.anim.fade_in, R.anim.fade_out)
            val nextPage = Intent(this@LoginActivity, SignupActivity::class.java)
            startActivity(nextPage, fadeOptions.toBundle())
        }
        loginBtn.setOnClickListener {
            val name = nameField.text.toString().trim()
            val password = passField.text.toString().trim()

            if (name.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Compilare tutti i campi", Toast.LENGTH_SHORT).show()
            } else {
                login()
            }
        }
    }

    fun login() {
        val name = nameField.text.toString().trim()
        val password = passField.text.toString().trim()

        val userRequest = LoginRequest(name, password)
        RetrofitClient.instance.checkUser(userRequest).enqueue(object : Callback<LoginResponse> {
            override fun onResponse(call: Call<LoginResponse>, response: Response<LoginResponse>) {
                if (response.isSuccessful) {
                    prefsEditor.putString("name", name)
                    prefsEditor.putString("surname", response.body()?.cognome)
                    prefsEditor.putString("password", password)
                    prefsEditor.putString("email", response.body()?.email)
                    prefsEditor.putString("userId", response.body()?.userId.toString())
                    prefsEditor.putBoolean("isLogged", true)
                    prefsEditor.apply()
                    Toast.makeText(this@LoginActivity, "Login avvenuto con successo! - ID: ${response.body()?.userId}", Toast.LENGTH_SHORT).show()

                    val fadeOptions = ActivityOptions.makeCustomAnimation(this@LoginActivity, R.anim.fade_in, R.anim.fade_out)
                    val nextPage = Intent(this@LoginActivity, MainActivity::class.java)
                    startActivity(nextPage, fadeOptions.toBundle())
                    finish()
                } else {
                    Toast.makeText(this@LoginActivity, "Login fallito, ricontrolla nome e password", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<LoginResponse>, t: Throwable) {
                Toast.makeText(this@LoginActivity, "Errore di rete: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }
}

private fun Call<LoginResponse>.enqueue(callback: Callback<ExistsResponse>) {}
