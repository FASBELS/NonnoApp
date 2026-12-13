package com.example.nonnoapp.features.emergency.telephony

data class SmsDispatch(
    val token: String,
    val telefono: String,
    val subscriptionId: Int,
    val parts: List<String>,
)

enum class SmsReportKind {
    SENT,
    DELIVERY,
}

data class SmsReport(
    val token: String,
    val partIndex: Int,
    val kind: SmsReportKind,
    val success: Boolean,
    val failure: String? = null,
)

interface SmsGateway {
    fun resolveSubscriptionId(configured: Int?): Int?

    fun divideMessage(message: String, subscriptionId: Int): List<String>

    suspend fun send(dispatch: SmsDispatch)
}
