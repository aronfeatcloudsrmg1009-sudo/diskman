package com.example.data.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.sin

class GyroscopeObserver(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _parallaxOffset = MutableStateFlow(ParallaxOffset(0f, 0f))
    val parallaxOffset: StateFlow<ParallaxOffset> = _parallaxOffset

    // Callback for flat vs vertical orientation
    var onOrientationChanged: ((isFlat: Boolean) -> Unit)? = null

    // Idle drift parameters for physics simulation in emulators
    private var simTime = 0f

    init {
        register()
    }

    fun register() {
        if (sensorManager != null && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun unregister() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            val ay = event.values[1] // tilt forward/backward
            val az = if (event.values.size > 2) event.values[2] else 0f

            // Detect flat orientation (Z gravity dominant, lay down on list/table)
            // vs vertical portrait orientation (Y gravity dominant)
            val isFlat = Math.abs(az) > 7.8f && Math.abs(ay) < 4.0f
            val isUpright = Math.abs(ay) > 6.0f

            if (isFlat) {
                onOrientationChanged?.invoke(true)
            } else if (isUpright) {
                onOrientationChanged?.invoke(false)
            }

            // Fixed layout, completely still as requested
            _parallaxOffset.value = ParallaxOffset(0f, 0f)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // Perform organic idle-drift simulation updates (called by the UI render loop or coroutine)
    fun updateSimulation() {
        // Keep totally fixed
        _parallaxOffset.value = ParallaxOffset(0f, 0f)
    }
}

data class ParallaxOffset(
    val x: Float = 0f,
    val y: Float = 0f
)
