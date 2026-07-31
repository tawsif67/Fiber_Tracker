package com.example.fibertracker.utils

import com.example.fibertracker.models.FiberIncident
import java.text.SimpleDateFormat
import java.util.*

object NotificationParser {
    fun parse(input: String): FiberIncident {
        // 1. Extract HOP: Content inside parentheses () or brackets []
        val hopRegex = Regex("""[\[\(]\s*\*?([^\])|*]+)""")
        val hop = hopRegex.find(input)?.groupValues?.get(1)?.trim() ?: ""

        // 2. Reason of Cut / Fiber Break: Check for "RSL" or "break"/"OF cut"
        val isRsl = input.contains("RSL", ignoreCase = true)
        val faultType = when {
            isRsl -> "RSL"
            input.contains("fiber break", ignoreCase = true) || 
            input.contains("break", ignoreCase = true) ||
            input.contains("OF cut", ignoreCase = true) ||
            input.contains("cut", ignoreCase = true) -> "Fiber Break"
            else -> "Fiber Break" // Default to Fiber Break if not specified
        }

        // 3. Vendor
        val vendorKeywords = listOf("SCL", "F@H", "FHL", "BTCL", "BAHON", "BR", "UG")
        var vendor = ""
        for (v in vendorKeywords) {
            if (input.contains(v, ignoreCase = true)) {
                vendor = if (v.equals("F@H", ignoreCase = true)) "FHL" else v.uppercase()
                break
            }
        }

        // 4. Incident Time: 24-hour time before "hrs"
        val timeRegex = Regex("""(\d{2}:\d{2})\s*hrs""")
        val incidentTime = timeRegex.find(input)?.groupValues?.get(1) ?: ""

        // 5. Date: DD-MMMM-YY (e.g., 26-July-26)
        val date = SimpleDateFormat("dd-MMMM-yy", Locale.ENGLISH).format(Date())

        // 6. Routing Logic & Ring/Layer
        val isDark = input.contains("DF", ignoreCase = true) || 
            input.contains("dark fiber", ignoreCase = true)
        
        val database = if (isDark) "Dark" else "OSN"
        
        val ringLayer = if (isDark) {
            "Access Router"
        } else {
            val ringRegex = Regex("""\|\s*([^)]+)\)""")
            ringRegex.find(input)?.groupValues?.get(1)?.trim() ?: ""
        }

        // 7. Age Calculation
        val age = if (isRsl) {
            "N/A"
        } else {
            calculateAge(incidentTime)
        }

        return FiberIncident(
            database = database,
            hop = hop,
            ringLayer = ringLayer,
            faultType = faultType,
            vendor = vendor,
            date = date,
            incidentTime = incidentTime,
            age = age
        )
    }

    private fun calculateAge(incidentTime: String): String {
        if (incidentTime.isBlank()) return ""
        try {
            val sdf = SimpleDateFormat("HH:mm", Locale.ENGLISH)
            val incidentDate = sdf.parse(incidentTime) ?: return ""
            
            val calendar = Calendar.getInstance()
            val nowStr = SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date())
            val now = sdf.parse(nowStr) ?: return ""
            
            var diffMillis = now.time - incidentDate.time
            if (diffMillis < 0) {
                diffMillis += 24 * 60 * 60 * 1000
            }
            
            val hours = diffMillis / (1000 * 60 * 60)
            val minutes = (diffMillis / (1000 * 60)) % 60
            
            return when {
                hours > 0 -> "$hours hr $minutes mins"
                else -> "$minutes mins"
            }
        } catch (e: Exception) {
            return ""
        }
    }
}
