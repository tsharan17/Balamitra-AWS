package com.balamitra.cloud

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.balamitra.data.local.BalamitraDatabase
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Uploads this month's centre-level counts when the phone is online and a worker account
 * is signed in. Retries with backoff. Records the outcome so the app can show it honestly.
 */
class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val status = SyncStatus(applicationContext)
        val session = CognitoAuth(applicationContext).currentSession()
        if (session == null || "worker" !in session.groups) {
            status.record("Not synced: sign in with a worker account to sync centre counts.", ok = false)
            return Result.success()
        }
        return try {
            val db = BalamitraDatabase.getInstance(applicationContext)
            val children = db.childDao().getAllChildrenOnce().map { c ->
                val g = db.observationDao().latestGrowth(c.id)
                CentreAggregates.ChildGrowth(c.ageMonths, c.gender, g?.weightKg, g?.heightCm)
            }
            val monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val domains = db.observationDao().developmentSince(monthStart).map { it.domain }
            val period = LocalDate.now().toString().substring(0, 7)
            CloudApi(applicationContext).syncAggregates(session.idToken, period, CentreAggregates.build(children, domains))
            status.record("Synced $period counts for ${children.size} children (centre ${session.centreId ?: "-"}).", ok = true)
            Result.success()
        } catch (e: CloudException) {
            status.record("Sync failed (HTTP ${e.status}). Will retry.", ok = false)
            if (e.status in 400..499) Result.failure() else Result.retry()
        } catch (e: Exception) {
            status.record("Sync failed (${e.javaClass.simpleName}). Will retry.", ok = false)
            Result.retry()
        }
    }

    companion object {
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedulePeriodic(context: Context) {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(12, TimeUnit.HOURS)
                .setConstraints(online)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("centre-sync", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun syncNow(context: Context) {
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(online)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("centre-sync-now", ExistingWorkPolicy.REPLACE, req)
        }
    }
}

class SyncStatus(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sync_status", Context.MODE_PRIVATE)
    fun record(message: String, ok: Boolean) {
        prefs.edit().putString("message", message).putBoolean("ok", ok).putLong("at", System.currentTimeMillis()).apply()
    }
    fun message(): String = prefs.getString("message", null) ?: "Not synced yet."
    fun lastAt(): Long = prefs.getLong("at", 0)
    fun ok(): Boolean = prefs.getBoolean("ok", false)
}
