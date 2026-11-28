package com.swipengo

import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.AutocompletePrediction
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.api.net.PlacesClient
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Calendar
import java.util.Locale

class addActivity : AppCompatActivity() {

    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var prefsEditor: android.content.SharedPreferences.Editor
    private lateinit var placesClient: PlacesClient
    private lateinit var searchInput: EditText
    private lateinit var dateInput: EditText
    private lateinit var timeInput: EditText
    private lateinit var createBtn: Button
    private lateinit var resultsList: RecyclerView
    private var predictions: List<AutocompletePrediction> = listOf()
    
    private var selectedLatLng: LatLng? = null
    private var selectedPlaceName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add)

        prefs = getSharedPreferences("app_cache", MODE_PRIVATE)
        prefsEditor = prefs.edit()
        // Initialize Places
        if (!Places.isInitialized()) {
            Places.initialize(applicationContext, "AIzaSyB2sWUDv-tIBZaqiWwTKJARnoy5Fj65QYA")
        }
        placesClient = Places.createClient(this)

        searchInput = findViewById(R.id.place_search_input)
        dateInput = findViewById(R.id.date_input)
        timeInput = findViewById(R.id.time_input)
        createBtn = findViewById(R.id.create_exit_btn)
        resultsList = findViewById(R.id.places_recycler_view)

        resultsList.layoutManager = LinearLayoutManager(this)
        val adapter = PlaceAdapter()
        resultsList.adapter = adapter

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (s.isNullOrEmpty() || s.length < 3) {
                    resultsList.visibility = View.GONE
                    return
                }
                fetchPredictions(s.toString(), adapter)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        dateInput.setOnClickListener { showDatePicker() }
        timeInput.setOnClickListener { showTimePicker() }
        
        createBtn.setOnClickListener {
            savePlaceToBackend()
        }

        // Recupera dati passati dall'intent (se presenti)
        val intentName = intent.getStringExtra("PLACE_NAME")
        val intentLat = intent.getStringExtra("LAT")
        val intentLon = intent.getStringExtra("LON")

        if (intentName != null && intentLat != null && intentLon != null) {
            selectedPlaceName = intentName
            selectedLatLng = LatLng(intentLat.toDouble(), intentLon.toDouble())
            searchInput.setText(intentName)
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

    private fun savePlaceToBackend() {
        val lat = selectedLatLng?.latitude
        val lon = selectedLatLng?.longitude
        val name = selectedPlaceName

        if (name == null || lat == null || lon == null) {
            Toast.makeText(this, "Seleziona prima un luogo dai suggerimenti", Toast.LENGTH_SHORT).show()
            return
        }

        prefs = getSharedPreferences("app_cache", MODE_PRIVATE)
        // PlaceResponse ora accetta Double per lat e lon
        val userId = prefs.getString("userId", "")
        Toast.makeText(this@addActivity, "userId:" + userId, Toast.LENGTH_SHORT).show()
        val placeRequest = PlaceRequest(name, lat, lon, userId)
        RetrofitClient.instance.addPlace(placeRequest).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                if (response.isSuccessful) {
                    Toast.makeText(this@addActivity, "Luogo salvato con successo!", Toast.LENGTH_SHORT).show()
                    finish() // Close activity and return to map
                } else {
                    Toast.makeText(this@addActivity, "Errore nel salvataggio", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                Toast.makeText(this@addActivity, "Errore di rete: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun fetchPredictions(query: String, adapter: PlaceAdapter) {
        val request = FindAutocompletePredictionsRequest.builder()
            .setQuery(query)
            .build()

        placesClient.findAutocompletePredictions(request)
            .addOnSuccessListener { response ->
                predictions = response.autocompletePredictions
                adapter.notifyDataSetChanged()
                resultsList.visibility = if (predictions.isEmpty()) View.GONE else View.VISIBLE
            }
            .addOnFailureListener { exception ->
                exception.printStackTrace()
            }
    }

    private fun showDatePicker() {
        val datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Seleziona data")
            .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
            .build()

        datePicker.addOnPositiveButtonClickListener { selection ->
            val calendar = Calendar.getInstance()
            calendar.timeInMillis = selection
            val formattedDate = String.format(Locale.getDefault(), "%02d/%02d/%d",
                calendar.get(Calendar.DAY_OF_MONTH),
                calendar.get(Calendar.MONTH) + 1,
                calendar.get(Calendar.YEAR))
            dateInput.setText(formattedDate)
        }
        datePicker.show(supportFragmentManager, "DATE_PICKER")
    }

    private fun showTimePicker() {
        val timePicker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(12)
            .setMinute(0)
            .setTitleText("Seleziona ora")
            .build()

        timePicker.addOnPositiveButtonClickListener {
            val formattedTime = String.format(Locale.getDefault(), "%02d:%02d", timePicker.hour, timePicker.minute)
            timeInput.setText(formattedTime)
        }
        timePicker.show(supportFragmentManager, "TIME_PICKER")
    }

    inner class PlaceAdapter : RecyclerView.Adapter<PlaceAdapter.ViewHolder>() {
        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val text: TextView = view.findViewById(android.R.id.text1)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = layoutInflater.inflate(android.R.layout.simple_list_item_1, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val prediction = predictions[position]
            holder.text.text = prediction.getFullText(null)
            holder.itemView.setOnClickListener {
                val placeId = prediction.placeId
                val placeFields = listOf(Place.Field.ID, Place.Field.DISPLAY_NAME, Place.Field.LOCATION)
                val request = FetchPlaceRequest.newInstance(placeId, placeFields)

                placesClient.fetchPlace(request).addOnSuccessListener { response ->
                    val place = response.place
                    selectedLatLng = place.location
                    selectedPlaceName = place.displayName
                    searchInput.setText(place.displayName)
                    resultsList.visibility = View.GONE
                    Toast.makeText(this@addActivity, "Luogo confermato: ${place.displayName}", Toast.LENGTH_SHORT).show()
                }.addOnFailureListener {
                    Toast.makeText(this@addActivity, "Errore nel recupero dei dettagli", Toast.LENGTH_SHORT).show()
                }
            }
        }

        override fun getItemCount() = predictions.size
    }
}
