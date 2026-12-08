package com.biblewordings.shared

actual fun platformName(): String = "Android " + android.os.Build.VERSION.RELEASE
