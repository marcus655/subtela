package br.com.tradutela

import android.app.Application
import br.com.tradutela.di.AppContainer

class TraduTelaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
