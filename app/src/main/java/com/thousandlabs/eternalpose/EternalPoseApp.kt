package com.thousandlabs.eternalpose

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.thousandlabs.eternalpose.data.Apps
import com.thousandlabs.eternalpose.data.FileOps
import com.thousandlabs.eternalpose.data.Prefs
import com.thousandlabs.eternalpose.data.Trash
import com.thousandlabs.eternalpose.shizuku.ShizukuBridge

class EternalPoseApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        FileOps.appContext = this
        Prefs.init(this)
        Apps.init(this)
        Trash.init(this)
        ShizukuBridge.init(this)
        if (android.os.Build.VERSION.SDK_INT < 28 || getProcessName() == packageName)
            runCatching { com.thousandlabs.eternalpose.data.IconSwitcher.schedule(this) }
    }

    /** Miniatures des photos et des vidéos dans la liste. */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(VideoFrameDecoder.Factory()) }
        .crossfade(true)
        .build()
}
