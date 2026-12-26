package com.melox.player.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NumberPickerDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal fun formatTimerDuration(seconds: Int): String {
    val value = seconds.coerceAtLeast(0)
    return "${(value / 3600).toString().padStart(2, '0')}:" +
        "${((value / 60) % 60).toString().padStart(2, '0')}:" +
        (value % 60).toString().padStart(2, '0')
}

@Composable
private fun RowScope.TimerDigit(
    value: Int,
    modifier: Modifier = Modifier,
    showPlus: Boolean = false,
) {
    val digitStyle = MiuixTheme.textStyles.title1.copy(fontWeight = FontWeight.SemiBold)
    Box(
        modifier = modifier.weight(1f).height(NumberPickerDefaults.ItemHeight),
        contentAlignment = Alignment.Center,
    ) {
        if (showPlus) {
            Row(
                modifier = Modifier.wrapContentWidth(unbounded = true),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "+", style = digitStyle)
                Spacer(Modifier.width(4.dp))
                Text(text = value.toString().padStart(2, '0'), style = digitStyle)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "+",
                    style = digitStyle,
                    color = Color.Transparent,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        } else {
            Text(text = value.toString().padStart(2, '0'), style = digitStyle)
        }
    }
}

@Composable
private fun TimerSeparator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.width(12.dp).height(NumberPickerDefaults.ItemHeight),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = ":", fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TimerTimeRow(
    seconds: Int,
    modifier: Modifier = Modifier,
    showPlus: Boolean = false,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        TimerDigit(seconds / 3600, showPlus = showPlus)
        TimerSeparator()
        TimerDigit(seconds / 60 % 60)
        TimerSeparator()
        TimerDigit(seconds % 60)
    }
}

