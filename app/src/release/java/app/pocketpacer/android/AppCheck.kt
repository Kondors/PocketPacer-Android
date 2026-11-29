package app.pocketpacer.android

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

fun configureAppCheck() {
    if (BuildConfig.RECAPTCHA_SITE_KEY.isNotBlank()) {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(BuildConfig.RECAPTCHA_SITE_KEY))
    }
}
