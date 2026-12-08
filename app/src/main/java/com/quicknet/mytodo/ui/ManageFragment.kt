package com.quicknet.mytodo.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.quicknet.mytodo.data.TodoRepository
import com.quicknet.mytodo.databinding.FragmentManageBinding
import com.quicknet.mytodo.util.DateTimeUtils
import kotlinx.coroutines.launch
import java.util.Calendar

/** Delete scoped by day/week/month/year/everything — "entire week option needed... or entire the database option needed". */
class ManageFragment : Fragment() {

    private var _binding: FragmentManageBinding? = null
    private val binding get() = _binding!!
    private lateinit var repo: TodoRepository
    private var pickedDate: String = DateTimeUtils.todayIso()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentManageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = TodoRepository(requireContext())
        updateDateButton()

        binding.btnPickDate.setOnClickListener {
            val picker = MaterialDatePicker.Builder.datePicker().build()
            picker.addOnPositiveButtonClickListener { millis ->
                val cal = Calendar.getInstance()
                cal.timeInMillis = millis
                pickedDate = DateTimeUtils.isoDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
                updateDateButton()
            }
            picker.show(parentFragmentManager, "date")
        }

        binding.btnDeleteDay.setOnClickListener {
            confirm("Delete everything on $pickedDate?") { repo.deleteDay(pickedDate) }
        }
        binding.btnDeleteWeek.setOnClickListener {
            confirm("Delete the whole week containing $pickedDate?") { repo.deleteWeek(pickedDate) }
        }
        binding.btnDeleteMonth.setOnClickListener {
            val cal = isoToCalendar(pickedDate)
            confirm("Delete the whole month of ${cal.get(Calendar.MONTH) + 1}/${cal.get(Calendar.YEAR)}?") {
                repo.deleteMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
            }
        }
        binding.btnDeleteYear.setOnClickListener {
            val cal = isoToCalendar(pickedDate)
            confirm("Delete the whole year ${cal.get(Calendar.YEAR)}?") { repo.deleteYear(cal.get(Calendar.YEAR)) }
        }
        binding.btnDeleteAll.setOnClickListener {
            confirm("Delete EVERYTHING — every to-do and common to-do, in every day/week/month/year? This cannot be undone.") { repo.deleteAll() }
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(requireContext(), SettingsActivity::class.java))
        }
    }

    private fun isoToCalendar(iso: String): Calendar {
        val parts = iso.split("-")
        val cal = Calendar.getInstance()
        if (parts.size == 3) cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        return cal
    }

    private fun updateDateButton() {
        binding.btnPickDate.text = "Date: $pickedDate"
    }

    private fun confirm(message: String, action: suspend () -> Result<Unit>) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Are you sure?")
            .setMessage(message)
            .setPositiveButton(com.quicknet.mytodo.R.string.do_delete) { _, _ ->
                lifecycleScope.launch {
                    action().onSuccess {
                        Toast.makeText(requireContext(), "Deleted.", Toast.LENGTH_SHORT).show()
                        (activity as? MainActivity)?.refreshToday()
                    }.onFailure {
                        Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton(com.quicknet.mytodo.R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
