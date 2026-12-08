package com.prantiux.pixelgallery.ui.screens.edit.editor.utils

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.net.Uri
import android.widget.Toast

fun Context.getEditImageCapableApps(): List<ResolveInfo> {
    return try {
        val intent1 = Intent(Intent.ACTION_EDIT).apply {
            setDataAndType(Uri.parse("content://media/external/images/media/1"), "image/*")
        }
        val intent2 = Intent(Intent.ACTION_EDIT).apply {
            type = "image/*"
        }
        val list1 = packageManager.queryIntentActivities(intent1, 0)
        val list2 = packageManager.queryIntentActivities(intent2, 0)
        (list1 + list2)
            .distinctBy { it.activityInfo.packageName }
            .filterNot { it.activityInfo.packageName == packageName }
    } catch (e: Exception) {
        emptyList()
    }
}

fun Context.launchEditImageIntent(packageName: String, activityName: String? = null, uri: Uri) {
    try {
        val intent = Intent(Intent.ACTION_EDIT).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            setDataAndType(uri, "image/*")
            putExtra("mimeType", "image/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!activityName.isNullOrEmpty()) {
                component = android.content.ComponentName(packageName, activityName)
            } else {
                setPackage(packageName)
            }
        }
        startActivity(intent)
    } catch (e: Exception) {
        try {
            val fallback = Intent(Intent.ACTION_EDIT).apply {
                setDataAndType(uri, "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage(packageName)
            }
            startActivity(fallback)
        } catch (e2: Exception) {
            android.util.Log.e("ExternalAppUtils", "Failed to launch image editor", e2)
            Toast.makeText(this, "Could not open image editor", Toast.LENGTH_SHORT).show()
        }
    }
}

fun Context.getEditVideoCapableApps(): List<ResolveInfo> {
    return try {
        val intent = Intent(Intent.ACTION_EDIT).apply {
            setDataAndType(Uri.parse("content://media/external/video/media/1"), "video/*")
        }
        val resolveInfoList = packageManager.queryIntentActivities(intent, 0)
        resolveInfoList
            .distinctBy { it.activityInfo.packageName }
            .filterNot { it.activityInfo.packageName == packageName }
    } catch (e: Exception) {
        emptyList()
    }
}

fun Context.launchEditVideoIntent(packageName: String, activityName: String? = null, uri: Uri) {
    try {
        val intent = Intent(Intent.ACTION_EDIT).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            setDataAndType(uri, "video/*")
            putExtra("mimeType", "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!activityName.isNullOrEmpty()) {
                component = android.content.ComponentName(packageName, activityName)
            } else {
                setPackage(packageName)
            }
        }
        startActivity(intent)
    } catch (e: Exception) {
        try {
            val fallback = Intent(Intent.ACTION_EDIT).apply {
                setDataAndType(uri, "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage(packageName)
            }
            startActivity(fallback)
        } catch (e2: Exception) {
            android.util.Log.e("ExternalAppUtils", "Failed to launch video editor", e2)
            Toast.makeText(this, "Could not open video editor", Toast.LENGTH_SHORT).show()
        }
    }
}
