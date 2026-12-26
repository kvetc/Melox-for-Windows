package com.melox.player.data.lyrics

private val jyutpingCaption = Regex("[a-zA-Z]+[1-6](?:\\s++[a-zA-Z]+[1-6])*+")

internal fun isJyutpingCaption(text: String, caption: String): Boolean =
    jyutpingCaption.matches(caption.trim()) && text.count { it in '㐀'..'鿿' } == caption.trim().count { it in '1'..'6' }
