package com.company.swe_project


import com.company.swe_project.BuildConfig

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sendinblue.ApiClient
import sibApi.TransactionalEmailsApi
import sibModel.SendSmtpEmail
import sibModel.SendSmtpEmailSender
import sibModel.SendSmtpEmailTo

class SignUpActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private val db = Firebase.firestore

    private var currentStep = 1

    // UI elements
    private lateinit var stepProgressBar: ProgressBar
    private lateinit var overallProgressBar: ProgressBar
    private lateinit var btnNext: Button
    private lateinit var btnPrevious: Button

    // step layouts
    private lateinit var layoutSection1: LinearLayout
    private lateinit var layoutSection2: LinearLayout
    private lateinit var layoutSection3: ScrollView
    private lateinit var layoutSection4: LinearLayout

    private lateinit var nameEt: EditText
    private lateinit var ageEt: EditText
    private lateinit var emailEt: EditText
    private lateinit var passwordEt: EditText
    private lateinit var confirmPasswordEt: EditText

    private lateinit var otpEt: EditText

    private var generatedOtpCode: String? = null
    private val allCheckBoxes by lazy {
        listOf(
            findViewById<CheckBox>(R.id.cbPeanuts), findViewById<CheckBox>(R.id.cbTreeNuts),
            findViewById<CheckBox>(R.id.cbMilk), findViewById<CheckBox>(R.id.cbFish),
            findViewById<CheckBox>(R.id.cbSoy), findViewById<CheckBox>(R.id.cbEggs),
            findViewById<CheckBox>(R.id.cbShellfish), findViewById<CheckBox>(R.id.cbWheat),
            findViewById<CheckBox>(R.id.cbPollen), findViewById<CheckBox>(R.id.cbPetDander),
            findViewById<CheckBox>(R.id.cbDustMites), findViewById<CheckBox>(R.id.cbMold),
            findViewById<CheckBox>(R.id.cbPenicillin), findViewById<CheckBox>(R.id.cbAspirin),
            findViewById<CheckBox>(R.id.cbIbuprofen)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signup)

        auth = Firebase.auth
        initializeUI()
        updateUIForStep()

        btnNext.setOnClickListener {
            if (isStepValid()) {
                if (currentStep < 4) {
                    if (currentStep == 3) {
                        sendOtpEmail()
                    } else {
                        currentStep++
                        updateUIForStep()
                    }
                } else {
                    handleRegistration()
                }
            }
        }

        btnPrevious.setOnClickListener {
            if (currentStep > 1) {
                currentStep--
                updateUIForStep()
            }
        }
    }

    private fun isStepValid(): Boolean {
        return when (currentStep) {
            1 -> {
                if (nameEt.text.isBlank() || ageEt.text.isBlank()) {
                    toast("Please enter your name and age.")
                    false
                } else true
            }
            2 -> {
                val email = emailEt.text.toString()
                val password = passwordEt.text.toString()
                val confirmPassword = confirmPasswordEt.text.toString()
                if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    toast("Please enter a valid email address.")
                    false
                } else if (password.length < 6) {
                    toast("Password must be at least 6 characters long.")
                    false
                } else if (password != confirmPassword) {
                    toast("Passwords do not match.")
                    false
                } else true
            }
            3 -> true // optional kasi allergies
            4 -> {
                if (otpEt.text.length != 6) {
                    toast("Please enter the 6-digit code.")
                    false
                } else {
                    true
                }
            }
            else -> false
        }
    }

    private fun updateUIForStep() {
        stepProgressBar.progress = currentStep
        layoutSection1.visibility = if (currentStep == 1) View.VISIBLE else View.GONE
        layoutSection2.visibility = if (currentStep == 2) View.VISIBLE else View.GONE
        layoutSection3.visibility = if (currentStep == 3) View.VISIBLE else View.GONE
        layoutSection4.visibility = if (currentStep == 4) View.VISIBLE else View.GONE
        btnPrevious.visibility = if (currentStep > 1) View.VISIBLE else View.INVISIBLE

        when (currentStep) {
            1, 2 -> btnNext.text = "Next"
            3 -> btnNext.text = "Send Verification Code"
            4 -> btnNext.text = "Verify & Register"
        }
    }

    private fun sendOtpEmail() {
        setLoading(true)
        val userEmail = emailEt.text.toString().trim()
        val userName = nameEt.text.toString().trim()
        generatedOtpCode = (100000..999999).random().toString()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val client = ApiClient()
                val apiKey = client.getAuthentication("api-key") as sendinblue.auth.ApiKeyAuth
                apiKey.apiKey = BuildConfig.BREVO_API_KEY
                val apiInstance = TransactionalEmailsApi(client)
                val smtpEmail = SendSmtpEmail().apply {
                    sender = SendSmtpEmailSender().apply {
                        name = "Cart Companion"
                        email = "cherrypogiced@gmail.com"
                    }
                    to = listOf(SendSmtpEmailTo().apply { email = userEmail })
                    subject = "Your Cart Companion Verification Code"
                    htmlContent = "<html><body><h1>Hello $userName,< /h1><p>Your verification code is: <strong>$generatedOtpCode</strong></p></body></html>"
                }

                val result = apiInstance.sendTransacEmail(smtpEmail)
                Log.d("SignUpActivity", "Email sent successfully. Result: $result")

                withContext(Dispatchers.Main) {
                    setLoading(false)
                    toast("Verification code sent to your email.")
                    currentStep++
                    updateUIForStep()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    setLoading(false)
                    toast("Error: Could not send email. Check API Key or Internet.")
                    Log.e("SignUpActivity", "Email sending failed", e)
                }
            }
        }
    }

    private fun handleRegistration() {
        val enteredOtp = otpEt.text.toString().trim()
        if (enteredOtp != generatedOtpCode) {
            toast("Incorrect code. Please try again.")
            return
        }

        setLoading(true)
        val email = emailEt.text.toString().trim()
        val password = passwordEt.text.toString().trim()

        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { authResult ->
                val user = authResult.user
                if (user != null) {
                    Log.d("SignUpActivity", "OTP Verified. Creating user and saving data.")
                    saveUserDataToFirestore(user.uid)
                } else {
                    setLoading(false)
                    toast("Failed to create user. Please try again.")
                }
            }
            .addOnFailureListener { e ->
                setLoading(false)
                toast(e.localizedMessage ?: "Registration failed")
            }
    }

    private fun saveUserDataToFirestore(userId: String) {
        val allergies = getSelectedAllergies()
        val userData = hashMapOf(
            "userId" to userId,
            "name" to nameEt.text.toString().trim(),
            "age" to ageEt.text.toString().trim().toIntOrNull(),
            "email" to emailEt.text.toString().trim(),
            "allergies" to allergies
        )

        db.collection("users").document(userId)
            .set(userData)
            .addOnSuccessListener {
                Log.d("SignUpActivity", "User data successfully saved to Firestore.")
                toast("Registration successful!")
                goToMain()
            }
            .addOnFailureListener { e ->
                setLoading(false)
                Log.e("SignUpActivity", "Error saving user data to Firestore.", e)
                toast("Failed to save user profile. Please try again.")
            }
    }

    private fun goToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun getSelectedAllergies(): Map<String, List<String>> {
        val food = allCheckBoxes.filter { it.text in setOf("Peanuts", "Tree Nuts", "Milk/Dairy", "Fish", "Soy", "Eggs", "Shellfish", "Wheat/Gluten") && it.isChecked }.map { it.text.toString() }
        val env = allCheckBoxes.filter { it.text in setOf("Pollen", "Pet Dander", "Dust Mites", "Mold") && it.isChecked }.map { it.text.toString() }
        val med = allCheckBoxes.filter { it.text in setOf("Penicillin", "Aspirin", "Ibuprofen") && it.isChecked }.map { it.text.toString() }

        return mapOf("food" to food, "environmental" to env, "medication" to med)
    }

    private fun setLoading(isLoading: Boolean) {
        overallProgressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        btnNext.isEnabled = !isLoading
        btnPrevious.isEnabled = !isLoading
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }

    private fun initializeUI() {
        stepProgressBar = findViewById(R.id.stepProgressBar)
        overallProgressBar = findViewById(R.id.signupProgressBar)
        btnNext = findViewById(R.id.btnNext)
        btnPrevious = findViewById(R.id.btnPrevious)

        layoutSection1 = findViewById(R.id.layoutSection1)
        layoutSection2 = findViewById(R.id.layoutSection2)
        layoutSection3 = findViewById(R.id.layoutSection3)
        layoutSection4 = findViewById(R.id.layoutSection4)
        otpEt = findViewById(R.id.etOtpCode)

        nameEt = findViewById(R.id.etName)
        ageEt = findViewById(R.id.etAge)
        emailEt = findViewById(R.id.etSignupEmail)
        passwordEt = findViewById(R.id.etSignupPassword)
        confirmPasswordEt = findViewById(R.id.etConfirmPassword)
    }
}
