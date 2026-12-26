package com.basicfit.pplu.ui.components

import androidx.compose.runtime.Immutable

@Immutable
data class UiSnackbarMessage(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)
