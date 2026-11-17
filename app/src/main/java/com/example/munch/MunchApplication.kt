package com.example.munch

import android.app.Application
import com.example.munch.di.AppContainer

/** Application-level composition root; no Activity owns the database. */
class MunchApplication : Application() {
    val container: AppContainer by lazy { AppContainer(applicationContext) }
}
