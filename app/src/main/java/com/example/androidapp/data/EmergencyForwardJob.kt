package com.example.androidapp.data

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The backup for a queued in-app alert: runs once there's a network, also
 * after the app is closed or the phone restarts, until the alert is confirmed.
 * The reconnect trigger in [EmergencyDispatcher.watchConnectivity] is the
 * fast path; both forward with the same requestId, so it goes once.
 */
class EmergencyForwardJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        work = scope.launch {
            val done = EmergencyDispatcher.forwardQueued(applicationContext)
            jobFinished(params, !done)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }

    companion object {
        private const val JOB_ID = 8102
        private const val BACKOFF_MILLIS = 30_000L
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

        /** Replaces any earlier one: there's one queued alert per account. */
        fun schedule(context: Context) {
            context.getSystemService(JobScheduler::class.java)?.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(context, EmergencyForwardJob::class.java))
                    // Any network; a captive portal just fails and backs off.
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    // Not straight away: the first call is usually still on its way.
                    .setMinimumLatency(BACKOFF_MILLIS)
                    .setBackoffCriteria(BACKOFF_MILLIS, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                    .setPersisted(true)
                    .build()
            )
        }

        fun cancel(context: Context) {
            context.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID)
        }
    }
}
