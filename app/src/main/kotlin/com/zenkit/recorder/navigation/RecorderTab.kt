package com.zenkit.recorder.navigation

import androidx.annotation.StringRes
import com.zenkit.recorder.R
import com.zenkit.recorder.ui.RecorderIcon

enum class RecorderTab(@StringRes val labelRes: Int, val icon: RecorderIcon) {
    RECORDER(R.string.tab_recorder, RecorderIcon.MIC),
    FILES(R.string.tab_files, RecorderIcon.FILES),
    SETTINGS(R.string.tab_settings, RecorderIcon.SETTINGS),
}
