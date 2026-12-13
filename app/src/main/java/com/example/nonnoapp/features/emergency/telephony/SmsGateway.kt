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
    /** Fallo de radio o red que puede resolverse con un segundo intento. */
    val retryable: Boolean = false,
)

interface SmsGateway {
    fun resolveSubscriptionId(configured: Int?): Int?

    fun divideMessage(message: String, subscriptionId: Int): List<String>

    suspend fun send(dispatch: SmsDispatch)

    /**
     * true si Android cede el envío a la app de mensajes predeterminada. Su SENT
     * solo indica la cesión y repetir el envío podría duplicarlo.
     */
    fun delegatesSending(): Boolean = false

    /** Motivo para no intentar el SMS porque no saldría y daría un falso éxito. */
    fun blockingReason(): String? = null
}
