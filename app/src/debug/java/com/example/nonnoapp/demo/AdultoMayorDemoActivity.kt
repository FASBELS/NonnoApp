package com.example.nonnoapp.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.nonnoapp.R
import com.example.nonnoapp.feature.adultomayor.presentation.AdultoMayorRoute
import com.example.nonnoapp.feature.adultomayor.presentation.AdultoMayorViewModel
import com.example.nonnoapp.feature.adultomayor.integration.IntegracionesAdulto
import com.example.nonnoapp.feature.adultomayor.recordatorios.RecordatoriosRepository

class AdultoMayorDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Retain the same DB/container across rotations, separately from saved UI state.
        val holder = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = DemoHolder(DemoDependencies(applicationContext, intent.getBooleanExtra("sync", false))) as T
        })[DemoHolder::class.java]
        val deps = holder.dependencies
        val vm = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
                AdultoMayorViewModel(extras.createSavedStateHandle(), deps.repository, deps.audio(), DemoDependencies.OWNER, false,
                    RecordatoriosRepository(applicationContext, DemoDependencies.OWNER)) as T
        })[AdultoMayorViewModel::class.java]
        setContent {
            AdultoMayorRoute(vm, getString(R.string.adulto_nombre_demo))
        }
        if (intent.getBooleanExtra("abrir_recordatorios", false)) vm.recordatorios()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("abrir_recordatorios", false)) ViewModelProvider(this)[AdultoMayorViewModel::class.java].recordatorios()
    }
}

private class DemoHolder(val dependencies: DemoDependencies) : ViewModel() {
    override fun onCleared() { dependencies.cerrar(); super.onCleared() }
}
