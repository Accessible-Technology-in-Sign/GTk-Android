package edu.gatech.ccg.slrgtk.engine

import android.app.Activity
import android.util.Log
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import edu.gatech.ccg.slrgtk.camera.StreamCameraX
import edu.gatech.ccg.slrgtk.common.requestCameraPermission
import edu.gatech.ccg.slrgtk.model.LiteRTPopsignIsolatedSLR
import edu.gatech.ccg.slrgtk.model.MPHands
import edu.gatech.ccg.slrgtk.model.MPVisionInput
import edu.gatech.ccg.slrgtk.model.PopsignIsolatedSLRInput
import edu.gatech.ccg.slrgtk.system.Buffer
import edu.gatech.ccg.slrgtk.system.DefaultFillerDefinitions
import java.io.File

@ExperimentalCamera2Interop
class LiteRTTestEngine(activity: Activity) {
    var camera: StreamCameraX = StreamCameraX()
    var mp: MPHands = MPHands(activity)
    var buffer: Buffer<HandLandmarkerResult> = Buffer(DefaultFillerDefinitions<HandLandmarkerResult>().capacityFiller(bufferWindow))

    companion object {
//        private val tflite = "563-double-lstm-120-cpu.tflite"
//        private val signList = "signsList.txt"
//        private val bufferWindow = 60
        private val tflite = "rohit-fs.tflite"
        private val signList = "rohit-fs-signList.txt"
        private val bufferWindow = 150
    }
    var predictor = LiteRTPopsignIsolatedSLR(
        activity.assets.open(tflite).let { input ->
            File.createTempFile("model", ".tflite").apply {
                deleteOnExit()
                outputStream().use { output -> input.copyTo(output) }
            }
        },        activity.assets.open(signList).bufferedReader().readLines()
    )
    init {
        requestCameraPermission(activity)
        camera.addCallback("ImageReceiver") {
                image ->
            mp.run(MPVisionInput(image, System.currentTimeMillis()))
        }
        mp.addCallback("MPHandsPrinter") {
                result ->
            Log.d("MP", "${result.result}")
        }
        mp.addCallback("BufferManager") {
                result ->
            if (result.result.landmarks().size > 0)
            // TODO: maybe some logic to clear if the results are blank for extended periods of time?
                buffer.addElement(result.result)
        }
        buffer.addCallback("BufferPrinter") {
                bufferedVal ->
            Log.d("Buffer", "Got ${bufferedVal.size} elements.")
        }
        buffer.addCallback("PredictorManager") {
            bufferedVal -> predictor.run(PopsignIsolatedSLRInput(bufferedVal))
        }
        predictor.addCallback("ResultPrinter") {
            result ->
            Log.d("Sign Prediction", result.classes[result.probabilities.argmax()])
        }
        camera.poll(activity)
    }
}

fun <T : Comparable<T>> Iterable<T>.argmax(): Int {
    return withIndex().maxBy { it.value }.index
}
fun FloatArray.argmax(): Int {
    return toList().argmax()
}
