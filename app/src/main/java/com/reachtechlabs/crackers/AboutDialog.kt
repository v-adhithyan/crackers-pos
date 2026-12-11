package com.reachtechlabs.crackers

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.reachtechlabs.crackers.databinding.DialogAboutBinding

internal fun MainActivity.showAboutDialog() {
    val binding = DialogAboutBinding.inflate(layoutInflater)
    binding.aboutGithub.setOnClickListener {
        openDeveloperProfile("https://github.com/v-adhithyan")
    }
    binding.aboutLinkedin.setOnClickListener {
        openDeveloperProfile("https://www.linkedin.com/in/adhithyan-vijayakumar-7bb10b69/")
    }
    MaterialAlertDialogBuilder(this)
        .setView(binding.root)
        .setPositiveButton(android.R.string.ok, null)
        .show()
}

private fun MainActivity.openDeveloperProfile(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.about_no_browser, Toast.LENGTH_SHORT).show()
    }
}
