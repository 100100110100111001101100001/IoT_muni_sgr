package com.example.ejemplo1

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cn.pedant.SweetAlert.SweetAlertDialog

class FlashlightActivity : AppCompatActivity() {

    private var isOn = false
    private var cameraId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_flashlight)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        cameraId = runCatching {
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()

        val iv = findViewById<ImageView>(R.id.ivLight)
        val tv = findViewById<TextView>(R.id.tvEstado)
        val btn = findViewById<Button>(R.id.btnToggle)

        btn.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 100)
            } else {
                toggle(iv, tv, btn)
            }
        }
    }

    private fun toggle(iv: ImageView, tv: TextView, btn: Button) {
        val id = cameraId
        if (id == null) {
            showError("Este dispositivo no tiene linterna disponible")
            return
        }
        val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val target = !isOn
        runCatching { cm.setTorchMode(id, target) }
            .onSuccess {
                isOn = target
                iv.setImageResource(if (isOn) R.drawable.circle_on else R.drawable.circle_off)
                tv.text = if (isOn) "ENCENDIDA" else "APAGADA"
                btn.text = if (isOn) "Apagar" else "Encender"
            }
            .onFailure { showError(it.message ?: "No se pudo controlar la linterna") }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                val iv = findViewById<ImageView>(R.id.ivLight)
                val tv = findViewById<TextView>(R.id.tvEstado)
                val btn = findViewById<Button>(R.id.btnToggle)
                toggle(iv, tv, btn)
            } else {
                showError("Se necesita permiso de cámara para usar la linterna")
            }
        }
    }

    private fun showError(message: String) {
        SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
            .setTitleText("Atención")
            .setContentText(message)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Apagar la linterna al salir
        val id = cameraId
        if (id != null && isOn) {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            runCatching { cm.setTorchMode(id, false) }
        }
    }
}
