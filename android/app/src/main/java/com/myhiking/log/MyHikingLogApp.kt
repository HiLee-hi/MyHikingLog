package com.myhiking.log

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.myhiking.log.util.AppLogger
import com.naver.maps.map.NaverMapSdk
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MyHikingLogApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        AppLogger.i("APP_INIT", "Application started | version=${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE}) | debug=${BuildConfig.DEBUG}")
        // new NCP Maps keys -> NcpKeyClient (old NaverCloudPlatformClient ids don't work)
        if (BuildConfig.NAVER_MAP_CLIENT_ID.isNotBlank()) {
            NaverMapSdk.getInstance(this).client = NaverMapSdk.NcpKeyClient(BuildConfig.NAVER_MAP_CLIENT_ID)
        }
        AppLogger.i("APP_INIT", "Naver map key configured=${BuildConfig.NAVER_MAP_CLIENT_ID.isNotBlank()}")
    }
}
