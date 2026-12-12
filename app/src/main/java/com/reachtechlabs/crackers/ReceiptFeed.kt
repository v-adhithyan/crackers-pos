package com.reachtechlabs.crackers

import android.animation.ValueAnimator
import android.graphics.Rect
import android.os.Build
import android.provider.Settings
import android.view.animation.LinearInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.animation.doOnEnd
import androidx.core.view.doOnLayout
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.reachtechlabs.crackers.databinding.DialogReceiptFeedBinding

internal fun AppCompatActivity.showReceiptFeed(bill: Bill, onReady: () -> Unit) {
    if (isFinishing || isDestroyed) return
    val animationsEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        ValueAnimator.areAnimatorsEnabled()
    } else {
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    if (!animationsEnabled) {
        onReady()
        return
    }

    val binding = DialogReceiptFeedBinding.inflate(layoutInflater)
    binding.feedBillNumber.text = getString(
        R.string.receipt_feed_bill_number,
        bill.id,
        getReadableDateTime(bill.date)
    )
    val lines = bill.items.lineSequence().filter { it.isNotBlank() }.toList()
    binding.feedItems.text = buildString {
        append(lines.take(2).joinToString("\n"))
        if (lines.size > 2) {
            append('\n')
            append(resources.getQuantityString(R.plurals.receipt_feed_more, lines.size - 2, lines.size - 2))
        }
    }
    binding.feedTotal.text = getString(R.string.receipt_feed_total, formatRupees(bill.totalAmount))
    binding.receiptPaper.clipBounds = Rect()

    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(R.string.receipt_feed_title)
        .setView(binding.root)
        .setPositiveButton(R.string.receipt_feed_skip, null)
        .setCancelable(false)
        .create()

    var animator: ValueAnimator? = null
    var readyToPrint = false
    val advance = Runnable {
        if (dialog.isShowing && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            dialog.dismiss()
        }
    }
    val observer = object : DefaultLifecycleObserver {
        override fun onResume(owner: LifecycleOwner) {
            if (readyToPrint) binding.root.post(advance)
        }

        override fun onDestroy(owner: LifecycleOwner) {
            dialog.dismiss()
        }
    }
    dialog.setOnDismissListener {
        lifecycle.removeObserver(observer)
        animator?.removeAllListeners()
        animator?.cancel()
        binding.root.removeCallbacks(advance)
        if (!isFinishing && !isDestroyed && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            onReady()
        }
    }
    lifecycle.addObserver(observer)
    dialog.show()

    binding.receiptPaper.doOnLayout { paper ->
        if (!dialog.isShowing) return@doOnLayout
        val clip = Rect(0, 0, paper.width, 0)
        animator = ValueAnimator.ofInt(0, paper.height).apply {
            duration = 950L
            interpolator = LinearInterpolator()
            addUpdateListener {
                clip.bottom = it.animatedValue as Int
                paper.clipBounds = clip
            }
            doOnEnd {
                readyToPrint = true
                binding.root.postDelayed(advance, 500L)
            }
            start()
        }
    }
}
