package fr.marcnunes.andronomicisland.torch

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import androidx.core.content.ContextCompat
import fr.marcnunes.andronomicisland.island.IslandBus
import fr.marcnunes.andronomicisland.island.IslandEvent

class TorchWatcher(private val context: Context) {

    private val appContext = context.applicationContext
    private val cameraManager =
        appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var registered = false

    var cameraId: String? = null
        private set

    val maxLevel: Int
        get() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1
            val id = cameraId ?: return 1
            return runCatching {
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
            }.getOrDefault(1).coerceAtLeast(1)
        }

    private val callback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            cameraId = id
            IslandBus.post(IslandEvent.TorchChanged(enabled))
        }
    }

    fun setLevel(level: Int) {
        val id = cameraId ?: return
        runCatching {
            if (level <= 0) {
                cameraManager.setTorchMode(id, false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxLevel > 1) {
                turnOnWithStrength(id, level)
            } else {
                cameraManager.setTorchMode(id, true)
            }
        }
    }

    private fun turnOnWithStrength(id: String, level: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        runCatching {
            cameraManager.turnOnTorchWithStrengthLevel(id, level)
        }.onFailure {
            runCatching {
                cameraManager.setTorchMode(id, false)
                cameraManager.turnOnTorchWithStrengthLevel(id, level)
            }
        }
    }

    fun start() {
        if (registered) return
        cameraManager.registerTorchCallback(ContextCompat.getMainExecutor(appContext), callback)
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { cameraManager.unregisterTorchCallback(callback) }
        registered = false
    }
}
