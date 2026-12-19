package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvInteractiveCard(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  onLongClick: (() -> Unit)? = null,
  shape: Shape = MaterialTheme.shapes.medium,
  containerColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
  selected: Boolean = false,
  content: @Composable () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isFocused) 1.028f else 1f,
      animationSpec = spring(stiffness = 500f),
      label = "tvCardScale",
    )

  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val outline = MaterialTheme.colorScheme.outline

  val borderBrush =
    when {
      isFocused || selected ->
        Brush.linearGradient(colors = listOf(primary, secondary))
      isHovered ->
        Brush.linearGradient(colors = listOf(primary.copy(alpha = 0.8f), primary.copy(alpha = 0.35f)))
      else ->
        Brush.linearGradient(colors = listOf(outline.copy(alpha = 0.7f), outline.copy(alpha = 0.25f)))
    }
  val borderWidth = if (isFocused || selected) 2.dp else 1.dp

  OutlinedCard(
    shape = shape,
    colors =
      CardDefaults.outlinedCardColors(
        containerColor =
          if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
          } else {
            containerColor
          },
      ),
    elevation =
      CardDefaults.outlinedCardElevation(
        defaultElevation = if (isFocused) 4.dp else 1.dp,
        hoveredElevation = 3.dp,
      ),
    border = BorderStroke(borderWidth, borderBrush),
    modifier =
      modifier
        .scale(scale)
        .hoverable(interactionSource = interactionSource)
        .focusable(interactionSource = interactionSource)
        .combinedClickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          onClick = onClick,
          onLongClick = onLongClick,
        ),
  ) {
    content()
  }
}
