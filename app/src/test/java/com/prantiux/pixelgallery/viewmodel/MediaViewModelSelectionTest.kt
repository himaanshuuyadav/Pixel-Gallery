package com.prantiux.pixelgallery.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaViewModelSelectionTest {

    @Test
    fun toggleSelection_addsRemovesAndExitsWhenEmpty() {
        val vm = MediaViewModel()

        vm.enterSelectionMode(10L)
        assertTrue(vm.isSelectionMode.value)
        assertEquals(setOf(10L), vm.selectedItems.value)

        vm.toggleSelection(20L)
        assertEquals(setOf(10L, 20L), vm.selectedItems.value)

        vm.toggleSelection(10L)
        assertEquals(setOf(20L), vm.selectedItems.value)
        assertTrue(vm.isSelectionMode.value)

        vm.toggleSelection(20L)
        assertTrue(vm.selectedItems.value.isEmpty())
        assertFalse(vm.isSelectionMode.value)
    }

    @Test
    fun selectAll_andExitSelectionMode_resetStateCleanly() {
        val vm = MediaViewModel()
        vm.enterSelectionMode(1L)
        vm.selectAll(listOf(1L, 2L, 3L, 2L))
        assertEquals(setOf(1L, 2L, 3L), vm.selectedItems.value)

        vm.deselectItem(2L)
        assertEquals(setOf(1L, 3L), vm.selectedItems.value)

        vm.exitSelectionMode()
        assertFalse(vm.isSelectionMode.value)
        assertTrue(vm.selectedItems.value.isEmpty())
    }
}
