package com.example.hello

import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var count = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val tvMessage = findViewById<TextView>(R.id.tv_message)
        val tvDevice = findViewById<TextView>(R.id.tv_device)
        val btnTap = findViewById<Button>(R.id.btn_tap)

        tvMessage.text = getString(R.string.hello)
        tvDevice.text = "设备：${Build.MANUFACTURER} ${Build.MODEL}\n" +
            "Android ${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）"

        btnTap.setOnClickListener {
            count++
            tvMessage.text = "已点击 $count 次"
        }
    }
}
