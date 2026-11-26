package com.felipe.tvshows

import android.app.Application
import com.felipe.tvshows.di.appModules
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

/**
 * Application: o primeiro objeto criado quando o processo do app sobe (antes de qualquer tela).
 * É o lugar de ligar o Koin, como o main() que sobe o contexto do Spring.
 */
class TvShowsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger(if (BuildConfig.DEBUG) Level.INFO else Level.NONE)
            androidContext(this@TvShowsApp)
            modules(appModules)
        }
    }
}
