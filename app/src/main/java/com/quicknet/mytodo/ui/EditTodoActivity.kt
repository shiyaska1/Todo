package com.quicknet.mytodo.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.quicknet.mytodo.data.TodoDto
import com.quicknet.mytodo.data.TodoRepository
import com.quicknet.mytodo.databinding.ActivityEditTodoBinding
import com.quicknet.mytodo.util.DateTimeUtils
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import java.util.Locale

class EditTodoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditTodoBinding
    private lateinit var repo: TodoRepository
    private var editing: TodoDto? = null

    private var pickedDate: String = ""
    private var pickedTime: String = ""
    private var pendingAttachmentUri: Uri? = null
    private var pendingAttachmentExt: String = "jpg"
    private var cameraPhotoUri: Uri? = null

    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null

    // ---- Activity result launchers ----
    private val speechLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!text.isNullOrEmpty()) {
            val existing = binding.editTitle.text?.toString()?.trim().orEmpty()
            binding.editTitle.setText(if (existing.isEmpty()) text else "$existing $text")
            binding.editTitle.setSelection(binding.editTitle.text?.length ?: 0)
        }
    }

    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && cameraPhotoUri != null) {
            setPendingAttachment(cameraPhotoUri!!, "jpg", isImage = true)
        }
    }

    private val galleryImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) setPendingAttachment(uri, "jpg", isImage = true)
    }

    private val galleryVideoLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) setPendingAttachment(uri, "mp4", isImage = false, isVideo = true)
    }

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startVoiceRecording()
    }
    private val cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditTodoBinding.inflate(layoutInflater)
        setContentView(binding.root)
        repo = TodoRepository(this)

        @Suppress("DEPRECATION")
        editing = intent.getSerializableExtra(EXTRA_TODO) as? TodoDto
        title = if (editing != null) "Edit To-Do" else "New To-Do"

        pickedDate = editing?.date ?: DateTimeUtils.todayIso()
        pickedTime = editing?.time ?: ""
        binding.editTitle.setText(editing?.title ?: "")
        val defaultTemplate = intent.getBooleanExtra(EXTRA_DEFAULT_TEMPLATE, false)
        binding.checkTemplate.isChecked = editing?.is_template ?: defaultTemplate
        binding.checkNotify.isChecked = editing?.notify_enabled ?: true
        updateDateTimeButtons()
        showExistingAttachment()

        binding.btnDictate.setOnClickListener { startDictation() }
        binding.btnPickDate.setOnClickListener { pickDate() }
        binding.btnPickTime.setOnClickListener { pickTime() }

        binding.btnCamera.setOnClickListener { requestCameraAndLaunch() }
        binding.btnGallery.setOnClickListener { galleryImageLauncher.launch("image/*") }
        binding.btnVideo.setOnClickListener { galleryVideoLauncher.launch("video/*") }
        binding.btnVoice.setOnClickListener { requestMicAndRecord() }
        binding.btnStopRecording.setOnClickListener { stopVoiceRecording() }

        binding.btnCancel.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener { save() }
    }

    private fun startDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your to-do…")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Voice typing isn't available on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun pickDate() {
        val picker = MaterialDatePicker.Builder.datePicker().build()
        picker.addOnPositiveButtonClickListener { millis ->
            val cal = Calendar.getInstance()
            cal.timeInMillis = millis
            pickedDate = DateTimeUtils.isoDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
            updateDateTimeButtons()
        }
        picker.show(supportFragmentManager, "date")
    }

    private fun pickTime() {
        val picker = MaterialTimePicker.Builder().setTimeFormat(TimeFormat.CLOCK_12H).build()
        picker.addOnPositiveButtonClickListener {
            pickedTime = String.format(Locale.US, "%02d:%02d:00", picker.hour, picker.minute)
            updateDateTimeButtons()
        }
        picker.show(supportFragmentManager, "time")
    }

    private fun updateDateTimeButtons() {
        binding.btnPickDate.text = "Date: ${pickedDate.ifEmpty { "—" }}"
        binding.btnPickTime.text = "Time: ${if (pickedTime.isEmpty()) "—" else DateTimeUtils.formatTime12(pickedTime)}"
    }

    // ---- Camera ----
    private fun requestCameraAndLaunch() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchCamera() {
        val file = File(cacheDir, "camera_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        cameraPhotoUri = uri
        cameraLauncher.launch(uri)
    }

    // ---- Voice note recording ----
    private fun requestMicAndRecord() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startVoiceRecording()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startVoiceRecording() {
        try {
            val file = File(cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            recordingFile = file
            recorder = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            binding.recordingIndicator.visibility = android.view.View.VISIBLE
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't start recording: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopVoiceRecording() {
        try {
            recorder?.stop()
        } catch (e: Exception) { /* ignore */ }
        recorder?.release()
        recorder = null
        binding.recordingIndicator.visibility = android.view.View.GONE
        recordingFile?.let { setPendingAttachment(Uri.fromFile(it), "m4a", isImage = false, isVoice = true) }
    }

    // ---- Attachment preview ----
    private fun setPendingAttachment(uri: Uri, ext: String, isImage: Boolean, isVideo: Boolean = false, isVoice: Boolean = false) {
        pendingAttachmentUri = uri
        pendingAttachmentExt = ext
        binding.attachPreviewImage.visibility = android.view.View.GONE
        binding.attachPreviewText.visibility = android.view.View.GONE
        when {
            isImage -> {
                binding.attachPreviewImage.setImageURI(uri)
                binding.attachPreviewImage.visibility = android.view.View.VISIBLE
            }
            isVideo -> {
                binding.attachPreviewText.text = "🎬 Video attached"
                binding.attachPreviewText.visibility = android.view.View.VISIBLE
            }
            isVoice -> {
                binding.attachPreviewText.text = "🎤 Voice note recorded"
                binding.attachPreviewText.visibility = android.view.View.VISIBLE
            }
        }
    }

    private fun showExistingAttachment() {
        val path = editing?.attachment_path ?: return
        val file = File(path)
        if (!file.exists()) return

        if (editing?.attachment_type == "image") {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            binding.attachPreviewImage.setImageURI(uri)
            binding.attachPreviewImage.visibility = android.view.View.VISIBLE
        } else {
            binding.attachPreviewText.visibility = android.view.View.VISIBLE
            binding.attachPreviewText.text = when (editing?.attachment_type) {
                "video" -> "🎬 Current attachment: video"
                "voice" -> "🎤 Current attachment: voice note"
                else -> "📎 Current attachment"
            }
        }
    }

    private fun save() {
        val titleText = binding.editTitle.text?.toString()?.trim().orEmpty()
        if (titleText.isEmpty()) {
            Toast.makeText(this, getString(com.quicknet.mytodo.R.string.hint_title), Toast.LENGTH_SHORT).show()
            return
        }
        val isTemplate = binding.checkTemplate.isChecked
        val notifyEnabled = binding.checkNotify.isChecked
        val date = if (isTemplate) null else pickedDate.ifEmpty { null }
        val time = pickedTime.ifEmpty { null }

        val attachment = pendingAttachmentUri?.let {
            TodoRepository.AttachmentFile.fromUri(this, it, pendingAttachmentExt)
        }

        lifecycleScope.launch {
            val result = if (editing != null) {
                repo.update(
                    id = editing!!.id,
                    title = titleText,
                    date = date,
                    time = time,
                    notifyEnabled = notifyEnabled,
                    attachment = attachment
                )
            } else {
                repo.create(
                    title = titleText,
                    date = date,
                    time = time,
                    isTemplate = isTemplate,
                    notifyEnabled = notifyEnabled,
                    attachment = attachment
                )
            }
            result.onSuccess {
                Toast.makeText(this@EditTodoActivity, "Saved.", Toast.LENGTH_SHORT).show()
                finish()
            }.onFailure {
                Toast.makeText(this@EditTodoActivity, it.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    companion object {
        const val EXTRA_TODO = "extra_todo"
        const val EXTRA_DEFAULT_TEMPLATE = "extra_default_template"
    }
}
