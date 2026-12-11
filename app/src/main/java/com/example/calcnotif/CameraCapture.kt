package com.example.calcnotif

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.hardware.camera2.*
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.io.File

object CameraCapture {
    @Volatile private var busy = false

    fun hasPermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun capture(ctx: Context, front: Boolean, callback: (File?) -> Unit) {
        if (!hasPermission(ctx)) { callback(null); return }
        if (busy) { callback(null); return }
        busy = true

        val thread = HandlerThread("CamCap").apply { start() }
        Handler(thread.looper).post {
            try { doCapture(ctx, front, callback) }
            catch (e: Exception) { done(thread, callback, null) }
        }
    }

    private fun done(thread: HandlerThread, callback: (File?) -> Unit, file: File?) {
        busy = false
        try { thread.quitSafely() } catch (_: Exception) {}
        Handler(Looper.getMainLooper()).post { callback(file) }
    }

    private fun doCapture(ctx: Context, front: Boolean, callback: (File?) -> Unit) {
        val manager = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            val facing = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
            facing == if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
        } ?: run { busy = false; callback(null); return }

        val thread = HandlerThread("CamHold").apply { start() }
        val file = File(ctx.filesDir, "photo_${System.currentTimeMillis()}.jpg")
        
        // استخدام YUV بدلاً من JPEG ليتوافق مع كل الهواتف
        val reader = ImageReader.newInstance(640, 480, ImageFormat.YUV_420_888, 1) 
        var finished = false

        fun finish(result: File?) {
            if (finished) return
            finished = true
            try { reader.close() } catch (_: Exception) {}
            done(thread, callback, result)
        }

        reader.setOnImageAvailableListener({ r ->
            try {
                val image = r.acquireLatestImage()
                if (image == null) { finish(null); return@setOnImageAvailableListener }
                try {
                    val yBuffer = image.planes[0].buffer
                    val uBuffer = image.planes[1].buffer
                    val vBuffer = image.planes[2].buffer
                    val ySize = yBuffer.remaining()
                    val uSize = uBuffer.remaining()
                    val vSize = vBuffer.remaining()
                    val nv21 = ByteArray(ySize + uSize + vSize)
                    yBuffer.get(nv21, 0, ySize)
                    vBuffer.get(nv21, ySize, vSize)
                    uBuffer.get(nv21, ySize + vSize, uSize)
                    
                    val yuvImage = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
                    val out = ByteArrayOutputStream()
                    yuvImage.compressToJpeg(Rect(0, 0, image.width, image.height), 90, out)
                    val imageBytes = out.toByteArray()
                    file.writeBytes(imageBytes)
                    finish(file)
                } finally { try { image.close() } catch (_: Exception) {} }
            } catch (e: Exception) { finish(null) }
        }, null)

        val stateCb = object : CameraDevice.StateCallback() {
            override fun onOpened(device: CameraDevice) {
                try {
                    device.createCaptureSession(listOf(reader.surface), object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(s: CameraCaptureSession) {
                            try {
                                val req = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                                req.addTarget(reader.surface)
                                s.capture(req.build(), null, null)
                            } catch (e: Exception) { finish(null) }
                        }
                        override fun onConfigureFailed(s: CameraCaptureSession) { finish(null) }
                    }, null)
                } catch (e: Exception) { finish(null) }
            }
            override fun onDisconnected(device: CameraDevice) { try { device.close() } catch (_: Exception) {}; finish(null) }
            override fun onError(device: CameraDevice, error: Int) { try { device.close() } catch (_: Exception) {}; finish(null) }
        }

        try { manager.openCamera(cameraId, stateCb, null) } catch (e: Exception) { finish(null) }
        Handler(Looper.getMainLooper()).postDelayed({ finish(null) }, 15000)
    }
}
