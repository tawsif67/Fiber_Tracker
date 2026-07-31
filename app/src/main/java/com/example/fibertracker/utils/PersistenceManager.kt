package com.example.fibertracker.utils

import android.content.Context
import com.example.fibertracker.models.FiberIncident
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object PersistenceManager {
    private const val PREFS_NAME = "fiber_tracker_prefs"
    private const val KEY_ACTIVE = "active_incidents"
    private const val KEY_ARCHIVED = "archived_incidents"
    private val gson = Gson()

    fun saveActiveIncidents(context: Context, incidents: List<FiberIncident>) {
        val json = gson.toJson(incidents)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACTIVE, json).apply()
    }

    fun loadActiveIncidents(context: Context): List<FiberIncident> {
        val json = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE, null) ?: return emptyList()
        val type = object : TypeToken<List<FiberIncident>>() {}.type
        return gson.fromJson(json, type)
    }

    fun saveArchivedIncidents(context: Context, incidents: List<FiberIncident>) {
        val json = gson.toJson(incidents)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_ARCHIVED, json).apply()
    }

    fun loadArchivedIncidents(context: Context): List<FiberIncident> {
        val json = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ARCHIVED, null) ?: return emptyList()
        val type = object : TypeToken<List<FiberIncident>>() {}.type
        return gson.fromJson(json, type)
    }
}
