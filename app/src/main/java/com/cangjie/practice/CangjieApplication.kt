package com.cangjie.practice

import android.app.Application
import com.cangjie.practice.platform.AndroidContext

/**
 * 共用碼（:shared）攞 assets、filesDir、SharedPreferences 都要個 application context，
 * 而佢哋唔一定喺 composition 入面行，所以喺呢度一開機就入咗佢。
 */
class CangjieApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AndroidContext.init(this)
    }
}
