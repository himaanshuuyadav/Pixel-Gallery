package com.prantiux.pixelgallery.ui.utils

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.MultiplePermissionsState

object PermissionUtils {

    fun getRequiredMediaPermissions(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            listOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            listOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
        } else {
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun hasMediaPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val fullImages = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
            val fullVideos = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            val userSelected = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
            (fullImages && fullVideos) || userSelected
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun isMediaPermissionGranted(results: Map<String, Boolean>): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val fullImages = results[Manifest.permission.READ_MEDIA_IMAGES] == true
            val fullVideos = results[Manifest.permission.READ_MEDIA_VIDEO] == true
            val userSelected = results[Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED] == true
            (fullImages && fullVideos) || userSelected
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            results[Manifest.permission.READ_MEDIA_IMAGES] == true &&
            results[Manifest.permission.READ_MEDIA_VIDEO] == true
        } else {
            results[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        }
    }

    @OptIn(ExperimentalPermissionsApi::class)
    fun isMediaPermissionGranted(permissionsState: MultiplePermissionsState): Boolean {
        if (permissionsState.allPermissionsGranted) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val userSelected = permissionsState.permissions.any {
                it.permission == Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED &&
                it.status == com.google.accompanist.permissions.PermissionStatus.Granted
            }
            if (userSelected) return true
            val imagesGranted = permissionsState.permissions.any {
                it.permission == Manifest.permission.READ_MEDIA_IMAGES &&
                it.status == com.google.accompanist.permissions.PermissionStatus.Granted
            }
            val videosGranted = permissionsState.permissions.any {
                it.permission == Manifest.permission.READ_MEDIA_VIDEO &&
                it.status == com.google.accompanist.permissions.PermissionStatus.Granted
            }
            return imagesGranted && videosGranted
        }
        return false
    }

    fun hasPartialMediaAccess(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        val fullImages = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        val fullVideos = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        val userSelected = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        return userSelected && !(fullImages && fullVideos)
    }

    @OptIn(ExperimentalPermissionsApi::class)
    fun hasPartialMediaAccess(permissionsState: MultiplePermissionsState): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        if (permissionsState.allPermissionsGranted) return false
        val userSelected = permissionsState.permissions.any {
            it.permission == Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED &&
            it.status == com.google.accompanist.permissions.PermissionStatus.Granted
        }
        val imagesGranted = permissionsState.permissions.any {
            it.permission == Manifest.permission.READ_MEDIA_IMAGES &&
            it.status == com.google.accompanist.permissions.PermissionStatus.Granted
        }
        val videosGranted = permissionsState.permissions.any {
            it.permission == Manifest.permission.READ_MEDIA_VIDEO &&
            it.status == com.google.accompanist.permissions.PermissionStatus.Granted
        }
        return userSelected && !(imagesGranted && videosGranted)
    }

    fun hasManageMediaPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || MediaStore.canManageMedia(context)
    }

    fun canSilentlyManageMedia(context: Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(context)
    }

    fun openManageMediaSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return try {
            val intent = Intent(
                Settings.ACTION_REQUEST_MANAGE_MEDIA,
                Uri.parse("package:${context.packageName}")
            )
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA))
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
