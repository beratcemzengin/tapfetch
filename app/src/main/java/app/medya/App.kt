package app.medya

import android.app.Application
import app.medya.data.DefaultMediaResolverRepository
import app.medya.data.HttpResolverApi
import app.medya.data.MediaDownloader
import app.medya.data.MediaResolverRepository
import app.medya.data.SettingsStore

/** Uygulama genelindeki bağımlılıkların tek kurulum noktası. */
class App : Application() {
    val settings by lazy { SettingsStore(this) }
    val resolver: MediaResolverRepository by lazy {
        DefaultMediaResolverRepository(settings, HttpResolverApi())
    }
    val downloader by lazy { MediaDownloader(this) }
}
