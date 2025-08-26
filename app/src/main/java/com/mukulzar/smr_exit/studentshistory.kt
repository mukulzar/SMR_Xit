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
import com.mukulzar.smr_exit.databinding.ActivityStudentshistoryBinding

class studentshistory : AppCompatActivity() {
    private lateinit var binding: ActivityStudentshistoryBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var historyAdapter: StudentHistoryAdapter
    private val historyStudentsList = mutableListOf<HistoryStudent>()
    private lateinit var historyStudentsRef: DatabaseReference
    private var historyListener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        auth = FirebaseAuth.getInstance()
        binding = ActivityStudentshistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        loadStudentHistory()
//        setupBackPressHandler()
    }

    private fun setupToolbar() {
        val toolbar: androidx.appcompat.widget.Toolbar? = findViewById(R.id.historytoolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        val largerOverflowIcon = ContextCompat.getDrawable(this, R.drawable.more_vert)
        toolbar?.overflowIcon = largerOverflowIcon

        val nameTextView = findViewById<TextView>(R.id.livestdtext)
        nameTextView.text = "History"

        val currentUser = auth.currentUser
        if (currentUser != null) {
            val uid = currentUser.uid
            val databaseReference = FirebaseDatabase.getInstance().getReference()
            databaseReference.child("users").child(uid).child("name").get()
                .addOnSuccessListener { snapshot ->
                    val name = snapshot.value.toString()
                    // Keep the title as "History" but you can use the name elsewhere if needed
                }
                .addOnFailureListener {
                    // Handle failure if needed
                }
        }
    }

    private fun setupRecyclerView() {
        binding.stdhistoryRecyclerView.layoutManager = LinearLayoutManager(this)
        historyAdapter = StudentHistoryAdapter(historyStudentsList)
        binding.stdhistoryRecyclerView.adapter = historyAdapter
    }

    private fun loadStudentHistory() {
        historyStudentsRef = FirebaseDatabase.getInstance().getReference("studentsHistory")

        // Remove old listener if exists
        historyListener?.let { historyStudentsRef.removeEventListener(it) }

        historyListener = historyStudentsRef.orderByChild("gatekeeperPermission").equalTo(false)
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    historyStudentsList.clear()
                    for (studentSnap in snapshot.children) {
                        val student = studentSnap.getValue(HistoryStudent::class.java)
                        if (student != null) {
                            historyStudentsList.add(student.copy(key = studentSnap.key ?: ""))
                        }
                    }
                    // Sort by entry time (most recent first)
                    historyStudentsList.sortByDescending { it.entryTime }
                    historyAdapter.notifyDataSetChanged()

                    if (historyStudentsList.isEmpty()) {
                        Toast.makeText(this@studentshistory, "No history available", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Toast.makeText(this@studentshistory, "Failed to load history", Toast.LENGTH_SHORT).show()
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
//                    backToast = Toast.makeText(this@studentshistory, "Press back again to exit", Toast.LENGTH_SHORT)
//                    backToast.show()
//                    backPressedTime = System.currentTimeMillis()
//                }
//            }
//        })
//    }

//    override fun onCreateOptionsMenu(menu: Menu): Boolean {
//        menuInflater.inflate(R.menu.stdhistory_menu, menu)
//        return true
//    }
//
//    override fun onOptionsItemSelected(item: MenuItem): Boolean {
//        when (item.itemId) {
//            R.id.qrscanningg -> {
//                val intent = Intent(this, QRScanningGatekeeper::class.java)
//                startActivity(intent)
//                return true
//            }
//        }
//        return super.onOptionsItemSelected(item)
//    }
//
//    override fun onDestroy() {
//        super.onDestroy()
//        historyListener?.let { historyStudentsRef.removeEventListener(it) }
//    }

    // Data class for history students
    data class HistoryStudent(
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
        val entryTime: String = "",
        val gatekeeperPermission: Boolean = false,
        val wardenUid: String = "",
        val status: String = ""
    )

    // Adapter for history students
    inner class StudentHistoryAdapter(
        private val students: List<HistoryStudent>
    ) : RecyclerView.Adapter<StudentHistoryAdapter.HistoryStudentViewHolder>() {

        inner class HistoryStudentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val studentName: TextView = itemView.findViewById(R.id.studentName)
            private val studentPhoneText: TextView = itemView.findViewById(R.id.studentPhoneNo)
            private val parentPhoneText: TextView = itemView.findViewById(R.id.parentPhoneNo)
            private val collegeYearText: TextView = itemView.findViewById(R.id.collegeYear)
            private val roomNo: TextView = itemView.findViewById(R.id.roomNo)
            private val destinationText: TextView = itemView.findViewById(R.id.destination)
            private val timeText: TextView = itemView.findViewById(R.id.timeText)

            fun bind(student: HistoryStudent) {
                studentName.text = student.name
                studentPhoneText.text = "Phone No.: ${student.phoneno}"
                parentPhoneText.text = "Parent Phone: ${student.parentPhone}"
                collegeYearText.text = "College Year: ${student.collegeno}"
                roomNo.text = "Room No.: ${student.hostelno}"
                destinationText.text = "Destination: ${student.destination}"
                timeText.text = "Exited at: ${student.exitTime}\nReturned at: ${student.entryTime}"
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryStudentViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_historystd, parent, false)
            return HistoryStudentViewHolder(view)
        }

        override fun onBindViewHolder(holder: HistoryStudentViewHolder, position: Int) {
            holder.bind(students[position])
        }

        override fun getItemCount() = students.size
    }
}