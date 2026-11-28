package com.purcell.esp32lights.ui.components

import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import com.purcell.esp32lights.ui.theme.Esp

/** Slider with a visible inactive track (the old BorderStrong track was ~1.4:1 on panels). */
@Composable
fun espSliderColors() = SliderDefaults.colors(
    thumbColor = Esp.Accent,
    activeTrackColor = Esp.Accent,
    inactiveTrackColor = Esp.Control,
    activeTickColor = Esp.Ground,
    inactiveTickColor = Esp.TextSecondary,
)

/** Switch whose "off" state is clearly visible, not a dark outline on a dark panel. */
@Composable
fun espSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Esp.Ground,
    checkedTrackColor = Esp.Accent,
    checkedBorderColor = Esp.Accent,
    uncheckedThumbColor = Esp.TextSecondary,
    uncheckedTrackColor = Esp.Ground,
    uncheckedBorderColor = Esp.Control,
)
