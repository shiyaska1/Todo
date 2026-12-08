package com.quicknet.mytodo.ui

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.quicknet.mytodo.R
import com.quicknet.mytodo.data.TodoDto
import com.quicknet.mytodo.databinding.ItemTodoBinding
import com.quicknet.mytodo.util.DateTimeUtils

/**
 * One adapter, two behaviors: a normal to-do list (tick/edit/comment/
 * delete, drag handle enabled for manual re-ordering) used by Today and
 * History, and a "selectable" mode (tap toggles a checkmark instead of
 * completing) used by the Templates/copy screen.
 */
class TodoAdapter(
    private val selectable: Boolean = false,
    private val isSelected: ((TodoDto) -> Boolean)? = null,
    private val onToggleComplete: (TodoDto) -> Unit = {},
    private val onToggleSelect: (TodoDto) -> Unit = {},
    private val onEdit: (TodoDto) -> Unit = {},
    private val onComment: (TodoDto) -> Unit = {},
    private val onDelete: (TodoDto) -> Unit = {},
    private val onDragHandleTouch: ((RecyclerView.ViewHolder) -> Unit)? = null
) : ListAdapter<TodoDto, TodoAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemTodoBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemTodoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val b = holder.binding

        b.title.text = item.title
        b.title.paintFlags = if (item.isCompleted) {
            b.title.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            b.title.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }

        val metaParts = mutableListOf<String>()
        item.timeShort()?.let { metaParts.add(DateTimeUtils.formatTime12(item.time)) }
        if (item.time != null) {
            metaParts.add(if (!item.notify_enabled) "🔇 no alarm" else "🔔")
        }
        if (item.carried_count > 0) metaParts.add("carried forward ×${item.carried_count}")
        if (metaParts.isNotEmpty()) {
            b.meta.visibility = android.view.View.VISIBLE
            b.meta.text = metaParts.joinToString(" · ")
        } else {
            b.meta.visibility = android.view.View.GONE
        }

        if (!item.comment.isNullOrBlank()) {
            b.comment.visibility = android.view.View.VISIBLE
            b.comment.text = item.comment
        } else {
            b.comment.visibility = android.view.View.GONE
        }

        val checked = if (selectable) isSelected?.invoke(item) == true else item.isCompleted
        b.checkMark.visibility = if (checked) android.view.View.VISIBLE else android.view.View.INVISIBLE
        b.checkCircle.setBackgroundResource(
            if (checked) R.drawable.bg_check_circle_filled else R.drawable.bg_check_circle
        )

        b.checkWrap.setOnClickListener {
            if (selectable) onToggleSelect(item) else onToggleComplete(item)
        }

        if (selectable) {
            b.dragHandle.visibility = android.view.View.INVISIBLE
            b.btnComment.visibility = android.view.View.GONE
        } else {
            b.dragHandle.visibility = android.view.View.VISIBLE
            b.btnComment.visibility = android.view.View.VISIBLE
            b.btnComment.setOnClickListener { onComment(item) }

            if (onDragHandleTouch != null) {
                b.dragHandle.setOnTouchListener { _, event ->
                    if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
                        onDragHandleTouch.invoke(holder)
                    }
                    false
                }
            }
        }

        b.btnEdit.setOnClickListener { onEdit(item) }
        b.btnDelete.setOnClickListener { onDelete(item) }

        b.root.alpha = if (item.isCompleted) 0.7f else 1f
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<TodoDto>() {
            override fun areItemsTheSame(oldItem: TodoDto, newItem: TodoDto) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: TodoDto, newItem: TodoDto) = oldItem == newItem
        }
    }
}
