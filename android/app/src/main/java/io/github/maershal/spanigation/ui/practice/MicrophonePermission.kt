package io.github.maershal.spanigation.ui.practice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** Asks for the microphone only when it is about to be used. See the parameter of [PracticeScreen]. */
@Composable
fun rememberMicrophonePermission(): (onRefused: () -> Unit, onAllowed: () -> Unit) -> Unit {
    val context = LocalContext.current
    val waiting = remember { mutableStateOf<Pair<() -> Unit, () -> Unit>?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
        val (onRefused, onAllowed) = waiting.value ?: return@rememberLauncherForActivityResult
        waiting.value = null
        if (isAllowed) onAllowed() else onRefused()
    }
    return { onRefused, onAllowed ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            onAllowed()
        } else {
            waiting.value = onRefused to onAllowed
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
