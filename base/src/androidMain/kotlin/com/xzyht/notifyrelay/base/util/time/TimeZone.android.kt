package com.xzyht.notifyrelay.base.util.time

import java.util.TimeZone

actual fun currentZoneOffsetMinutes(): Int = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000
