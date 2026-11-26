package com.felipe.tvshows

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity

/**
 * A única Activity do app. Ela vai hospedar os Fragments (lista e detalhe) no
 * FragmentContainerView do layout activity_main.xml.
 */
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
    }
}
