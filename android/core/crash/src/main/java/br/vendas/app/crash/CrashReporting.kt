package br.vendas.app.crash

import android.content.Context
import io.sentry.Sentry
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid
import kotlinx.coroutines.CancellationException

/**
 * Crash reports through Sentry, without personal data (see [CrashScrubber]).
 *
 * Off unless the build has a DSN (`sentry.dsn` in `local.properties`, or the `SENTRY_DSN` secret
 * in the release workflow): demo builds, CI and the UI tests never send anything.
 */
object CrashReporting {

    /**
     * Starts crash reporting when [dsn] is set. Call once, from `Application.onCreate`.
     *
     * [proguardUuid] names the R8 mapping that the release workflow uploaded to Sentry for this
     * build; Sentry uses it to turn the obfuscated stack traces back into class and line names.
     */
    fun start(context: Context, dsn: String, environment: String, proguardUuid: String = "") {
        if (dsn.isBlank()) return
        SentryAndroid.init(context) { options ->
            options.dsn = dsn
            options.environment = environment
            if (proguardUuid.isNotBlank()) options.proguardUuid = proguardUuid
            // No user, IP or device name; no screenshots, view trees or taps.
            options.isSendDefaultPii = false
            options.isAttachScreenshot = false
            options.isAttachViewHierarchy = false
            options.isEnableUserInteractionBreadcrumbs = false
            options.isEnableUserInteractionTracing = false
            // Sessions would send an install id; crashes alone are enough.
            options.isEnableAutoSessionTracking = false
            options.maxBreadcrumbs = MAX_BREADCRUMBS
            options.beforeBreadcrumb = SentryOptions.BeforeBreadcrumbCallback { breadcrumb, _ ->
                CrashScrubber.keepBreadcrumb(breadcrumb)
            }
            options.beforeSend = SentryOptions.BeforeSendCallback { event, _ ->
                CrashScrubber.scrubEvent(event)
            }
        }
    }

    /**
     * Reports an error the app caught but did not expect. Does nothing when reporting is off.
     * The report goes through [CrashScrubber] like a crash.
     */
    fun report(error: Throwable) {
        // A screen closed while it was working: not an error.
        if (error is CancellationException) return
        Sentry.captureException(error)
    }

    private const val MAX_BREADCRUMBS = 30
}
