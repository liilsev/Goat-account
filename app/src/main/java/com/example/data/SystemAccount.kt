package com.example.data

import android.accounts.AbstractAccountAuthenticator
import android.accounts.Account
import android.accounts.AccountAuthenticatorResponse
import android.accounts.AccountManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.IBinder
import com.example.MainActivity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

/** Lists the signed-in Goat account under the device's account settings. */
object SystemAccount {
    const val TYPE = "com.goat.account"
    private var watching = false

    /** Keeps the device entry in step with sign-in and sign-out. */
    fun watch(context: Context) {
        if (watching) return
        watching = true
        val app = context.applicationContext
        Firebase.auth.addAuthStateListener { update(app, it.currentUser) }
    }

    fun update(context: Context, user: FirebaseUser?) {
        runCatching {
            val manager = AccountManager.get(context)
            val name = user?.email?.ifBlank { null } ?: user?.displayName?.ifBlank { null }
            val existing = manager.getAccountsByType(TYPE)
            existing.filter { it.name != name }.forEach { manager.removeAccountExplicitly(it) }
            if (name != null && existing.none { it.name == name }) {
                manager.addAccountExplicitly(Account(name, TYPE), null, null)
            }
        }
    }
}

/** Android requires an authenticator for an account type; sign-in itself stays in the app. */
class GoatAuthenticatorService : Service() {
    private val authenticator by lazy { Authenticator(applicationContext) }

    override fun onBind(intent: Intent?): IBinder? = authenticator.iBinder

    private class Authenticator(private val context: Context) : AbstractAccountAuthenticator(context) {
        private fun openApp() = Bundle().apply {
            putParcelable(AccountManager.KEY_INTENT, Intent(context, MainActivity::class.java))
        }

        override fun addAccount(
            response: AccountAuthenticatorResponse?,
            accountType: String?,
            authTokenType: String?,
            requiredFeatures: Array<out String>?,
            options: Bundle?,
        ): Bundle = openApp()

        /** Removing the account in device settings signs out of the app too. */
        override fun getAccountRemovalAllowed(response: AccountAuthenticatorResponse?, account: Account?): Bundle {
            Firebase.auth.signOut()
            DevicePreferences(context).clearActiveAccountCache()
            return Bundle().apply { putBoolean(AccountManager.KEY_BOOLEAN_RESULT, true) }
        }

        override fun editProperties(response: AccountAuthenticatorResponse?, accountType: String?): Bundle = openApp()

        override fun confirmCredentials(response: AccountAuthenticatorResponse?, account: Account?, options: Bundle?): Bundle =
            openApp()

        override fun getAuthToken(
            response: AccountAuthenticatorResponse?,
            account: Account?,
            authTokenType: String?,
            options: Bundle?,
        ): Bundle = Bundle().apply {
            // Other apps never receive a sign-in token.
            putInt(AccountManager.KEY_ERROR_CODE, AccountManager.ERROR_CODE_UNSUPPORTED_OPERATION)
            putString(AccountManager.KEY_ERROR_MESSAGE, "Not supported")
        }

        override fun getAuthTokenLabel(authTokenType: String?): String? = null

        override fun updateCredentials(
            response: AccountAuthenticatorResponse?,
            account: Account?,
            authTokenType: String?,
            options: Bundle?,
        ): Bundle = openApp()

        override fun hasFeatures(response: AccountAuthenticatorResponse?, account: Account?, features: Array<out String>?): Bundle =
            Bundle().apply { putBoolean(AccountManager.KEY_BOOLEAN_RESULT, false) }
    }
}
