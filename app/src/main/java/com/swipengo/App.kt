package com.swipengo

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.swipengo.data.Backend
import com.swipengo.data.GooglePlaces
import com.swipengo.data.Session

class App : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
        GooglePlaces.init(this)
    }

    // Profile pictures need the session token
    override fun newImageLoader() = ImageLoader.Builder(this).okHttpClient(Backend.http).crossfade(true).build()
}
