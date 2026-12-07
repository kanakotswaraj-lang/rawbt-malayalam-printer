package com.example.malayalamprinter // നിങ്ങളുടെ യഥാർത്ഥ package പേര് ഇവിടെ നിലനിർത്തുക

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var etMacAddress: EditText
    private lateinit var etReceiptText: EditText
    private lateinit var btnSelectPrinter: Button
    private lateinit var btnPrint: Button
    private lateinit var tvStatus: TextView

    private val prefs by lazy { getSharedPreferences("malayalam_printer_prefs", MODE_PRIVATE) }
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = grants.values.all { it }
        if (allGranted) {
            showPairedPrintersDialog()
        } else {
            Toast.makeText(this, "ബ്ലൂടൂത്ത് അനുമതി നൽകുക", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etMacAddress = findViewById(R.id.etMacAddress)
        etReceiptText = findViewById(R.id.etReceiptText)
        btnSelectPrinter = findViewById(R.id.btnSelectPrinter)
        btnPrint = findViewById(R.id.btnPrint)
        tvStatus = findViewById(R.id.tvStatus)

        val savedMac = prefs.getString("printer_mac", "") ?: ""
        if (savedMac.isNotBlank()) {
            etMacAddress.setText(savedMac)
            tvStatus.text = "തിരഞ്ഞെടുത്തത്: $savedMac"
        }

        btnSelectPrinter.setOnClickListener {
            checkBluetoothPermissionAndPickPrinter()
        }

        btnPrint.setOnClickListener {
            val mac = etMacAddress.text.toString().trim().uppercase()
            val text = etReceiptText.text.toString()
            if (mac.isEmpty()) {
                Toast.makeText(this, "പ്രിന്റർ MAC വിലാസം നൽകുക", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (text.isBlank()) {
                Toast.makeText(this, "പ്രിന്റ് ചെയ്യാൻ ബിൽ വിവരങ്ങൾ ഇല്ല", Toast.LENGTH_SHORT).show()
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

    private fun handleIncomingIntent(incomingIntent: Intent?) {
        val uri: Uri? = incomingIntent?.data ?: return
        if (uri.scheme.equals("myprint", ignoreCase = true)) {
            val rawText = uri.getQueryParameter("text")
            if (!rawText.isNullOrBlank()) {
                // പഴയ ബിൽ മാറ്റി പുതിയ ബിൽ ബോക്സിലേക്ക് സെറ്റ് ചെയ്യുന്നു
                etReceiptText.setText("")
                etReceiptText.setText(rawText)
                etReceiptText.setSelection(etReceiptText.text.length)

                val savedMac = etMacAddress.text.toString().trim().uppercase()
                if (savedMac.isNotEmpty()) {
                    printMalayalamText(savedMac, rawText)
                }
            }
        }
    }

    private fun checkBluetoothPermissionAndPickPrinter() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val hasConnect = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasConnect) {
                bluetoothPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_SCAN
                    )
                )
                return
            }
        }
        showPairedPrintersDialog()
    }

    @SuppressLint("MissingPermission")
    private fun showPairedPrintersDialog() {
        val bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = bluetoothManager.adapter
        if (adapter == null) {
            Toast.makeText(this, "ഈ ഫോണിൽ ബ്ലൂടൂത്ത് ലഭ്യമല്ല", Toast.LENGTH_SHORT).show()
            return
        }
        if (!adapter.isEnabled) {
            Toast.makeText(this, "ആദ്യം ബ്ലൂടൂത്ത് ഓൺ ചെയ്യുക", Toast.LENGTH_SHORT).show()
            return
        }

        val pairedDevices: Set<BluetoothDevice> = adapter.bondedDevices ?: emptySet()
        if (pairedDevices.isEmpty()) {
            Toast.makeText(this, "പെയർ ചെയ്ത ബ്ലൂടൂത്ത് പ്രിന്ററുകൾ കാണുന്നില്ല", Toast.LENGTH_SHORT).show()
            return
        }

        val deviceList = pairedDevices.toList()
        val labels = deviceList.map { "${it.name ?: "Printer"} (${it.address})" }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("പ്രിന്റർ തിരഞ്ഞെടുക്കുക")
            .setItems(labels) { _, which ->
                val chosen = deviceList[which]
                etMacAddress.setText(chosen.address)
                prefs.edit().putString("printer_mac", chosen.address).apply()
                tvStatus.text = "തിരഞ്ഞെടുത്തത്: ${chosen.address}"
            }
            .show()
    }

    private fun printMalayalamText(macAddress: String, text: String) {
        tvStatus.text = "പ്രിന്റ് ചെയ്യുന്നു..."
        Thread {
            var socket: BluetoothSocket? = null
            var outputStream: OutputStream? = null
            try {
                val bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
                val adapter = bluetoothManager.adapter
                val device = adapter?.getRemoteDevice(macAddress)
                    ?: throw IOException("പ്രിന്റർ കണ്ടെത്താനായില്ല")

                socket = try {
                    device.createRfcommSocketToServiceRecord(sppUuid)
                } catch (_: Exception) {
                    device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                        .invoke(device, 1) as BluetoothSocket
                }

                adapter.cancelDiscovery()
                socket.connect()
                outputStream = socket.outputStream

                val bitmap = renderTextTo58mmBitmap(text)
                val escPosBytes = convertBitmapToEscPos(bitmap)

                outputStream.write(escPosBytes)
                outputStream.write(byteArrayOf(0x0A, 0x0A, 0x0A))
                outputStream.flush()

                bitmap.recycle()

                runOnUiThread {
                    tvStatus.text = "പ്രിന്റ് പൂർത്തിയായി: $macAddress"
                    Toast.makeText(this, "ബിൽ പ്രിന്റ് ചെയ്തു", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvStatus.text = "പ്രിന്റ് പിശക്: ${e.message ?: "കണക്ട് ചെയ്യാനായില്ല"}"
                    Toast.makeText(this, "പ്രിന്റ് ചെയ്യാൻ കഴിഞ്ഞില്ല", Toast.LENGTH_SHORT).show()
                }
            } finally {
                try {
                    outputStream?.close()
                } catch (_: Exception) {}
                try {
                    socket?.close()
                } catch (_: Exception) {}
            }
        }.start()
    }

    private fun renderTextTo58mmBitmap(text: String): Bitmap {
        val widthPx = 384
        val marginPx = 8
        val usableWidth = widthPx - (marginPx * 2)

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val staticLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, usableWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1.0f)
            .setIncludePad(true)
            .build()

        val heightPx = staticLayout.height + 24
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        canvas.save()
        canvas.translate(marginPx.toFloat(), 12f)
        staticLayout.draw(canvas)
        canvas.restore()

        return bitmap
    }

    private fun convertBitmapToEscPos(bitmap: Bitmap): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val bytesPerRow = (width + 7) / 8

        val result = ArrayList<Byte>()
        // Initialize printer
        result.addAll(listOf(0x1B, 0x40))
        // GS v 0 m xL xH yL yH (normal mode = 0)
        result.addAll(listOf(0x1D, 0x76, 0x30, 0x00))
        result.add((bytesPerRow and 0xFF).toByte())
        result.add(((bytesPerRow shr 8) and 0xFF).toByte())
        result.add((height and 0xFF).toByte())
        result.add(((height shr 8) and 0xFF).toByte())

        for (y in 0 until height) {
            for (xByte in 0 until bytesPerRow) {
                var byteVal = 0
                for (bit in 0 until 8) {
                    val x = xByte * 8 + bit
                    if (x < width) {
                        val pixel = bitmap.getPixel(x, y)
                        val r = Color.red(pixel)
                        val g = Color.green(pixel)
                        val b = Color.blue(pixel)
                        val luminance = (0.299 * r + 0.587 * g + 0.114 * b)
                        if (luminance < 160) {
                            byteVal = byteVal or (1 shl (7 - bit))
                        }
                    }
                }
                result.add(byteVal.toByte())
            }
        }
        return result.toByteArray()
    }
}
