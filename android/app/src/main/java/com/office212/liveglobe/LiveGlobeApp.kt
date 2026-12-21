package com.office212.liveglobe

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder

class LiveGlobeApp : Application(), ImageLoaderFactory {
    /** Station logos from the web, and the website's SVG flags from the APK's assets. Data saver stops the web ones (LogoGate). */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(SvgDecoder.Factory()); add(com.office212.liveglobe.ui.LogoGate) }
        .crossfade(180)
        .build()
}
