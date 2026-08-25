package dev.jdtech.jellyfin.presentation.player

import android.app.Dialog
import android.os.Bundle
import android.os.SystemClock
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.DialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dev.jdtech.jellyfin.R
import dev.jdtech.jellyfin.player.local.R as PlayerR
import dev.jdtech.jellyfin.player.local.presentation.PlayerViewModel
import java.lang.IllegalStateException

class SubtitleTimingDialogFragment(private val viewModel: PlayerViewModel) : DialogFragment() {

    private var audioMarkMs: Long? = null
    private var subtitleMarkMs: Long? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return activity?.let { activity ->
            val view = activity.layoutInflater.inflate(R.layout.dialog_subtitle_timing, null)

            val offsetText = view.findViewById<TextView>(R.id.offset_text)
            val seekBar = view.findViewById<SeekBar>(R.id.offset_seekbar)
            val decrementButton = view.findViewById<TextView>(R.id.btn_decrement)
            val incrementButton = view.findViewById<TextView>(R.id.btn_increment)
            val resetButton = view.findViewById<TextView>(R.id.btn_reset)
            val offsetInput = view.findViewById<EditText>(R.id.offset_input)
            val markAudioButton = view.findViewById<TextView>(R.id.btn_mark_audio)
            val markSubtitleButton = view.findViewById<TextView>(R.id.btn_mark_subtitle)

            seekBar.max = 300

            fun applyOffset(offset: Long) {
                viewModel.setSubtitleOffset(offset)
                seekBar.progress = ((offset + 15000L) / 100).toInt().coerceIn(0, 300)
                updateOffsetText(offsetText, offset)
                if (!offsetInput.hasFocus()) {
                    offsetInput.setText(String.format("%.1f", offset / 1000.0))
                }
            }

            applyOffset(viewModel.subtitleOffset.value)

            seekBar.setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                        seekBar: SeekBar?,
                        progress: Int,
                        fromUser: Boolean,
                    ) {
                        if (fromUser) applyOffset((progress * 100L) - 15000L)
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                }
            )

            decrementButton.setOnClickListener { applyOffset(viewModel.subtitleOffset.value - 100L) }
            incrementButton.setOnClickListener { applyOffset(viewModel.subtitleOffset.value + 100L) }
            resetButton.setOnClickListener { applyOffset(0L) }

            offsetInput.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    offsetInput.text.toString().toDoubleOrNull()?.let { seconds ->
                        applyOffset((seconds * 1000).toLong())
                    }
                    true
                } else {
                    false
                }
            }

            fun trySync() {
                val audioMark = audioMarkMs
                val subtitleMark = subtitleMarkMs
                if (audioMark != null && subtitleMark != null) {
                    applyOffset(viewModel.subtitleOffset.value + (subtitleMark - audioMark))
                    audioMarkMs = null
                    subtitleMarkMs = null
                }
            }

            markAudioButton.setOnClickListener {
                audioMarkMs = SystemClock.elapsedRealtime()
                trySync()
            }
            markSubtitleButton.setOnClickListener {
                subtitleMarkMs = SystemClock.elapsedRealtime()
                trySync()
            }

            val builder = MaterialAlertDialogBuilder(activity)
            builder
                .setTitle(getString(PlayerR.string.subtitle_timing))
                .setView(view)
                .setPositiveButton(android.R.string.ok) { dialog, _ -> dialog.dismiss() }
            builder.create()
        } ?: throw IllegalStateException("Activity cannot be null")
    }

    private fun updateOffsetText(textView: TextView, offsetMs: Long) {
        val sign = if (offsetMs >= 0) "+" else ""
        val seconds = offsetMs / 1000.0
        textView.text = String.format("%s%.1fs", sign, seconds)
    }

    override fun onDestroy() {
        super.onDestroy()
        // Fix for hiding the system bars on API < 30
        activity?.window?.let {
            WindowCompat.getInsetsController(it, it.decorView).apply {
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}
