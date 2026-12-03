package org.tcftrainer.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import org.tcftrainer.app.data.PreferencesLearnerRepository
import org.tcftrainer.app.ui.TcfTrainerApp

class MainActivity : ComponentActivity() {
    private val learnerRepository by lazy(LazyThreadSafetyMode.NONE) {
        PreferencesLearnerRepository(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TcfTrainerApp(repository = learnerRepository)
        }
    }
}
