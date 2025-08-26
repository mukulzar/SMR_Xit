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
import com.mukulzar.smr_exit.databinding.ActivityLiveHistoryBinding

class LiveHistory : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var binding: ActivityLiveHistoryBinding
    private lateinit var liveStudentsAdapter: LiveStudentsAdapter
    private val liveStudentsList = mutableListOf<LiveStudent>()
    private lateinit var liveStudentsRef: DatabaseReference
    private var studentsListener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        auth = FirebaseAuth.getInstance()
        binding = ActivityLiveHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        loadLiveStudents()
//        setupBackPressHandler()
    }

    private fun setupToolbar() {
        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.historytoolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        toolbar?.overflowIcon = ContextCompat.getDrawable(this, R.drawable.more_vert)

        val nameTextView = findViewById<TextView>(R.id.livestdtext)
        nameTextView.text = "Live Students"

        val currentUser = auth.currentUser
        if (currentUser != null) {
            val uid = currentUser.uid
            val databaseReference = FirebaseDatabase.getInstance().getReference()
            databaseReference.child("users").child(uid).child("name").get()
                .addOnSuccessListener { snapshot ->
                    val name = snapshot.getValue(String::class.java)
                    // Keep the title as "Live Students" but you can use the name elsewhere if needed
                }
                .addOnFailureListener {
                    // Handle failure if needed
                }
        }
    }

    private fun setupRecyclerView() {
        binding.stdhistoryRecyclerView.layoutManager = LinearLayoutManager(this)
        liveStudentsAdapter = LiveStudentsAdapter(liveStudentsList)
        binding.stdhistoryRecyclerView.adapter = liveStudentsAdapter
    }

    private fun loadLiveStudents() {
        liveStudentsRef = FirebaseDatabase.getInstance().getReference("liveStudents")

        // Remove old listener if exists
        studentsListener?.let { liveStudentsRef.removeEventListener(it) }

        studentsListener = liveStudentsRef.orderByChild("gatekeeperPermission").equalTo(true)
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    liveStudentsList.clear()
                    for (studentSnap in snapshot.children) {
                        val student = studentSnap.getValue(LiveStudent::class.java)
                        if (student != null) {
                            liveStudentsList.add(student.copy(key = studentSnap.key ?: ""))
                        }
                    }
                    liveStudentsAdapter.notifyDataSetChanged()

                    // Update UI based on list size
                    if (liveStudentsList.isEmpty()) {
                        // You can show an empty state message here if needed
                        Toast.makeText(this@LiveHistory, "No students currently outside", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Toast.makeText(this@LiveHistory, "Failed to load live students", Toast.LENGTH_SHORT).show()
                }
            })
    }

//    private fun setupBackPressHandler() {
//        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
//            private var backPressedTime: Long = 0
//            private lateinit var backToast: Toast
//
//            override fun handleOnBackPressed() {
//                if (backPressedTime + 2000 > System.currentTimeMillis()) {
//                    backToast.cancel()
//                    finishAffinity()
//                } else {
//                    backToast = Toast.makeText(this@LiveHistory, "Press back again to exit", Toast.LENGTH_SHORT)
//                    backToast.show()
//                    backPressedTime = System.currentTimeMillis()
//                }
//            }
//        })
//    }

//    override fun onCreateOptionsMenu(menu: Menu): Boolean {
//        menuInflater.inflate(R.menu.gatekepper_menu, menu)
//        return true
//    }
//
//    override fun onOptionsItemSelected(item: MenuItem): Boolean {
//        when (item.itemId) {
//            R.id.out_student -> {
//                // Already on live students page
//                return true
//            }
//            R.id.history -> {
//                val intent = Intent(this, studentshistory::class.java)
//                startActivity(intent)
//                return true
//            }
//            R.id.logoutme -> {
//                FirebaseAuth.getInstance().signOut()
//                val intent = Intent(this, LandingPage::class.java)
//                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
//                startActivity(intent)
//                finish()
//                return true
//            }
//        }
//        return super.onOptionsItemSelected(item)
//    }

    override fun onDestroy() {
        super.onDestroy()
        studentsListener?.let { liveStudentsRef.removeEventListener(it) }
    }

    // Data class for live students
    data class LiveStudent(
        val key: String = "",
        val id: String = "",
        val name: String = "",
        val phoneno: String = "",
        val parentPhone: String = "",
        val collegeno: String = "",
        val hostelno: String = "",
        val destination: String = "",
//        val leaveTime: String = "",
//        val returnTime: String = "",
        val exitTime: String = "",
        val gatekeeperPermission: Boolean = false,
        val wardenUid: String = "",
        val status: String = ""
    )

    // Adapter for live students
    inner class LiveStudentsAdapter(
        private val students: List<LiveStudent>
    ) : RecyclerView.Adapter<LiveStudentsAdapter.LiveStudentViewHolder>() {

        inner class LiveStudentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val studentName: TextView = itemView.findViewById(R.id.studentName)
            private val studentPhoneText: TextView = itemView.findViewById(R.id.studentPhoneNo)
            private val parentPhoneText: TextView = itemView.findViewById(R.id.parentPhoneNo)
            private val collegeYearText: TextView = itemView.findViewById(R.id.collegeYear)
            private val roomNo: TextView = itemView.findViewById(R.id.roomNo)
            private val destinationText: TextView = itemView.findViewById(R.id.destination)
            private val timeText: TextView = itemView.findViewById(R.id.timeText)

            fun bind(student: LiveStudent) {
                studentName.text = student.name
                studentPhoneText.text = "Phone No.: ${student.phoneno}"
                parentPhoneText.text = "Parent Phone: ${student.parentPhone}"
                collegeYearText.text = "College Year: ${student.collegeno}"
                roomNo.text = "Room No.: ${student.hostelno}"
                destinationText.text = "Destination: ${student.destination}"
                timeText.text = "Exited at: ${student.exitTime}"
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LiveStudentViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_livehistory, parent, false)
            return LiveStudentViewHolder(view)
        }

        override fun onBindViewHolder(holder: LiveStudentViewHolder, position: Int) {
            holder.bind(students[position])
        }

        override fun getItemCount() = students.size
    }
}