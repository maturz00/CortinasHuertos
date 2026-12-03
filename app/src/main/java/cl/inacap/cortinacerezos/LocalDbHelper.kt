package cl.inacap.cortinacerezos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RegistroLocal(
    val id: Long,
    val tipo: String,
    val detalle: String,
    val sincronizado: Int,
    val fecha: String
)

class LocalDbHelper(context: Context) :
    SQLiteOpenHelper(context, "cortina_cerezos_local.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE registros (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                tipo TEXT NOT NULL,
                detalle TEXT NOT NULL,
                sincronizado INTEGER NOT NULL DEFAULT 0,
                fecha TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS registros")
        onCreate(db)
    }

    fun guardarRegistro(tipo: String, detalle: String, sincronizado: Boolean): Long {
        val values = ContentValues().apply {
            put("tipo", tipo)
            put("detalle", detalle)
            put("sincronizado", if (sincronizado) 1 else 0)
            put("fecha", SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date()))
        }
        return writableDatabase.insert("registros", null, values)
    }

    fun obtenerPendientes(): List<RegistroLocal> {
        val lista = mutableListOf<RegistroLocal>()
        val cursor = readableDatabase.rawQuery(
            "SELECT id, tipo, detalle, sincronizado, fecha FROM registros WHERE sincronizado = 0",
            null
        )
        cursor.use {
            while (it.moveToNext()) {
                lista.add(
                    RegistroLocal(
                        id = it.getLong(0),
                        tipo = it.getString(1),
                        detalle = it.getString(2),
                        sincronizado = it.getInt(3),
                        fecha = it.getString(4)
                    )
                )
            }
        }
        return lista
    }

    fun marcarSincronizado(id: Long) {
        val values = ContentValues().apply { put("sincronizado", 1) }
        writableDatabase.update("registros", values, "id = ?", arrayOf(id.toString()))
    }

    fun contarTotal(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM registros", null).use {
            return if (it.moveToFirst()) it.getInt(0) else 0
        }
    }
}