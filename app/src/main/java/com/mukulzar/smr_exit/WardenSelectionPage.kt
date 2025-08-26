package com.mukulzar.smr_exit

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.MotionEvent
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.mukulzar.smr_exit.databinding.ActivityWardenSelectionPageBinding
import org.json.JSONObject
import java.util.UUID

class WardenSelectionPage : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private var leaveTime: String = ""
    private var returnTime: String = ""
    private lateinit var binding: ActivityWardenSelectionPageBinding
    private lateinit var wardensAdapter: WardensAdapter
    private val wardensList = mutableListOf<Warden>()

    // new flags
    private var hasPendingRequest = false
    private var hasActiveQR = false

    companion object {
        private const val TAG = "WardenSelectionPage"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        auth = FirebaseAuth.getInstance()
        binding = ActivityWardenSelectionPageBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbarAndName()

        val editText = binding.editTextText

        editText.setOnTouchListener { _, event: MotionEvent ->
            if (event.action == MotionEvent.ACTION_UP) {
                val drawableEnd = editText.compoundDrawablesRelative[2]
                if (drawableEnd != null && event.rawX >= (editText.right - drawableEnd.bounds.width())) {
//                    showTimePicker()
                    return@setOnTouchListener true
                }
            }
            false
        }

        binding.wardenRecyclerView.layoutManager = LinearLayoutManager(this)
        wardensAdapter = WardensAdapter(wardensList) { warden -> sendApprovalRequest(warden) }
        binding.wardenRecyclerView.adapter = wardensAdapter

        loadWardens()
        setupBackPressHandler()

        // Check if student already has pending request
//        checkPendingRequest()
        // Check if student has active QR code
        checkActiveQR()
    }

