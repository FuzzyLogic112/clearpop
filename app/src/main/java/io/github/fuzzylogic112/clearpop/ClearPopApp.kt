package io.github.fuzzylogic112.clearpop

import android.app.Application
import io.github.fuzzylogic112.clearpop.data.ClearPopRepository

class ClearPopApp : Application() {
    lateinit var repository: ClearPopRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = ClearPopRepository(this)
    }
}
