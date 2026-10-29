package com.example.nonnoapp.emergency.telephony

data class SmsDispatch(val token: String, val telefono: String, val subscriptionId: Int, val parts: List<String>)
enum class SmsReportKind { SENT, DELIVERY }
data class SmsReport(val token: String, val partIndex: Int, val kind: SmsReportKind, val success: Boolean)

/** The engine can run unchanged with a capturing gateway on JVM/emulator. */
interface SmsGateway {
    val demonstration: Boolean get() = false
    fun resolveSubscriptionId(configured: Int?): Int?
    fun divideMessage(message: String, subscriptionId: Int): List<String>
    suspend fun send(dispatch: SmsDispatch)
}

/** Never accesses telephony. Reports are explicitly injected into PersistentAlertEngine.report(). */
class FakeSmsGateway(private val segmentLength: Int = 70) : SmsGateway {
    override val demonstration = true
    val dispatched = java.util.Collections.synchronizedList(mutableListOf<SmsDispatch>())
    var failFor: Set<String> = emptySet()
    init { require(segmentLength > 0) }
    override fun resolveSubscriptionId(configured: Int?) = configured ?: 1
    override fun divideMessage(message: String, subscriptionId: Int) = message.chunked(segmentLength)
    override suspend fun send(dispatch: SmsDispatch) {
        if (dispatch.telefono in failFor) throw IllegalStateException("Fallo simulado de telefonía")
        dispatched.add(dispatch)
    }
}
