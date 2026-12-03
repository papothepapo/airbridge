package com.mintlabs.airpodsnative9.aap

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.ParcelUuid
import android.util.Log
import java.io.IOException
import java.lang.reflect.InvocationTargetException

@SuppressLint("MissingPermission")
class L2capSocketFactory {
    fun createSocket(device: BluetoothDevice, psm: Int): BluetoothSocket {
        require(psm > 0) { "Invalid PSM: $psm" }

        try {
            HiddenApiBypass.setExemptions("Landroid/bluetooth/")
        } catch (error: Throwable) {
            Log.w(TAG, "Unable to set hidden API exemptions", error)
        }

        secureSocket(device, psm)?.let { return it }

        try {
            return invokeHidden(device, psm, "createL2capSocket")
        } catch (error: Throwable) {
            Log.d(TAG, "Secure L2CAP method failed: ${error.message}")
        }

        return invokeHidden(device, psm, "createInsecureL2capSocket")
    }

    private fun secureSocket(device: BluetoothDevice, psm: Int): BluetoothSocket? {
        val appleUuid = ParcelUuid.fromString(APPLE_AAP_UUID)
        val constructors = listOf(
            ConstructorSpec(
                types = arrayOf(
                    Int::class.javaPrimitiveType!!,
                    Int::class.javaPrimitiveType!!,
                    Boolean::class.javaPrimitiveType!!,
                    Boolean::class.javaPrimitiveType!!,
                    BluetoothDevice::class.java,
                    Int::class.javaPrimitiveType!!,
                    ParcelUuid::class.java
                ),
                args = arrayOf(BluetoothSocket.TYPE_L2CAP, -1, true, true, device, psm, appleUuid)
            ),
            ConstructorSpec(
                types = arrayOf(
                    Int::class.javaPrimitiveType!!,
                    Int::class.javaPrimitiveType!!,
                    Boolean::class.javaPrimitiveType!!,
                    Boolean::class.javaPrimitiveType!!,
                    BluetoothDevice::class.java,
                    Int::class.javaPrimitiveType!!,
                    ParcelUuid::class.java,
                    Boolean::class.javaPrimitiveType!!,
                    Boolean::class.javaPrimitiveType!!
                ),
                args = arrayOf(
                    BluetoothSocket.TYPE_L2CAP,
                    -1,
                    true,
                    true,
                    device,
                    psm,
                    appleUuid,
                    false,
                    false
                )
            )
        )

        for (spec in constructors) {
            try {
                val constructor = BluetoothSocket::class.java.getDeclaredConstructor(*spec.types)
                constructor.isAccessible = true
                return constructor.newInstance(*spec.args) as BluetoothSocket
            } catch (error: InvocationTargetException) {
                Log.d(TAG, "Secure L2CAP constructor failed: ${error.cause?.message}")
            } catch (error: Throwable) {
                Log.d(TAG, "Secure L2CAP constructor unavailable: ${error.message}")
            }
        }
        return null
    }

    private fun invokeHidden(device: BluetoothDevice, psm: Int, methodName: String): BluetoothSocket {
        return try {
            val method = BluetoothDevice::class.java.getDeclaredMethod(
                methodName,
                Int::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(device, psm) as BluetoothSocket
        } catch (error: InvocationTargetException) {
            throw error.cause ?: IOException("$methodName failed", error)
        } catch (error: ReflectiveOperationException) {
            throw IOException("Unable to create L2CAP socket via $methodName", error)
        }
    }

    private data class ConstructorSpec(
        val types: Array<Class<*>>,
        val args: Array<Any>,
    )

    companion object {
        private const val TAG = "AirPodsNative9"
        private const val APPLE_AAP_UUID = "74ec2172-0bad-4d01-8f77-997b2be0722a"
    }
}
