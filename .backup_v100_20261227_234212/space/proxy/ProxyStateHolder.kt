package com.markali.space.proxy

import com.markali.space.domain.ProxyRuntimeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object ProxyStateHolder {
    private val _state = MutableStateFlow(ProxyRuntimeState())
    val state: StateFlow<ProxyRuntimeState> = _state.asStateFlow()

    fun update(block: (ProxyRuntimeState) -> ProxyRuntimeState) {
        _state.update(block)
    }

    fun reset(error: String? = null) {
        _state.value = ProxyRuntimeState(lastError = error)
    }
}
