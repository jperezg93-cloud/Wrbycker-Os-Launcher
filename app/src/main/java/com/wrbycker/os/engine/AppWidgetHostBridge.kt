package com.wrbycker.os.engine

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.SizeF

class AppWidgetHostBridge(private val context: Context) {
    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(context.applicationContext, HOST_ID)

    @Volatile
    private var listening: Boolean = false

    val isListening: Boolean
        get() = listening

    fun startListening() {
        if (listening) return
        runCatching {
            appWidgetHost.startListening()
            listening = true
        }
    }

    fun stopListening() {
        if (!listening) return
        runCatching {
            appWidgetHost.stopListening()
        }
        listening = false
    }

    fun installedProviders(): List<AppWidgetProviderInfo> {
        return runCatching {
            appWidgetManager.installedProviders.sortedBy {
                it.loadLabel(context.packageManager).lowercase()
            }
        }.getOrDefault(emptyList())
    }

    fun allocateWidgetId(): Int = runCatching {
        appWidgetHost.allocateAppWidgetId()
    }.getOrDefault(-1)

    fun deleteWidgetId(appWidgetId: Int) {
        if (appWidgetId >= 0) {
            runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
        }
    }

    fun tryBindWidget(appWidgetId: Int, info: AppWidgetProviderInfo): Boolean {
        if (appWidgetId < 0) return false
        return runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, info.provider)
        }.getOrDefault(false)
    }

    fun buildBindIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        }
    }

    fun getProviderInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        if (appWidgetId < 0) return null
        return runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }

    fun buildConfigureIntent(appWidgetId: Int, info: AppWidgetProviderInfo?): Intent? {
        val configureComponent = info?.configure ?: return null
        if (appWidgetId < 0) return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configureComponent
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
    }

    fun isWidgetBound(appWidgetId: Int): Boolean {
        if (appWidgetId < 0) return false
        return getProviderInfo(appWidgetId) != null
    }

    fun createHostView(appWidgetId: Int): AppWidgetHostView? {
        if (appWidgetId < 0) return null
        val info = runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull() ?: return null
        return runCatching {
            appWidgetHost.createView(context, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
            }
        }.getOrNull()
    }

    fun updateWidgetSize(hostView: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val safeW = widthDp.coerceAtLeast(48).toFloat()
        val safeH = heightDp.coerceAtLeast(48).toFloat()
        runCatching {
            hostView.updateAppWidgetSize(Bundle.EMPTY, listOf(SizeF(safeW, safeH)))
        }
    }

    companion object {
        const val HOST_ID = 0x5742
    }
}
