package com.smilekart.pos.malayalam

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var printerManager: BluetoothPrinterManager
    private lateinit var etMacAddress: EditText
    private lateinit var etReceiptText: EditText
    private lateinit var tvStatus: TextView

    private val prefs by lazy {
        getSharedPreferences("smilekart_pos_malayalam_prefs", Context.MODE_PRIVATE)
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = grants.values.all { it }
        if (allGranted) {
            tvStatus.text = "അനുമതി ലഭിച്ചു"
        } else {
            tvStatus.text = "Bluetooth അനുമതി ആവശ്യമാണ്"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        printerManager = BluetoothPrinterManager(this)

        etMacAddress = findViewById(R.id.etMacAddress)
        etReceiptText = findViewById(R.id.etReceiptText)
        tvStatus = findViewById(R.id.tvStatus)

        val btnSelectPrinter: Button = findViewById(R.id.btnSelectPrinter)
        val btnPrint: Button = findViewById(R.id.btnPrint)

        val savedMac = prefs.getString("printer_mac", "") ?: ""
        if (savedMac.isNotEmpty()) {
            etMacAddress.setText(savedMac)
        }

        val defaultSample = """
            കോളയാട് ബേക്കറി
            തീയതി: 07/12/2026
            ------------------------
            ചായ x2 = ₹24
            പഴംപൊരി x3 = ₹45
            ------------------------
            ആകെ തുക: ₹69
        """.trimIndent()

        etReceiptText.setText(defaultSample)

        requestBluetoothPermissionsIfNeeded()

        btnSelectPrinter.setOnClickListener {
            showPairedPrintersDialog()
        }

        btnPrint.setOnClickListener {
            val mac = etMacAddress.text.toString().trim()
            val text = etReceiptText.text.toString().trim()

            if (mac.isEmpty()) {
                Toast.makeText(this, "പ്രിന്റർ MAC വിലാസം നൽകുക", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (text.isEmpty()) {
                Toast.makeText(this, "പ്രിന്റ് ചെയ്യേണ്ട വിവരം നൽകുക", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            prefs.edit().putString("printer_mac", mac).apply()
            printMalayalamText(mac, text)
        }

        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        val extracted = PrintPayloadParser.extractReceiptText(incoming?.data) ?: return
        etReceiptText.setText("")
        etReceiptText.setText(extracted)

        val savedMac = prefs.getString("printer_mac", "")?.trim().orEmpty().ifEmpty {
            etMacAddress.text.toString().trim()
        }

        if (savedMac.isNotEmpty()) {
            etMacAddress.setText(savedMac)
            printMalayalamText(savedMac, extracted, autoReturn = true)
        } else {
            tvStatus.text = "ബിൽ ലഭിച്ചു — പ്രിന്റർ തിരഞ്ഞെടുക്കുക"
        }
    }

    private fun printMalayalamText(macAddress: String, text: String, autoReturn: Boolean = false) {
        tvStatus.text = "പ്രിന്റ് ചെയ്യുന്നു..."
        try {
            val bitmap = MalayalamBitmapConverter.textTo58mmBitmap(text)
            val escPosBytes = EscPosGsV0Encoder.encode(bitmap)

            printerManager.enqueuePrint(macAddress, escPosBytes) { result ->
                runOnUiThread {
                    result.onSuccess {
                        tvStatus.text = "പ്രിന്റിംഗ് പൂർത്തിയായി"
                        Toast.makeText(this, "പ്രിന്റിംഗ് പൂർത്തിയായി", Toast.LENGTH_SHORT).show()
                        if (autoReturn) {
                            tvStatus.postDelayed({ finish() }, 600)
                        }
                    }.onFailure { err ->
                        tvStatus.text = err.message ?: "പ്രിന്റ് പിഴവ്"
                        Toast.makeText(this, err.message ?: "പ്രിന്റ് പിഴവ്", Toast.LENGTH_LONG).show()
                    }
                }
            }
        } catch (e: Exception) {
            tvStatus.text = "തയ്യാറാക്കുന്നതിൽ പിഴവ്: ${e.message}"
        }
    }

    private fun showPairedPrintersDialog() {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = manager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            Toast.makeText(this, "Bluetooth ഓൺ ചെയ്യുക", Toast.LENGTH_SHORT).show()
            return
        }

        val paired: Set<BluetoothDevice>? = try {
            adapter.bondedDevices
        } catch (_: SecurityException) {
            requestBluetoothPermissionsIfNeeded()
            null
        }

        if (paired.isNullOrEmpty()) {
            Toast.makeText(this, "പെയർ ചെയ്ത Bluetooth ഉപകരണങ്ങൾ ഇല്ല", Toast.LENGTH_SHORT).show()
            return
        }

        val devicesList = paired.toList()
        val labels = devicesList.map { dev ->
            val name = try { dev.name ?: "Unknown" } catch (_: SecurityException) { "Device" }
            "$name (${dev.address})"
        }.toTypedArray()

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("പ്രിന്റർ തിരഞ്ഞെടുക്കുക")
            .setItems(labels) { _, which ->
                val chosen = devicesList[which]
                etMacAddress.setText(chosen.address)
                prefs.edit().putString("printer_mac", chosen.address).apply()
                tvStatus.text = "തിരഞ്ഞെടുത്തത്: ${chosen.address}"
            }
            .show()
    }

    private fun requestBluetoothPermissionsIfNeeded() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.BLUETOOTH_SCAN)
            }
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        printerManager.release()
    }
}
