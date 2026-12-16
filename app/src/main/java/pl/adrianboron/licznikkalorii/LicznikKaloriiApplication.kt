package pl.adrianboron.licznikkalorii

import android.app.Application

class LicznikKaloriiApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
