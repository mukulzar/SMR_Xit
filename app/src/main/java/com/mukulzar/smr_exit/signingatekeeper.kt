package com.mukulzar.smr_exit

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.Window
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.mukulzar.smr_exit.databinding.ActivityQrscanningGatekeeperBinding
import com.mukulzar.smr_exit.databinding.ActivitySigningatekeeperBinding

class signingatekeeper : AppCompatActivity() {

    private val binding by lazy {
        ActivitySigningatekeeperBinding.inflate(layoutInflater)
    }
    private lateinit var auth: FirebaseAuth
    private lateinit var databaseReference: DatabaseReference

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        auth = FirebaseAuth.getInstance()
        databaseReference = FirebaseDatabase.getInstance().reference
        setContentView(binding.root)


        binding.signingate.setOnClickListener {
            val email = binding.enteremail.text.toString()
            val password = binding.enterpassword.text.toString()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
            }else{
                auth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this) { task ->
                        if(task.isSuccessful){
                            val uid = auth.currentUser!!.uid
                            databaseReference.child("users").child(uid).child("role").get()
                                .addOnSuccessListener { snapshot ->
                                    val role = snapshot.getValue(String::class.java)
                                    if(role == "gatekeeper"){
                                        Toast.makeText(this, "Login Successful", Toast.LENGTH_SHORT).show()
                                        val intent = Intent(this, QRScanningGatekeeper::class.java)
                                        startActivity(intent)
                                        finish()
                                    }else{
                                        Toast.makeText(this, "This is not a gatekeeper account.", Toast.LENGTH_SHORT).show()
                                        auth.signOut()
                                    }
                                }
                                .addOnFailureListener {
                                    Toast.makeText(this, "Failed to verify user role.", Toast.LENGTH_SHORT).show()
                                    auth.signOut()
                                }
                        }else{
                            Toast.makeText(this, "Login Failed: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                        }
                        }
            }
        }
    }
}