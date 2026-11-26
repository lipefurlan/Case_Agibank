package com.felipe.tvshows.presentation.common

import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Observador que escreve no Logcat cada passo do ciclo de vida (filtre por "Lifecycle").
 * Serve para demonstrar e estudar a ordem real dos callbacks, por exemplo ao girar a tela:
 *   MainActivity ON_PAUSE -> ON_STOP -> ON_DESTROY -> (nova) ON_CREATE -> ON_START -> ON_RESUME
 * enquanto o ViewModel continua vivo e não refaz a chamada à API.
 */
class LifecycleLogger(private val name: String) : DefaultLifecycleObserver {
    override fun onCreate(owner: LifecycleOwner) = log("ON_CREATE")
    override fun onStart(owner: LifecycleOwner) = log("ON_START")
    override fun onResume(owner: LifecycleOwner) = log("ON_RESUME")
    override fun onPause(owner: LifecycleOwner) = log("ON_PAUSE")
    override fun onStop(owner: LifecycleOwner) = log("ON_STOP")
    override fun onDestroy(owner: LifecycleOwner) = log("ON_DESTROY")

    private fun log(event: String) {
        Log.d(TAG, "$name $event")
    }

    private companion object {
        const val TAG = "Lifecycle"
    }
}
