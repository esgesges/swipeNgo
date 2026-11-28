package com.swipengo

import android.Manifest
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.PhotoMetadata
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.model.RectangularBounds
import com.google.android.libraries.places.api.net.FetchPhotoRequest
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.api.net.PlacesClient
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class MainActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private lateinit var prefsEditor: android.content.SharedPreferences.Editor


    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("app_cache", MODE_PRIVATE)
        prefsEditor = prefs.edit()

        MapsInitializer.initialize(applicationContext, MapsInitializer.Renderer.LATEST, null)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        val swipeBtn = findViewById<Button>(R.id.swipeBtn)
        val rootView = findViewById<ViewGroup>(R.id.main)

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        prefs.getBoolean("isLogged", false)
        if(!prefs.getBoolean("isLogged", false))
            startActivity(Intent(this, LoginActivity::class.java))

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

        swipeBtn.setOnClickListener {
            val fadeOptions = ActivityOptions.makeCustomAnimation(this, R.anim.fade_in, R.anim.fade_out)
            val nextPage = Intent(this, swipeActivity::class.java)
            startActivity(nextPage, fadeOptions.toBundle())
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        mMap.uiSettings.isScrollGesturesEnabled = true
        mMap.uiSettings.isZoomGesturesEnabled = true

        enableMyLocation()
        fetchPlacesAndAddMarkers()

        // Gestione del click sui POI (Point of Interest) di Google
        mMap.setOnPoiClickListener { poi ->
            checkPlaceAndShowPopup(poi.name, poi.latLng, poi.placeId)
        }

        // Gestione del click sui "bottoni" (marker)
        mMap.setOnMarkerClickListener { marker ->
            val place = marker.tag as? PlaceResponse
            if (place != null) {
                checkPlaceAndShowPopup(place.name, LatLng(place.lat, place.lon))
            } else {
                Toast.makeText(this, "Dettagli non disponibili", Toast.LENGTH_SHORT).show()
            }
            true // Ritorna true per gestire noi l'evento e non far apparire la toolbar di default di Google
        }
    }

    private fun checkPlaceAndShowPopup(name: String, latLng: LatLng, placeId: String? = null) {
        val request = ExistsRequest(latLng.latitude.toString(), latLng.longitude.toString())
        RetrofitClient.instance.checkPlaceExists(request).enqueue(object : Callback<ExistsResponse> {
            override fun onResponse(call: Call<ExistsResponse>, response: Response<ExistsResponse>) {
                if (response.isSuccessful) {
                    val body = response.body()
                    val exists = body?.exists ?: false
                    val ev = body?.event
                    if (exists && ev != null) {
                        showPlaceDetails(ev, name, latLng, placeId)
                    } else {
                        showCreateEventSheet(name, latLng)
                    }
                } else if (response.code() == 404) {
                    showCreateEventSheet(name, latLng)
                } else {
                    val errorMsg = try { response.errorBody()?.string() } catch (e: Exception) { null }
                    Toast.makeText(this@MainActivity, "Errore (${response.code()}): ${errorMsg ?: "Errore verifica luogo"}", Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(call: Call<ExistsResponse>, t: Throwable) {
                Toast.makeText(this@MainActivity, "Errore di rete: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun showCreateEventSheet(name: String, latLng: LatLng) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_create_event, null)

        val titleTv = view.findViewById<TextView>(R.id.sheet_create_title)
        val createBtn = view.findViewById<Button>(R.id.sheet_create_btn)

        titleTv.text = name

        createBtn.setOnClickListener {
            val intent = Intent(this, addActivity::class.java).apply {
                putExtra("PLACE_NAME", name)
                putExtra("LAT", latLng.latitude.toString())
                putExtra("LON", latLng.longitude.toString())
            }
            startActivity(intent)
            dialog.dismiss()
        }

        dialog.setContentView(view)
        dialog.show()
    }

    private fun showPlaceDetails(
        eventObj: event,
        placeName: String? = null,
        latLng: LatLng? = null,
        placeId: String? = null
    ) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_place, null)

        val nameTv = view.findViewById<TextView>(R.id.sheet_place_name)
        val participantsTv = view.findViewById<TextView>(R.id.sheet_place_participants)
        val descTv = view.findViewById<TextView>(R.id.sheet_place_description)
        val actionBtn = view.findViewById<Button>(R.id.sheet_action_btn)

        val photosProgress = view.findViewById<ProgressBar>(R.id.sheet_photos_progress)
        val noPhotosTv = view.findViewById<TextView>(R.id.sheet_no_photos_tv)
        val photosScroll = view.findViewById<HorizontalScrollView>(R.id.sheet_photos_scroll)
        val photosContainer = view.findViewById<LinearLayout>(R.id.sheet_photos_container)

        val nameToShow = eventObj.name ?: placeName ?: "Evento"
        nameTv.text = nameToShow

        val list = eventObj.participants ?: emptyList()
        val top3Str = if (list.isNotEmpty()) {
            val names = list.take(3).mapNotNull { it.name }.joinToString(", ")
            if (list.size > 3) {
                "Partecipanti: $names (+${list.size - 3} altri)"
            } else {
                "Partecipanti: $names"
            }
        } else {
            "Partecipanti: Nessuno"
        }

        participantsTv?.text = top3Str

        if (!eventObj.desc.isNullOrEmpty()) {
            descTv.text = eventObj.desc
        } else {
            descTv.text = "Luogo salvato"
        }

        actionBtn.setOnClickListener {
            val prefs = getSharedPreferences("app_cache", MODE_PRIVATE)
            val userIdStr = prefs.getString("userId", "")
            val userIdInt = userIdStr?.toIntOrNull() ?: 0
            val eventIdInt = eventObj.id ?: 0

            val partReq = participants(userId = userIdInt, eventId = eventIdInt)

            RetrofitClient.instance.participate(partReq).enqueue(object : Callback<response> {
                override fun onResponse(call: Call<response>, response: Response<response>) {
                    if (response.isSuccessful) {
                        Toast.makeText(this@MainActivity, "Ti sei unito all'evento!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this@MainActivity, "Errore nella partecipazione", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onFailure(call: Call<response?>, t: Throwable) {
                    Toast.makeText(this@MainActivity, "Errore di rete: ${t.message}", Toast.LENGTH_SHORT).show()
                }
            })
            dialog.dismiss()
        }

        val locationForPhotos = latLng ?: if (eventObj.lat != null && eventObj.lon != null) {
            LatLng(eventObj.lat, eventObj.lon)
        } else null

        fetchPlacePhotos(
            placeId = placeId,
            placeName = nameToShow,
            latLng = locationForPhotos,
            photosContainer = photosContainer,
            progressView = photosProgress,
            noPhotosTv = noPhotosTv,
            photosScroll = photosScroll
        )

        dialog.setContentView(view)
        dialog.show()
    }

    private fun fetchPlacePhotos(
        placeId: String?,
        placeName: String,
        latLng: LatLng?,
        photosContainer: LinearLayout,
        progressView: ProgressBar,
        noPhotosTv: TextView,
        photosScroll: HorizontalScrollView
    ) {
        if (!Places.isInitialized()) {
            Places.initialize(applicationContext, "AIzaSyB2sWUDv-tIBZaqiWwTKJARnoy5Fj65QYA")
        }
        val placesClient = Places.createClient(this)

        if (!placeId.isNullOrEmpty()) {
            val placeFields = listOf(Place.Field.PHOTO_METADATAS)
            val request = FetchPlaceRequest.newInstance(placeId, placeFields)
            placesClient.fetchPlace(request)
                .addOnSuccessListener { response ->
                    val photoMetadatas = response.place.photoMetadatas
                    if (!photoMetadatas.isNullOrEmpty()) {
                        loadPhotoBitmaps(placesClient, photoMetadatas, photosContainer, progressView, noPhotosTv, photosScroll)
                    } else if (latLng != null) {
                        searchPlaceAndLoadPhotos(placesClient, placeName, latLng, photosContainer, progressView, noPhotosTv, photosScroll)
                    } else {
                        showNoPhotos(progressView, noPhotosTv, photosScroll)
                    }
                }
                .addOnFailureListener {
                    if (latLng != null) {
                        searchPlaceAndLoadPhotos(placesClient, placeName, latLng, photosContainer, progressView, noPhotosTv, photosScroll)
                    } else {
                        showNoPhotos(progressView, noPhotosTv, photosScroll)
                    }
                }
        } else if (latLng != null) {
            searchPlaceAndLoadPhotos(placesClient, placeName, latLng, photosContainer, progressView, noPhotosTv, photosScroll)
        } else {
            showNoPhotos(progressView, noPhotosTv, photosScroll)
        }
    }

    private fun searchPlaceAndLoadPhotos(
        placesClient: PlacesClient,
        placeName: String,
        latLng: LatLng,
        photosContainer: LinearLayout,
        progressView: ProgressBar,
        noPhotosTv: TextView,
        photosScroll: HorizontalScrollView
    ) {
        val bounds = RectangularBounds.newInstance(
            LatLng(latLng.latitude - 0.05, latLng.longitude - 0.05),
            LatLng(latLng.latitude + 0.05, latLng.longitude + 0.05)
        )

        val request = FindAutocompletePredictionsRequest.builder()
            .setQuery(placeName)
            .setLocationRestriction(bounds)
            .build()

        placesClient.findAutocompletePredictions(request)
            .addOnSuccessListener { response ->
                val prediction = response.autocompletePredictions.firstOrNull()
                if (prediction != null) {
                    val fetchRequest = FetchPlaceRequest.newInstance(prediction.placeId, listOf(Place.Field.PHOTO_METADATAS))
                    placesClient.fetchPlace(fetchRequest)
                        .addOnSuccessListener { fetchResponse ->
                            val photoMetadatas = fetchResponse.place.photoMetadatas
                            if (!photoMetadatas.isNullOrEmpty()) {
                                loadPhotoBitmaps(placesClient, photoMetadatas, photosContainer, progressView, noPhotosTv, photosScroll)
                            } else {
                                showNoPhotos(progressView, noPhotosTv, photosScroll)
                            }
                        }
                        .addOnFailureListener {
                            showNoPhotos(progressView, noPhotosTv, photosScroll)
                        }
                } else {
                    showNoPhotos(progressView, noPhotosTv, photosScroll)
                }
            }
            .addOnFailureListener {
                showNoPhotos(progressView, noPhotosTv, photosScroll)
            }
    }

    private fun loadPhotoBitmaps(
        placesClient: PlacesClient,
        photoMetadatas: List<PhotoMetadata>,
        photosContainer: LinearLayout,
        progressView: ProgressBar,
        noPhotosTv: TextView,
        photosScroll: HorizontalScrollView
    ) {
        photosContainer.removeAllViews()
        progressView.visibility = View.GONE
        noPhotosTv.visibility = View.GONE
        photosScroll.visibility = View.VISIBLE

        val maxPhotos = photoMetadatas.take(8)

        for (metadata in maxPhotos) {
            val photoRequest = FetchPhotoRequest.builder(metadata)
                .setMaxWidth(600)
                .setMaxHeight(600)
                .build()

            placesClient.fetchPhoto(photoRequest)
                .addOnSuccessListener { photoResponse ->
                    val bitmap = photoResponse.bitmap
                    addPhotoCardToContainer(bitmap, photosContainer)
                }
                .addOnFailureListener {
                    // Ignora singoli errori
                }
        }
    }

    private fun addPhotoCardToContainer(bitmap: Bitmap, container: LinearLayout) {
        val context = container.context

        val cardView = com.google.android.material.card.MaterialCardView(context).apply {
            radius = dpToPx(context, 16).toFloat()
            cardElevation = dpToPx(context, 2).toFloat()
            strokeWidth = 0
            useCompatPadding = true

            val params = LinearLayout.LayoutParams(
                dpToPx(context, 200),
                dpToPx(context, 180)
            ).apply {
                marginEnd = dpToPx(context, 12)
            }
            layoutParams = params
        }

        val imageView = ImageView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageBitmap(bitmap)
        }

        cardView.addView(imageView)
        container.addView(cardView)
    }

    private fun showNoPhotos(
        progressView: ProgressBar,
        noPhotosTv: TextView,
        photosScroll: HorizontalScrollView
    ) {
        progressView.visibility = View.GONE
        photosScroll.visibility = View.GONE
        noPhotosTv.visibility = View.VISIBLE
    }

    private fun dpToPx(context: Context, dp: Int): Int {
        return (dp * context.resources.displayMetrics.density + 0.5f).toInt()
    }

    private fun fetchPlacesAndAddMarkers() {
        RetrofitClient.instance.getPlaces().enqueue(object : Callback<List<PlaceResponse>> {
            override fun onResponse(call: Call<List<PlaceResponse>>, response: Response<List<PlaceResponse>>) {
                if (response.isSuccessful) {
                    val places = response.body()
                    places?.forEach { place ->
                        val pos = LatLng(place.lat, place.lon)
                        val marker = mMap.addMarker(
                            MarkerOptions()
                                .position(pos)
                                .title(place.name)
                                // Utilizza la funzione helper per ridimensionare a 32dp
                                .icon(bitmapDescriptorFromVector(this@MainActivity, R.drawable.circle, 32))
                        )
                        marker?.tag = place
                    }
                } else {
                    Toast.makeText(this@MainActivity, "Errore nel recupero dei luoghi", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<List<PlaceResponse>>, t: Throwable) {
                Toast.makeText(this@MainActivity, "Errore di rete: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    // Funzione helper per convertire e ridimensionare il drawable XML in un BitmapDescriptor
    private fun bitmapDescriptorFromVector(context: Context, vectorResId: Int, sizeInDp: Int): BitmapDescriptor? {
        val drawable = ContextCompat.getDrawable(context, vectorResId) ?: return null

        // Converte i DP in Pixel in base alla densità dello schermo
        val scale = context.resources.displayMetrics.density
        val sizeInPx = (sizeInDp * scale + 0.5f).toInt()

        drawable.setBounds(0, 0, sizeInPx, sizeInPx)
        val bitmap = Bitmap.createBitmap(sizeInPx, sizeInPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.draw(canvas)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    private fun enableMyLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            mMap.isMyLocationEnabled = true
            getDeviceLocation()
        } else {
            ActivityCompat.requestPermissions(this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                LOCATION_PERMISSION_REQUEST_CODE)
        }
    }

    private fun getDeviceLocation() {
        try {
            if (mMap.isMyLocationEnabled) {
                fusedLocationClient.lastLocation.addOnCompleteListener(this) { task ->
                    if (task.isSuccessful) {
                        val lastKnownLocation = task.result
                        if (lastKnownLocation != null) {
                            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                                LatLng(lastKnownLocation.latitude,
                                    lastKnownLocation.longitude), 15f))
                        }
                    }
                }
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableMyLocation()
            } else {
                Toast.makeText(this, "Permission denied", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun getUserInfo(){

    }
}
