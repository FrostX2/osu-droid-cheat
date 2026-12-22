package com.osudroid.ui

import android.graphics.Color
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.edlplan.ui.fragment.BaseFragment
import com.osudroid.license.LicenseManager
import com.osudroid.resources.R.string
import ru.nsu.ccfit.zuev.osu.MainActivity
import ru.nsu.ccfit.zuev.osuplus.R

/**
 * Dialog that shows the device code, accepts a device-bound license key and offers the Discord
 * key request flow. A valid key unlocks cheats; without one the player can still continue normally.
 */
class ArcLicenseDialog : BaseFragment() {

    override val layoutID = R.layout.dialog_arc_license

    var onLicenseChanged: (() -> Unit)? = null

    override fun onLoadView() {
        val context = requireContext()
        LicenseManager.initialize(context)

        val statusView = findViewById<TextView>(R.id.license_status)!!
        val deviceView = findViewById<TextView>(R.id.device_code)!!
        val keyInput = findViewById<EditText>(R.id.license_key_input)!!
        val keyStatus = findViewById<TextView>(R.id.key_status)!!
        val validateButton = findViewById<Button>(R.id.button_validate)!!
        val getKeyButton = findViewById<Button>(R.id.button_get_key)!!
        val continueButton = findViewById<Button>(R.id.button_continue)!!

        deviceView.text = LicenseManager.getDeviceCode(context)
        LicenseManager.getStoredKey(context)?.let { keyInput.setText(it) }

        fun renderStatus() {
            val status = LicenseManager.getLicenseStatus(context)
            if (status.valid) {
                statusView.text = context.getString(string.opt_license_status_valid)
                keyStatus.text = context.getString(string.arc_license_key_status_valid)
                keyStatus.setTextColor(Color.rgb(124, 252, 154))
            } else {
                statusView.text = context.getString(string.opt_license_status_missing)
                val reason = status.storedKey?.let { status.result.reason }
                keyStatus.text = if (reason.isNullOrBlank()) {
                    context.getString(string.arc_license_key_status_missing)
                } else {
                    reason + " — " + context.getString(string.arc_license_key_status_missing)
                }
                keyStatus.setTextColor(Color.rgb(255, 138, 138))
            }
        }

        renderStatus()

        validateButton.setOnClickListener {
            val input = keyInput.text.toString()
            val result = LicenseManager.validateAndStore(context, input)
            if (result.valid) {
                val stored = LicenseManager.getStoredKey(context)
                if (!stored.isNullOrEmpty()) {
                    keyInput.setText(stored)
                    keyInput.setSelection(stored.length)
                }
                renderStatus()
                Toast.makeText(context, string.arc_license_key_valid_toast, Toast.LENGTH_SHORT).show()
                onLicenseChanged?.invoke()
                (activity as? MainActivity)?.syncArcFloatingMenu()
            } else {
                keyStatus.text = (result.reason ?: context.getString(string.arc_license_invalid_key)) +
                        " — " + context.getString(string.arc_license_key_status_missing)
                keyStatus.setTextColor(Color.rgb(255, 138, 138))
                // If a previously stored valid key still exists, keep the main status accurate.
                val status = LicenseManager.getLicenseStatus(context)
                statusView.text = if (status.valid) {
                    context.getString(string.opt_license_status_valid)
                } else {
                    context.getString(string.opt_license_status_missing)
                }
            }
        }

        getKeyButton.setOnClickListener {
            val generatedKey = LicenseManager.requestKey(requireActivity())
            keyInput.setText(generatedKey)
            keyInput.setSelection(generatedKey.length)
            renderStatus()
            onLicenseChanged?.invoke()
            (activity as? MainActivity)?.syncArcFloatingMenu()
            Toast.makeText(context, string.arc_license_request_sent, Toast.LENGTH_LONG).show()
        }

        continueButton.setOnClickListener {
            dismiss()
        }
    }

    override fun dismiss() {
        super.dismiss()
        (activity as? MainActivity)?.syncArcFloatingMenu()
    }
}
