package com.example.chatai

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

class HandOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var resultado: HandLandmarkerResult? = null

    private var imageWidth = 1
    private var imageHeight = 1

    private val pointPaint = Paint(
        Paint.ANTI_ALIAS_FLAG
    ).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val linePaint = Paint(
        Paint.ANTI_ALIAS_FLAG
    ).apply {
        color = Color.GREEN
        strokeWidth = 5f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val conexiones = arrayOf(

        0 to 1,
        1 to 2,
        2 to 3,
        3 to 4,

        0 to 5,
        5 to 6,
        6 to 7,
        7 to 8,

        5 to 9,
        9 to 10,
        10 to 11,
        11 to 12,

        9 to 13,
        13 to 14,
        14 to 15,
        15 to 16,

        13 to 17,
        17 to 18,
        18 to 19,
        19 to 20,

        0 to 17
    )

    fun actualizarResultados(
        nuevoResultado: HandLandmarkerResult,
        ancho: Int,
        alto: Int
    ) {

        resultado = nuevoResultado
        imageWidth = ancho.coerceAtLeast(1)
        imageHeight = alto.coerceAtLeast(1)

        invalidate()
    }

    fun limpiar() {

        resultado = null
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {

        super.onDraw(canvas)

        val manos = resultado?.landmarks() ?: return

        val escala = minOf(
            width.toFloat() / imageWidth,
            height.toFloat() / imageHeight
        )

        val offsetX =
            (width - imageWidth * escala) / 2f

        val offsetY =
            (height - imageHeight * escala) / 2f

        for (mano in manos) {

            if (mano.size < 21) continue

            for ((inicio, fin) in conexiones) {

                val punto1 = mano[inicio]
                val punto2 = mano[fin]

                canvas.drawLine(

                    punto1.x() * imageWidth * escala + offsetX,
                    punto1.y() * imageHeight * escala + offsetY,

                    punto2.x() * imageWidth * escala + offsetX,
                    punto2.y() * imageHeight * escala + offsetY,

                    linePaint
                )
            }

            for (punto in mano) {

                canvas.drawCircle(

                    punto.x() * imageWidth * escala + offsetX,
                    punto.y() * imageHeight * escala + offsetY,

                    6f,

                    pointPaint
                )
            }
        }
    }
}