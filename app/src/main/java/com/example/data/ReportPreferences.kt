package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.reportDataStore by preferencesDataStore(name = "gold_edge_report_prefs")

class ReportPreferences(private val context: Context) {

    private val lastAutoReportMonthKey = stringPreferencesKey("last_auto_report_month")

    val lastAutoReportMonth: Flow<String?> = context.reportDataStore.data.map { prefs ->
        prefs[lastAutoReportMonthKey]
    }

    suspend fun markMonthReportGenerated(yearMonthKey: String) {
        context.reportDataStore.edit { prefs ->
            prefs[lastAutoReportMonthKey] = yearMonthKey
        }
    }
}
