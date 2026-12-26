package com.basicfit.pplu.ui

import com.basicfit.pplu.ui.system.FILE_READ_ERROR_MESSAGE
import com.basicfit.pplu.ui.system.FILE_SAVE_ERROR_MESSAGE
import com.basicfit.pplu.ui.system.FILE_SHARE_ERROR_MESSAGE
import com.basicfit.pplu.ui.system.formatAutoBackupError
import com.basicfit.pplu.ui.system.formatBackupParseError
import com.basicfit.pplu.ui.system.formatHealthConnectError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumanErrorMessagesTest {

    @Test
    fun fileErrorMessagesAreHumanAndActionable() {
        assertTrue(FILE_SAVE_ERROR_MESSAGE.contains("Impossible d'enregistrer"))
        assertTrue(FILE_SHARE_ERROR_MESSAGE.contains("partage"))
        assertTrue(FILE_READ_ERROR_MESSAGE.contains("Impossible de lire"))
    }

    @Test
    fun formatBackupParseErrorPreservesKnownMessagesAndMasksRawExceptions() {
        assertEquals(
            "Le fichier ou texte de sauvegarde est vide.",
            formatBackupParseError("Le fichier ou texte de sauvegarde est vide.")
        )
        assertEquals(
            "Cette sauvegarde est incomplète ou non reconnue.",
            formatBackupParseError("Cette sauvegarde est incomplète ou non reconnue.")
        )
        assertEquals(
            "Ce fichier ne semble pas être une sauvegarde PPLU valide.",
            formatBackupParseError("Unexpected JSON token at offset 0: Expected start of the object '{'")
        )
        assertEquals(
            "Ce fichier ne semble pas être une sauvegarde PPLU valide.",
            formatBackupParseError(null)
        )
    }

    @Test
    fun formatHealthConnectErrorPreservesKnownMessagesAndMasksRawExceptions() {
        assertEquals(
            "Health Connect indisponible sur cet appareil",
            formatHealthConnectError("Health Connect indisponible sur cet appareil")
        )
        assertEquals(
            "Mise à jour de Health Connect requise",
            formatHealthConnectError("Mise à jour de Health Connect requise")
        )
        assertEquals(
            "Permission d'écriture Health Connect manquante",
            formatHealthConnectError("Permission d'écriture Health Connect manquante")
        )
        assertEquals(
            "Impossible d'envoyer la séance vers Santé Connect pour le moment. Réessaie plus tard.",
            formatHealthConnectError("android.os.DeadObjectException: binder died")
        )
    }

    @Test
    fun formatAutoBackupErrorPreservesKnownMessagesAndMasksRawExceptions() {
        assertEquals(
            "L'accès au dossier a été révoqué. Sélectionne-le à nouveau.",
            formatAutoBackupError("L'accès au dossier a été révoqué. Sélectionne-le à nouveau.")
        )
        assertEquals(
            "Choisis d'abord un dossier de sauvegarde automatique.",
            formatAutoBackupError("Choisis d'abord un dossier de sauvegarde automatique.")
        )
        assertEquals(
            "Impossible d'enregistrer la sauvegarde automatique. Vérifie le dossier choisi dans les réglages.",
            formatAutoBackupError("java.io.IOException: ENOSPC")
        )
    }
}
