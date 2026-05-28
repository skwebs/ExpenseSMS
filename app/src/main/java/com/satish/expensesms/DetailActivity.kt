package com.satish.expensesms

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.satish.expensesms.databinding.ActivityDetailBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            
            binding.topBarDetail.setPadding(
                binding.topBarDetail.paddingLeft,
                systemBars.top,
                binding.topBarDetail.paddingRight,
                binding.topBarDetail.paddingBottom
            )
            
            binding.scrollView.setPadding(
                binding.scrollView.paddingLeft,
                binding.scrollView.paddingTop,
                binding.scrollView.paddingRight,
                systemBars.bottom
            )
            
            insets
        }

        // Extract message parameters from extras
        val sender = intent.getStringExtra(EXTRA_SENDER) ?: "Unknown Sender"
        val body = intent.getStringExtra(EXTRA_BODY) ?: ""
        val timestamp = intent.getLongExtra(EXTRA_DATE, 0L)

        // Bind text elements
        binding.tvSenderDetail.text = sender
        binding.tvBodyDetail.text = body
        binding.tvDateDetail.text = formatFullDateTime(timestamp)

        // Avatar configuration
        val initial = sender.trim().firstOrNull()?.toString()?.uppercase(Locale.ROOT) ?: "#"
        binding.tvAvatarDetail.text = if (initial.firstOrNull()?.isLetterOrDigit() == true) initial else "#"

        // Setup actions
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnCopyText.setOnClickListener {
            copyToClipboard(body)
        }
    }

    private fun formatFullDateTime(timestamp: Long): String {
        if (timestamp == 0L) return ""
        val date = Date(timestamp)
        val formatter = SimpleDateFormat("EEEE, MMMM dd, yyyy • h:mm a", Locale.getDefault())
        return formatter.format(date)
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("SMS Message", text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(this, "Message copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val EXTRA_SENDER = "extra_sender"
        private const val EXTRA_BODY = "extra_body"
        private const val EXTRA_DATE = "extra_date"

        fun start(context: Context, sms: SmsMessage) {
            val intent = Intent(context, DetailActivity::class.java).apply {
                putExtra(EXTRA_SENDER, sms.address)
                putExtra(EXTRA_BODY, sms.body)
                putExtra(EXTRA_DATE, sms.date)
            }
            context.startActivity(intent)
        }
    }
}
