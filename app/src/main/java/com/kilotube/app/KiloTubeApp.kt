package com.kilotube.app

import android.app.Application
import com.kilotube.app.data.AppLanguageManager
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
        AppLanguageManager.init(this)
        VideoPlayerController.init(this)
        val lang = AppLanguageManager.language.value
        val country = when (lang.code) {
            "en" -> "US"
            "ja" -> "JP"
            else -> "ID"
        }
        NewPipe.init(
            OkHttpDownloader.instance,
            Localization(lang.code, country),
            ContentCountry("ID")
        )
    }
}
