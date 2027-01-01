package ir.karajrent.x

import android.app.Application
import androidx.work.Configuration
import ir.karajrent.x.security.PrivacyManager

class KarajRentApp : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        PrivacyManager.installCrashRedactor()
        container = AppContainer(this)
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setMinimumLoggingLevel(android.util.Log.ERROR).build()
}
