package proto.media.fiezta.browser.car.projection

import android.content.Context
import android.support.car.Car
import android.support.car.CarConnectionCallback
import android.support.car.CarInfoManager
import android.support.car.hardware.CarSensorManager
import proto.media.fiezta.browser.settings.car.ScreenSide
import timber.log.Timber

class CarInfo(context: Context, private val listener: Listener) {

    interface Listener {
        fun onDriverSide(side: ScreenSide)
        fun onParkingBrake(engaged: Boolean)
    }

    private var connected: Car? = null

    private val sensorsListener = CarSensorManager.OnSensorChangedListener { _, event ->
        try {
            if (event.sensorType == CarSensorManager.SENSOR_TYPE_PARKING_BRAKE) {
                event.parkingBrakeData?.let { listener.onParkingBrake(it.isEngaged) }
            }
        } catch (e: Throwable) {
            Timber.tag(TAG).w(e, "Parking brake event unreadable")
        }
    }

    private val connectionCallback = object : CarConnectionCallback() {
        override fun onConnected(car: Car) {
            readDriverSide(car)?.let(listener::onDriverSide)
            connected = car
            listenToParkingBrake(car)
        }

        override fun onDisconnected(car: Car) {
            Timber.tag(TAG).d("Disconnected from car")
        }
    }

    private val car: Car = Car.createCar(context, connectionCallback)

    fun connect() = car.connect()

    fun disconnect() {
        if (car.isConnected) car.disconnect()
    }

    fun microphone(): CarMicrophone? = CarMicrophone.of(connected)

    private fun listenToParkingBrake(car: Car) {
        try {
            val sensors = car.getCarManager(Car.SENSOR_SERVICE) as CarSensorManager
            sensors.addListener(sensorsListener, CarSensorManager.SENSOR_TYPE_PARKING_BRAKE, CarSensorManager.SENSOR_RATE_NORMAL)
            val latest = if (sensors.isSensorSupported(CarSensorManager.SENSOR_TYPE_PARKING_BRAKE)) {
                sensors.getLatestSensorEvent(CarSensorManager.SENSOR_TYPE_PARKING_BRAKE)
            } else {
                null
            }
            if (latest != null) sensorsListener.onSensorChanged(sensors, latest) else listener.onParkingBrake(false)
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Parking brake unavailable")
            listener.onParkingBrake(false)
        }
    }

    private fun readDriverSide(car: Car): ScreenSide? = try {
        val driverPosition = (car.getCarManager(Car.INFO_SERVICE) as CarInfoManager).driverPosition
        Timber.tag(TAG).d("Driver position reported by the car: $driverPosition")
        when (driverPosition) {
            CarInfoManager.DRIVER_SIDE_LEFT, CarInfoManager.DRIVER_SIDE_CENTER -> ScreenSide.LEFT
            CarInfoManager.DRIVER_SIDE_RIGHT -> ScreenSide.RIGHT
            else -> null
        }
    } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Driver position unavailable")
        null
    }

    private companion object {
        const val TAG = "CarInfo"
    }
}
