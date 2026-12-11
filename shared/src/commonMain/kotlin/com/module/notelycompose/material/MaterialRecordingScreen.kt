package com.module.notelycompose.material

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.module.notelycompose.notes.ui.theme.LocalCustomColors
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun MaterialRecordingScreen(
    audioPath: String,
    navigateBack: () -> Unit,
    viewModel: MaterialRecordingViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    DisposableEffect(Unit) {
        viewModel.requestPermission()
        viewModel.startRecording(audioPath)
        onDispose {
            viewModel.stopRecording()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = LocalCustomColors.current.bodyBackgroundColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Material Voice Input",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = LocalCustomColors.current.bodyContentColor
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LocalCustomColors.current.noteListBackgroundColor)
                        .border(1.dp, LocalCustomColors.current.floatActionButtonBorderColor, RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = "Live Transcription:",
                            fontWeight = FontWeight.SemiBold,
                            color = LocalCustomColors.current.bodyContentColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = uiState.transcribedText.ifEmpty { "Listening for material, length, width, height, thickness..." },
                            color = LocalCustomColors.current.bodyContentColor
                        )
                    }
                }

                uiState.parsedMaterial?.let { material ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = "Parsed Material: ${material.materialName}", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                            Text(text = "Length: ${material.length}", color = Color(0xFF1B5E20))
                            Text(text = "Width: ${material.width}", color = Color(0xFF1B5E20))
                            Text(text = "Height: ${material.height}", color = Color(0xFF1B5E20))
                            Text(text = "Thickness: ${material.thickness}", color = Color(0xFF1B5E20))
                            HorizontalDivider(color = Color(0xFFC8E6C9))
                            Text(text = "Volume: ${material.volume}", fontWeight = FontWeight.SemiBold, color = Color(0xFF1B5E20))
                        }
                    }
                }
            }

            Button(
                onClick = {
                    viewModel.stopRecording()
                    navigateBack()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(text = if (uiState.isRecording) "Stop Recording & Save" else "Done", color = Color.White, fontSize = 16.sp)
            }
        }
    }
}
