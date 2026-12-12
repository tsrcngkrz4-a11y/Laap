package com.example.calcnotif

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Surface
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
        val reader = ImageReader.newInstance(1280, 720, ImageFormat.JPEG, 1)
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
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)
                    file.writeBytes(bytes)
                    finish(file)
                } finally { try { image.close() } catch (_: Exception) {} }
            } catch (e: Exception) { finish(null) }
        }, null)

        val stateCb = object : CameraDevice.StateCallback() {
            override fun onOpened(device: CameraDevice) {
                try {
                    // إنشاء شاشة وهمية مخفية لخداع نظام شاومي وإجباره على فتح الكاميرا
                    val texture = SurfaceTexture(10)
                    val dummySurface = Surface(texture)
                    
                    device.createCaptureSession(listOf(reader.surface, dummySurface), object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(s: CameraCaptureSession) {
                            try {
                                val req = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                                req.addTarget(reader.surface)
                                req.addTarget(dummySurface) // إضافة الشاشة الوهمية
                                
                                val orient = manager.getCameraCharacteristics(device.id).get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
                                req.set(CaptureRequest.JPEG_ORIENTATION, orient)
                                req.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                req.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                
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
