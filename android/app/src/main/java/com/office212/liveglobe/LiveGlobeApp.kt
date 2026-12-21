package com.office212.liveglobe

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder

class LiveGlobeApp : Application(), ImageLoaderFactory {
    /** Station logos from the web, and the website's SVG flags from the APK's assets. Data saver stops the web ones (LogoGate). */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(SvgDecoder.Factory()); add(com.office212.liveglobe.ui.LogoGate) }
        // Wikimedia, which hosts many logos, answers 403 to the image library's default User-Agent
        .okHttpClient { okhttp3.OkHttpClient.Builder().addInterceptor { c ->
            c.proceed(c.request().newBuilder().header("User-Agent", "LiveGlobe-Android/1.0 (https://office212.github.io/live-globe/)").build()) }.build() }
        .crossfade(180)
        .build()
}
