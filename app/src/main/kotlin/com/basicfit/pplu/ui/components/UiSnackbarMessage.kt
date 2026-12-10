package com.basicfit.pplu.ui.components

data class UiSnackbarMessage(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)
