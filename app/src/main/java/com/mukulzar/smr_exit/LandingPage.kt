package com.mukulzar.smr_exit

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.widget.Button
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.mukulzar.smr_exit.databinding.LandingPageBinding

class LandingPage : AppCompatActivity() {

    private lateinit var binding: LandingPageBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        val splashScreen = installSplashScreen()

        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()

        enableEdgeToEdge()

        var isLoadingFinished = false
        splashScreen.setKeepOnScreenCondition { !isLoadingFinished }

        binding = LandingPageBinding.inflate(layoutInflater)
        setContentView(binding.root)

        checkUserAndNavigate {
            isLoadingFinished = true
        }

        binding.gotostudent.setOnClickListener {
            startActivity(Intent(this, SigninPage::class.java))
        }

        binding.gotowarden.setOnClickListener {
            startActivity(Intent(this, signinwarden::class.java))
        }

        binding.gotogatekeeper.setOnClickListener {
            startActivity(Intent(this, signingatekeeper::class.java))
        }
    }

    private fun checkUserAndNavigate(onComplete: () -> Unit) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            onComplete()
            return
        }

        val uid = currentUser.uid
        val databaseReference = FirebaseDatabase.getInstance().reference

        databaseReference.child("users").child(uid).child("role").get()
            .addOnSuccessListener { snapshot ->
                val role = snapshot.getValue(String::class.java)
                when (role) {
                    "student" -> navigateTo(WardenSelectionPage::class.java)
                    "warden" -> navigateTo(WardenApprovalPage::class.java)
                    "gatekeeper" -> navigateTo(QRScanningGatekeeper::class.java)
                    else -> onComplete()
                }
            }
            .addOnFailureListener {
                onComplete()
            }
    }

    private fun navigateTo(target: Class<*>) {
        startActivity(Intent(this, target))
        finish()
    }
}
