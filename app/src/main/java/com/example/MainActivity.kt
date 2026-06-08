package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.tracker.TrackerScreen
import com.example.ui.tracker.TrackerViewModel
import com.example.worker.TrackingWorkerManager

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    // Implement ActivityLifecycleCallbacks listener to safely clean up references
    // and Background Workers on Activity Stop / Destruction to prevent DeadObjectException of the Window context.
    application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
      override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
      override fun onActivityStarted(activity: Activity) {}
      override fun onActivityResumed(activity: Activity) {}
      override fun onActivityPaused(activity: Activity) {}
      override fun onActivityStopped(activity: Activity) {
        if (activity === this@MainActivity) {
          TrackingWorkerManager.cleanup(activity)
        }
      }
      override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
      override fun onActivityDestroyed(activity: Activity) {
        if (activity === this@MainActivity) {
          application.unregisterActivityLifecycleCallbacks(this)
          TrackingWorkerManager.cleanup(activity)
        }
      }
    })

    // Directly instantiate our TrackerViewModel with the application context
    val viewModel = TrackerViewModel(application)
    setContent {
      MyApplicationTheme(darkTheme = false) {
        TrackerScreen(viewModel = viewModel)
      }
    }
  }
}

