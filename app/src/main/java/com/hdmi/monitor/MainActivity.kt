package com.hdmi.monitor

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.jiangdg.ausbc.MultiCameraClient
import com.jiangdg.ausbc.callback.ICameraStateCallBack
import com.jiangdg.ausbc.callback.IDeviceConnectCallBack
import com.jiangdg.ausbc.camera.CameraUVC
import com.jiangdg.ausbc.camera.bean.CameraRequest
import com.jiangdg.ausbc.widget.AspectRatioTextureView

class MainActivity : AppCompatActivity() {

    private lateinit var cameraView: AspectRatioTextureView
    private lateinit var statusText: TextView
    private var cameraClient: MultiCameraClient? = null
    private var currentCamera: CameraUVC? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)

        cameraView = findViewById(R.id.camera_view)
        statusText = findViewById(R.id.status_text)

        checkPermissionsAndStart()
    }

    private fun checkPermissionsAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 101)
        } else {
            initUsbCamera()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 101 && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            initUsbCamera()
        } else {
            statusText.text = "Camera permission zaroori hai USB video ke liye."
        }
    }

    private fun initUsbCamera() {
        cameraClient = MultiCameraClient(this, object : IDeviceConnectCallBack {
            override fun onAttachDev(device: UsbDevice?) {
                device ?: return
                runOnUiThread {
                    statusText.text = "Device mila: ${device.productName ?: "USB Capture"} — Permission maang raha hai..."
                }
                cameraClient?.requestPermission(device)
            }

            override fun onDetachDev(device: UsbDevice?) {
                runOnUiThread {
                    statusText.visibility = View.VISIBLE
                    statusText.text = "HDMI Capture Card disconnect ho gaya."
                }
                currentCamera?.closeCamera()
                currentCamera = null
            }

            override fun onConnectDev(device: UsbDevice?, ctrlBlock: MultiCameraClient.UsbControlBlock?) {
                device ?: return
                ctrlBlock ?: return
                runOnUiThread {
                    statusText.text = "Connecting video stream..."
                }
                openHdmiStream(device, ctrlBlock)
            }

            override fun onDisConnectDec(device: UsbDevice?, ctrlBlock: MultiCameraClient.UsbControlBlock?) {
                currentCamera?.closeCamera()
                currentCamera = null
            }

            override fun onCancelDev(device: UsbDevice?) {
                runOnUiThread {
                    statusText.text = "USB Permission cancel kar di gayi."
                }
            }
        })
        cameraClient?.register()
    }

    private fun openHdmiStream(device: UsbDevice, ctrlBlock: MultiCameraClient.UsbControlBlock) {
        val camera = CameraUVC(this, device)
        currentCamera = camera

        val request = CameraRequest.Builder()
            .setPreviewWidth(1280)
            .setPreviewHeight(720)
            .setRenderMode(CameraRequest.RenderMode.OPENGL)
            .setDefaultRotateType(com.jiangdg.ausbc.render.env.RotateType.ANGLE_0)
            .setAudioSource(CameraRequest.AudioSource.NONE)
            .create()

        camera.setCameraStateCallBack(object : ICameraStateCallBack {
            override fun onCameraState(
                self: MultiCameraClient.ICamera,
                code: ICameraStateCallBack.State,
                msg: String?
            ) {
                runOnUiThread {
                    when (code) {
                        ICameraStateCallBack.State.OPENED -> {
                            statusText.visibility = View.GONE
                        }
                        ICameraStateCallBack.State.CLOSED -> {
                            statusText.visibility = View.VISIBLE
                            statusText.text = "Stream band ho gayi."
                        }
                        ICameraStateCallBack.State.ERROR -> {
                            statusText.visibility = View.VISIBLE
                            statusText.text = "Error: $msg"
                            Toast.makeText(this@MainActivity, "Stream Error: $msg", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        })

        camera.openCamera(cameraView, request)
    }

    override fun onDestroy() {
        super.onDestroy()
        currentCamera?.closeCamera()
        cameraClient?.unRegister()
        cameraClient?.destroy()
    }
}
