package com.basicfit.pplu.ui.system

internal const val FILE_SAVE_ERROR_MESSAGE =
    "Impossible d'enregistrer le fichier ici. Choisis un autre emplacement et réessaie."

internal const val FILE_SHARE_ERROR_MESSAGE =
    "Impossible d'ouvrir le menu de partage pour le moment."

internal const val FILE_READ_ERROR_MESSAGE =
    "Impossible de lire ce fichier. Vérifie qu'il est bien accessible sur l'appareil."

internal fun formatBackupParseError(rawMessage: String?): String {
    val msg = rawMessage?.trim().orEmpty()
    val isKnownHumanMessage = msg.startsWith("Le fichier ou texte de sauvegarde est vide") ||
        msg.startsWith("Ce fichier ne semble pas être une sauvegarde") ||
        msg.startsWith("Cette sauvegarde est incomplète")
    return if (isKnownHumanMessage) {
        msg
    } else {
        "Ce fichier ne semble pas être une sauvegarde PPLU valide."
    }
}

internal fun formatHealthConnectError(rawMessage: String?): String {
    val msg = rawMessage?.trim().orEmpty()
    val isKnownHumanMessage = msg.contains("indisponible", ignoreCase = true) ||
        msg.contains("Mise à jour", ignoreCase = true) ||
        msg.contains("Permission", ignoreCase = true)
    return if (isKnownHumanMessage) {
        msg
    } else {
        "Impossible d'envoyer la séance vers Santé Connect pour le moment. Réessaie plus tard."
    }
}

internal fun formatAutoBackupError(rawMessage: String?): String {
    val msg = rawMessage?.trim().orEmpty()
    val isKnownHumanMessage = msg.contains("dossier", ignoreCase = true) ||
        msg.contains("révoqué", ignoreCase = true) ||
        msg.contains("sélectionne", ignoreCase = true)
    return if (isKnownHumanMessage) {
        msg
    } else {
        "Impossible d'enregistrer la sauvegarde automatique. Vérifie le dossier choisi dans les réglages."
    }
}
