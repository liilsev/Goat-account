package com.example

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import com.example.data.BackupAccess
import com.example.data.DevicePreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/** Asks the user whether another app may back up into the signed-in account. */
class BackupConsentActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.filterTouchesWhenObscured = true

        // Only set for startActivityForResult, so the caller cannot be faked.
        val caller = callingPackage
        if (caller == null) {
            finish()
            return
        }
        val user = Firebase.auth.currentUser
        if (user == null) {
            // Nobody is signed in yet: open the app so they can.
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        val label = BackupAccess.labelOf(this, caller)
        AlertDialog.Builder(this)
            .setTitle("Back up $label?")
            .setMessage(
                "$label will save its history, bookmarks, tabs, shortcuts, settings and encrypted passwords to " +
                    "${user.email ?: "your Goat Account"}. It can read that backup and show your profile " +
                    "(name, picture, Goat ID, email, phone and bio).",
            )
            .setPositiveButton("Allow") { _, _ ->
                DevicePreferences(applicationContext).setDetectedAppRevoked(caller, false)
                if (BackupAccess.approve(this, caller)) setResult(RESULT_OK)
                finish()
            }
            .setNegativeButton("Not now") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }
}
