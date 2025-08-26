package com.mukulzar.smr_exit

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.database.*
import com.mukulzar.smr_exit.databinding.ActivityQrdisplayBinding
import org.json.JSONObject
import java.util.UUID

class QRDisplayActivity : AppCompatActivity() {

    private lateinit var binding: ActivityQrdisplayBinding
    private lateinit var requestRef: DatabaseReference
    private val handler = Handler(Looper.getMainLooper())

    private var showingEntryQR = false
    private var exitQrScanned = false
    private var entryQrScanned = false

    private val qrRunnable = object : Runnable {
        override fun run() {
            if (entryQrScanned) return

            val secretKey = UUID.randomUUID().toString()
            val type = if (showingEntryQR) "entry" else "exit"

            updateQRCode(secretKey, type)

            handler.postDelayed(this, 5000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setFlags(
            android.view.WindowManager.LayoutParams.FLAG_SECURE,
            android.view.WindowManager.LayoutParams.FLAG_SECURE
        )

        binding = ActivityQrdisplayBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val qrContent = intent.getStringExtra("qr_content") ?: return finish()
        val json = JSONObject(qrContent)
        val wardenUid = json.getString("wardenUid")
        val requestId = json.getString("requestId")

        requestRef = FirebaseDatabase.getInstance()
            .getReference("approvalRequests")
            .child(wardenUid)
            .child(requestId)

        requestRef.child("scanned").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(ds: DataSnapshot) {
                val scanned = ds.getValue(Boolean::class.java) ?: false
                if (scanned && !exitQrScanned) {
                    exitQrScanned = true
                    showingEntryQR = true

                    val secretKey = UUID.randomUUID().toString()
                    updateQRCode(secretKey, "entry")
                }
            }

            override fun onCancelled(e: DatabaseError) {
                Toast.makeText(this@QRDisplayActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        })

        // Updated listener for entry scanning
        requestRef.child("entryScanned").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(ds: DataSnapshot) {
                val scanned = ds.getValue(Boolean::class.java) ?: false
                if (scanned && !entryQrScanned) {
                    entryQrScanned = true
                    handler.removeCallbacks(qrRunnable)
                    binding.statusText.text = "Entry successful - You have returned to hostel"

                    getSharedPreferences("QR_PREFS", MODE_PRIVATE)
                        .edit()
                        .remove("last_qr")
                        .apply()

                    // Optional: Finish the activity after a delay
                    handler.postDelayed({
                        finish()
                    }, 3000)
                }
            }

            override fun onCancelled(e: DatabaseError) {}
        })

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (entryQrScanned) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                } else {
                    Toast.makeText(this@QRDisplayActivity, "Cannot exit until entry is complete", Toast.LENGTH_SHORT).show()
                }
            }
        })

        handler.post(qrRunnable)
    }

    private fun updateQRCode(secretKey: String, type: String) {
        if (type == "exit") {
            requestRef.child("secretKey").setValue(secretKey)
        } else {
            requestRef.child("returnSecretKey").setValue(secretKey)
            requestRef.child("returnQrGenerated").setValue(true)
        }

        val qrJson = JSONObject().apply {
            put("wardenUid", requestRef.parent?.key ?: "")
            put("requestId", requestRef.key ?: "")
            put("secretKey", secretKey)
            put("type", type)
        }

        getSharedPreferences("QR_PREFS", MODE_PRIVATE)
            .edit()
            .putString("last_qr", qrJson.toString())
            .apply()

        binding.qrCodeImage.setImageBitmap(QRCodeHelper.generateQRCode(qrJson.toString()))
        binding.statusText.text = if (type == "exit") {
            "Scan this Exit QR to leave hostel"
        } else {
            "Scan this Entry QR to re-enter hostel"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(qrRunnable)
    }
}