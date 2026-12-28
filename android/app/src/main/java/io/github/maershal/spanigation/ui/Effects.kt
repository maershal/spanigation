package io.github.maershal.spanigation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** Whether movement, vibration and the picture go with answers, see `Settings.effects`. */
val LocalEffects = staticCompositionLocalOf { true }

/**
 * A light vibration for a right answer. It needs no permission, and a phone that has vibration of touch turned off stays
 * still. Before Android 11 there is no such signal, so nothing happens.
 */
@Composable
internal fun rememberRightSignal(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    val isOn = LocalEffects.current
    return { if (isOn) haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
}

/**
 * Gives the signal when [question] turns from unanswered, with [isRight] null, to right. An answer that was there
 * already, e.g. after closing the book, gives none.
 */
@Composable
internal fun SignalRightAnswer(question: Any, isRight: Boolean?) {
    val signal = rememberRightSignal()
    var isWaiting by remember(question) { mutableStateOf(false) }
    LaunchedEffect(question, isRight) {
        if (isRight == true && isWaiting) signal()
        isWaiting = isRight == null
    }
}
