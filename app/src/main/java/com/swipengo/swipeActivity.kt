package com.swipengo

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.yuyakaido.android.cardstackview.CardStackLayoutManager
import com.yuyakaido.android.cardstackview.CardStackListener
import com.yuyakaido.android.cardstackview.CardStackView
import com.yuyakaido.android.cardstackview.Direction
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class swipeActivity : AppCompatActivity(), CardStackListener {

    private lateinit var cardStackView: CardStackView
    private lateinit var manager: CardStackLayoutManager
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val adapter = CardStackAdapter()
    private var lastLocation: Location? = null
    private var nextPos = 0
    private var isLoading = false

    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_swipe)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        cardStackView = findViewById(R.id.card_stack_view)
        manager = CardStackLayoutManager(this, this)

        // Torna alla mappa (MainActivity resta nello stack, la mappa non viene ricreata)
        val mapBtn = findViewById<Button>(R.id.mapBtn)
        mapBtn.setOnClickListener {
            finish()
            overridePendingTransition(R.anim.fade_in, R.anim.no_fade)
        }

        cardStackView.layoutManager = manager
        cardStackView.adapter = adapter
        
        checkLocationPermissionAndFetch()
    }

    private fun checkLocationPermissionAndFetch() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            fetchCurrentLocationAndRecommended()
        } else {
            ActivityCompat.requestPermissions(this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                LOCATION_PERMISSION_REQUEST_CODE)
        }
    }

    private fun fetchCurrentLocationAndRecommended() {
        try {
            fusedLocationClient.lastLocation.addOnSuccessListener { location: Location? ->
                if (location != null) {
                    lastLocation = location
                    loadRecommendedPlaces(location, 0)
                    nextPos = 2 
                } else {
                    Toast.makeText(this, "Impossibile ottenere la posizione attuale", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    private fun loadRecommendedPlaces(userLocation: Location, pos: Int) {
        if (isLoading) return
        isLoading = true

        val request = RecommendedRequest(
            lat = userLocation.latitude.toString(),
            lon = userLocation.longitude.toString(),
            pos = pos
        )

        RetrofitClient.instance.getRecommended(request).enqueue(object : Callback<RecommendedListWrapper> {
            override fun onResponse(call: Call<RecommendedListWrapper>, response: Response<RecommendedListWrapper>) {
                isLoading = false
                if (response.isSuccessful) {
                    val wrapper = response.body()
                    val cardItems = wrapper?.places?.map { CardItem(it.name, R.drawable.back) } ?: emptyList()
                    
                    if (pos == 0) {
                        adapter.setItems(cardItems)
                    } else {
                        adapter.addItems(cardItems)
                    }
                } else {
                    Toast.makeText(this@swipeActivity, "Errore nel caricamento dei suggerimenti", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<RecommendedListWrapper>, t: Throwable) {
                isLoading = false
                Toast.makeText(this@swipeActivity, "Errore di rete: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                fetchCurrentLocationAndRecommended()
            } else {
                Toast.makeText(this, "Permesso posizione negato", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Callback di CardStackListener
    override fun onCardDragging(direction: Direction, ratio: Float) {}
    override fun onCardSwiped(direction: Direction) {
        val remainingCount = adapter.itemCount - manager.topPosition
        if (remainingCount <= 7 && !isLoading) {
            lastLocation?.let {
                loadRecommendedPlaces(it, nextPos)
                nextPos++ 
            }
        }
    }
    override fun onCardRewound() {}
    override fun onCardCanceled() {}
    override fun onCardAppeared(view: View, position: Int) {}
    override fun onCardDisappeared(view: View, position: Int) {}

    // Adapter interno
    data class CardItem(val name: String, val imageRes: Int)

    inner class CardStackAdapter : RecyclerView.Adapter<CardStackAdapter.ViewHolder>() {
        private var items: List<CardItem> = emptyList()

        fun setItems(items: List<CardItem>) {
            this.items = items
            notifyDataSetChanged()
        }

        fun addItems(newItems: List<CardItem>) {
            val startPos = this.items.size
            this.items = this.items + newItems
            notifyItemRangeInserted(startPos, newItems.size)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return ViewHolder(inflater.inflate(R.layout.item_card, parent, false))
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.name.text = item.name
            holder.image.setImageResource(item.imageRes)
        }

        override fun getItemCount(): Int = items.size

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val name: TextView = view.findViewById(R.id.item_name)
            val image: ImageView = view.findViewById(R.id.item_image)
        }
    }
}
