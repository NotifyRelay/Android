package com.xzyht.notifyrelay.shared.ui.pages.devicelist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceInfo

/** 当前选中的可投送音频设备；媒体控制页据此发起投送。 */
object SelectedAudioDeviceHolder {
    private var _selected by mutableStateOf<MiPlayDeviceInfo?>(null)

    var selected: MiPlayDeviceInfo?
        get() = _selected
        set(value) {
            _selected = value
        }

    @Composable
    fun current(): State<MiPlayDeviceInfo?> =
        androidx.compose.runtime.remember {
            object : State<MiPlayDeviceInfo?> {
                override val value: MiPlayDeviceInfo? get() = _selected
            }
        }
}
