package com.example.finalwork.feature.timer

import com.example.finalwork.core.data.DateUtils

/** 计时页格式化工具。成员 A（张恩鸣）维护。 */
object TimerFormat {

    /** 秒数 -> mm:ss */
    fun seconds(totalSeconds: Int): String {
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format("%02d:%02d", minutes, seconds)
    }

    /** 分钟 -> “x小时y分” */
    fun duration(minutes: Int): String = DateUtils.formatDuration(minutes)
}
