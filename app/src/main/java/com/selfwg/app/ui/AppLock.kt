package com.selfwg.app.ui

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** Gemeinsame Helfer für Fingerabdruck/Gerätesperre (App-Sperre + Schlüssel aufdecken). */
object AppLock {

    fun allowedAuthenticators(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }

    /** true, wenn auf dem Gerät eine nutzbare Sperre (Fingerabdruck/PIN/Muster) eingerichtet ist. */
    fun canAuthenticate(ctx: Context): Boolean =
        BiometricManager.from(ctx).canAuthenticate(allowedAuthenticators()) ==
            BiometricManager.BIOMETRIC_SUCCESS

    /**
     * Fragt Fingerabdruck/Gerätesperre ab und ruft bei Erfolg [onSuccess] auf.
     * Ist keine Sperre eingerichtet, gibt es nichts zum Abfragen -> direkt [onSuccess].
     */
    fun confirm(ctx: Context, title: String, subtitle: String, onSuccess: () -> Unit) {
        if (!canAuthenticate(ctx)) {
            onSuccess()
            return
        }
        // Ohne Activity kein Dialog möglich -> sicherheitshalber nichts freigeben.
        val activity = ctx.findFragmentActivity() ?: return
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(allowedAuthenticators())
            .build()
        prompt.authenticate(info)
    }

    private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.findFragmentActivity()
        else -> null
    }
}
