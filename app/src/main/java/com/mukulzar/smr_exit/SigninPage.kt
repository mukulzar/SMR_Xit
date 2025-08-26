package com.mukulzar.smr_exit

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableString
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import com.google.firebase.database.DatabaseReference
import android.text.style.ClickableSpan
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.mukulzar.smr_exit.databinding.ActivitySigninPageBinding

class SigninPage : AppCompatActivity() {

    private val binding by lazy {
        ActivitySigninPageBinding.inflate(layoutInflater)
    }

    private lateinit var databaseReference: DatabaseReference
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        databaseReference = FirebaseDatabase.getInstance().reference

        supportActionBar?.hide()
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

//        val textView = findViewById<TextView>(R.id.wannaregister)
//        val text = getString(R.string.wannaregister)
//        val spannableString = SpannableString(text)

//        val clickablePart = "Register"
//        val startIndex = text.indexOf(clickablePart)
//        val endIndex = startIndex + clickablePart.length
//
//        val clickableSpan = object : ClickableSpan() {
//            override fun onClick(widget: View) {
//                val intent = Intent(this@SigninPage, RegistrationPage::class.java)
//                startActivity(intent)
//            }
//
//            override fun updateDrawState(ds: TextPaint) {
//                super.updateDrawState(ds)
//                ds.color = Color.YELLOW
//                ds.isUnderlineText = true
//            }
//        }
//        spannableString.setSpan(clickableSpan, startIndex, endIndex, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE)
//
//        textView.text = spannableString
//        textView.movementMethod = LinkMovementMethod.getInstance()
//        textView.highlightColor = Color.TRANSPARENT

        val currentUser = FirebaseAuth.getInstance().currentUser
        if(currentUser!=null){
            val intent = Intent(this, WardenSelectionPage::class.java)
            startActivity(intent)
            finish()
        }else{
            Toast.makeText(this, "Please Login", Toast.LENGTH_SHORT).show()
        }


        binding.signingate.setOnClickListener {
            val username = binding.enteremail.text.toString()
            val password = binding.enterpassword.text.toString()

            if (username.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please fill all the fields", Toast.LENGTH_SHORT).show()
            } else {
                auth.signInWithEmailAndPassword(username, password)
                    .addOnCompleteListener(this) { task ->
                        if (task.isSuccessful) {
                            val uid = auth.currentUser!!.uid
                            databaseReference.child("users").child(uid).child("role").get()
                                .addOnSuccessListener { snapshot ->
                                    val role = snapshot.getValue(String::class.java)
                                    if (role == "student") {
                                        val intent = Intent(this, WardenSelectionPage::class.java)
                                        startActivity(intent)
                                        finish()
                                    } else {
                                        Toast.makeText(this, "This is not a student account.", Toast.LENGTH_SHORT).show()
                                        auth.signOut()
                                    }
                                }
                                .addOnFailureListener {
                                    Toast.makeText(this, "Could not verify user role.", Toast.LENGTH_SHORT).show()
                                    auth.signOut()
                                }
                        } else {
                            Toast.makeText(this, "Login Failed: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                        }
                    }

            }
        }
    }
}