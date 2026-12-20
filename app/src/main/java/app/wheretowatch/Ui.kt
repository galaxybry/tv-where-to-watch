package app.wheretowatch

import android.app.Activity
import android.content.Intent
import android.widget.Toast

/** Shared handling for errors from TMDB calls. */
fun Activity.handleError(e: Throwable) {
    Toast.makeText(this, e.message ?: e.toString(), Toast.LENGTH_LONG).show()
    if (e is TokenRejectedException) {
        startActivity(Intent(this, SetupActivity::class.java))
    }
}
