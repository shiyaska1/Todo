package com.quicknet.mytodo.ui

import android.app.Dialog
import android.os.Bundle
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.datepicker.MaterialDatePicker
import com.quicknet.mytodo.data.CopyTemplatesBody
import com.quicknet.mytodo.data.TodoRepository
import com.quicknet.mytodo.databinding.DialogCopyScopeBinding
import com.quicknet.mytodo.util.DateTimeUtils
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * "Copy selected common to-dos to…" — covers the day/week/month/year
 * scopes the user asked for ("entire month, or entire year option
 * needed... how many calendar coming, which, which, which is I copy").
 * All four scopes are derived from one picked calendar date, which keeps
 * the UI to a single date-picker rather than four different pickers.
 */
class CopyScopeDialogFragment : DialogFragment() {

    private var _binding: DialogCopyScopeBinding? = null
    private val binding get() = _binding!!
    private var pickedDate: String = DateTimeUtils.todayIso()

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogCopyScopeBinding.inflate(layoutInflater)
        val ids = requireArguments().getIntArray(ARG_IDS)?.toList().orEmpty()
        updateDateText()

        binding.btnPickDate.setOnClickListener {
            val picker = MaterialDatePicker.Builder.datePicker().build()
            picker.addOnPositiveButtonClickListener { millis ->
                val cal = Calendar.getInstance()
                cal.timeInMillis = millis
                pickedDate = DateTimeUtils.isoDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
                updateDateText()
            }
            picker.show(parentFragmentManager, "date")
        }

        binding.btnScopeDay.setOnClickListener { doCopy(ids, CopyTemplatesBody(ids = ids, scope = "day", date = pickedDate)) }
        binding.btnScopeWeek.setOnClickListener { doCopy(ids, CopyTemplatesBody(ids = ids, scope = "week", date = pickedDate)) }
        binding.btnScopeMonth.setOnClickListener {
            val cal = isoToCalendar(pickedDate)
            doCopy(ids, CopyTemplatesBody(ids = ids, scope = "month", year = cal.get(Calendar.YEAR), month = cal.get(Calendar.MONTH) + 1))
        }
        binding.btnScopeYear.setOnClickListener {
            val cal = isoToCalendar(pickedDate)
            doCopy(ids, CopyTemplatesBody(ids = ids, scope = "year", year = cal.get(Calendar.YEAR)))
        }
        binding.btnCancel.setOnClickListener { dismiss() }

        return com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setView(binding.root)
            .create()
    }

    private fun isoToCalendar(iso: String): Calendar {
        val parts = iso.split("-")
        val cal = Calendar.getInstance()
        if (parts.size == 3) {
            cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        }
        return cal
    }

    private fun updateDateText() {
        binding.txtPickedDate.text = "Date: $pickedDate"
    }

    private fun doCopy(ids: List<Int>, body: CopyTemplatesBody) {
        if (ids.isEmpty()) {
            Toast.makeText(requireContext(), "Select at least one common to-do first.", Toast.LENGTH_SHORT).show()
            return
        }
        val repo = TodoRepository(requireContext())
        lifecycleScope.launch {
            repo.copyTemplates(ids, body).onSuccess { result ->
                Toast.makeText(requireContext(), "Copied to ${result.created} day(s).", Toast.LENGTH_SHORT).show()
                (parentFragment as? TemplatesFragment)?.clearSelection()
                dismiss()
            }.onFailure {
                Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_IDS = "ids"

        fun newInstance(ids: List<Int>): CopyScopeDialogFragment {
            val f = CopyScopeDialogFragment()
            f.arguments = Bundle().apply { putIntArray(ARG_IDS, ids.toIntArray()) }
            return f
        }
    }
}
