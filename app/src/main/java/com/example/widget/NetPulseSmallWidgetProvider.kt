package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NetPulseSmallWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUpdateHelper.updateAllWidgets(context, CoroutineScope(Dispatchers.Main))
    }

    override fun onEnabled(context: Context) {
        WidgetUpdateHelper.updateAllWidgets(context, CoroutineScope(Dispatchers.Main))
    }
}
