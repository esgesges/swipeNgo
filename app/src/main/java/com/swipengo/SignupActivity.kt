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

class SignupActivity : AppCompatActivity() {

    private lateinit var prefsEditor: android.content.SharedPreferences.Editor
    private lateinit var loginBtn: Button
    private lateinit var emailField: EditText
    private lateinit var passField: EditText
    private lateinit var nameField: EditText
    private lateinit var surnameField: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signup)

        val prefs = getSharedPreferences("app_cache", MODE_PRIVATE)
        prefsEditor = prefs.edit()

        loginBtn = findViewById(R.id.loginBtn)
        emailField = findViewById(R.id.emailField)
        passField = findViewById(R.id.passField)
        nameField = findViewById(R.id.nameField)
        surnameField = findViewById(R.id.surnameField)

        loginBtn.setOnClickListener {
            val name = nameField.text.toString().trim()
            val surname = surnameField.text.toString().trim()
            val password = passField.text.toString().trim()
            val email = emailField.text.toString().trim()

            if (name.isEmpty() || surname.isEmpty() || password.isEmpty() || email.isEmpty()) {
                Toast.makeText(this, "Compilare tutti i campi", Toast.LENGTH_SHORT).show()
            } else {
                sendUserData()
            }
        }
    }

    fun sendUserData() {
        val name = nameField.text.toString().trim()
        val surname = surnameField.text.toString().trim()
        val password = passField.text.toString().trim()
        val email = emailField.text.toString().trim()

        val userRequest = User(name, surname, password, email)
        RetrofitClient.instance.addUser(userRequest).enqueue(object : Callback<response> {
            override fun onResponse(call: Call<response>, response: Response<response>) {
                if (response.isSuccessful) {
                    prefsEditor.putString("name", name)
                    prefsEditor.putString("surname", surname)
                    prefsEditor.putString("password", password)
                    prefsEditor.putString("email", email)
                    prefsEditor.putBoolean("isLogged", true)
                    prefsEditor.apply()

                    val loginRequest = LoginRequest(name, password)
                    RetrofitClient.instance.checkUser(loginRequest).enqueue(object : Callback<LoginResponse> {
                        override fun onResponse(call: Call<LoginResponse>, loginResponse: Response<LoginResponse>) {
                            if (loginResponse.isSuccessful) {
                                val userId = loginResponse.body()?.userId
                                prefsEditor.putString("userId", userId.toString())
                                prefsEditor.apply()
                            }
                            Toast.makeText(this@SignupActivity, "Registrazione avvenuta con successo!", Toast.LENGTH_SHORT).show()

                            val fadeOptions = ActivityOptions.makeCustomAnimation(this@SignupActivity, R.anim.fade_in, R.anim.fade_out)
                            val nextPage = Intent(this@SignupActivity, MainActivity::class.java)
                            startActivity(nextPage, fadeOptions.toBundle())
                            finish()
                        }

                        override fun onFailure(call: Call<LoginResponse>, t: Throwable) {
                            Toast.makeText(this@SignupActivity, "Registrazione completata, ma errore nel recupero ID", Toast.LENGTH_SHORT).show()
                            val fadeOptions = ActivityOptions.makeCustomAnimation(this@SignupActivity, R.anim.fade_in, R.anim.fade_out)
                            val nextPage = Intent(this@SignupActivity, MainActivity::class.java)
                            startActivity(nextPage, fadeOptions.toBundle())
                            finish()
                        }
                    })
                } else {
                    Toast.makeText(this@SignupActivity, "Errore durante la registrazione", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<response>, t: Throwable) {
                Toast.makeText(this@SignupActivity, "Errore di rete: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }
}
