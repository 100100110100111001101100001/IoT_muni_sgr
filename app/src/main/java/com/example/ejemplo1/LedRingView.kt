package com.example.ejemplo1

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Aro LED de 12 luces que representa el indicador visual del prototipo.
 * Verde = acceso permitido, Rojo = acceso denegado, Azul = control manual,
 * Idle = en espera. Se dibuja por completo en canvas, sin imágenes externas.
 */
class LedRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class Estado { IDLE, VERDE, ROJO, AZUL }

    private var estado = Estado.IDLE
    private val totalLeds = 12

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val colorIdle = Color.parseColor("#5E4B8B")
    private val colorVerde = Color.parseColor("#4CAF50")
    private val colorRojo = Color.parseColor("#F44336")
    private val colorAzul = Color.parseColor("#2196F3")
    private val colorAro = Color.parseColor("#B388FF")
    private val colorHub = Color.parseColor("#1A1033")

    fun setEstado(nuevo: Estado) {
        if (estado == nuevo) return
        estado = nuevo
        invalidate()
    }

    private fun colorActual(): Int = when (estado) {
        Estado.VERDE -> colorVerde
        Estado.ROJO -> colorRojo
        Estado.AZUL -> colorAzul
        Estado.IDLE -> colorIdle
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val cx = width / 2f
        val cy = height / 2f
        val radio = min(width, height) / 2f * 0.72f
        val radioLed = radio * 0.15f

        // Anillo interior (hub)
        paint.style = Paint.Style.FILL
        paint.color = colorHub
        canvas.drawCircle(cx, cy, radio * 0.55f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = radio * 0.035f
        paint.color = colorAro
        canvas.drawCircle(cx, cy, radio * 0.55f, paint)

        val color = colorActual()
        for (i in 0 until totalLeds) {
            val angulo = Math.toRadians((360.0 / totalLeds) * i - 90.0)
            val x = cx + (radio * cos(angulo)).toFloat()
            val y = cy + (radio * sin(angulo)).toFloat()

            if (estado != Estado.IDLE) {
                glowPaint.style = Paint.Style.FILL
                glowPaint.color = color
                glowPaint.alpha = 70
                canvas.drawCircle(x, y, radioLed * 1.7f, glowPaint)
            }

            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawCircle(x, y, radioLed, paint)
        }
    }
}
