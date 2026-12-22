package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class FeatureIconPalette(
    val topLight: Color,
    val midTone: Color,
    val bottomDark: Color,
    val rimLight: Color,
    val glow: Color
) {
    SAPPHIRE(
        topLight = Color(0xFF60A5FA),
        midTone = Color(0xFF2563EB),
        bottomDark = Color(0xFF1E3A8A),
        rimLight = Color(0xFFBFDBFE),
        glow = Color(0xFF3B82F6)
    ),
    EMERALD(
        topLight = Color(0xFF34D399),
        midTone = Color(0xFF059669),
        bottomDark = Color(0xFF064E3B),
        rimLight = Color(0xFFA7F3D0),
        glow = Color(0xFF10B981)
    ),
    VIOLET(
        topLight = Color(0xFFA78BFA),
        midTone = Color(0xFF7C3AED),
        bottomDark = Color(0xFF4C1D95),
        rimLight = Color(0xFFDDD6FE),
        glow = Color(0xFF8B5CF6)
    ),
    CORAL(
        topLight = Color(0xFFFB923C),
        midTone = Color(0xFFEA580C),
        bottomDark = Color(0xFF9A3412),
        rimLight = Color(0xFFFED7AA),
        glow = Color(0xFFF97316)
    ),
    CYAN(
        topLight = Color(0xFF22D3EE),
        midTone = Color(0xFF0891B2),
        bottomDark = Color(0xFF164E63),
        rimLight = Color(0xFFA5F3FC),
        glow = Color(0xFF06B6D4)
    ),
    ROSE(
        topLight = Color(0xFFFB7185),
        midTone = Color(0xFFE11D48),
        bottomDark = Color(0xFF881337),
        rimLight = Color(0xFFFECDD3),
        glow = Color(0xFFF43F5E)
    ),
    GOLD(
        topLight = Color(0xFFFCD34D),
        midTone = Color(0xFFD97706),
        bottomDark = Color(0xFF78350F),
        rimLight = Color(0xFFFEF08A),
        glow = Color(0xFFF59E0B)
    ),
    INDIGO(
        topLight = Color(0xFF818CF8),
        midTone = Color(0xFF4F46E5),
        bottomDark = Color(0xFF312E81),
        rimLight = Color(0xFFC7D2FE),
        glow = Color(0xFF6366F1)
    ),
    TEAL(
        topLight = Color(0xFF2DD4BF),
        midTone = Color(0xFF0D9488),
        bottomDark = Color(0xFF134E4A),
        rimLight = Color(0xFF99F6E4),
        glow = Color(0xFF14B8A6)
    ),
    MAGENTA(
        topLight = Color(0xFFE879F9),
        midTone = Color(0xFFC026D3),
        bottomDark = Color(0xFF701A75),
        rimLight = Color(0xFFF5D0FE),
        glow = Color(0xFFD946EF)
    ),
    SKY(
        topLight = Color(0xFF38BDF8),
        midTone = Color(0xFF0284C7),
        bottomDark = Color(0xFF0C4A6E),
        rimLight = Color(0xFFBAE6FD),
        glow = Color(0xFF0EA5E9)
    ),
    LIME(
        topLight = Color(0xFFA3E635),
        midTone = Color(0xFF65A30D),
        bottomDark = Color(0xFF365314),
        rimLight = Color(0xFFD9F99D),
        glow = Color(0xFF84CC16)
    );

    companion object {
        fun forIndex(index: Int): FeatureIconPalette = entries[index.mod(entries.size)]
    }
}

/**
 * Glossy 3D illustrated feature icon badge with layered bevels, specular sheen,
 * colored ambient elevation, inner shadow depth, and subtle floating animation.
 */
@Composable
fun FeatureIcon3D(
    icon: ImageVector,
    palette: FeatureIconPalette,
    size: Dp = 50.dp,
    cornerRadius: Dp = 16.dp,
    enableFloatAnimation: Boolean = true,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val floatOffsetY = if (enableFloatAnimation) {
        val infiniteTransition = rememberInfiniteTransition(label = "icon3d_float")
        val y by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = -2.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "icon3d_y"
        )
        y.dp
    } else {
        0.dp
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .offset(y = floatOffsetY)
            .size(size)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = palette.glow.copy(alpha = 0.55f),
                spotColor = palette.glow.copy(alpha = 0.55f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.topLight, palette.midTone, palette.bottomDark),
                    start = Offset.Zero,
                    end = Offset(0f, 160f)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Layered 3D bevel, rim light, and top specular glass highlight
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = cornerRadius.toPx()
            // Lower bevel shadow lip
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.22f),
                topLeft = Offset(0f, this.size.height * 0.84f),
                size = Size(this.size.width, this.size.height * 0.22f),
                cornerRadius = CornerRadius(r * 0.7f, r * 0.7f)
            )
            // Soft upper-left radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.rimLight.copy(alpha = 0.52f), Color.Transparent),
                    center = Offset(this.size.width * 0.28f, this.size.height * 0.22f),
                    radius = this.size.width * 0.62f
                ),
                center = Offset(this.size.width * 0.28f, this.size.height * 0.22f),
                radius = this.size.width * 0.62f
            )
            // Glossy curved specular highlight strip
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.04f))
                ),
                topLeft = Offset(this.size.width * 0.1f, this.size.height * 0.06f),
                size = Size(this.size.width * 0.8f, this.size.height * 0.36f),
                cornerRadius = CornerRadius(r * 0.65f, r * 0.65f)
            )
        }

        // Subtle dark drop shadow behind icon for tangible 3D lift
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.Black.copy(alpha = 0.26f),
            modifier = Modifier
                .size(size * 0.50f)
                .offset(x = 1.dp, y = 2.dp)
        )
        // Crisp foreground icon
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(size * 0.50f)
        )
    }
}

/**
 * Displays a generated glossy 3D artwork illustration inside a rounded squircle frame
 * with colored ambient glow, subtle rim highlight, and gentle floating motion.
 */
@Composable
fun FeatureArtwork3D(
    @androidx.annotation.DrawableRes resId: Int,
    glowColor: Color,
    size: Dp = 64.dp,
    cornerRadius: Dp = 18.dp,
    enableFloatAnimation: Boolean = true,
    floatDurationMs: Int = 2600,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val floatOffsetY = if (enableFloatAnimation) {
        val infiniteTransition = rememberInfiniteTransition(label = "artwork3d_float")
        val y by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = -3.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = floatDurationMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "artwork3d_y"
        )
        y.dp
    } else {
        0.dp
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .offset(y = floatOffsetY)
            .size(size)
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = glowColor.copy(alpha = 0.45f),
                spotColor = glowColor.copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(glowColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id = resId),
            contentDescription = contentDescription,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Subtle glossy top rim highlight for realistic 3D depth
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = cornerRadius.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)
                ),
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(this.size.width - 2.dp.toPx(), this.size.height - 2.dp.toPx()),
                cornerRadius = CornerRadius(r, r),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
            )
        }
    }
}

