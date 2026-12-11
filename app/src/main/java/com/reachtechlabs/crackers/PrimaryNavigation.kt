package com.reachtechlabs.crackers

import android.content.Intent
import androidx.activity.addCallback
import androidx.annotation.IdRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import com.google.android.material.bottomnavigation.BottomNavigationView

internal fun AppCompatActivity.configurePrimaryNavigation(@IdRes currentTab: Int? = null) {
    val navigation = findViewById<BottomNavigationView>(R.id.primaryNavigation)
    // Both activities apply the system bar insets to their root layout.
    ViewCompat.setOnApplyWindowInsetsListener(navigation) { _, insets -> insets }
    if (currentTab == null) {
        // Inventory and Dashboard are outside the primary tabs.
        navigation.menu.setGroupCheckable(0, true, false)
        for (index in 0 until navigation.menu.size()) {
            navigation.menu.getItem(index).isChecked = false
        }
    } else {
        navigation.selectedItemId = currentTab
    }
    navigation.setOnItemSelectedListener { item ->
        if (item.itemId == currentTab) {
            true
        } else {
            openPrimaryTab(item.itemId)
            if (currentTab == null) finish()
            false
        }
    }
    if (currentTab == null) return
    onBackPressedDispatcher.addCallback(this) {
        if (currentTab == R.id.navHome) {
            moveTaskToBack(true)
        } else {
            openPrimaryTab(R.id.navHome)
        }
    }
}

private fun AppCompatActivity.openPrimaryTab(@IdRes destination: Int) {
    val target = when (destination) {
        R.id.navHome -> MainActivity::class.java
        R.id.navBill -> BillActivity::class.java
        else -> return
    }
    startActivity(Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
}
