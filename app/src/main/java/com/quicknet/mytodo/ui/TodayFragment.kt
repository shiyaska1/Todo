package com.quicknet.mytodo.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.quicknet.mytodo.alarm.AlarmScheduler
import com.quicknet.mytodo.data.TodoDto
import com.quicknet.mytodo.data.TodoRepository
import com.quicknet.mytodo.databinding.FragmentTodayBinding
import kotlinx.coroutines.launch

class TodayFragment : Fragment() {
    private var _binding: FragmentTodayBinding? = null
    private val binding get() = _binding!!
    private lateinit var repo: TodoRepository
    private lateinit var adapter: TodoAdapter
    private var currentItems = mutableListOf<TodoDto>()
    private var touchHelper: ItemTouchHelper? = null
    var pendingOpenId: Int? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTodayBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = TodoRepository(requireContext())

        adapter = TodoAdapter(
            onToggleComplete = { toggleComplete(it) },
            onEdit = { openEdit(it) },
            onComment = { openPostpone(it) },
            onDelete = { confirmDelete(it) },
            onDragHandleTouch = { holder -> touchHelper?.startDrag(holder) }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter

        val callback = object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun onMove(rv: RecyclerView, source: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
                val from = source.bindingAdapterPosition
                val to = target.bindingAdapterPosition
                if (from == -1 || to == -1) return false
                // Don't let a pending item get dragged below a completed one or vice versa.
                if (currentItems[to].status != currentItems[from].status) return false
                val moved = currentItems.removeAt(from)
                currentItems.add(to, moved)
                adapter.submitList(currentItems.toList())
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}

            override fun clearView(rv: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(rv, viewHolder)
                persistOrder()
            }

            override fun isLongPressDragEnabled(): Boolean = false
        }
        touchHelper = ItemTouchHelper(callback)
        touchHelper?.attachToRecyclerView(binding.recyclerView)

        binding.swipeRefresh.setOnRefreshListener { load() }
        load()
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    fun load() {
        lifecycleScope.launch {
            val result = repo.today()
            binding.swipeRefresh.isRefreshing = false
            result.onSuccess { data ->
                currentItems = data.items.toMutableList()
                adapter.submitList(currentItems.toList())
                binding.emptyText.visibility = if (currentItems.isEmpty()) View.VISIBLE else View.GONE
                // Keep alarms in sync with whatever the local database now says.
                AlarmScheduler.applySchedule(requireContext(), data.items)

                pendingOpenId?.let { id ->
                    pendingOpenId = null
                    currentItems.find { it.id == id }?.let { openPostpone(it) }
                }
            }.onFailure {
                android.widget.Toast.makeText(requireContext(), it.message, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun persistOrder() {
        val pendingIds = currentItems.filter { it.isPending }.map { it.id.toString() }
        lifecycleScope.launch { repo.reorder(pendingIds) }
    }

    private fun toggleComplete(item: TodoDto) {
        lifecycleScope.launch {
            if (item.isCompleted) repo.uncomplete(item.id) else repo.complete(item.id)
            load()
        }
    }

    private fun openEdit(item: TodoDto?) {
        val intent = android.content.Intent(requireContext(), EditTodoActivity::class.java)
        if (item != null) intent.putExtra(EditTodoActivity.EXTRA_TODO, item)
        startActivity(intent)
    }

    fun openPostpone(item: TodoDto) {
        PostponeDialogFragment.newInstance(item).show(childFragmentManager, "postpone")
    }

    fun refreshAfterPostpone() = load()

    private fun confirmDelete(item: TodoDto) {
        AlertDialog.Builder(requireContext())
            .setMessage("Delete \"${item.title}\"?")
            .setPositiveButton("Delete") { _, _ ->
                lifecycleScope.launch {
                    repo.deleteSingle(item.id)
                    load()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    fun findItemById(id: Int): TodoDto? = currentItems.find { it.id == id }

    fun openAdd() = openEdit(null)

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
