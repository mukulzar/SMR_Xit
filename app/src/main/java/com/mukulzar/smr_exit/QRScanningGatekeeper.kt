package com.mukulzar.smr_exit

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.view.Menu
import android.widget.Toast
import android.view.MenuItem
import android.view.Window
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.google.zxing.integration.android.IntentIntegrator
import com.mukulzar.smr_exit.databinding.ActivityQrscanningGatekeeperBinding
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class QRScanningGatekeeper : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var binding: ActivityQrscanningGatekeeperBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        super.onCreate(savedInstanceState)

        requestWindowFeature(Window.FEATURE_NO_TITLE)

        auth = FirebaseAuth.getInstance()

        binding = ActivityQrscanningGatekeeperBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val toolbar: androidx.appcompat.widget.Toolbar? = findViewById(R.id.approvalwarden)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        toolbar?.overflowIcon?.setTint(Color.WHITE)
        val largerOverflowIcon = ContextCompat.getDrawable(this, R.drawable.more_vert)
        toolbar?.overflowIcon = largerOverflowIcon

        val nameTextView = findViewById<TextView>(R.id.gatkeepername1)
        nameTextView.text = UserSession.username ?: "Loading..."
        val currentUser = auth.currentUser
        if(currentUser != null){
            val uid = currentUser.uid
            val databaseReference = FirebaseDatabase.getInstance().getReference()
            databaseReference.child("users").child(uid).child("name").get()
                .addOnSuccessListener { snapshot ->
                    val name = snapshot.value.toString()
                    if(name != null){
                        nameTextView.text = name
                    } else {
                        nameTextView.text = "Guest"
                    }
                }
                .addOnFailureListener {
                    nameTextView.text = "Guest"
                }
        } else {
            nameTextView.text = "Guest"
        }

        binding.btnScan.setOnClickListener {
            startScanner()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            private var backPressedTime: Long = 0
            private lateinit var backToast: Toast

            override fun handleOnBackPressed() {
                if (backPressedTime + 2000 > System.currentTimeMillis()) {
                    backToast.cancel()
                    finishAffinity()
                } else {
                    backToast =
                        Toast.makeText(this@QRScanningGatekeeper, "Press back again to exit", Toast.LENGTH_SHORT)
                    backToast.show()
                    backPressedTime = System.currentTimeMillis()
                }
            }
        })

    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.gatekepper_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.out_student -> {
                val intent = Intent(this, LiveHistory::class.java)
                startActivity(intent)
                return true
            }
            R.id.history -> {
                val intent = Intent(this, studentshistory::class.java)
                startActivity(intent)
                return true
            }
            R.id.logoutme -> {
                FirebaseAuth.getInstance().signOut()
                val intent = Intent(this, LandingPage::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
                return true
            }
        }
        return super.onOptionsItemSelected(item)
    }

    private fun startScanner() {
        val integrator = IntentIntegrator(this)
        integrator.setPrompt("Scan a QR code")
        integrator.setCameraId(0)
        integrator.setBeepEnabled(true)
        integrator.setOrientationLocked(false)
        integrator.initiateScan()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val result = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (result != null) {
            if (result.contents == null) {
                Toast.makeText(this, "Cancelled", Toast.LENGTH_SHORT).show()
            } else {
                handleQRCode(result.contents)
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    private fun handleQRCode(qrContent: String) {
        try {
            val json = JSONObject(qrContent)
            val wardenUid = json.getString("wardenUid")
            val requestId = json.getString("requestId")
            val scannedKey = json.getString("secretKey")
            val type = json.optString("type", "exit")

            val requestRef = FirebaseDatabase.getInstance()
                .getReference("approvalRequests")
                .child(wardenUid)
                .child(requestId)

            requestRef.addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val status = snapshot.child("status").getValue(String::class.java)

                    val storedKey = if (type == "entry") {
                        snapshot.child("returnSecretKey").getValue(String::class.java)
                    } else {
                        snapshot.child("secretKey").getValue(String::class.java)
                    }

                    val scanned = snapshot.child("scanned").getValue(Boolean::class.java) ?: false
                    val returnQrGenerated = snapshot.child("returnQrGenerated").getValue(Boolean::class.java) ?: false

                    // Get student information
                    val studentName = snapshot.child("name").getValue(String::class.java) ?: ""
                    val studentPhone = snapshot.child("phoneno").getValue(String::class.java) ?: ""
                    val parentPhone = snapshot.child("parentPhone").getValue(String::class.java) ?: ""
                    val collegeNo = snapshot.child("collegeno").getValue(String::class.java) ?: ""
                    val hostelNo = snapshot.child("hostelno").getValue(String::class.java) ?: ""
                    val destination = snapshot.child("destination").getValue(String::class.java) ?: ""
                    val leaveTime = snapshot.child("leaveTime").getValue(String::class.java) ?: ""
                    val returnTime = snapshot.child("returnTime").getValue(String::class.java) ?: ""

                    if (status != "approved") {
                        Toast.makeText(this@QRScanningGatekeeper, "Not approved yet", Toast.LENGTH_LONG).show()
                        return
                    }

                    if (scannedKey != storedKey) {
                        Toast.makeText(this@QRScanningGatekeeper, "Invalid QR", Toast.LENGTH_LONG).show()
                        return
                    }

                    if (type == "exit") {
                        if (scanned) {
                            Toast.makeText(this@QRScanningGatekeeper, "Already used Exit QR", Toast.LENGTH_LONG).show()
                        } else {
                            requestRef.child("scanned").setValue(true)

                            // Create live student entry
                            createLiveStudentEntry(studentName, studentPhone, parentPhone, collegeNo, hostelNo,
                                destination, leaveTime, returnTime, requestId, wardenUid)

                            Toast.makeText(this@QRScanningGatekeeper, "Exit granted, the student can leave now", Toast.LENGTH_LONG).show()
                        }
                    } else if (type == "entry") {
                        if (!returnQrGenerated) {
                            Toast.makeText(this@QRScanningGatekeeper, "Entry QR not generated yet", Toast.LENGTH_LONG).show()
                        } else {
                            val entryScanned = snapshot.child("entryScanned").getValue(Boolean::class.java) ?: false
                            if (entryScanned) {
                                Toast.makeText(this@QRScanningGatekeeper, "Entry QR already used", Toast.LENGTH_LONG).show()
                            } else {
                                requestRef.child("entryScanned").setValue(true)

                                // Move student from live to history
                                moveStudentToHistory(requestId, wardenUid)

                                Toast.makeText(this@QRScanningGatekeeper, "Entry granted, the student can re-enter now", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Toast.makeText(this@QRScanningGatekeeper, "Error: ${error.message}", Toast.LENGTH_LONG).show()
                }
            })
        } catch (e: Exception) {
            Toast.makeText(this, "Invalid QR format", Toast.LENGTH_LONG).show()
        }
    }

    private fun createLiveStudentEntry(name: String, phone: String, parentPhone: String,
                                       collegeNo: String, hostelNo: String, destination: String,
                                       leaveTime: String, returnTime: String, requestId: String, wardenUid: String) {
        val liveStudentRef = FirebaseDatabase.getInstance().getReference("liveStudents")
        val studentKey = "${wardenUid}_${requestId}" // Unique key combining warden and request ID

        val currentTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

        val liveStudentData = mapOf(
            "id" to requestId,
            "name" to name,
            "phoneno" to phone,
            "parentPhone" to parentPhone,
            "collegeno" to collegeNo,
            "hostelno" to hostelNo,
            "destination" to destination,
//            "leaveTime" to leaveTime,
//            "returnTime" to returnTime,
            "exitTime" to currentTime,
            "gatekeeperPermission" to true,
            "wardenUid" to wardenUid,
            "status" to "outside"
        )

        liveStudentRef.child(studentKey).setValue(liveStudentData)
    }

    private fun moveStudentToHistory(requestId: String, wardenUid: String) {
        val studentKey = "${wardenUid}_${requestId}"
        val liveStudentRef = FirebaseDatabase.getInstance().getReference("liveStudents").child(studentKey)
        val historyRef = FirebaseDatabase.getInstance().getReference("studentsHistory")

        // Get the live student data
        liveStudentRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val studentData = snapshot.getValue() as? Map<String, Any>
                if (studentData != null) {
                    // Add entry time and update status
                    val currentTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                    val historyData = studentData.toMutableMap()
                    historyData["entryTime"] = currentTime
                    historyData["gatekeeperPermission"] = false
                    historyData["status"] = "returned"

                    // Move to history
                    historyRef.child(studentKey).setValue(historyData)

                    // Remove from live students
                    liveStudentRef.removeValue()
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@QRScanningGatekeeper, "Error moving student to history", Toast.LENGTH_SHORT).show()
            }
        })
    }
}