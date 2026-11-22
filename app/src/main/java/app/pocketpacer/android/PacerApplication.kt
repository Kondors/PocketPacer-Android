package app.pocketpacer.android

import android.app.Application
import com.google.firebase.FirebaseApp

class PacerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.initializeApp(this) != null) {
            configureAppCheck()
        }
    }
}
