package com.voidpp.lyricdeck.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voidpp.lyricdeck.model.ProgressBarStyle

@Composable
fun SettingsScreen(
    fontSize: Float,
    onFontSizeChange: (Float) -> Unit,
    progressStyle: ProgressBarStyle,
    onProgressStyleChange: (ProgressBarStyle) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Settings",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Font size
        Text(
            text = "Lyrics Font Size: ${fontSize.toInt()} sp",
            color = Color.White,
            fontSize = 18.sp,
        )
        Slider(
            value = fontSize,
            onValueChange = onFontSizeChange,
            valueRange = 12f..48f,
            modifier = Modifier.padding(vertical = 8.dp),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.2f),
            ),
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Progress bar style
        Text(text = "Progress Bar Style", color = Color.White, fontSize = 18.sp)
        Spacer(modifier = Modifier.height(8.dp))

        ProgressBarStyle.entries.forEach { style ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onProgressStyleChange(style) }
                    .padding(vertical = 4.dp),
            ) {
                RadioButton(
                    selected = progressStyle == style,
                    onClick = { onProgressStyleChange(style) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = MaterialTheme.colorScheme.primary,
                        unselectedColor = Color.White.copy(alpha = 0.5f),
                    ),
                )
                Text(
                    text = style.displayName,
                    color = Color.White,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Credits",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Lyrics powered by LRCLIB",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp,
        )
        Text(
            text = "Designed for Workout Efficiency",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp,
        )

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = "LyricDeck v1.0",
            color = Color.White.copy(alpha = 0.3f),
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}
