package com.example.sim

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs

/**
 * Gerencia entrada por acelerômetro e controles físicos Bluetooth / Volante USB (OTG).
 */
class ControllerInputHandler(context: Context) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    var accelSteer: Float = 0f
        private set

    var gamepadSteer: Float = 0f
        private set

    var gamepadThrottle: Float = 0f
        private set

    var gamepadBrake: Float = 0f
        private set

    var onGamepadShiftUp: (() -> Unit)? = null
    var onGamepadShiftDown: (() -> Unit)? = null
    var onGamepadHorn: ((Boolean) -> Unit)? = null
    var onGamepadHeadlights: (() -> Unit)? = null

    fun registerAccelerometer() {
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun unregisterAccelerometer() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            val rotation = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                val dm = appContext.getSystemService(android.hardware.display.DisplayManager::class.java)
                dm?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.rotation ?: android.view.Surface.ROTATION_90
            } else {
                @Suppress("DEPRECATION")
                windowManager?.defaultDisplay?.rotation ?: android.view.Surface.ROTATION_90
            }
            val sign = if (rotation == android.view.Surface.ROTATION_270) -1f else 1f
            val rawY = event.values[1] * sign
            val normalized = (rawY / 6.0f).coerceIn(-1f, 1f)
            accelSteer = if (abs(normalized) < 0.08f) 0f else normalized
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun handleGenericMotionEvent(event: MotionEvent): Boolean {
        val isJoystickOrWheel = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystickOrWheel) return false

        val axisX = event.getAxisValue(MotionEvent.AXIS_X)
        gamepadSteer = if (abs(axisX) < 0.1f) 0f else axisX.coerceIn(-1f, 1f)

        val rTrigger = event.getAxisValue(MotionEvent.AXIS_RTRIGGER)
            .coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_GAS))
        val lTrigger = event.getAxisValue(MotionEvent.AXIS_LTRIGGER)
            .coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_BRAKE))

        gamepadThrottle = rTrigger.coerceIn(0f, 1f)
        gamepadBrake = lTrigger.coerceIn(0f, 1f)
        return true
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (!isGamepad) return false

        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_R1 -> {
                    onGamepadShiftUp?.invoke()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_L1 -> {
                    onGamepadShiftDown?.invoke()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_A -> {
                    onGamepadHorn?.invoke(true)
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_Y -> {
                    onGamepadHeadlights?.invoke()
                    return true
                }
            }
        } else if (event.action == KeyEvent.ACTION_UP && event.keyCode == KeyEvent.KEYCODE_BUTTON_A) {
            onGamepadHorn?.invoke(false)
            return true
        }
        return false
    }

    fun hasConnectedController(): Boolean {
        return InputDevice.getDeviceIds().any { id ->
            val dev = InputDevice.getDevice(id) ?: return@any false
            val src = dev.sources
            (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        }
    }
}
