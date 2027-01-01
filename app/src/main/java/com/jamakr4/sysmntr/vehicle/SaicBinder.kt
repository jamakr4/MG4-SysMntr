package com.jamakr4.sysmntr.vehicle

import android.os.IBinder
import android.os.Parcel

/** Hand-written proxy for a SAIC AIDL service: interface token + arguments, then exception + result. */
class SaicBinder(private val binder: IBinder, private val descriptor: String) {
    init {
        check(binder.interfaceDescriptor == descriptor) { "Unexpected interface: ${binder.interfaceDescriptor}" }
    }

    val alive: Boolean get() = binder.isBinderAlive

    fun <T> call(code: Int, write: (Parcel) -> Unit = {}, read: (Parcel) -> T): T {
        val request = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            request.writeInterfaceToken(descriptor)
            write(request)
            check(binder.transact(code, request, reply, 0)) { "Unsupported transaction $code on $descriptor" }
            reply.readException()
            return read(reply)
        } finally {
            request.recycle()
            reply.recycle()
        }
    }

    /** Both SAIC hubs hand out their sub-services by name with transaction 1. */
    fun service(name: String, descriptor: String): SaicBinder? =
        call(1, { it.writeString(name) }) { it.readStrongBinder() }?.let { SaicBinder(it, descriptor) }
}
