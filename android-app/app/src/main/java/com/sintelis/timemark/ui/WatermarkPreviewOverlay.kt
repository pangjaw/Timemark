package com.sintelis.timemark.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sintelis.timemark.R
import com.sintelis.timemark.data.WatermarkLogoStore
import com.sintelis.timemark.domain.LocationState
import com.sintelis.timemark.domain.ScheduleCalculator
import com.sintelis.timemark.domain.WatermarkConfig
import com.sintelis.timemark.domain.WatermarkLogoGapFraction
import com.sintelis.timemark.domain.WatermarkLogoSizeFraction
import com.sintelis.timemark.domain.watermarkCoordinates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

private val RobotoCondensedFamily = FontFamily(
    Font(R.font.roboto_condensed_regular, FontWeight.Normal),
    Font(R.font.roboto_condensed_medium, FontWeight.Medium),
    Font(R.font.roboto_condensed_bold, FontWeight.Bold)
)

@Composable
fun WatermarkPreviewOverlay(
    presetDateTime: LocalDateTime,
    location: LocationState,
    config: WatermarkConfig,
    slotBadgeText: String? = null,
    includeTime: Boolean = true,
    onClickDate: (() -> Unit)? = null,
    onClickLocation: (() -> Unit)? = null,
    onClickAddress: (() -> Unit)? = null,
    onClickLogo: (() -> Unit)? = null,
    onClickBrand: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dropShadow = Shadow(
        color = Color.Black.copy(alpha = 0.85f),
        offset = Offset(0f, 2f),
        blurRadius = 6f
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val shortEdge = minOf(maxWidth, maxHeight)
        val margin = shortEdge * 0.032f
        val bottomBlockWidth = maxWidth * 0.74f - margin
        // Top-left GPS pill
        if (config.showGpsPill) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(margin)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .then(if (onClickLocation != null) Modifier.clickable(onClick = onClickLocation) else Modifier)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = location.watermarkCoordinates(config.coordinateFormat, config.accuracyUnit).ifBlank { "Menunggu GPS" },
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = RobotoCondensedFamily
                )
            }
        }

        // Top-right slot badge (preview-only indicator, not stamped into final JPEG)
        if (!slotBadgeText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(margin)
                    .clip(RoundedCornerShape(6.dp))
                    .background(TimemarkOrange.copy(alpha = 0.9f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = slotBadgeText,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Bottom-left bar + tanggal tanpa box + 2-line address
        val hasAddress = config.showAddress && (location.addressLine1.isNotBlank() || location.addressLine2.isNotBlank() || onClickAddress != null)
        val hasText = config.showDate || hasAddress
        Column(Modifier.align(Alignment.BottomStart).padding(margin), verticalArrangement = Arrangement.spacedBy(shortEdge * WatermarkLogoGapFraction)) {
            if (config.showLogo) {
                val context = LocalContext.current
                val logo = produceState<android.graphics.Bitmap?>(null, config.logoFileName, context) {
                    value = withContext(Dispatchers.IO) { WatermarkLogoStore.load(context, config.logoFileName) }
                }
                logo.value?.let { bitmap ->
                    val aspect = bitmap.width.toFloat() / bitmap.height
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Logo watermark",
                        modifier = Modifier.width(shortEdge * WatermarkLogoSizeFraction * minOf(1f, aspect))
                            .aspectRatio(aspect)
                            .then(if (onClickLogo != null) Modifier.clickable(onClick = onClickLogo) else Modifier)
                    )
                }
            }
            if (hasText) {
                Row(
                    modifier = Modifier.width(bottomBlockWidth).height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(shortEdge * 0.018f)
                ) {
                    val barWidth = shortEdge * 0.0085f
                    Box(
                        modifier = Modifier.width(barWidth).fillMaxHeight()
                            .clip(RoundedCornerShape(barWidth / 2)).background(Color(config.accentColor.argb))
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(shortEdge * 0.014f)) {
                        if (config.showDate) {
                            val dateText = if (includeTime) {
                                ScheduleCalculator.formatWatermarkDateTime(presetDateTime, config.dateFormatStyle)
                            } else {
                                ScheduleCalculator.formatWatermarkDateOnly(presetDateTime, config.dateFormatStyle)
                            }
                            Text(
                                text = dateText,
                                modifier = if (onClickDate != null) Modifier.clickable(onClick = onClickDate) else Modifier,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(Color.White, 12.sp, FontWeight.Bold, fontFamily = RobotoCondensedFamily, shadow = dropShadow)
                            )
                        }
                        if (hasAddress) {
                            val addresses = listOf(location.addressLine1, location.addressLine2).filter { it.isNotBlank() }
                            Column(
                                modifier = if (onClickAddress != null) Modifier.clickable(onClick = onClickAddress) else Modifier,
                                verticalArrangement = Arrangement.spacedBy(shortEdge * 0.008f)
                            ) {
                                addresses.ifEmpty { listOf("Atur alamat") }.forEach { line ->
                                    Text(
                                        text = line,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(Color.White, 11.sp, fontFamily = RobotoCondensedFamily, shadow = dropShadow)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom-right branding
        if (config.brandTopText.isNotBlank() || config.brandSubText.isNotBlank() || onClickBrand != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(margin)
                    .then(if (onClickBrand != null) Modifier.clickable(onClick = onClickBrand) else Modifier),
                horizontalAlignment = Alignment.End
            ) {
                if (config.brandTopText.isBlank() && config.brandSubText.isBlank()) {
                    Text(
                        text = "+ Brand",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 11.sp,
                        fontFamily = RobotoCondensedFamily,
                        style = TextStyle(shadow = dropShadow)
                    )
                }
                if (config.brandTopText.isNotBlank()) {
                    if (config.brandTopText.equals("Timemark", ignoreCase = true)) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = TimemarkGold, fontWeight = FontWeight.Bold)) {
                                    append("Time")
                                }
                                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                                    append("mark")
                                }
                            },
                            fontSize = 13.sp,
                            fontFamily = RobotoCondensedFamily,
                            style = TextStyle(shadow = dropShadow)
                        )
                    } else {
                        Text(
                            text = config.brandTopText,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontFamily = RobotoCondensedFamily,
                            fontSize = 13.sp,
                            style = TextStyle(shadow = dropShadow)
                        )
                    }
                }
                if (config.brandSubText.isNotBlank()) {
                    Text(
                        text = config.brandSubText,
                        color = Color.White.copy(alpha = 0.92f),
                        fontWeight = FontWeight.Medium,
                        fontFamily = RobotoCondensedFamily,
                        fontSize = 11.sp,
                        style = TextStyle(shadow = dropShadow)
                    )
                }
            }
        }
    }
}
