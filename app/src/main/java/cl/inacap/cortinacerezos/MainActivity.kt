package cl.inacap.cortinacerezos

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class MainActivity : AppCompatActivity() {

    private lateinit var dbRef: DatabaseReference
    private lateinit var localDb: LocalDbHelper
    private var hayRed = true

    private lateinit var tvConexion: TextView
    private lateinit var tvEstadoCortina: TextView
    private lateinit var tvLluvia: TextView
    private lateinit var tvSensores: TextView
    private lateinit var tvModoActual: TextView
    private lateinit var tvOfflineInfo: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (FirebaseAuth.getInstance().currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        localDb = LocalDbHelper(this)
        dbRef = FirebaseDatabase.getInstance().getReference("cortina_cerezos")

        tvConexion = findViewById(R.id.tvConexion)
        tvEstadoCortina = findViewById(R.id.tvEstadoCortina)
        tvLluvia = findViewById(R.id.tvLluvia)
        tvSensores = findViewById(R.id.tvSensores)
        tvModoActual = findViewById(R.id.tvModoActual)
        tvOfflineInfo = findViewById(R.id.tvOfflineInfo)

        findViewById<Button>(R.id.btnModoAuto).setOnClickListener { enviarComando("AUTO") }
        findViewById<Button>(R.id.btnCerrarCortina).setOnClickListener { enviarComando("CERRAR") }
        findViewById<Button>(R.id.btnAbrirCortina).setOnClickListener { enviarComando("ABRIR") }

        findViewById<Button>(R.id.btnCerrarSesion).setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        registrarMonitorRed()
        escucharTelemetria()
        actualizarResumenLocal()
    }

    private fun escucharTelemetria() {
        dbRef.child("telemetria").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val estado = snapshot.child("estado_cortina").getValue(String::class.java) ?: "--"
                val lluvia = snapshot.child("lluvia_detectada").getValue(Boolean::class.java) ?: false
                val humedad = (snapshot.child("humedad").value as? Number)?.toDouble() ?: 0.0
                val temp = (snapshot.child("temperatura").value as? Number)?.toDouble() ?: 0.0
                val modo = snapshot.child("modo").getValue(String::class.java) ?: "AUTO"

                tvEstadoCortina.text = "Cortina: $estado"
                tvLluvia.text = if (lluvia) "Lluvia detectada: SÍ (Alerta activa)" else "Lluvia detectada: NO"
                tvSensores.text = "Humedad: $humedad % | Temperatura: $temp °C"
                tvModoActual.text = "Modo operativo: $modo"

                localDb.guardarRegistro("TELEMETRIA", "Cortina=$estado, Hum=$humedad%", true)
                actualizarResumenLocal()
            }

            override fun onCancelled(error: DatabaseError) {
                tvConexion.text = "Error de lectura Firebase: ${error.message}"
            }
        })
    }

    private fun enviarComando(comando: String) {
        tvModoActual.text = "Modo operativo: $comando"
        if (estaConectado()) {
            dbRef.child("comando").setValue(comando)
                .addOnSuccessListener {
                    localDb.guardarRegistro("COMANDO", comando, true)
                    actualizarResumenLocal()
                }
                .addOnFailureListener {
                    localDb.guardarRegistro("COMANDO", comando, false)
                    actualizarResumenLocal()
                }
        } else {
            localDb.guardarRegistro("COMANDO", comando, false)
            actualizarResumenLocal()
        }
    }

    private fun sincronizarPendientes() {
        val pendientes = localDb.obtenerPendientes()
        for (item in pendientes) {
            if (item.tipo == "COMANDO") {
                dbRef.child("comando").setValue(item.detalle).addOnSuccessListener {
                    localDb.marcarSincronizado(item.id)
                    actualizarResumenLocal()
                }
            }
        }
    }

    private fun registrarMonitorRed() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        hayRed = estaConectado()
        actualizarBannerRed()

        cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                runOnUiThread {
                    hayRed = true
                    actualizarBannerRed()
                    sincronizarPendientes()
                }
            }

            override fun onLost(network: Network) {
                runOnUiThread {
                    hayRed = false
                    actualizarBannerRed()
                }
            }
        })
    }

    private fun estaConectado(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun actualizarBannerRed() {
        if (hayRed) {
            tvConexion.text = "Estado Red: ONLINE (Firebase + SQLite sincronizado)"
            tvConexion.setBackgroundColor(0xFFE8F5E9.toInt())
        } else {
            tvConexion.text = "Estado Red: OFFLINE (Guardando en SQLite local)"
            tvConexion.setBackgroundColor(0xFFFFEBEE.toInt())
        }
    }

    private fun actualizarResumenLocal() {
        val total = localDb.contarTotal()
        val pendientes = localDb.obtenerPendientes().size
        tvOfflineInfo.text = "SQLite local: $total registros | $pendientes pendientes de sync"
    }
}