package com.safemode.safekeepingforxc2

import android.app.Application
import com.safemode.safekeepingforxc2.di.AppContainer

class Xc2Application : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