@Composable
fun SleepTimerSheet(
    show: Boolean,
    timerSeconds: Int,
    remainingSeconds: Int,
    extending: Boolean,
    extensionSeconds: Int,
    autoExtend: Boolean,
    onDismiss: () -> Unit,
    onTimerSecondsChange: (Int) -> Unit,
    onStart: (Int) -> Unit,
    onCancel: () -> Unit,
    onAutoExtendChange: (Boolean) -> Unit,
) {
    val scrollState = rememberScrollState()
    val hourPicker = remember(show) { TimerNumberPickerState(timerSeconds / 3600, 0..23) }
    val minutePicker = remember(show) { TimerNumberPickerState(timerSeconds / 60 % 60, 0..59) }
    val secondPicker = remember(show) { TimerNumberPickerState(timerSeconds % 60, 0..59) }
    val startScope = rememberCoroutineScope()
    var startJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(show) {
        onDispose {
            startJob?.cancel()
            hourPicker.unlock()
            minutePicker.unlock()
            secondPicker.unlock()
        }
    }
    val pickerDuration = { hourPicker.value * 3600 + minutePicker.value * 60 + secondPicker.value }
    val active = remainingSeconds > 0 || extending
    var lastActiveTimerSeconds by remember(show) {
        mutableIntStateOf(if (extending) extensionSeconds else remainingSeconds)
    }
    var lastActiveTimerWasExtended by remember(show) { mutableStateOf(extending) }
    SideEffect {
        if (active) {
            lastActiveTimerSeconds = if (extending) extensionSeconds else remainingSeconds
            lastActiveTimerWasExtended = extending
        }
    }
    val selectedTimerSeconds = pickerDuration()
    LaunchedEffect(active) {
        if (!active) {
            startJob?.cancel()
            startJob = null
            hourPicker.unlock()
            minutePicker.unlock()
            secondPicker.unlock()
        }
    }
    val timerCollapseProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "timerCollapse",
    )
    val expandedTimerHeight = NumberPickerDefaults.ItemHeight * 3 + 24.dp
    val collapsedTimerHeight = 64.dp
    val timerCardHeight = expandedTimerHeight +
        (collapsedTimerHeight - expandedTimerHeight) * timerCollapseProgress
    val pickerAlpha = (1f - timerCollapseProgress / 0.2f).coerceIn(0f, 1f)
    val overlayAlpha = 1f - pickerAlpha
    val selectedTimeFraction = ((1f - timerCollapseProgress) / 0.75f).coerceIn(0f, 1f)
    OverlayBottomSheet(
        show = show,
        title = "睡眠定时",
        startAction = {
            BottomSheetHeaderButton(onClick = onDismiss, progressiveHeader = true) {
                Icon(MiuixIcons.Symbol.Close1.toImageVector(), "关闭", modifier = Modifier.size(28.dp))
            }
        },
        onDismissRequest = onDismiss,
        defaultWindowInsetsPadding = false,
        scrollOffset = { scrollState.value.toFloat() },
    ) { headerPadding ->
        Column(
            modifier = Modifier.fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(headerPadding)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth()
                    .height(timerCardHeight)
                    .squircleClip(cornerRadius = GlassCardDefaults.CornerRadius),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.align(Alignment.Center)
                            .fillMaxWidth()
                            .requiredHeight(expandedTimerHeight)
                            .padding(12.dp)
                            .graphicsLayer { alpha = pickerAlpha },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TimerNumberPicker(
                            state = hourPicker,
                            onValueChange = { onTimerSecondsChange(pickerDuration()) },
                            modifier = Modifier.weight(1f),
                            enabled = !active,
                        )
                        TimerSeparator()
                        TimerNumberPicker(
                            state = minutePicker,
                            onValueChange = { onTimerSecondsChange(pickerDuration()) },
                            modifier = Modifier.weight(1f),
                            enabled = !active,
                        )
                        TimerSeparator()
                        TimerNumberPicker(
                            state = secondPicker,
                            onValueChange = { onTimerSecondsChange(pickerDuration()) },
                            modifier = Modifier.weight(1f),
                            enabled = !active,
                        )
                    }
                    val expandedTimeWidth = maxWidth - 24.dp
                    val compactTimeWidth = minOf(168.dp, expandedTimeWidth)
                    val timeRowCompactness = ((timerCollapseProgress - 0.2f) / 0.8f).coerceIn(0f, 1f)
                    val timeWidth = expandedTimeWidth +
                        (compactTimeWidth - expandedTimeWidth) * timeRowCompactness
                    val timeRowModifier = Modifier.align(Alignment.Center).width(timeWidth)
                    TimerTimeRow(
                        seconds = if (active) {
                            if (extending) extensionSeconds else remainingSeconds
                        } else {
                            lastActiveTimerSeconds
                        },
                        showPlus = if (active) extending else lastActiveTimerWasExtended,
                        modifier = timeRowModifier.graphicsLayer {
                            alpha = overlayAlpha * if (active) 1f else 1f - selectedTimeFraction
                        },
                    )
                    if (!active) {
                        TimerTimeRow(
                            seconds = selectedTimerSeconds,
                            modifier = timeRowModifier.graphicsLayer {
                                alpha = overlayAlpha * selectedTimeFraction
                            },
                        )
                    }
                }
            }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SwitchPreference(
                    title = "延长到单首歌曲播完",
                    checked = autoExtend,
                    onCheckedChange = onAutoExtendChange,
                )
            }
            Button(
                onClick = {
                    if (active) {
                        startJob?.cancel()
                        hourPicker.unlock()
                        minutePicker.unlock()
                        secondPicker.unlock()
                        onCancel()
                    } else {
                        if (hourPicker.inputLocked) return@Button
                        val duration = hourPicker.captureForStart() * 3600 +
                            minutePicker.captureForStart() * 60 + secondPicker.captureForStart()
                        if (duration > 0) {
                            onTimerSecondsChange(duration)
                            startJob = startScope.launch {
                                var started = false
                                try {
                                    coroutineScope {
                                        val hours = async { hourPicker.alignForStart() }
                                        val minutes = async { minutePicker.alignForStart() }
                                        val seconds = async { secondPicker.alignForStart() }
                                        hours.await()
                                        minutes.await()
                                        seconds.await()
                                    }
                                    onStart(duration)
                                    started = true
                                } finally {
                                    if (!started) {
                                        hourPicker.unlock()
                                        minutePicker.unlock()
                                        secondPicker.unlock()
                                    }
                                }
                            }
                        } else {
                            hourPicker.unlock()
                            minutePicker.unlock()
                            secondPicker.unlock()
                        }
                    }
                },
                enabled = active || selectedTimerSeconds > 0,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(
                    text = if (active) "停止" else "开始",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

