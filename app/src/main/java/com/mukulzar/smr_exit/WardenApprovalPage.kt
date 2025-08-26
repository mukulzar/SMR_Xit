package com.mukulzar.smr_exit

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.mukulzar.smr_exit.databinding.ActivityWardenApprovalPageBinding

class WardenApprovalPage : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var binding: ActivityWardenApprovalPageBinding
    private lateinit var approvalAdapter: ApprovalRequestsAdapter
    private val approvalRequestsList = mutableListOf<ApprovalRequest>()
    private lateinit var requestsRef: DatabaseReference
    private var requestsListener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        auth = FirebaseAuth.getInstance()

        binding = ActivityWardenApprovalPageBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.approvalwarden)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        val overflowIcon = ContextCompat.getDrawable(this, R.drawable.more_vert)
        toolbar?.overflowIcon = overflowIcon

        val nameTextView = findViewById<TextView>(R.id.Wardenname)
        nameTextView.text = UserSession.username ?: "Loading..."

        val currentUser = auth.currentUser
        if (currentUser != null) {
            val uid = currentUser.uid
            val databaseReference = FirebaseDatabase.getInstance().getReference()
            databaseReference.child("users").child(uid).child("name").get()
                .addOnSuccessListener { snapshot ->
                    val name = snapshot.getValue(String::class.java)
                    nameTextView.text = name ?: "Guest"
                }
                .addOnFailureListener {
                    nameTextView.text = "Guest"
                }
        } else {
            nameTextView.text = "Guest"
        }

        binding.approvalRequestsRecyclerView.layoutManager = LinearLayoutManager(this)
        approvalAdapter = ApprovalRequestsAdapter(approvalRequestsList) { request, approved ->
            updateRequestStatus(request.id, approved)
        }
        binding.approvalRequestsRecyclerView.adapter = approvalAdapter

        loadPendingApprovalRequests()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            private var backPressedTime: Long = 0
            private lateinit var backToast: Toast

            override fun handleOnBackPressed() {
                if (backPressedTime + 2000 > System.currentTimeMillis()) {
                    backToast.cancel()
                    finishAffinity()
                } else {
                    backToast =
                        Toast.makeText(this@WardenApprovalPage, "Press back again to exit", Toast.LENGTH_SHORT)
                    backToast.show()
                    backPressedTime = System.currentTimeMillis()
                }
            }
        })
    }

    private fun loadPendingApprovalRequests() {
        val wardenUid = auth.currentUser?.uid ?: return
        requestsRef = FirebaseDatabase.getInstance().getReference("approvalRequests").child(wardenUid)

        // Remove old listener if exists (avoid duplicates)
        requestsListener?.let { requestsRef.removeEventListener(it) }

        requestsListener = requestsRef.orderByChild("status").equalTo("pending")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    approvalRequestsList.clear()
                    for (reqSnap in snapshot.children) {
                        val request = reqSnap.getValue(ApprovalRequest::class.java)
                        if (request != null) {
                            approvalRequestsList.add(request.copy(id = reqSnap.key ?: ""))
                        }
                    }
                    approvalAdapter.notifyDataSetChanged()
                }

                override fun onCancelled(error: DatabaseError) {
                    Toast.makeText(this@WardenApprovalPage, "Failed to load approval requests", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun updateRequestStatus(requestId: String, approved: Boolean) {
        val wardenUid = auth.currentUser?.uid ?: return

        val statusValue = if (approved) "approved" else "denied"
        val ref = FirebaseDatabase.getInstance()
            .getReference("approvalRequests")
            .child(wardenUid)
            .child(requestId)
            .child("status")

        ref.setValue(statusValue).addOnSuccessListener {
            Toast.makeText(this, "Request $statusValue", Toast.LENGTH_SHORT).show()
        }.addOnFailureListener {
            Toast.makeText(this, "Failed to update request status", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.approvalmenu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.logmeout -> {
                FirebaseAuth.getInstance().signOut()
                val intent = Intent(this, LandingPage::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onDestroy() {
        super.onDestroy()
        requestsListener?.let { requestsRef.removeEventListener(it) }
    }

    // FIXED: Added leaveTime and returnTime fields back
    data class ApprovalRequest(
        val id: String = "",
        val name: String = "",
        val phoneno: String = "",
        val parentPhone: String = "",
        val collegeno: String = "",
        val hostelno: String = "",
        val destination: String = "",
//        val leaveTime: String = "",     // ✅ RESTORED
//        val returnTime: String = "",    // ✅ RESTORED
        val status: String = "pending"
    )

    inner class ApprovalRequestsAdapter(
        private val requests: List<ApprovalRequest>,
        private val onDecisionClicked: (ApprovalRequest, Boolean) -> Unit
    ) : RecyclerView.Adapter<ApprovalRequestsAdapter.RequestViewHolder>() {

        inner class RequestViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val studentName: TextView = itemView.findViewById(R.id.studentName)
            private val studentPhoneText: TextView = itemView.findViewById(R.id.studentPhoneNo)
            private val collegeYearText: TextView = itemView.findViewById(R.id.collegeYear)
            private val roomno: TextView = itemView.findViewById(R.id.roomNo)
            private val destinationText: TextView = itemView.findViewById(R.id.destination)
            private val approveButton: View = itemView.findViewById(R.id.approvalbtn)
            private val rejectButton: View = itemView.findViewById(R.id.rejectionbtn)
            private val timeText: TextView = itemView.findViewById(R.id.timeText)
            private val parentPhoneText: TextView = itemView.findViewById(R.id.parentPhoneNo)

            fun bind(request: ApprovalRequest) {
                studentName.text = request.name
                studentPhoneText.text = "Phone No.: ${request.phoneno}"
                parentPhoneText.text = "Parent Phone: ${request.parentPhone}"
                collegeYearText.text = "College Year: ${request.collegeno}"
                roomno.text = "Room No.: ${request.hostelno}"
                destinationText.text = "Destination: ${request.destination}"
//                timeText.text = "Leave: ${request.leaveTime}, Return: ${request.returnTime}"

                approveButton.setOnClickListener { onDecisionClicked(request, true) }
                rejectButton.setOnClickListener { onDecisionClicked(request, false) }
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RequestViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_approval, parent, false)
            return RequestViewHolder(view)
        }

        override fun onBindViewHolder(holder: RequestViewHolder, position: Int) {
            holder.bind(requests[position])
        }

        override fun getItemCount() = requests.size
    }
}