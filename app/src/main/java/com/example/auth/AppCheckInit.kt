package com.example.auth

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
internal const val APPCHECK_DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RUNTIME_PREFS_NAME = "com.example.appcheck.runtime"
private const val EXPLICIT_DEBUG_TOKEN_KEY = "explicit_debug_token"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

internal enum class AppCheckProviderChoice {
  DEBUG_WITH_EXPLICIT_TOKEN,
  RECAPTCHA_ENTERPRISE,
  DEBUG_FALLBACK,
  NONE
}

internal fun resolveAppCheckProviderChoice(
  isDebugBuild: Boolean,
  intentDebugToken: String?,
  savedExplicitDebugToken: String?,
  recaptchaSiteKey: String?
): AppCheckProviderChoice {
  val hasExplicitDebugToken = !intentDebugToken.isNullOrBlank() || !savedExplicitDebugToken.isNullOrBlank()
  val hasRecaptchaKey = !recaptchaSiteKey.isNullOrBlank()

  return when {
    isDebugBuild && hasExplicitDebugToken -> AppCheckProviderChoice.DEBUG_WITH_EXPLICIT_TOKEN
    hasRecaptchaKey -> AppCheckProviderChoice.RECAPTCHA_ENTERPRISE
    isDebugBuild -> AppCheckProviderChoice.DEBUG_FALLBACK
    else -> AppCheckProviderChoice.NONE
  }
}

private fun loadRecaptchaSiteKey(context: Context): String? {
  val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
  if (resId == 0) {
    return null
  }
  return context.getString(resId).trim().takeIf { it.isNotEmpty() }
}

fun configureAppCheck(context: Context, intent: Intent?) {
  try {
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }

    val intentDebugToken = intent?.getStringExtra(APPCHECK_DEBUG_TOKEN_EXTRA)?.trim()?.takeIf { it.isNotEmpty() }
    val runtimePrefs = context.getSharedPreferences(RUNTIME_PREFS_NAME, Context.MODE_PRIVATE)
    val savedExplicitDebugToken = if (BuildConfig.DEBUG) {
      runtimePrefs.getString(EXPLICIT_DEBUG_TOKEN_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }
    } else {
      null
    }
    val siteKey = loadRecaptchaSiteKey(context)

    when (
      resolveAppCheckProviderChoice(
        isDebugBuild = BuildConfig.DEBUG,
        intentDebugToken = intentDebugToken,
        savedExplicitDebugToken = savedExplicitDebugToken,
        recaptchaSiteKey = siteKey
      )
    ) {
      AppCheckProviderChoice.DEBUG_WITH_EXPLICIT_TOKEN -> {
        val effectiveDebugToken = intentDebugToken ?: savedExplicitDebugToken.orEmpty()
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val debugPrefs = context.getSharedPreferences(
          "$DEBUG_STORE_PREFIX$persistenceKey",
          Context.MODE_PRIVATE
        )
        // CRITICAL: Use synchronous commit() so DebugAppCheckProviderFactory reads the injected secret immediately.
        debugPrefs.edit()
          .putString(DEBUG_SECRET_KEY, effectiveDebugToken)
          .commit()
        if (intentDebugToken != null) {
          runtimePrefs.edit()
            .putString(EXPLICIT_DEBUG_TOKEN_KEY, intentDebugToken)
            .commit()
        }
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
          DebugAppCheckProviderFactory.getInstance()
        )
        Log.d(TAG, "DebugAppCheckProviderFactory installed with explicit debug token.")
      }

      AppCheckProviderChoice.RECAPTCHA_ENTERPRISE -> {
        val resolvedSiteKey = siteKey ?: return
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
          RecaptchaAppCheckProviderFactory.getInstance(resolvedSiteKey)
        )
        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
      }

      AppCheckProviderChoice.DEBUG_FALLBACK -> {
        Log.w(TAG, "No debug token or recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
          DebugAppCheckProviderFactory.getInstance()
        )
      }

      AppCheckProviderChoice.NONE -> {
        Log.e(TAG, "recaptcha_site_key string resource is missing or blank; App Check provider not installed.")
      }
    }
  } catch (e: Exception) {
    Log.e(TAG, "Failed to initialize Firebase App Check", e)
  }
}
