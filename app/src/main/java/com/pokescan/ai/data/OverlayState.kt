package com.pokescan.ai.data

import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OverlayState @Inject constructor() {
    val active = MutableStateFlow(false)
    val settings = MutableStateFlow<Settings?>(null)
    val notice = MutableStateFlow<String?>(null)
    val test = MutableStateFlow(false)
}
