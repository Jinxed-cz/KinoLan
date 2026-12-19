package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

@Composable
fun FuturisticBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val bg = MaterialTheme.colorScheme.background
  val isLight = bg.luminance() > 0.5f
  val primaryGlow = MaterialTheme.colorScheme.primary
  val secondaryGlow = MaterialTheme.colorScheme.secondary
  val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = if (isLight) 0.16f else 0.14f)
  val primaryAlpha = if (isLight) 0.10f else 0.14f
  val secondaryAlpha = if (isLight) 0.08f else 0.12f

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(bg)
        .drawBehind {
          // Subtle cyber-radial ambient glow top-left & bottom-right
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = primaryAlpha), Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.08f),
                radius = size.maxDimension * 0.48f,
              ),
            radius = size.maxDimension * 0.48f,
            center = Offset(size.width * 0.12f, size.height * 0.08f),
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(secondaryGlow.copy(alpha = secondaryAlpha), Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.88f),
                radius = size.maxDimension * 0.46f,
              ),
            radius = size.maxDimension * 0.46f,
            center = Offset(size.width * 0.92f, size.height * 0.88f),
          )

          // Precision HUD micro-grid
          val stepPx = 48.dp.toPx()
          var x = stepPx
          while (x < size.width) {
            drawLine(
              color = gridColor,
              start = Offset(x, 0f),
              end = Offset(x, size.height),
              strokeWidth = 0.6f,
            )
            x += stepPx
          }
          var y = stepPx
          while (y < size.height) {
            drawLine(
              color = gridColor,
              start = Offset(0f, y),
              end = Offset(size.width, y),
              strokeWidth = 0.6f,
            )
            y += stepPx
          }
        },
    content = content,
  )
}
