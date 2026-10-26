package com.example.nonnoapp.emergency

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.example.nonnoapp.emergency.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

/** Minimal local test/permission entry; the team's Compose route can replace this content later. */
class EmergencyActivity : ComponentActivity() {
    private lateinit var container: EmergencyContainer
    private lateinit var status: TextView
    private lateinit var validation: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = EmergencyContainer.from(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 24, 24, 24) }
        content.addView(TextView(this).apply { text = "NONNO — Emergencia local"; textSize = 24f })
        content.addView(TextView(this).apply { text = "Prueba de telefonía real. Activar envía SMS a los contactos seleccionados; puede generar cargos." })
        validation = TextView(this)
        status = TextView(this)
        content.addView(validation)
        fun button(label: String, action: () -> Unit) {
            content.addView(Button(this).apply { text = label; setOnClickListener { action() } })
        }
        button("Activar alerta SMS") { activate(OrigenAlerta.PANTALLA) }
        button("Permitir envío SMS") { requestPermissions(arrayOf(Manifest.permission.SEND_SMS), 10) }
        button("Permitir listar SIM (opcional)") { requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE), 11) }
        button("Configurar prueba local") { configureTest() }
        button("Reintentar destinatarios fallidos") {
            lifecycleScope.launch {
                container.alertEngine.state.value.alerta?.let { showResult(container.alertEngine.retryFailed(it.id)) }
            }
        }
        button("Llamar al contacto principal") {
            lifecycleScope.launch {
                val primary = container.repository.primaryContact.first()
                validation.text = if (primary == null) "Configura un contacto principal." else container.callHelper.dial(primary.telefono).toString()
            }
        }
        content.addView(status)
        setContentView(ScrollView(this).apply { addView(content) })
        lifecycleScope.launch {
            container.alertEngine.state.collect { state ->
                status.text = state.alerta?.destinatarios?.joinToString("\n") { "${it.nombre}: ${it.estado}${it.error?.let { message -> " — $message" }.orEmpty()}" }
                    ?: "Todavía no hay alertas locales."
            }
        }
        if (savedInstanceState == null && intent.action == ACTION_ACTIVATE) activate(OrigenAlerta.WIDGET)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_ACTIVATE) activate(OrigenAlerta.WIDGET)
    }

    private fun activate(origin: OrigenAlerta) {
        lifecycleScope.launch { showResult(container.alertEngine.activate(origin)) }
    }

    private fun showResult(result: ResultadoActivacion) {
        validation.text = when (result) {
            is ResultadoActivacion.Iniciada -> "Alerta iniciada. Comprueba los resultados por destinatario."
            is ResultadoActivacion.Rechazada -> when (result.fallo) {
                is FalloValidacion.FaltaConfiguracion -> "Falta configurar mensaje, referencia o destinatarios. Usa Configurar prueba local."
                is FalloValidacion.FaltaPermiso -> "Falta permiso SMS. Usa Permitir envío SMS; si lo denegaste permanentemente, habilítalo en Ajustes de Android."
                is FalloValidacion.SinLinea -> "No hay una línea SMS disponible. Revisa SIM, línea predeterminada y permisos."
                is FalloValidacion.AlertaYaActiva -> "Ya hay una alerta en proceso. Se muestran sus resultados."
                is FalloValidacion.AlertaNoEncontrada -> "La alerta ya no existe."
                FalloValidacion.SinDestinatariosFallidos -> "No hay destinatarios fallidos para reintentar."
            }
        }
    }

    private fun configureTest() {
        val fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 8, 24, 8) }
        fun field(hint: String) = EditText(this).apply { this.hint = hint; fields.addView(this) }
        val name = field("Nombre del contacto de prueba")
        val phone = field("Teléfono autorizado para la prueba (+51…)")
        phone.inputType = android.text.InputType.TYPE_CLASS_PHONE
        val message = field("Texto del SMS de prueba")
        val address = field("Referencia de domicilio guardada")
        AlertDialog.Builder(this).setTitle("Configuración local de prueba").setView(fields)
            .setNegativeButton("Cancelar", null).setPositiveButton("Guardar") { _, _ ->
                lifecycleScope.launch {
                    val id = UUID.randomUUID().toString()
                    val saved = container.repository.saveContact(ContactoEmergencia(id, name.text.toString(), phone.text.toString(), true))
                    if (saved is ResultadoEdicion.Rechazado) { validation.text = saved.motivo; return@launch }
                    container.repository.setPrimaryContact(id)
                    container.repository.saveConfiguration(ConfiguracionAlerta(message.text.toString(), address.text.toString()))
                    validation.text = "Configuración guardada. No se envió ningún SMS. Activar avisará también a otros destinatarios seleccionados."
                }
            }.show()
    }

    companion object { const val ACTION_ACTIVATE = "com.example.nonnoapp.emergency.ACTIVATE" }
}
