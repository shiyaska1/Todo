package com.quicknet.mytodo.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.datepicker.MaterialDatePicker
import com.quicknet.mytodo.data.TodoDto
import com.quicknet.mytodo.data.TodoRepository
import com.quicknet.mytodo.databinding.FragmentHistoryBinding
import com.quicknet.mytodo.util.DateTimeUtils
import kotlinx.coroutines.launch
import java.util.Calendar

/** Archived (completed + past) to-dos — "go automatic bottom... completed automatically removing [from Today]" but kept visible here, never deleted unless the user explicitly deletes one. */
class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!
    private lateinit var repo: TodoRepository
    private lateinit var adapter: TodoAdapter

    private var fromDate: String = DateTimeUtils.plusDaysIso(DateTimeUtils.todayIso(), -30)
    private var toDate: String = DateTimeUtils.todayIso()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = TodoRepository(requireContext())

        adapter = TodoAdapter(
            onToggleComplete = { item ->
                lifecycleScope.launch {
                    val result = if (item.isCompleted) repo.uncomplete(item.id) else repo.complete(item.id)
                    result.onSuccess { load() }.onFailure { Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show() }
                }
            },
            onEdit = { item ->
                startActivity(Intent(requireContext(), EditTodoActivity::class.java).apply {
                    putExtra(EditTodoActivity.EXTRA_TODO, item)
                })
            },
            onDelete = { item -> confirmDelete(item) }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
        binding.swipeRefresh.setOnRefreshListener { load() }

        binding.btnFrom.setOnClickListener { pickDate(isFrom = true) }
        binding.btnTo.setOnClickListener { pickDate(isFrom = false) }
        updateButtons()

        load()
    }

    private fun pickDate(isFrom: Boolean) {
        val picker = MaterialDatePicker.Builder.datePicker().build()
        picker.addOnPositiveButtonClickListener { millis ->
            val cal = Calendar.getInstance()
            cal.timeInMillis = millis
            val iso = DateTimeUtils.isoDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
            if (isFrom) fromDate = iso else toDate = iso
            updateButtons()
            load()
        }
        picker.show(parentFragmentManager, if (isFrom) "from" else "to")
    }

    private fun updateButtons() {
        binding.btnFrom.text = "From: $fromDate"
        binding.btnTo.text = "To: $toDate"
    }

    private fun load() {
        lifecycleScope.launch {
            repo.history(fromDate, toDate).onSuccess { list ->
                adapter.submitList(list)
                binding.emptyText.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                binding.swipeRefresh.isRefreshing = false
            }.onFailure {
                binding.swipeRefresh.isRefreshing = false
                Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun confirmDelete(item: TodoDto) {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.title)
            .setMessage("Permanently delete this to-do from history?")
            .setPositiveButton(com.quicknet.mytodo.R.string.do_delete) { _, _ ->
                lifecycleScope.launch {
                    repo.deleteSingle(item.id).onSuccess { load() }
                        .onFailure { Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show() }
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
