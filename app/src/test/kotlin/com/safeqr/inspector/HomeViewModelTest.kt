package com.safeqr.inspector

import com.safeqr.inspector.ui.home.HomeViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeViewModelTest {
    @Test
    fun increment_updatesCounterState() {
        val viewModel = HomeViewModel()
        assertEquals(0, viewModel.uiState.value.count)

        viewModel.increment()
        assertEquals(1, viewModel.uiState.value.count)

        viewModel.reset()
        assertEquals(0, viewModel.uiState.value.count)
    }
}
