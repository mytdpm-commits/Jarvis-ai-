
package com.example

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA =
    "FIREBASE_APPCHECK_DEBUG_TOKEN"

private const val DEBUG_STORE_PREFIX =
    "com.google.firebase.appcheck.debug.store."

private const val DEBUG_SECRET_KEY =
    "com.google.firebase.appcheck.debug.DEBUG_SECRET"

private const val RECAPTCHA_SITE_KEY_RES =
    "recaptcha_site_key"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val firebaseApp = FirebaseApp.getApps(context).firstOrNull()
            ?: FirebaseApp.initializeApp(context)
            ?: throw IllegalStateException(
                "Firebase initialization failed. Check google-services.json"
            )

        val appCheck = FirebaseAppCheck.getInstance(firebaseApp)

        if (BuildConfig.DEBUG) {

            val debugToken =
                intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrBlank()) {
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX${firebaseApp.persistenceKey}",
                    Context.MODE_PRIVATE
                )

                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()

                Log.d(TAG, "Debug token configured.")
            } else {
                Log.w(TAG, "No debug token supplied.")
            }

            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )

            Log.d(TAG, "Debug App Check installed.")

        } else {

            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName
            )

            if (resId == 0) {
                throw IllegalStateException(
                    "recaptcha_site_key resource not found."
                )
            }

            val siteKey = context.getString(resId)

            if (siteKey.isBlank()) {
                throw IllegalStateException(
                    "recaptcha_site_key is blank."
                )
            }

            appCheck.installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )

            Log.d(TAG, "Recaptcha App Check installed.")
        }

    } catch (e: Exception) {
        Log.e(TAG, "Firebase App Check initialization failed", e)
        throw e
    }
}
