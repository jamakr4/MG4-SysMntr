package com.jamakr4.sysmntr

import android.os.Bundle
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.jamakr4.sysmntr.ui.Fullscreen
import com.jamakr4.sysmntr.ui.MonitorView
import com.jamakr4.sysmntr.ui.Ui

class MainActivity : AppCompatActivity() {
    private lateinit var model: MonitorViewModel
    private lateinit var fullscreen: Fullscreen

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = ViewModelProvider(this)[MonitorViewModel::class.java]
        setContentView(R.layout.activity_main)
        fullscreen = Fullscreen(window)
        val view = MonitorView(Ui(this), model)
        findViewById<FrameLayout>(R.id.main).addView(view)
        model.onChange = view::render
        view.render()
    }

    override fun onStart() {
        super.onStart()
        model.start()
    }

    override fun onStop() {
        if (!isChangingConfigurations) model.stop()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) fullscreen.apply()
    }

    override fun onDestroy() {
        fullscreen.release()
        model.onChange = null
        super.onDestroy()
    }
}
