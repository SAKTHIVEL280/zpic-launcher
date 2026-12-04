package com.zpic.launcher.ui

import android.content.Intent
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.zpic.launcher.system.SystemActions

/** Android answered faster than anyone can tap: it didn't show its dialog at all. */
internal fun answeredWithoutAsking(askedAt: Long, answeredAt: Long) = answeredAt - askedAt < 400

/**
 * Asks for one runtime [permission]. After two refusals Android stops showing its dialog and says no at once, so a
 * tap would silently do nothing: then Zpic's page in Android's settings opens instead, where it can be allowed.
 * Returns the function that asks; [onResult] hears the answer either way.
 */
@Composable
fun rememberPermissionAsk(permission: String, onResult: (Boolean) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val askedAt = remember { mutableLongStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        onResult(ok)
        if (!ok && answeredWithoutAsking(askedAt.longValue, SystemClock.uptimeMillis())) {
            SystemActions.toast(context, "Allow it under Permissions")
            SystemActions.start(context, Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
        }
    }
    return { askedAt.longValue = SystemClock.uptimeMillis(); launcher.launch(permission) }
}
