package com.example.rmflix

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class RMflixApplication : Application(), SingletonImageLoader.Factory {
    @Inject lateinit var imageLoader: Lazy<ImageLoader>

    override fun newImageLoader(context: Context): ImageLoader = imageLoader.get()
}
