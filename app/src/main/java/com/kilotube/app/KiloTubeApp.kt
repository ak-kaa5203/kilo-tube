package com.kilotube.app

import android.app.Application
import com.kilotube.app.data.MusicPlayerController
import com.kilotube.app.data.OfflineMusicManager
import com.kilotube.app.data.OkHttpDownloader
import com.kilotube.app.data.SessionManager
import com.kilotube.app.data.VideoPlayerController
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

class KiloTubeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SessionManager.init(this)
        OfflineMusicManager.init(this)
        MusicPlayerController.init(this)
        VideoPlayerController.init(this)
        NewPipe.init(
            OkHttpDownloader.instance,
            Localization("id", "ID"),
            ContentCountry("ID")
        )
    }
}
