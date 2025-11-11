package com.example.kalynar

import android.Manifest
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.LocationManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    // UI елементи
    private lateinit var satelliteCountText: TextView
    private lateinit var connectionStatusText: TextView
    private lateinit var infoText: TextView
    private lateinit var refreshButton: Button

    // GPS менеджер
    private lateinit var locationManager: LocationManager
    private var gnssStatusCallback: GnssStatus.Callback? = null

    // Дані про супутники
    private var totalSatellites = 0
    private var usedSatellites = 0

    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Ініціалізація UI
        try {
            satelliteCountText = findViewById(R.id.satelliteCountText)
            connectionStatusText = findViewById(R.id.connectionStatusText)
            infoText = findViewById(R.id.infoText)
            refreshButton = findViewById(R.id.refreshButton)
        } catch (e: Exception) {
            Toast.makeText(this, "Помилка ініціалізації UI: ${e.message}", Toast.LENGTH_LONG).show()
            return
        }

        // Ініціалізація LocationManager
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager

        // Перевірка дозволів
        checkLocationPermission()

        // Обробник кнопки оновлення
        refreshButton.setOnClickListener {
            if (hasLocationPermission()) {
                startGPSTracking()
            } else {
                requestLocationPermission()
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkLocationPermission() {
        if (hasLocationPermission()) {
            startGPSTracking()
        } else {
            requestLocationPermission()
        }
    }

    private fun requestLocationPermission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            LOCATION_PERMISSION_REQUEST_CODE
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startGPSTracking()
                Toast.makeText(this, "Дозвіл надано", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    this,
                    "Для роботи додатку потрібен дозвіл на використання GPS",
                    Toast.LENGTH_LONG
                ).show()
                updateConnectionStatus(0, 0)
            }
        }
    }

    private fun startGPSTracking() {
        // Перевірка чи GPS увімкнено
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Toast.makeText(this, "Будь ласка, увімкніть GPS", Toast.LENGTH_LONG).show()
            updateConnectionStatus(0, 0)
            return
        }

        // Видалення попереднього callback якщо існує
        gnssStatusCallback?.let {
            locationManager.unregisterGnssStatusCallback(it)
        }

        // Створення нового callback для отримання даних про супутники
        gnssStatusCallback = object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatus) {
                super.onSatelliteStatusChanged(status)

                // Підрахунок супутників
                totalSatellites = status.satelliteCount
                usedSatellites = 0

                for (i in 0 until status.satelliteCount) {
                    if (status.usedInFix(i)) {
                        usedSatellites++
                    }
                }

                // Оновлення UI
                runOnUiThread {
                    updateConnectionStatus(totalSatellites, usedSatellites)
                }
            }

            override fun onStarted() {
                super.onStarted()
                runOnUiThread {
                    Toast.makeText(
                        this@MainActivity,
                        "Пошук супутників...",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            override fun onStopped() {
                super.onStopped()
                runOnUiThread {
                    Toast.makeText(
                        this@MainActivity,
                        "GPS зупинено",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        // Реєстрація callback (потрібна перевірка дозволів)
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            locationManager.registerGnssStatusCallback(gnssStatusCallback!!, null)
            Toast.makeText(this, "Відстеження GPS розпочато", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateConnectionStatus(total: Int, used: Int) {
        // Оновлення кількості супутників
        satelliteCountText.text = total.toString()

        // Визначення статусу з'єднання
        val status: String
        val color: Int

        when {
            total == 0 -> {
                status = "Немає сигналу"
                color = ContextCompat.getColor(this, android.R.color.holo_red_dark)
            }
            used >= 4 -> {
                status = "Стабільний"
                color = ContextCompat.getColor(this, android.R.color.holo_green_dark)
            }
            used in 1..3 -> {
                status = "Нестабільний"
                color = ContextCompat.getColor(this, android.R.color.holo_orange_dark)
            }
            else -> {
                status = "Немає сигналу"
                color = ContextCompat.getColor(this, android.R.color.holo_red_dark)
            }
        }

        connectionStatusText.text = status
        connectionStatusText.setTextColor(color)

        // Додаткова інформація
        infoText.text = "Використовується: $used\nВ зоні видимості: $total"
    }

    override fun onDestroy() {
        super.onDestroy()
        // Відписка від callback при знищенні Activity
        gnssStatusCallback?.let {
            locationManager.unregisterGnssStatusCallback(it)
        }
    }
}