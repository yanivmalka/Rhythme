package com.example.rhythme

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

// When the app closes because of a bug, what went wrong is kept (on the phone only), and the next
// time the app opens it offers to share it, so the bug can be found and fixed. Nothing is sent
// anywhere by itself.

object CrashLog {
    private const val FILE = "last_crash.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            try {
                val version = try {
                    app.packageManager.getPackageInfo(app.packageName, 0).versionName
                } catch (_: Exception) { "?" }
                File(app.filesDir, FILE).writeText(
                    "Rhythme $version · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                        "thread: ${thread.name}\n\n" + e.stackTraceToString().take(12000)
                )
            } catch (_: Exception) { }
            previous?.uncaughtException(thread, e)
        }
    }

    fun read(context: Context): String? = File(context.filesDir, FILE).takeIf { it.exists() }?.readText()

    fun clear(context: Context) { File(context.filesDir, FILE).delete() }
}

/** After a crash: what happened, with a button to share it (to paste it to whoever fixes the app). */
@Composable
fun CrashReportDialog() {
    val context = LocalContext.current
    var report by remember { mutableStateOf(CrashLog.read(context)) }
    val text = report ?: return
    val close = { CrashLog.clear(context); report = null }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.crash_title)) },
        text = {
            Text(
                stringResource(R.string.crash_body) + "\n\n" + text,
                fontSize = 12.sp,
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                context.startActivity(Intent.createChooser(send, null))
                close()
            }) { Text(stringResource(R.string.crash_share)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.crash_close)) } }
    )
}
