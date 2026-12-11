package com.basicfit.pplu.platform.health

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.PpluTheme

class HealthConnectRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            PpluTheme {
                Scaffold(
                    containerColor = ObsidianColors.Background
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = ObsidianColors.Surface,
                            border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = ObsidianColors.SuccessLight,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "Confidentialité & Health Connect",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ObsidianColors.TextPrimary
                                )
                                Text(
                                    text = "PPLU Basic-Fit fonctionne 100 % hors-ligne sur votre appareil, sans compte ni serveur distant.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ObsidianColors.TextSecondary
                                )
                                Text(
                                    text = "La permission d'écriture Health Connect sert uniquement à enregistrer vos séances de musculation archivées (titre, durée, tonnage, nombre de séries) afin qu'elles apparaissent dans Samsung Health ou Google Fit.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ObsidianColors.TextSecondary
                                )
                                Text(
                                    text = "Aucune donnée de santé n'est lue, collectée ou partagée avec un tiers.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ObsidianColors.SuccessLight,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = { finish() },
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ObsidianColors.Primary,
                                        contentColor = androidx.compose.ui.graphics.Color.White
                                    )
                                ) {
                                    Text("Fermer", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
