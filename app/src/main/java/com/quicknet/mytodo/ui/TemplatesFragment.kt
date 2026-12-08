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
import com.quicknet.mytodo.data.TodoDto
import com.quicknet.mytodo.data.TodoRepository
import com.quicknet.mytodo.databinding.FragmentTemplatesBinding
import kotlinx.coroutines.launch

/** "Common to-dos" — templates with no fixed date that can be copied into any day/week/month/year. */
class TemplatesFragment : Fragment() {

    private var _binding: FragmentTemplatesBinding? = null
    private val binding get() = _binding!!
    private lateinit var repo: TodoRepository
    private lateinit var adapter: TodoAdapter

    private var templates: List<TodoDto> = emptyList()
    private val selectedIds = mutableSetOf<Int>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTemplatesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = TodoRepository(requireContext())

        adapter = TodoAdapter(
            selectable = true,
            isSelected = { selectedIds.contains(it.id) },
            onToggleSelect = { item ->
                if (!selectedIds.add(item.id)) selectedIds.remove(item.id)
                adapter.notifyItemChanged(templates.indexOf(item))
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

        binding.btnSelectAll.setOnClickListener {
            if (selectedIds.size < templates.size) {
                selectedIds.clear()
                selectedIds.addAll(templates.map { it.id })
            } else {
                selectedIds.clear()
            }
            adapter.notifyDataSetChanged()
        }

        binding.btnNewTemplate.setOnClickListener {
            startActivity(Intent(requireContext(), EditTodoActivity::class.java).apply {
                putExtra(EditTodoActivity.EXTRA_DEFAULT_TEMPLATE, true)
            })
        }

        binding.btnCopyTo.setOnClickListener {
            CopyScopeDialogFragment.newInstance(selectedIds.toList()).show(childFragmentManager, "copy")
        }

        load()
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    fun clearSelection() {
        selectedIds.clear()
        adapter.notifyDataSetChanged()
    }

    private fun load() {
        lifecycleScope.launch {
            repo.templates().onSuccess { list ->
                templates = list
                adapter.submitList(list)
                binding.emptyText.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }.onFailure {
                Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun confirmDelete(item: TodoDto) {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.title)
            .setMessage("Delete this common to-do?")
            .setPositiveButton(com.quicknet.mytodo.R.string.do_delete) { _, _ ->
                lifecycleScope.launch {
                    repo.deleteTemplate(item.id).onSuccess {
                        selectedIds.remove(item.id)
                        load()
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
