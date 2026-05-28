package com.satish.expensesms

/**
 * Data class representing a simplified SMS message.
 */
data class SmsMessage(
    val id: String,
    val address: String,
    val body: String,
    val date: Long,
    val isRead: Boolean
)
