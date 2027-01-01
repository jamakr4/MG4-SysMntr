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
        val root = findViewById<FrameLayout>(R.id.main)
        fullscreen = Fullscreen(window, root)
        val view = MonitorView(Ui(this), model)
        root.addView(view)
        model.onChange = view::render
        view.render()
    }

    override fun onStart() {
        super.onStart()
        model.start()
    }

    override fun onResume() {
        super.onResume()
        fullscreen.onResume()
    }

    override fun onPause() {
        fullscreen.onPause()
        super.onPause()
    }

    override fun onStop() {
        if (!isChangingConfigurations) model.stop()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        fullscreen.onFocusChanged(hasFocus)
    }

    override fun onDestroy() {
        fullscreen.release()
        model.onChange = null
        super.onDestroy()
    }
}
