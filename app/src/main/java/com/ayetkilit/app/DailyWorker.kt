package com.ayetkilit.app

import android.content.Context
import androidx.work.*
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Sabit duvar kağıdı modunda her gece yeni ayet uygular. */
class DailyWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result = try {
        Selector.advance(applicationContext)
        Backgrounds.advance(applicationContext)
        WallpaperApplier.apply(applicationContext)
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }
}

object Scheduler {
    private const val NAME = "daily_ayah"

    fun schedule(ctx: Context) {
        val now = LocalDateTime.now()
        val next = now.toLocalDate().plusDays(1).atTime(0, 5)
        val delay = Duration.between(now, next).toMillis()
        val req = PeriodicWorkRequestBuilder<DailyWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun cancel(ctx: Context) = WorkManager.getInstance(ctx).cancelUniqueWork(NAME)
}
