package com.quicknet.mytodo.ui

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.quicknet.mytodo.data.Prefs
import com.quicknet.mytodo.databinding.ActivityOnboardingBinding
import com.quicknet.mytodo.util.BatteryOptimizationHelper

/**
 * First-run setup: where the PHP backend lives, plus the three permission
 * requests the user explicitly asked for ("while install ask permission
 * battery full") so reminders are not throttled or killed in the background.
 * Each is the OS's own dialog — this screen only launches them and reflects
 * their state back; it never pretends to grant a permission itself.
 */
class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding

    private val notifPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshButtonStates()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.editServerUrl.setText(Prefs.getServerRootUrl(this))

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            binding.sectionNotif.visibility = android.view.View.GONE
            binding.bodyNotif.visibility = android.view.View.GONE
            binding.btnNotif.visibility = android.view.View.GONE
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            binding.sectionExactAlarm.visibility = android.view.View.GONE
            binding.bodyExactAlarm.visibility = android.view.View.GONE
            binding.btnExactAlarm.visibility = android.view.View.GONE
        }

        binding.btnBattery.setOnClickListener { requestBatteryExemption() }
        binding.btnNotif.setOnClickListener { requestNotificationPermission() }
        binding.btnExactAlarm.setOnClickListener { requestExactAlarmPermission() }

        binding.btnContinue.setOnClickListener { finishOnboarding() }
        binding.btnSkip.setOnClickListener { finishOnboarding() }
    }

    override fun onResume() {
        super.onResume()
        refreshButtonStates()
    }

    private fun requestBatteryExemption() {
        if (BatteryOptimizationHelper.isIgnoringBatteryOptimizations(this)) {
            Toast.makeText(this, "Already allowed.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(BatteryOptimizationHelper.requestIgnoreBatteryOptimizationsIntent(this))
        } catch (e: Exception) {
            try {
                startActivity(BatteryOptimizationHelper.batteryOptimizationSettingsIntent())
            } catch (e2: Exception) {
                Toast.makeText(this, "Couldn't open battery settings on this device.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @SuppressLint("InlinedApi")
    private fun requestExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:$packageName")
                    }
                )
            } catch (e: Exception) {
                Toast.makeText(this, "Couldn't open the exact alarm settings on this device.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun refreshButtonStates() {
        val batteryOk = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(this)
        binding.btnBattery.text = if (batteryOk) "✓ Allowed" else getString(com.quicknet.mytodo.R.string.perm_battery_action)
        binding.btnBattery.isEnabled = !batteryOk

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifOk = androidx.core.content.ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            binding.btnNotif.text = if (notifOk) "✓ Allowed" else getString(com.quicknet.mytodo.R.string.perm_notif_action)
            binding.btnNotif.isEnabled = !notifOk
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val exactOk = am.canScheduleExactAlarms()
            binding.btnExactAlarm.text = if (exactOk) "✓ Allowed" else getString(com.quicknet.mytodo.R.string.perm_exact_alarm_action)
            binding.btnExactAlarm.isEnabled = !exactOk
        }
    }

    private fun finishOnboarding() {
        val url = binding.editServerUrl.text?.toString()?.trim().orEmpty()
        if (url.isEmpty()) {
            binding.serverUrlLayout.error = "Please enter your server address first."
            return
        }
        binding.serverUrlLayout.error = null
        Prefs.setServerRootUrl(this, url)
        Prefs.setOnboarded(this, true)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
