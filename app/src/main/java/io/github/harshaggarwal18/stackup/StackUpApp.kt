package io.github.harshaggarwal18.stackup

import android.app.Application

class StackUpApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.seedCatalog()
    }
}
