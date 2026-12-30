package com.ozkancakir.plandeck

import android.app.Application

class PlanDeckApplication : Application() {
    val container: AppContainer by lazy { DefaultAppContainer(this) }
}
