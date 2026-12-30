package com.wrbycker.os.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/**
 * Wall-clock time that ticks on exact [periodMs] boundaries and only while the launcher is
 * visible (STARTED). It refreshes immediately when the user returns to the home screen.
 */
@Composable
fun rememberWallClock(periodMs: Long): State<Long> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lifecycleOwner, periodMs) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val current = System.currentTimeMillis()
                now.longValue = current
                delay(periodMs - current % periodMs)
            }
        }
    }
    return now
}
