package com.quicknet.mytodo.ui

import android.app.Dialog
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.quicknet.mytodo.data.TodoRepository
import com.quicknet.mytodo.databinding.DialogPostponeBinding
import com.quicknet.mytodo.util.DateTimeUtils
import kotlinx.coroutines.launch
import java.util.Calendar

class PostponeDialogFragment : DialogFragment() {

    private var _binding: DialogPostponeBinding? = null
    private val binding get() = _binding!!
    private var pickedDate: String = ""
    private var pickedTime: String = ""

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogPostponeBinding.inflate(layoutInflater)
        val todoId = requireArguments().getInt(ARG_ID)
        val existingComment = requireArguments().getString(ARG_COMMENT) ?: ""
        val existingTime = requireArguments().getString(ARG_TIME) ?: ""

        pickedDate = DateTimeUtils.plusDaysIso(DateTimeUtils.todayIso(), 1)
        pickedTime = existingTime
        binding.comment.setText(existingComment)
        updateButtons()

        binding.btnPickDate.setOnClickListener {
            val picker = MaterialDatePicker.Builder.datePicker().build()
            picker.addOnPositiveButtonClickListener { millis ->
                val cal = Calendar.getInstance()
                cal.timeInMillis = millis
                pickedDate = DateTimeUtils.isoDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
                updateButtons()
            }
            picker.show(parentFragmentManager, "date")
        }

        binding.btnPickTime.setOnClickListener {
            val picker = MaterialTimePicker.Builder().setTimeFormat(TimeFormat.CLOCK_12H).build()
            picker.addOnPositiveButtonClickListener {
                pickedTime = String.format("%02d:%02d:00", picker.hour, picker.minute)
                updateButtons()
            }
            picker.show(parentFragmentManager, "time")
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val repo = TodoRepository(requireContext())
            val comment = binding.comment.text.toString().trim()
            lifecycleScope.launch {
                repo.postpone(todoId, pickedDate, pickedTime, comment)
                (parentFragment as? TodayFragment)?.refreshAfterPostpone()
                    ?: (activity as? MainActivity)?.refreshToday()
                dismiss()
            }
        }

        return com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setView(binding.root)
            .create()
    }

    private fun updateButtons() {
        binding.btnPickDate.text = "${getString(com.quicknet.mytodo.R.string.label_date)}: $pickedDate"
        binding.btnPickTime.text = "${getString(com.quicknet.mytodo.R.string.label_time)}: " +
            (if (pickedTime.isEmpty()) "—" else DateTimeUtils.formatTime12(pickedTime))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_ID = "id"
        private const val ARG_COMMENT = "comment"
        private const val ARG_TIME = "time"

        fun newInstance(item: com.quicknet.mytodo.data.TodoDto): PostponeDialogFragment {
            val f = PostponeDialogFragment()
            f.arguments = Bundle().apply {
                putInt(ARG_ID, item.id)
                putString(ARG_COMMENT, item.comment ?: "")
                putString(ARG_TIME, item.time ?: "")
            }
            return f
        }
    }
}