//    private fun showTimePicker() {
//        val startPicker = MaterialTimePicker.Builder()
//            .setTimeFormat(TimeFormat.CLOCK_12H)
//            .setHour(9)
//            .setMinute(0)
//            .setTitleText("Select Leave Time")
//            .build()
//
//        startPicker.addOnPositiveButtonClickListener {
//            val startHour = startPicker.hour
//            val startMinute = startPicker.minute
//            leaveTime = formatTime(startHour, startMinute)
//
//            val endPicker = MaterialTimePicker.Builder()
//                .setTimeFormat(TimeFormat.CLOCK_12H)
//                .setHour(startHour + 1)
//                .setMinute(startMinute)
//                .setTitleText("Select Return Time")
//                .build()
//
//            endPicker.addOnPositiveButtonClickListener {
//                val endHour = endPicker.hour
//                val endMinute = endPicker.minute
//                returnTime = formatTime(endHour, endMinute)
//                Toast.makeText(this, "Time selected: $leaveTime - $returnTime", Toast.LENGTH_SHORT).show()
//            }
//
//            endPicker.show(supportFragmentManager, "endPicker")
//        }
//
//        startPicker.show(supportFragmentManager, "startPicker")
//    }

    private fun formatTime(hour: Int, minute: Int): String {
        val amPm = if (hour >= 12) "PM" else "AM"
        val hour12 = if (hour % 12 == 0) 12 else hour % 12
        val minuteStr = minute.toString().padStart(2, '0')
        return "$hour12:$minuteStr $amPm"
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.wardenseletectionpagemenu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.yourqr -> {
                val savedQr = getSharedPreferences("QR_PREFS", MODE_PRIVATE)
                    .getString("last_qr", null)

                if (!savedQr.isNullOrEmpty()) {
                    startActivity(Intent(this, QRDisplayActivity::class.java)
                        .putExtra("qr_content", savedQr))
                } else {
                    Toast.makeText(this, "No recent QR available", Toast.LENGTH_SHORT).show()
                }

                return true
            }
            R.id.aboutme -> {
                Toast.makeText(this, "I am 19 years old Android Developer Mukul Zar", Toast.LENGTH_SHORT).show()
            }
            R.id.logout -> {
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

    private fun setupToolbarAndName() {
        val toolbar = findViewById<Toolbar>(R.id.historytoolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        toolbar?.overflowIcon = ContextCompat.getDrawable(this, R.drawable.more_vert)

        val nameText = findViewById<TextView>(R.id.usernamegg)
        nameText.text = UserSession.username ?: "Loading..."
        auth.currentUser?.uid?.let { uid ->
            FirebaseDatabase.getInstance().getReference("users").child(uid).child("name")
                .get().addOnSuccessListener { snap ->
                    nameText.text = snap.getValue(String::class.java) ?: "Guest"
                }.addOnFailureListener {
                    nameText.text = "Guest"
                }
        }
    }

    private fun setupBackPressHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            private var backTime = 0L
            private lateinit var toast: Toast
            override fun handleOnBackPressed() {
                if (backTime + 2000 > System.currentTimeMillis()) {
                    toast.cancel()
                    finishAffinity()
                } else {
                    toast = Toast.makeText(this@WardenSelectionPage, "Press back again to exit", Toast.LENGTH_SHORT)
                    toast.show()
                    backTime = System.currentTimeMillis()
                }
            }
        })
    }

    private fun loadWardens() {
        FirebaseDatabase.getInstance().getReference("users")
            .orderByChild("role").equalTo("warden")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    wardensList.clear()
                    snap.children.forEach { node ->
                        val w = node.getValue(Warden::class.java)
                        w?.let { wardensList.add(it.copy(uid = node.key!!)) }
                    }
                    wardensAdapter.notifyDataSetChanged()
                }

                override fun onCancelled(e: DatabaseError) {
                    Toast.makeText(this@WardenSelectionPage, "Failed to load wardens", Toast.LENGTH_SHORT).show()
                }
            })
    }

    // Check pending request from Firebase
    private fun checkPendingRequest() {
        auth.currentUser?.uid?.let { uid ->
            Log.d(TAG, "Checking pending request for user: $uid")
            FirebaseDatabase.getInstance().getReference("users").child(uid).child("currentRequestId")
                .get().addOnSuccessListener { snap ->
                    val requestId = snap.getValue(String::class.java)
                    hasPendingRequest = !requestId.isNullOrEmpty()
                    Log.d(TAG, "Has pending request: $hasPendingRequest, requestId: $requestId")
                }.addOnFailureListener { exception ->
                    Log.e(TAG, "Failed to check pending request: ${exception.message}")
                    hasPendingRequest = false
                }
        }
    }

    // Check if student has active QR code (exit/entry cycle in progress)
    private fun checkActiveQR() {
        val savedQr = getSharedPreferences("QR_PREFS", MODE_PRIVATE)
            .getString("last_qr", null)

        hasActiveQR = !savedQr.isNullOrEmpty()
        Log.d(TAG, "Has active QR: $hasActiveQR")
    }

    // Check current QR status in real-time
    private fun hasCurrentActiveQR(): Boolean {
        val savedQr = getSharedPreferences("QR_PREFS", MODE_PRIVATE)
            .getString("last_qr", null)
        return !savedQr.isNullOrEmpty()
    }

    private fun sendApprovalRequest(warden: Warden) {
        Log.d(TAG, "=== SENDING APPROVAL REQUEST ===")
        Log.d(TAG, "Warden: ${warden.name} (${warden.uid})")
        Log.d(TAG, "Has pending request: $hasPendingRequest")

        // Check current QR status in real-time instead of using cached value
        val currentlyHasQR = hasCurrentActiveQR()
        Log.d(TAG, "Currently has active QR: $currentlyHasQR")

        if (hasPendingRequest) {
            Toast.makeText(this, "You already have a pending request. Wait for approval.", Toast.LENGTH_SHORT).show()
            return
        }

        // NEW: Check if student has active QR code (in exit/entry cycle)
        if (currentlyHasQR) {
            Toast.makeText(this, "You're still outside", Toast.LENGTH_SHORT).show()
            return
        }

        val destReason = binding.editTextText.text.toString().trim()
        if (destReason.isEmpty()) {
            Toast.makeText(this, "Please enter destination and reason", Toast.LENGTH_SHORT).show()
            return
        }

        // FIXED: Remove time validation since times are optional
        Log.d(TAG, "Destination/Reason: $destReason")
//        Log.d(TAG, "Leave time: $leaveTime")
//        Log.d(TAG, "Return time: $returnTime")

        auth.currentUser?.let { user ->
            Log.d(TAG, "Current user: ${user.uid}")

            FirebaseDatabase.getInstance().getReference("users").child(user.uid)
                .get().addOnSuccessListener { snap ->
                    val student = snap.getValue(User::class.java)
                    if (student == null) {
                        Log.e(TAG, "Failed to get student data")
                        Toast.makeText(this, "Failed to load your profile data", Toast.LENGTH_SHORT).show()
                        return@addOnSuccessListener
                    }

                    Log.d(TAG, "Student data: ${student.name}")

                    val reqRef = FirebaseDatabase.getInstance().getReference("approvalRequests").child(warden.uid)
                    val newReq = reqRef.push()
                    val reqId = newReq.key!!

                    Log.d(TAG, "Generated request ID: $reqId")

                    // FIXED: Always include leaveTime and returnTime (even if empty)
                    val request = ApprovalRequest(
                        id = reqId,
                        name = student.name,
                        phoneno = student.phoneno,
                        parentPhone = student.parentPhone ?: "",
                        collegeno = student.collegeno,
                        hostelno = student.hostelno,
                        destination = destReason,
                        leaveTime = leaveTime.ifEmpty { "Not specified" }, // FIXED
                        returnTime = returnTime.ifEmpty { "Not specified" }, // FIXED
                        status = "pending"
                    )

                    Log.d(TAG, "Request object: $request")

                    newReq.setValue(request).addOnSuccessListener {
                        Log.d(TAG, "Request saved successfully")
                        hasPendingRequest = true

                        // Save pending status in student profile
                        FirebaseDatabase.getInstance().getReference("users").child(user.uid)
                            .child("currentRequestId").setValue(reqId).addOnSuccessListener {
                                Log.d(TAG, "Pending request ID saved to user profile")
                            }.addOnFailureListener { exception ->
                                Log.e(TAG, "Failed to save pending request ID: ${exception.message}")
                            }

                        Toast.makeText(this, "Request sent for approval", Toast.LENGTH_SHORT).show()
                        binding.editTextText.text.clear()
                        leaveTime = ""
                        returnTime = ""

                        listenForApproval(warden.uid, reqId)
                    }.addOnFailureListener { exception ->
                        Log.e(TAG, "Failed to save request: ${exception.message}")
                        Toast.makeText(this, "Failed to send request: ${exception.message}", Toast.LENGTH_SHORT).show()
                    }
                }.addOnFailureListener { exception ->
                    Log.e(TAG, "Failed to get student data: ${exception.message}")
                    Toast.makeText(this, "Failed to load your data: ${exception.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun listenForApproval(wardenUid: String, reqId: String) {
        Log.d(TAG, "Setting up approval listener for request: $reqId")

        val db = FirebaseDatabase.getInstance()
            .getReference("approvalRequests").child(wardenUid).child(reqId)

        db.child("status").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val status = s.getValue(String::class.java)
                Log.d(TAG, "Status update for request $reqId: $status")

                when (status) {
                    "approved" -> {
                        hasPendingRequest = false
                        clearStudentPendingRequest()

                        val secretKey = UUID.randomUUID().toString()
                        db.child("secretKey").setValue(secretKey)
                        db.child("scanned").setValue(false)
                        db.child("returnQrGenerated").setValue(false)
                        db.child("returnSecretKey").setValue("")

                        val qrJson = JSONObject().apply {
                            put("wardenUid", wardenUid)
                            put("requestId", reqId)
                            put("secretKey", secretKey)
                        }

                        startActivity(Intent(this@WardenSelectionPage, QRDisplayActivity::class.java)
                            .putExtra("qr_content", qrJson.toString()))
                        db.child("status").removeEventListener(this)
                    }
                    "denied" -> {
                        hasPendingRequest = false
                        clearStudentPendingRequest()

                        Toast.makeText(this@WardenSelectionPage, "Request denied", Toast.LENGTH_LONG).show()
                        db.child("status").removeEventListener(this)
                    }
                }
            }

            override fun onCancelled(e: DatabaseError) {
                Log.e(TAG, "Approval listener cancelled: ${e.message}")
                Toast.makeText(this@WardenSelectionPage, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    // helper to clear Firebase pending state
    private fun clearStudentPendingRequest() {
        auth.currentUser?.uid?.let { uid ->
            FirebaseDatabase.getInstance().getReference("users").child(uid)
                .child("currentRequestId").removeValue()
        }
    }

    inner class WardensAdapter(
        private val wardens: List<Warden>,
        private val onWardenSelected: (Warden) -> Unit
    ) : RecyclerView.Adapter<WardensAdapter.WardenViewHolder>() {

        inner class WardenViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val nameText: TextView = itemView.findViewById(R.id.wardenName)
            private val phoneText: TextView = itemView.findViewById(R.id.wardenPhone)
            private val fabArrow: View = itemView.findViewById(R.id.fabArrow)

            fun bind(warden: Warden) {
                nameText.text = warden.name
                phoneText.text = "Phone No.: ${warden.phoneno}"
                fabArrow.setOnClickListener { onWardenSelected(warden) }
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WardenViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_warden, parent, false)
            return WardenViewHolder(view)
        }

        override fun onBindViewHolder(holder: WardenViewHolder, position: Int) {
            holder.bind(wardens[position])
        }

        override fun getItemCount() = wardens.size
    }

    data class Warden(
        val uid: String = "",
        val name: String = "",
        val phoneno: String = "",
        val role: String = ""
    )

    data class ApprovalRequest(
        val id: String = "",
        val name: String = "",
        val phoneno: String = "",
        val parentPhone: String = "",
        val collegeno: String = "",
        val hostelno: String = "",
        val destination: String = "",
        val leaveTime: String = "", // FIXED: Always include
        val returnTime: String = "", // FIXED: Always include
        val status: String = "pending"
    )

    data class User(
        val name: String = "",
        val phoneno: String = "",
        val parentPhone: String = "",
        val collegeno: String = "",
        val hostelno: String = ""
    )
}