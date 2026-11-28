package com.balamitra.app

import android.app.Application
import com.balamitra.ai.LocalIndicSTTEngine
import com.balamitra.ai.OfflineRuleBasedParser
import com.balamitra.cloud.CloudApi
import com.balamitra.cloud.CognitoAuth
import com.balamitra.data.local.BalamitraDatabase
import com.balamitra.data.repository.ChildRepository

class BalamitraApplication : Application() {

    lateinit var repository: ChildRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = ChildRepository(
            appContext = this,
            database = BalamitraDatabase.getInstance(this),
            sttEngine = LocalIndicSTTEngine(this),
            llmEngine = OfflineRuleBasedParser(),
            cloud = CloudApi(this),
            auth = CognitoAuth(this)
        )
        // Periodic sync is scheduled after a worker signs in (see BalamitraViewModel).
    }
}
