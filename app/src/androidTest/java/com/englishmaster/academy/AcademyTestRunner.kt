package com.englishmaster.academy

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

/** Instrumentation runner referenced by defaultConfig.testInstrumentationRunner. */
class AcademyTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(cl, EnglishMasterApp::class.java.name, context)
}
