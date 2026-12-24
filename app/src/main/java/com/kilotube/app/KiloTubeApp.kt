package com.kilotube.app

import android.app.Application
import com.kilotube.app.data.OkHttpDownloader
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

class KiloTubeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NewPipe.init(
            OkHttpDownloader.instance,
            Localization("id", "ID"),
            ContentCountry("ID")
        )
    }
}
