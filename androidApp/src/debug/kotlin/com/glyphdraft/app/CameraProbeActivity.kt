package com.glyphdraft.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.Size
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.isInstalled
import com.glyphdraft.core.packFor
import com.glyphdraft.engine.OnDeviceEngine
import com.glyphdraft.engine.ocr.AndroidImageDecoder
import com.glyphdraft.engine.speech.AndroidAudioDecoder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking

/**
 * Debug builds only (it lives in `src/debug`, so no release APK has it): the measurements of the M6 camera spike
 * (docs/spikes/m6-camera.md). Started by hand:
 * `adb shell am start -n com.glyphdraft.app/.CameraProbeActivity --es lang en --es images en-clean.png --ei stills 2 --ei frames 10`.
 * Everything goes to logcat tag `GlyphDraftProbe`; the camera permission has to be granted before (`adb shell pm grant`).
 *
 * 1. `images` (names in the app's files folder, comma separated): OCR time per image, three runs each.
 * 2. `stills`: photos taken with `ImageCapture` into a memory stream; size, size in pixels, EXIF orientation, time of the
 *    capture and of the OCR.
 * 3. `frames`: frames of `ImageAnalysis` at 1280x720, one in flight, the latest only; time of conversion and of the OCR.
 *
 * Nothing here is product code: the product camera comes in task 3.
 */
class CameraProbeActivity : ComponentActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var engine: OnDeviceEngine
    private lateinit var language: Language
    private var framesWanted = 0
    private var framesDone = 0
    private var stillsWanted = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val code = intent.getStringExtra("lang") ?: "en"
        language = Language.Supported.first { it.code == code }
        stillsWanted = intent.getIntExtra("stills", 0)
        framesWanted = intent.getIntExtra("frames", 0)
        val images = intent.getStringExtra("images")?.split(",").orEmpty().filter { it.isNotBlank() }

        engine = OnDeviceEngine(filesDir.toPath().resolve("models"), AndroidImageDecoder(), AndroidAudioDecoder())
        val view = PreviewView(this)
        setContentView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        worker.execute {
            prepare()
            images.forEach { measureImage(it) }
            runOnUiThread { startCamera(view) }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        engine.close()
        super.onDestroy()
    }

    private fun prepare() {
        log("start: ${memory()}")
        val pack = engine.catalog.packFor(language)
        if (pack != null && !engine.catalog.isInstalled(pack)) {
            val started = SystemClock.elapsedRealtime()
            val outcome = runBlocking { engine.installer.install(pack) {} }
            log("install ${pack.id}: ${if (outcome is Outcome.Failure) "FAILED ${outcome.message}" else "ok"} in ${seconds(started)} s")
        }
    }

    private fun measureImage(name: String) {
        val bytes = File(filesDir, name).readBytes()
        repeat(RUNS) { run ->
            log("image $name run ${run + 1}: ${recognize(name, bytes)}")
        }
    }

    /** Runs the engine on [bytes]; returns what to log: the time and the beginning of the text. */
    private fun recognize(name: String, bytes: ByteArray): String {
        val started = SystemClock.elapsedRealtime()
        return when (val outcome = runBlocking { engine.engine.recognize(ImageInput(name, bytes), language) }) {
            is Outcome.Failure -> "FAILED ${outcome.message}"
            is Outcome.Success ->
                "${seconds(started)} s, ${outcome.value.text.length} chars, ${memory()}: ${outcome.value.text.replace('\n', ' ').take(PREVIEW)}"
        }
    }

    private fun startCamera(view: PreviewView) {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            log("camera permission not granted")
            finish()
            return
        }

        val future = ProcessCameraProvider.getInstance(this)
        future.addListener(
            {
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                val capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                val analysis =
                    ImageAnalysis.Builder()
                        .setResolutionSelector(
                            ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy(Size(WIDTH, HEIGHT), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build(),
                        )
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                log("cameras: back ${provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)}, front ${provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)}")
                try {
                    provider.unbindAll()
                    provider.bindToLifecycle(this, selector, preview, capture, analysis)
                } catch (e: IllegalArgumentException) {
                    log("bind FAILED: $e")
                    finish()
                    return@addListener
                }

                if (framesWanted > 0) {
                    analysis.setAnalyzer(worker) { frame -> analyse(frame) }
                }

                takeStills(capture)
            },
            ContextCompat.getMainExecutor(this),
        )
    }

    /** Takes [stillsWanted] photos one after the other into memory, then lets the analysis run to its end. */
    private fun takeStills(capture: ImageCapture) {
        var taken = 0

        fun next() {
            if (taken >= stillsWanted) {
                if (framesWanted == 0) {
                    finishProbe()
                }

                return
            }

            taken++
            val number = taken
            val stream = ByteArrayOutputStream()
            val started = SystemClock.elapsedRealtime()
            capture.takePicture(
                ImageCapture.OutputFileOptions.Builder(stream).build(),
                worker,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        val bytes = stream.toByteArray()
                        File(filesDir, "still-$number.jpg").writeBytes(bytes)
                        log("still $number: captured in ${seconds(started)} s, ${bytes.size / BYTES_PER_KB} KB, ${describe(bytes)}")
                        log("still $number: OCR ${recognize("still-$number.jpg", bytes)}")
                        runOnUiThread { next() }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        log("still $number: FAILED ${exception.imageCaptureError} $exception")
                        runOnUiThread { finishProbe() }
                    }
                },
            )
        }

        next()
    }

    /** One frame: to a bitmap, upright, to JPEG (what the engine takes), then the engine. Runs on [worker], one at a time. */
    private fun analyse(frame: ImageProxy) {
        frame.use {
            if (framesDone >= framesWanted) {
                return
            }

            framesDone++
            val number = framesDone
            val started = SystemClock.elapsedRealtime()
            val bitmap = it.toBitmap()
            val upright =
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(it.imageInfo.rotationDegrees.toFloat()) }, true)
            val stream = ByteArrayOutputStream()
            upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
            val converted = seconds(started)
            val bytes = stream.toByteArray()
            if (number == 1) {
                File(filesDir, "frame-1.jpg").writeBytes(bytes)
            }

            log("frame $number: ${bitmap.width}x${bitmap.height} rotation ${it.imageInfo.rotationDegrees}, converted in $converted s, ${bytes.size / BYTES_PER_KB} KB")
            log("frame $number: OCR ${recognize("frame-$number.jpg", bytes)}")
            if (framesDone >= framesWanted) {
                runOnUiThread { finishProbe() }
            }
        }
    }

    private fun describe(bytes: ByteArray): String {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        val orientation = ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, -1)
        return "${options.outWidth}x${options.outHeight}, EXIF orientation $orientation"
    }

    private fun finishProbe() {
        log("camera probe done: ${memory()}")
        finish()
    }

    private fun seconds(started: Long): String = "%.2f".format((SystemClock.elapsedRealtime() - started) / MILLIS)

    private fun memory(): String {
        val status = File("/proc/self/status").readLines().associate { it.substringBefore(':') to it.substringAfter(':').trim() }
        return "rss ${status["VmRSS"]}, peak ${status["VmHWM"]}"
    }

    private fun log(message: String) {
        Log.i(TAG, message)
    }

    private companion object {
        const val TAG = "GlyphDraftProbe"
        const val RUNS = 3
        const val WIDTH = 1280
        const val HEIGHT = 720
        const val JPEG_QUALITY = 90
        const val PREVIEW = 100
        const val MILLIS = 1000.0
        const val BYTES_PER_KB = 1024
    }
}
