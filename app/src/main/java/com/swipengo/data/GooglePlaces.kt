package com.swipengo.data

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.AutocompletePrediction
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.google.android.libraries.places.api.model.CircularBounds
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FetchPhotoRequest
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.api.net.PlacesClient
import com.swipengo.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class PickedPlace(val name: String, val address: String, val position: LatLng, val googlePlaceId: String?)

/** Place names, addresses and photos come from Google and are only cached in memory. */
object GooglePlaces {
    private lateinit var client: PlacesClient
    private var token: AutocompleteSessionToken? = null
    private val photos = LruCache<String, ImageBitmap>(20)
    private val withoutPhoto = mutableSetOf<String>()

    fun init(context: Context) {
        if (BuildConfig.MAPS_API_KEY.isEmpty()) return
        Places.initializeWithNewPlacesApiEnabled(context, BuildConfig.MAPS_API_KEY)
        client = Places.createClient(context)
    }

    private suspend fun <T> quietly(block: suspend () -> T): T? = if (!::client.isInitialized) null else try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("GooglePlaces", "request failed: ${e.message}")
        null
    }

    /** null = search unavailable, empty = no results. */
    suspend fun search(query: String, near: LatLng?): List<AutocompletePrediction>? = quietly {
        val session = token ?: AutocompleteSessionToken.newInstance().also { token = it }
        val request = FindAutocompletePredictionsRequest.builder().setQuery(query).setSessionToken(session)
        near?.let { request.setLocationBias(CircularBounds.newInstance(it, 15_000.0)) }
        client.findAutocompletePredictions(request.build()).await().autocompletePredictions
    }

    suspend fun pick(googlePlaceId: String): PickedPlace? = quietly {
        val request = FetchPlaceRequest.builder(googlePlaceId, listOf(Place.Field.DISPLAY_NAME, Place.Field.FORMATTED_ADDRESS, Place.Field.LOCATION))
            .setSessionToken(token).build()
        token = null
        val place = client.fetchPlace(request).await().place
        val name = place.displayName.orEmpty()
        place.location?.let { PickedPlace(name, place.formattedAddress ?: name, it, googlePlaceId) }
    }

    suspend fun photo(googlePlaceId: String): ImageBitmap? {
        photos.get(googlePlaceId)?.let { return it }
        if (googlePlaceId in withoutPhoto) return null
        val bitmap = quietly {
            val place = client.fetchPlace(FetchPlaceRequest.newInstance(googlePlaceId, listOf(Place.Field.PHOTO_METADATAS))).await().place
            place.photoMetadatas?.firstOrNull()?.let {
                client.fetchPhoto(FetchPhotoRequest.builder(it).setMaxWidth(1000).setMaxHeight(1000).build()).await().bitmap.asImageBitmap()
            }
        }
        if (bitmap == null) withoutPhoto += googlePlaceId else photos.put(googlePlaceId, bitmap)
        return bitmap
    }
}
