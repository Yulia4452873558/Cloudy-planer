package com.example.planer.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.planer.R
import com.example.planer.ui.theme.LocalP
import java.time.LocalDate
import java.time.Month
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

internal fun LocalDate.isNewYearSeason(): Boolean =
    month == Month.DECEMBER || (month == Month.JANUARY && dayOfMonth <= 14)

@Composable
internal fun WinterBackdrop(
    image: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale? = null,
    artBottomInset: Dp = 0.dp,
    artBottomColor: Color = Color.Transparent,
    snowExtension: Dp = 0.dp
) {
    val dark = LocalP.current.dark
    BoxWithConstraints(modifier.background(artBottomColor)) {
        if (snowExtension > 0.dp) {
            ExtendedSnowArtwork(ImageBitmap.imageResource(image), snowExtension, Modifier.matchParentSize())
        } else {
            Image(
                painter = painterResource(image),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(bottom = if (maxWidth <= maxHeight) artBottomInset else 0.dp),
                contentScale = contentScale ?: if (maxWidth <= maxHeight) ContentScale.FillBounds else ContentScale.Crop,
                alignment = Alignment.BottomCenter
            )
        }
        if (dark) {
            Box(Modifier.fillMaxSize().background(Color(0xB31A122C)))
        }
        FallingSparkles(Modifier.fillMaxSize())
    }
}

@Composable
internal fun WinterCloud(withGift: Boolean, width: Dp, artScale: Float = 1f, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(if (withGift) R.drawable.winter_cloud_gift else R.drawable.winter_cloud_hat),
        contentDescription = null,
        modifier = modifier.width(width).height(width * 0.7f).graphicsLayer {
            scaleX = artScale
            scaleY = artScale
        },
        contentScale = ContentScale.Fit
    )
}

@Composable
internal fun NewYearSplash(date: LocalDate) {
    val c = LocalP.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        WinterBackdrop(R.drawable.winter_lights, Modifier.fillMaxSize())
        val cloudWidth = minOf(244.dp, maxWidth * 0.74f, maxHeight * 0.56f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WinterCloud(withGift = true, width = cloudWidth)
            T(stringResource(R.string.app_name), 34, FontWeight.ExtraBold, c.ink, align = TextAlign.Center)
            T(
                if (date.month == Month.DECEMBER && date.dayOfMonth < 31) "С наступающим!" else "С Новым годом!",
                16, FontWeight.SemiBold, c.muted, align = TextAlign.Center
            )
        }
    }
}

/** Нижняя полоса сугроба продолжается за элементами управления. */
@Composable
private fun ExtendedSnowArtwork(image: ImageBitmap, snowExtension: Dp, modifier: Modifier) {
    Canvas(modifier) {
        val width = size.width.roundToInt()
        val height = size.height.roundToInt()
        if (width < 1 || height < 2) return@Canvas

        val snowStart = (image.height * 0.94f).toInt()
        val snowHeight = snowExtension.roundToPx().coerceIn(1, height / 2)
        val sceneHeight = height - snowHeight
        drawImage(
            image, srcSize = IntSize(image.width, snowStart),
            dstSize = IntSize(width, sceneHeight)
        )
        drawImage(
            image, srcOffset = IntOffset(0, snowStart), srcSize = IntSize(image.width, image.height - snowStart),
            dstOffset = IntOffset(0, sceneHeight), dstSize = IntSize(width, snowHeight)
        )
        val powder = Color(0xFFDAC9F4)
        drawRect(
            Brush.verticalGradient(
                0f to powder.copy(alpha = 0f),
                0.38f to powder.copy(alpha = 0.83f),
                1f to powder.copy(alpha = 0.9f),
                startY = sceneHeight.toFloat(),
                endY = height.toFloat()
            ),
            topLeft = Offset(0f, sceneHeight.toFloat()),
            size = Size(width.toFloat(), snowHeight.toFloat())
        )
    }
}

@Composable
internal fun NeonSnowflake(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val radius = size.minDimension * 0.29f
        if (radius <= 0f) return@Canvas
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFB38BFF).copy(alpha = 0.48f), Color.Transparent),
                center = center,
                radius = radius * 1.65f
            ),
            radius * 1.65f
        )
        drawSnowflake(center, radius, Color(0xFFB48CFF).copy(alpha = 0.42f), radius * 0.3f)
        drawSnowflake(center, radius, Color.White, radius * 0.15f)
    }
}

private val flakeArms = List(6) { arm ->
    val angle = (arm * 60 - 90) * kotlin.math.PI / 180
    Offset(cos(angle).toFloat(), sin(angle).toFloat())
}

private fun DrawScope.drawSnowflake(at: Offset, radius: Float, color: Color, stroke: Float) {
    for (direction in flakeArms) {
        val arm = direction * radius
        val side = Offset(-arm.y, arm.x) * 0.20f
        val fork = at + arm * 0.58f
        drawLine(color, at, at + arm, stroke, StrokeCap.Round)
        drawLine(color, fork, at + arm * 0.78f + side, stroke, StrokeCap.Round)
        drawLine(color, fork, at + arm * 0.78f - side, stroke, StrokeCap.Round)
    }
}

private data class Sparkle(val x: Float, val phase: Float, val speed: Int, val radius: Float)

@Composable
private fun FallingSparkles(modifier: Modifier) {
    val particles = remember {
        val random = Random(26)
        List(26) {
            Sparkle(random.nextFloat(), random.nextFloat(), random.nextInt(1, 4), 0.75f + random.nextFloat() * 1.1f)
        }
    }
    val animation = rememberInfiniteTransition(label = "holiday sparkle")
    val time = animation.animateFloat(0f, 1f, infiniteRepeatable(tween(30_000, easing = LinearEasing)), label = "fall")
    Canvas(modifier) {
        val cycle = time.value
        particles.forEachIndexed { index, particle ->
            val fraction = (particle.phase + cycle * particle.speed) % 1f
            val sway = sin(fraction * 6.283185 + index).toFloat() * 8.dp.toPx()
            val at = Offset(particle.x * size.width + sway, fraction * size.height)
            val edge = minOf(fraction * 8f, (1f - fraction) * 8f, 1f)
            val radius = particle.radius.dp.toPx()
            val color = Color.White.copy(alpha = edge * 0.74f)
            if (index % 5 == 0) {
                drawSnowflake(at, radius * 2.5f, color, radius * 0.45f)
            } else {
                drawCircle(color, radius, at)
            }
        }
    }
}
