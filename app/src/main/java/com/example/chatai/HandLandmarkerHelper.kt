package com.example.chatai

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

class HandLandmarkerHelper(context: Context) {

    private val handLandmarker: HandLandmarker

    private var ultimoTiempo = -1L

    init {

        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("hand_landmarker.task")
            .build()

        val options =
            HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.VIDEO)
                .setNumHands(2)
                .setMinHandDetectionConfidence(0.5f)
                .setMinHandPresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .build()

        handLandmarker = HandLandmarker.createFromOptions(
            context,
            options
        )
    }

    fun detectarManos(
        bitmap: Bitmap,
        timestamp: Long
    ): HandLandmarkerResult {

        val tiempo = maxOf(
            timestamp,
            ultimoTiempo + 1
        )

        ultimoTiempo = tiempo

        val imagen = BitmapImageBuilder(bitmap).build()

        return try {

            handLandmarker.detectForVideo(
                imagen,
                tiempo
            )

        } finally {

            imagen.close()
        }
    }

    fun cerrar() {
        handLandmarker.close()
    }
}