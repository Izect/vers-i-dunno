package com.module.notelycompose.notes.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.module.notelycompose.notes.ui.theme.LocalCustomColors
import com.module.notelycompose.resources.vectors.IcRecorder
import com.module.notelycompose.resources.vectors.Images

@Composable
fun BluetoothDictationBanner(
    modifier: Modifier = Modifier,
    isBluetoothConnected: Boolean,
    deviceName: String?,
    isDictating: Boolean,
    partialText: String,
    onToggleDictation: () -> Unit
) {
    AnimatedVisibility(
        visible = isBluetoothConnected || isDictating,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        val backgroundColor = if (isDictating) {
            Color(0xFFE8F5E9)
        } else {
            LocalCustomColors.current.noteListBackgroundColor
        }

        val primaryColor = if (isDictating) {
            Color(0xFF2E7D32)
        } else {
            LocalCustomColors.current.bodyContentColor
        }

        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(backgroundColor)
                .border(
                    width = 1.dp,
                    color = if (isDictating) Color(0xFF81C784) else LocalCustomColors.current.floatActionButtonBorderColor,
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable { onToggleDictation() }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (isDictating) Color(0xFF4CAF50) else Color.Gray)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Images.Icons.IcRecorder,
                            contentDescription = "Microphone",
                            tint = primaryColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isBluetoothConnected) {
                                "${deviceName ?: "Bluetooth Mic"}: ${if (isDictating) "Listening (Material, L, W, H/Thick)..." else "Connected (Tap to record material)"}"
                            } else {
                                if (isDictating) "Dictation: Speak Material, L, W, H/Thick..." else "Tap to dictate material"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isDictating) Color(0xFFD32F2F) else primaryColor)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isDictating) "Stop" else "Start",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isDictating && partialText.isNotBlank()) {
                    Text(
                        text = "“$partialText”",
                        fontSize = 12.sp,
                        fontStyle = FontStyle.Italic,
                        color = primaryColor.copy(alpha = 0.85f),
                        modifier = Modifier.padding(top = 4.dp, start = 18.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
