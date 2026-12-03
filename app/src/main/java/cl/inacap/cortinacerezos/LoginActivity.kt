package cl.inacap.cortinacerezos

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val tvStatus = findViewById<TextView>(R.id.tvLoginStatus)

        etEmail.setText(leerCorreoSeguro())

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val pass = etPassword.text.toString().trim()

            if (email.isEmpty() || pass.length < 6) {
                tvStatus.text = "Ingresa correo válido y contraseña de al menos 6 caracteres."
                return@setOnClickListener
            }

            tvStatus.text = "Autenticando..."
            auth.signInWithEmailAndPassword(email, pass)
                .addOnSuccessListener {
                    guardarSesionSegura(email)
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                }
                .addOnFailureListener { e ->
                    tvStatus.text = "Error de acceso: ${e.localizedMessage}"
                }
        }
    }

    private fun guardarSesionSegura(email: String) {
        try {
            val masterKey = MasterKey.Builder(this)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val prefs = EncryptedSharedPreferences.create(
                this,
                "secure_iot_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            prefs.edit().putString("ultimo_operador", email).apply()
        } catch (_: Exception) {
            getSharedPreferences("fallback_iot_prefs", MODE_PRIVATE)
                .edit().putString("ultimo_operador", email).apply()
        }
    }

    private fun leerCorreoSeguro(): String {
        return try {
            val masterKey = MasterKey.Builder(this)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val prefs = EncryptedSharedPreferences.create(
                this,
                "secure_iot_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            prefs.getString("ultimo_operador", "operador@cerezos.cl") ?: "operador@cerezos.cl"
        } catch (_: Exception) {
            "operador@cerezos.cl"
        }
    }
}