package com.quicknet.mytodo.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.quicknet.mytodo.R
import com.quicknet.mytodo.data.Prefs
import com.quicknet.mytodo.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var todayFragment: TodayFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        if (!Prefs.isOnboarded(this) || !Prefs.isConfigured(this)) {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_today -> showFragment(TodayFragment().also { todayFragment = it }, getString(R.string.title_today))
                R.id.nav_templates -> showFragment(TemplatesFragment(), getString(R.string.title_templates))
                R.id.nav_history -> showFragment(HistoryFragment(), getString(R.string.title_history))
                R.id.nav_manage -> showFragment(ManageFragment(), getString(R.string.title_manage))
            }
            true
        }

        binding.fabAdd.setOnClickListener {
            startActivity(Intent(this, EditTodoActivity::class.java))
        }

        if (savedInstanceState == null) {
            binding.bottomNav.selectedItemId = R.id.nav_today
        }

        handleAlarmIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAlarmIntent(intent)
    }

    private fun handleAlarmIntent(intent: Intent?) {
        val todoId = intent?.getIntExtra("todo_id", -1) ?: -1
        if (todoId == -1) return
        binding.bottomNav.selectedItemId = R.id.nav_today
        binding.fragmentContainer.post {
            val frag = todayFragment
            if (frag != null) {
                val existing = frag.findItemById(todoId)
                if (existing != null) {
                    frag.openPostpone(existing)
                } else {
                    // Not loaded yet (cold start) — ask the fragment to
                    // open it itself the moment its own load() finishes.
                    frag.pendingOpenId = todoId
                    frag.load()
                }
            }
        }
    }

    private fun showFragment(fragment: Fragment, title: String) {
        supportActionBar?.title = title
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
        binding.fabAdd.visibility = if (fragment is TodayFragment) android.view.View.VISIBLE else android.view.View.GONE
    }

    fun refreshToday() {
        todayFragment?.load()
    }
}
