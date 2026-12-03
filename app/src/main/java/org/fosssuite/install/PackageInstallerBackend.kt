package org.fosssuite.install

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Bridges the async PackageInstaller broadcast back to the suspended install() call. */
internal object InstallEvents {
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<InstallOutcome>>()

    fun register(sessionId: Int): CompletableDeferred<InstallOutcome> =
        CompletableDeferred<InstallOutcome>().also { pending[sessionId] = it }

    fun complete(sessionId: Int, outcome: InstallOutcome) {
        pending.remove(sessionId)?.complete(outcome)
    }
}

class PackageInstallerBackend(private val context: Context) : Installer {

    override suspend fun install(apk: File, packageName: String): InstallOutcome =
        withContext(Dispatchers.IO) {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                .apply {
                    setAppPackageName(packageName)
                    // Only honoured for updates of apps we installed; fresh installs always prompt.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                    }
                }
            val sessionId = installer.createSession(params)
            val result = InstallEvents.register(sessionId)
            try {
                installer.openSession(sessionId).use { session ->
                    apk.inputStream().use { input ->
                        session.openWrite("base.apk", 0, apk.length()).use { out ->
                            input.copyTo(out)
                            session.fsync(out)
                        }
                    }
                    // The system fills in extras, so this PendingIntent must be mutable but explicit.
                    val intent = Intent(context, InstallResultReceiver::class.java)
                        .setPackage(context.packageName)
                    val pending = PendingIntent.getBroadcast(
                        context, sessionId, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                    )
                    session.commit(pending.intentSender)
                }
                result.await()
            } catch (e: Exception) {
                InstallEvents.complete(sessionId, InstallOutcome.Failure(e.message ?: "Install failed"))
                InstallOutcome.Failure(e.message ?: "Install failed")
            }
        }
}
