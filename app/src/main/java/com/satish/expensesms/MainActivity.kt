package com.satish.expensesms

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.provider.Telephony
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.satish.expensesms.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var smsAdapter: SmsAdapter
    private var allMessages: List<SmsMessage> = emptyList()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        prefs.edit().putBoolean("asked_permission_before", true).apply()
        
        if (isGranted) {
            checkPermissionsAndSetup()
        } else {
            updatePermissionUiState()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            
            binding.topBar.setPadding(
                binding.topBar.paddingLeft,
                systemBars.top,
                binding.topBar.paddingRight,
                binding.topBar.paddingBottom
            )
            
            val density = resources.displayMetrics.density
            val existingTopPadding = (12 * density).toInt()
            val existingBottomPadding = (24 * density).toInt()
            binding.rvMessages.setPadding(
                binding.rvMessages.paddingLeft,
                existingTopPadding,
                binding.rvMessages.paddingRight,
                systemBars.bottom + existingBottomPadding
            )
            
            binding.layoutPermissionRequired.setPadding(
                binding.layoutPermissionRequired.paddingLeft,
                systemBars.top,
                binding.layoutPermissionRequired.paddingRight,
                systemBars.bottom
            )
            
            insets
        }

        setupRecyclerView()
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        checkPermissionsAndSetup()
    }

    private fun setupRecyclerView() {
        smsAdapter = SmsAdapter { selectedSms ->
            DetailActivity.start(this, selectedSms)
        }
        binding.rvMessages.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = smsAdapter
        }
    }

    private fun setupListeners() {
        // Pull-to-refresh
        binding.swipeRefresh.setOnRefreshListener {
            loadSmsMessages()
        }

        // Toolbar standard actions
        binding.btnRefresh.setOnClickListener {
            loadSmsMessages()
        }

        binding.btnSearch.setOnClickListener {
            enterSearchMode()
        }

        // Toolbar search actions
        binding.btnSearchClose.setOnClickListener {
            exitSearchMode()
        }

        // Search text change observer
        binding.etSearchQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterMessages(s.toString())
            }
            
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun checkPermissionsAndSetup() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_SMS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            // Permission granted: Show message UI and load messages
            binding.layoutPermissionRequired.visibility = View.GONE
            binding.swipeRefresh.visibility = View.VISIBLE
            binding.topBar.visibility = View.VISIBLE
            
            if (allMessages.isEmpty()) {
                loadSmsMessages()
            }
        } else {
            // Permission not granted: Show permission layout
            updatePermissionUiState()
        }
    }

    private fun updatePermissionUiState() {
        binding.layoutPermissionRequired.visibility = View.VISIBLE
        binding.swipeRefresh.visibility = View.GONE
        binding.topBar.visibility = View.GONE
        binding.layoutEmptyState.visibility = View.GONE
        binding.pbLoading.visibility = View.GONE

        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val hasAskedBefore = prefs.getBoolean("asked_permission_before", false)
        val shouldShowRationale = shouldShowRequestPermissionRationale(Manifest.permission.READ_SMS)

        if (!shouldShowRationale && hasAskedBefore) {
            // "Don't ask again" / blocked state
            binding.tvPermissionExplanation.text = "SMS permission has been permanently denied. Please enable it in Settings to read and search messages."
            binding.btnGrantPermission.text = "Open Settings"
            binding.btnGrantPermission.setOnClickListener {
                openAppSettings()
            }
        } else {
            // First time request or previous transient denys
            binding.tvPermissionExplanation.text = "To display and organize your messages, this app requires permission to read SMS inbox data. Your messages remain stored locally and secure."
            binding.btnGrantPermission.text = "Grant Access"
            binding.btnGrantPermission.setOnClickListener {
                requestPermissionLauncher.launch(Manifest.permission.READ_SMS)
            }
        }
    }

    private fun loadSmsMessages() {
        binding.pbLoading.visibility = View.VISIBLE
        binding.layoutEmptyState.visibility = View.GONE
        
        // Disable refresh animation if we trigger load via progress bar
        if (!binding.swipeRefresh.isRefreshing) {
            binding.swipeRefresh.isEnabled = false
        }

        // Fetch messages on a background thread to prevent UI stutter
        Thread {
            val messagesList = mutableListOf<SmsMessage>()
            val uri = Telephony.Sms.Inbox.CONTENT_URI
            val projection = arrayOf(
                Telephony.Sms.Inbox._ID,
                Telephony.Sms.Inbox.ADDRESS,
                Telephony.Sms.Inbox.BODY,
                Telephony.Sms.Inbox.DATE,
                Telephony.Sms.Inbox.READ
            )

            var cursor: Cursor? = null
            try {
                cursor = contentResolver.query(
                    uri,
                    projection,
                    null,
                    null,
                    Telephony.Sms.Inbox.DEFAULT_SORT_ORDER // Sorts newest first
                )

                cursor?.let {
                    val idCol = it.getColumnIndex(Telephony.Sms.Inbox._ID)
                    val addressCol = it.getColumnIndex(Telephony.Sms.Inbox.ADDRESS)
                    val bodyCol = it.getColumnIndex(Telephony.Sms.Inbox.BODY)
                    val dateCol = it.getColumnIndex(Telephony.Sms.Inbox.DATE)
                    val readCol = it.getColumnIndex(Telephony.Sms.Inbox.READ)

                    while (it.moveToNext()) {
                        val id = if (idCol != -1) it.getString(idCol) else ""
                        val address = if (addressCol != -1) it.getString(addressCol) ?: "Unknown" else "Unknown"
                        val body = if (bodyCol != -1) it.getString(bodyCol) ?: "" else ""
                        val date = if (dateCol != -1) it.getLong(dateCol) else 0L
                        val isRead = if (readCol != -1) it.getInt(readCol) == 1 else true

                        messagesList.add(SmsMessage(id, address, body, date, isRead))
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                cursor?.close()
            }

            // Update UI on UI Thread
            runOnUiThread {
                allMessages = messagesList
                binding.pbLoading.visibility = View.GONE
                binding.swipeRefresh.isRefreshing = false
                binding.swipeRefresh.isEnabled = true

                // In case search text is already entered (e.g. after refresh), filter immediately
                val currentQuery = binding.etSearchQuery.text.toString()
                if (currentQuery.isNotEmpty()) {
                    filterMessages(currentQuery)
                } else {
                    smsAdapter.submitList(allMessages)
                    updateEmptyState(allMessages.isEmpty(), false)
                }
            }
        }.start()
    }

    private fun filterMessages(query: String) {
        if (query.trim().isEmpty()) {
            smsAdapter.submitList(allMessages)
            updateEmptyState(allMessages.isEmpty(), false)
        } else {
            val filtered = allMessages.filter {
                it.address.contains(query, ignoreCase = true) ||
                        it.body.contains(query, ignoreCase = true)
            }
            smsAdapter.submitList(filtered)
            updateEmptyState(filtered.isEmpty(), true)
        }
    }

    private fun updateEmptyState(isEmpty: Boolean, isSearching: Boolean) {
        if (isEmpty) {
            binding.layoutEmptyState.visibility = View.VISIBLE
            binding.rvMessages.visibility = View.GONE
            
            if (isSearching) {
                binding.tvEmptyTitle.text = "No results found"
                binding.tvEmptyDescription.text = "Try searching for a different name, number,\nor message content."
            } else {
                binding.tvEmptyTitle.text = "No messages found"
                binding.tvEmptyDescription.text = "Your device SMS inbox appears to be empty."
            }
        } else {
            binding.layoutEmptyState.visibility = View.GONE
            binding.rvMessages.visibility = View.VISIBLE
        }
    }

    private fun enterSearchMode() {
        binding.toolbarStandard.visibility = View.GONE
        binding.toolbarSearch.visibility = View.VISIBLE
        binding.etSearchQuery.requestFocus()
        showKeyboard(binding.etSearchQuery)
    }

    private fun exitSearchMode() {
        binding.etSearchQuery.text.clear()
        hideKeyboard(binding.etSearchQuery)
        binding.toolbarSearch.visibility = View.GONE
        binding.toolbarStandard.visibility = View.VISIBLE
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }

    private fun showKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }
}