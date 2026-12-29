package com.fileconverter.pro

import android.app.Application

class AppContext : Application() {
    override fun onCreate() { super.onCreate(); app = this }
    companion object { lateinit var app: AppContext }
}
