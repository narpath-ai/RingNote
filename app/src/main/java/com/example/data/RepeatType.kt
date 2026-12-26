package com.example.data

enum class RepeatType(val storageValue: String, val label: String) {
    NONE("NONE", "Once"),
    DAILY("DAILY", "Daily"),
    WEEKDAYS("WEEKDAYS", "Weekdays"),
    WEEKLY("WEEKLY", "Weekly");

    companion object {
        fun fromStorage(value: String): RepeatType =
            entries.firstOrNull { it.storageValue == value } ?: NONE
    }
}
