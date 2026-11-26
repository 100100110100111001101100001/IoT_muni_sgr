package com.example.ejemplo1

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cn.pedant.SweetAlert.SweetAlertDialog
import com.example.ejemplo1.connectivity.NetworkMonitor
import com.example.ejemplo1.data.SessionPrefs
import com.example.ejemplo1.util.ConnectivityUi

class GestionUsuariosActivity : AppCompatActivity() {

    private var connMonitor: NetworkMonitor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_gestion_usuarios)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        if (!SessionPrefs(this).puedeGestionarUsuarios) {
            SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
                .setTitleText("Acceso restringido")
                .setContentText("Tu rol es de solo observación. Solo un administrador puede gestionar usuarios.")
                .setConfirmClickListener {
                    it.dismissWithAnimation()
                    finish()
                }
                .show()
            return
        }

        connMonitor = ConnectivityUi.bind(this, findViewById(R.id.tvConn))

        val btnIngresar = findViewById<Button>(R.id.btnIngresarUsuario)
        val btnListar = findViewById<Button>(R.id.btnListarUsuarios)

        btnIngresar.setOnClickListener {
            val intent = Intent(this, RegistroActivity::class.java)
            startActivity(intent)
        }

        btnListar.setOnClickListener {
            val intent = Intent(this, ListarUsuariosActivity::class.java)
            startActivity(intent)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        connMonitor?.stop()
    }
}
