package com.prantiux.pixelgallery.ui.screens.edit.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Brightness
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class EditViewModelTest {

    private lateinit var context: Context
    private lateinit var tempImageFile: File

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        tempImageFile = File(context.cacheDir, "edit_vm_test_source.png")
        val bmp = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawColor(Color.rgb(80, 100, 120))
        FileOutputStream(tempImageFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bmp.recycle()
    }

    @After
    fun tearDown() {
        if (tempImageFile.exists()) tempImageFile.delete()
    }

    private suspend fun waitUntil(timeoutMs: Long = 5000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            delay(40L)
        }
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    @Test
    fun adjustment_autoEnhance_undoRedo_andRotate_pipelineWorks() = runBlocking {
        val vm = EditViewModel()
        vm.setSourceData(context, Uri.fromFile(tempImageFile))
        waitUntil { vm.originalBitmap.value != null }

        assertFalse(vm.canUndo.value)
        assertFalse(vm.canRedo.value)
        assertFalse(vm.canSave.value)

        // Apply brightness adjustment
        vm.applyAdjustment(Brightness(0.25f))
        waitUntil { vm.appliedAdjustments.value.isNotEmpty() }
        assertTrue(vm.canUndo.value)
        assertTrue(vm.canSave.value)

        val editedPixel = vm.currentBitmap.value?.getPixel(16, 16)
        assertNotNull(editedPixel)
        assertTrue(Color.red(editedPixel!!) > 80)

        // Apply Auto Enhance preset (adds/updates Brightness, Contrast, Saturation, Warmth)
        val countBeforeEnhance = vm.appliedAdjustments.value.size
        vm.autoEnhance()
        waitUntil { vm.appliedAdjustments.value.size >= 4 && vm.appliedAdjustments.value.size > countBeforeEnhance }
        assertTrue(vm.canUndo.value)

        // Undo Auto Enhance -> reverts back to single Brightness adjustment and enables Redo
        vm.removeLast()
        waitUntil { vm.canRedo.value && vm.appliedAdjustments.value.size == countBeforeEnhance }
        assertTrue(vm.canRedo.value)

        // Redo restores Auto Enhance
        vm.redoLast()
        waitUntil { !vm.canRedo.value && vm.appliedAdjustments.value.size >= 4 }
        assertEquals(4, vm.appliedAdjustments.value.size)

        // Rotate 90 degrees swaps width & height cleanly (64x32 -> 32x64)
        val wBefore = vm.currentBitmap.value!!.width
        val hBefore = vm.currentBitmap.value!!.height
        vm.applyRotate90()
        waitUntil { vm.currentBitmap.value?.width == hBefore }
        assertEquals(wBefore, vm.currentBitmap.value!!.height)
    }
}
