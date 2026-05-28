package com.satish.expensesms

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.satish.expensesms.databinding.ItemSmsBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SmsAdapter(private val onItemClick: (SmsMessage) -> Unit) :
    RecyclerView.Adapter<SmsAdapter.SmsViewHolder>() {

    private var smsList: List<SmsMessage> = emptyList()

    fun submitList(newList: List<SmsMessage>) {
        val diffCallback = SmsDiffCallback(smsList, newList)
        val diffResult = DiffUtil.calculateDiff(diffCallback)
        this.smsList = newList
        diffResult.dispatchUpdatesTo(this)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SmsViewHolder {
        val binding = ItemSmsBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SmsViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SmsViewHolder, position: Int) {
        holder.bind(smsList[position])
    }

    override fun getItemCount(): Int = smsList.size

    inner class SmsViewHolder(private val binding: ItemSmsBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(message: SmsMessage) {
            binding.tvSender.text = message.address
            binding.tvBody.text = message.body
            binding.tvDate.text = formatDateTime(message.date)

            // Setup avatar with initials
            val cleanAddress = message.address.trim()
            val initial = cleanAddress.firstOrNull()?.toString()?.uppercase(Locale.ROOT) ?: "#"
            binding.tvAvatar.text = if (initial.firstOrNull()?.isLetterOrDigit() == true) initial else "#"

            // Set unread indicator visibility
            binding.viewUnreadDot.visibility = if (message.isRead) View.GONE else View.VISIBLE

            // Set card tap behavior
            binding.cardContainer.setOnClickListener {
                onItemClick(message)
            }
        }

        private fun formatDateTime(timestamp: Long): String {
            val date = Date(timestamp)
            // Shows relative date if from today/yesterday or exact format
            val currentYear = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())
            val smsYear = SimpleDateFormat("yyyy", Locale.getDefault()).format(date)
            
            val pattern = if (currentYear == smsYear) {
                "MMM dd, h:mm a" // e.g., "May 28, 6:00 AM"
            } else {
                "MM/dd/yy, h:mm a" // e.g., "05/28/25, 6:00 AM"
            }
            return SimpleDateFormat(pattern, Locale.getDefault()).format(date)
        }
    }

    private class SmsDiffCallback(
        private val oldList: List<SmsMessage>,
        private val newList: List<SmsMessage>
    ) : DiffUtil.Callback() {

        override fun getOldListSize(): Int = oldList.size

        override fun getNewListSize(): Int = newList.size

        override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition].id == newList[newItemPosition].id
        }

        override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition] == newList[newItemPosition]
        }
    }
}
