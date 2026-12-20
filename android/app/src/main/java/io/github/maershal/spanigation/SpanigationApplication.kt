package io.github.maershal.spanigation

import android.app.Application

class SpanigationApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
