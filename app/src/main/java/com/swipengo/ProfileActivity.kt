package com.swipengo

import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import coil.load
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream

class ProfileActivity : AppCompatActivity() {

    private lateinit var prefsEditor: android.content.SharedPreferences.Editor
    private lateinit var pfpImage: ImageView

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) uploadProfilePic(uri)
    }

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

        // Profile picture: worker serves it at GET /profilepic/<userId>.
        // If none is set yet the request 404s and Coil leaves the placeholder background visible.
        pfpImage = findViewById(R.id.pfpImage)
        val userId = prefs.getString("userId", null)
        if (userId != null) {
            pfpImage.load("https://sngworker.3mrys00.workers.dev/profilepic/$userId")
        }

        val changePicBtn = findViewById<Button>(R.id.changePicBtn)
        val openPicker = {
            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        changePicBtn.setOnClickListener { openPicker() }
        findViewById<FrameLayout>(R.id.pfpContainer).setOnClickListener { openPicker() }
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

    private fun uploadProfilePic(uri: Uri) {
        val userId = getSharedPreferences("app_cache", MODE_PRIVATE).getString("userId", null)
        if (userId == null) {
            Toast.makeText(this, "Login necessario", Toast.LENGTH_SHORT).show()
            return
        }

        // Compress before upload: subsampled decode + JPEG re-encode, max 1024px, q80
        val bytes = compressImage(uri)
        if (bytes == null) {
            Toast.makeText(this, "Immagine non valida", Toast.LENGTH_SHORT).show()
            return
        }

        val requestFile = RequestBody.create("image/jpeg".toMediaType(), bytes)
        val body = MultipartBody.Part.createFormData("photo", "profile.jpg", requestFile)
        val userIdBody = userId.toRequestBody("text/plain".toMediaType())

        RetrofitClient.instance.uploadProfilePic(userIdBody, body)
            .enqueue(object : retrofit2.Callback<response> {
                override fun onResponse(call: retrofit2.Call<response>, r: retrofit2.Response<response>) {
                    if (r.isSuccessful) {
                        Toast.makeText(this@ProfileActivity, "Foto profilo salvata!", Toast.LENGTH_SHORT).show()
                        // Cache-buster so the new picture shows immediately
                        pfpImage.load("https://sngworker.3mrys00.workers.dev/profilepic/$userId?t=${System.currentTimeMillis()}")
                    } else {
                        Toast.makeText(this@ProfileActivity, "Errore upload: ${r.code()}", Toast.LENGTH_SHORT).show()
                    }
                }
                override fun onFailure(call: retrofit2.Call<response>, t: Throwable) {
                    Toast.makeText(this@ProfileActivity, "Errore di rete: ${t.message}", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun compressImage(uri: Uri): ByteArray? {
        return try {
            // First pass: bounds only, to compute the subsampling factor
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            var sample = 1
            val maxDim = 1024
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2

            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
            bitmap.recycle()
            out.toByteArray()
        } catch (e: Exception) {
            null
        }
    }
}