package com.example.fibertracker.models

import java.util.UUID

data class FiberIncident(
    val id: String = UUID.randomUUID().toString(),
    var database: String = "OSN",
    var hop: String = "",
    var faultType: String = "",
    var vendor: String = "",
    var date: String = "",
    var incidentTime: String = "",
    var age: String = "",
    var rootCause: String = "",
    var isResolved: Boolean = false,
    var upTime: String = "",
    var upDate: String = "",
    var isUg: Boolean = true, // true = UG, false = OH
    var slaBreachReason: String = "",
    var status: String = "Pending",
    var ringLayer: String = "",
    var remarks: String = ""
)
