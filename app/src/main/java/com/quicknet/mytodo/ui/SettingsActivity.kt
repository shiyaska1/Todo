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
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.quicknet.mytodo.alarm.AlarmScheduler
import com.quicknet.mytodo.data.Prefs
import com.quicknet.mytodo.databinding.ActivitySettingsBinding
import com.quicknet.mytodo.service.SyncWorker
import com.quicknet.mytodo.service.TodoForegroundService
import com.quicknet.mytodo.util.BatteryOptimizationHelper
import kotlinx.coroutines.launch

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        title = getString(com.quicknet.mytodo.R.string.title_settings)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        binding.editServerUrl.setText(Prefs.getServerRootUrl(this))
        binding.switchForegroundService.isChecked = Prefs.isForegroundServiceEnabled(this)

        binding.btnSaveUrl.setOnClickListener {
            val url = binding.editServerUrl.text?.toString()?.trim().orEmpty()
            if (url.isEmpty()) {
                binding.serverUrlLayout.error = "Please enter your server address."
                return@setOnClickListener
            }
            binding.serverUrlLayout.error = null
            Prefs.setServerRootUrl(this, url)
            Toast.makeText(this, "Saved.", Toast.LENGTH_SHORT).show()
            lifecycleScope.launch { AlarmScheduler.syncAndScheduleAll(this@SettingsActivity) }
        }

        binding.switchForegroundService.setOnCheckedChangeListener { _, checked ->
            Prefs.setForegroundServiceEnabled(this, checked)
            if (checked) {
                TodoForegroundService.startIfEnabled(this)
            } else {
                TodoForegroundService.stop(this)
            }
        }

        binding.btnBattery.setOnClickListener { requestBatteryExemption() }
        binding.btnNotif.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        binding.btnExactAlarm.setOnClickListener { requestExactAlarmPermission() }

        SyncWorker.schedule(this)
    }

    private val notifPermissionLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
            refreshButtonStates()
        }

    override fun onResume() {
        super.onResume()
        refreshButtonStates()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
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
        } else {
            binding.btnNotif.visibility = android.view.View.GONE
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val exactOk = am.canScheduleExactAlarms()
            binding.btnExactAlarm.text = if (exactOk) "✓ Allowed" else getString(com.quicknet.mytodo.R.string.perm_exact_alarm_action)
            binding.btnExactAlarm.isEnabled = !exactOk
        } else {
            binding.btnExactAlarm.visibility = android.view.View.GONE
        }
    }
}
