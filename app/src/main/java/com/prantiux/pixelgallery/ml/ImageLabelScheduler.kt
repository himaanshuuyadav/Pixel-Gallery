package com.prantiux.pixelgallery.ml

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.work.*
import java.util.concurrent.TimeUnit

/**
 * Manages ML-based image labeling using WorkManager
 * 
 * Features:
 * - Schedules background work only when charging
 * - Respects battery constraints
 * - Periodic checks every 6 hours (when charging)
 * - One-time immediate scan when user opens app
 */
object ImageLabelScheduler {
    
    private const val LABEL_WORK_TAG = "image_labeling"
    private const val PERIODIC_WORK_TAG = "periodic_image_labeling"
    private const val PERIODIC_WORK_NAME = "periodic_image_labeling"
    
    /**
     * Schedule periodic image labeling (runs when charging)
     */
    fun schedulePeriodicLabeling(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiresCharging(true) // Only run when device is charging
            .setRequiresBatteryNotLow(true)
            .build()
        
        val periodicWork = PeriodicWorkRequestBuilder<ImageLabelWorker>(
            repeatInterval = 6, // Every 6 hours (minimum allowed)
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .addTag(PERIODIC_WORK_TAG)
            .build()
        
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP, // Keep existing work
            periodicWork
        )
    }
    
    /**
     * Trigger immediate one-time labeling
     * Called when user opens app - starts IMMEDIATELY with no charging requirement
     */
    fun triggerImmediateLabelingIfCharging(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiresCharging(true)
            .setRequiresDeviceIdle(true)
            .build()
            
        val oneTimeWork = OneTimeWorkRequestBuilder<ImageLabelWorker>()
            .setConstraints(constraints)
            .addTag(LABEL_WORK_TAG)
            .build()
        
        WorkManager.getInstance(context).enqueueUniqueWork(
            "immediate_labeling",
            ExistingWorkPolicy.REPLACE,
            oneTimeWork
        )
    }
    
    /**
     * Schedule deferred one-time labeling (only when charging & battery not low)
     * Uses KEEP policy to avoid duplicating or racing with active workers.
     */
    fun scheduleDeferredLabeling(
        context: Context,
        delaySeconds: Long = 120L,
        appendChain: Boolean = false
    ) {
        val constraints = Constraints.Builder()
            .setRequiresCharging(true)
            .setRequiresBatteryNotLow(true)
            .build()

        val oneTimeWork = OneTimeWorkRequestBuilder<ImageLabelWorker>()
            .setConstraints(constraints)
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .addTag(LABEL_WORK_TAG)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            LABEL_WORK_TAG,
            if (appendChain) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP,
            oneTimeWork
        )
    }

    /**
     * Enqueue user-triggered one-time labeling (runs without requiring a charger
     * so manual "Index remaining" / "Rebuild index" actions complete cleanly).
     */
    fun enqueueManualLabeling(
        context: Context,
        delaySeconds: Long = 0L,
        appendChain: Boolean = false
    ) {
        val builder = OneTimeWorkRequestBuilder<ImageLabelWorker>()
            .setInputData(workDataOf(ImageLabelWorker.KEY_USER_INITIATED to true))
            .addTag(LABEL_WORK_TAG)
        if (delaySeconds > 0L) {
            builder.setInitialDelay(delaySeconds, TimeUnit.SECONDS)
        }

        WorkManager.getInstance(context).enqueueUniqueWork(
            LABEL_WORK_TAG,
            if (appendChain) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE,
            builder.build()
        )
    }
    
    /**
     * Check if device is currently charging
     */
    fun isCharging(context: Context): Boolean {
        val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { filter ->
            context.registerReceiver(null, filter)
        }
        
        val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
               status == BatteryManager.BATTERY_STATUS_FULL
    }
    
    /**
     * Get current work info for UI display
     */
    fun getLabelingWorkInfo(context: Context) = 
        WorkManager.getInstance(context).getWorkInfosByTagLiveData(LABEL_WORK_TAG)
    
    /**
     * Cancel all labeling work (for debugging)
     */
    fun cancelAllWork(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(LABEL_WORK_TAG)
    }
}
