package com.smartnavbar.app

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.smartnavbar.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: NavBarPrefs
    private var isUpdatingUiFromPrefs = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = NavBarPrefs(this)

        setupPreviewClicks()
        setupControls()
        syncUiFromPrefs()
    }

    override fun onResume() {
        super.onResume()
        updateServiceStatusCard()
        refreshPreview()
    }

    private fun setupControls() {
        binding.btnEnableService.setOnClickListener {
            if (isAccessibilityServiceEnabled()) {
                openAccessibilitySettings()
            } else {
                showAccessibilityDisclosureDialog()
            }
        }

        binding.switchShowBar.setOnCheckedChangeListener { _, isChecked ->
            if (!isUpdatingUiFromPrefs) {
                prefs.isBarEnabled = isChecked
            }
        }

        binding.switchShowLabels.setOnCheckedChangeListener { _, isChecked ->
            if (!isUpdatingUiFromPrefs) {
                prefs.showLabels = isChecked
                refreshPreview()
            }
        }

        binding.switchShowCollapse.setOnCheckedChangeListener { _, isChecked ->
            if (!isUpdatingUiFromPrefs) {
                prefs.showCollapseButton = isChecked
                refreshPreview()
            }
        }

        binding.toggleStyle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isUpdatingUiFromPrefs && isChecked) {
                prefs.isPillStyle = checkedId == R.id.btnStylePill
                refreshPreview()
            }
        }

        binding.toggleTheme.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isUpdatingUiFromPrefs && isChecked) {
                prefs.themeMode = when (checkedId) {
                    R.id.btnThemeLight -> NavBarPrefs.THEME_LIGHT
                    R.id.btnThemeAuto -> NavBarPrefs.THEME_AUTO
                    else -> NavBarPrefs.THEME_DARK
                }
                refreshPreview()
            }
        }

        binding.sliderHeight.addOnChangeListener { _, value, fromUser ->
            val dp = value.toInt()
            binding.tvHeightLabel.text = getString(R.string.pref_height_format, dp)
            if (fromUser) {
                prefs.barHeightDp = dp
                refreshPreview()
            }
        }

        binding.sliderIconSize.addOnChangeListener { _, value, fromUser ->
            val dp = value.toInt()
            binding.tvIconSizeLabel.text = getString(R.string.pref_icon_size_format, dp)
            if (fromUser) {
                prefs.iconSizeDp = dp
                refreshPreview()
            }
        }

        binding.sliderOpacity.addOnChangeListener { _, value, fromUser ->
            val percent = value.toInt()
            binding.tvOpacityLabel.text = getString(R.string.pref_opacity_format, percent)
            if (fromUser) {
                prefs.backgroundOpacityPercent = percent
                refreshPreview()
            }
        }

        binding.sliderMargin.addOnChangeListener { _, value, fromUser ->
            val dp = value.toInt()
            binding.tvMarginLabel.text = getString(R.string.pref_margin_format, dp)
            if (fromUser) {
                prefs.bottomMarginDp = dp
            }
        }

        binding.radioOrder.setOnCheckedChangeListener { _, checkedId ->
            if (!isUpdatingUiFromPrefs) {
                prefs.buttonOrder = if (checkedId == R.id.rbOrderClassic) {
                    NavBarPrefs.ORDER_CLASSIC
                } else {
                    NavBarPrefs.ORDER_REQUESTED
                }
                refreshPreview()
            }
        }

        binding.toggleVolumeStream.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isUpdatingUiFromPrefs && isChecked) {
                prefs.volumeStreamMode = when (checkedId) {
                    R.id.btnStreamAuto -> NavBarPrefs.STREAM_AUTO
                    R.id.btnStreamRing -> NavBarPrefs.STREAM_RING
                    else -> NavBarPrefs.STREAM_MEDIA
                }
            }
        }

        binding.switchHaptic.setOnCheckedChangeListener { _, isChecked ->
            if (!isUpdatingUiFromPrefs) {
                prefs.isHapticEnabled = isChecked
            }
        }

        binding.btnReset.setOnClickListener {
            prefs.resetToDefaults()
            syncUiFromPrefs()
            Toast.makeText(this, R.string.toast_reset_done, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupPreviewClicks() {
        val preview = binding.previewOverlay
        val actions = listOf(
            preview.btnHome to getString(R.string.btn_home),
            preview.btnBack to getString(R.string.btn_back),
            preview.btnRecents to getString(R.string.btn_recents),
            preview.btnVolDown to getString(R.string.btn_vol_down),
            preview.btnVolUp to getString(R.string.btn_vol_up),
            preview.btnCollapse to getString(R.string.btn_collapse)
        )
        actions.forEach { (view, label) ->
            view.setOnClickListener { v ->
                if (prefs.isHapticEnabled) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
                Toast.makeText(
                    this,
                    getString(R.string.toast_preview_action, label),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun syncUiFromPrefs() {
        isUpdatingUiFromPrefs = true
        try {
            binding.switchShowBar.isChecked = prefs.isBarEnabled
            binding.switchShowLabels.isChecked = prefs.showLabels
            binding.switchShowCollapse.isChecked = prefs.showCollapseButton
            binding.switchHaptic.isChecked = prefs.isHapticEnabled

            binding.toggleStyle.check(
                if (prefs.isPillStyle) R.id.btnStylePill else R.id.btnStyleDocked
            )

            binding.toggleTheme.check(
                when (prefs.themeMode) {
                    NavBarPrefs.THEME_LIGHT -> R.id.btnThemeLight
                    NavBarPrefs.THEME_AUTO -> R.id.btnThemeAuto
                    else -> R.id.btnThemeDark
                }
            )

            binding.sliderHeight.value = prefs.barHeightDp.toFloat()
            binding.tvHeightLabel.text = getString(R.string.pref_height_format, prefs.barHeightDp)

            binding.sliderIconSize.value = prefs.iconSizeDp.toFloat()
            binding.tvIconSizeLabel.text =
                getString(R.string.pref_icon_size_format, prefs.iconSizeDp)

            binding.sliderOpacity.value = prefs.backgroundOpacityPercent.toFloat()
            binding.tvOpacityLabel.text =
                getString(R.string.pref_opacity_format, prefs.backgroundOpacityPercent)

            binding.sliderMargin.value = prefs.bottomMarginDp.toFloat()
            binding.tvMarginLabel.text =
                getString(R.string.pref_margin_format, prefs.bottomMarginDp)

            binding.radioOrder.check(
                if (prefs.buttonOrder == NavBarPrefs.ORDER_CLASSIC) {
                    R.id.rbOrderClassic
                } else {
                    R.id.rbOrderRequested
                }
            )

            binding.toggleVolumeStream.check(
                when (prefs.volumeStreamMode) {
                    NavBarPrefs.STREAM_AUTO -> R.id.btnStreamAuto
                    NavBarPrefs.STREAM_RING -> R.id.btnStreamRing
                    else -> R.id.btnStreamMedia
                }
            )

            refreshPreview()
        } finally {
            isUpdatingUiFromPrefs = false
        }
    }

    private fun refreshPreview() {
        NavBarStyler.applyStyle(this, binding.previewOverlay.root, prefs, isPreview = true)
    }

    private fun updateServiceStatusCard() {
        val active = isAccessibilityServiceEnabled() || NavBarAccessibilityService.isServiceRunning
        if (active) {
            binding.statusCard.setBackgroundResource(R.drawable.bg_status_active)
            binding.statusDot.setBackgroundResource(R.drawable.ic_dot_active)
            binding.statusTitle.setText(R.string.status_active_title)
            binding.statusTitle.setTextColor(ContextCompat.getColor(this, R.color.status_active_text))
            binding.statusDesc.setText(R.string.status_active_desc)
            binding.statusDesc.setTextColor(ContextCompat.getColor(this, R.color.status_active_text))
            binding.btnEnableService.setText(R.string.btn_manage_service)
        } else {
            binding.statusCard.setBackgroundResource(R.drawable.bg_status_inactive)
            binding.statusDot.setBackgroundResource(R.drawable.ic_dot_inactive)
            binding.statusTitle.setText(R.string.status_inactive_title)
            binding.statusTitle.setTextColor(ContextCompat.getColor(this, R.color.status_inactive_text))
            binding.statusDesc.setText(R.string.status_inactive_desc)
            binding.statusDesc.setTextColor(ContextCompat.getColor(this, R.color.status_inactive_text))
            binding.btnEnableService.setText(R.string.btn_enable_service)
        }
    }

    private fun showAccessibilityDisclosureDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.disclosure_title)
            .setMessage(R.string.disclosure_message)
            .setPositiveButton(R.string.disclosure_continue) { _, _ ->
                openAccessibilitySettings()
            }
            .setNegativeButton(R.string.disclosure_cancel, null)
            .show()
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.toast_open_settings_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponent = ComponentName(this, NavBarAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val componentName = ComponentName.unflattenFromString(splitter.next())
            if (componentName != null && componentName == expectedComponent) {
                return true
            }
        }
        return false
    }
}
