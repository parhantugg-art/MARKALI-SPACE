package com.markali.space.vpn

import com.markali.space.domain.VpnRuntimeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object VpnStateHolder {
    private val _state = MutableStateFlow(VpnRuntimeState())
    val state: StateFlow<VpnRuntimeState> = _state.asStateFlow()

    fun update(block: (VpnRuntimeState) -> VpnRuntimeState) {
        _state.update(block)
    }

    fun reset(note: String = "Terputus", error: String? = null) {
        _state.value = VpnRuntimeState(diagnosticsNote = note, lastError = error)
    }
}
