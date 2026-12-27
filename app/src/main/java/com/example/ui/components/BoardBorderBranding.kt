package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Renders the 4 brand/sponsor titles tucked directly into the outer board bezel
 * so zero playable 5x5 cell space is ever sacrificed:
 * - Top: "Vikasit Bharat Technologies"
 * - Bottom: "123pdfworld.com"
 * - Left: Trident Rider icon + full Varanasi movie title logo (rotated -90°)
 * - Right: "Contact ceo@123pdfworld.com to place your Ad here" (rotated +90°, tappable mailto)
 */
@Composable
fun BoardLeftVaranasiBorderStamp(
    stripWidth: Dp,
    stripHeight: Dp,
    modifier: Modifier = Modifier
) {
    val riderCd = stringResource(R.string.promo_trident_rider_cd)
    val logoCd = stringResource(R.string.promo_varanasi_title)
    val iconSize = (stripWidth * 0.86f).coerceIn(18.dp, 34.dp)
    val logoVisualW = (stripHeight * 0.56f).coerceIn(96.dp, 220.dp)
    val logoVisualH = (stripWidth * 0.90f).coerceIn(20.dp, 40.dp)

    Box(
        modifier = modifier
            .width(stripWidth)
            .height(stripHeight)
            .testTag("board_border_left_varanasi"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.layout { measurable, constraints ->
                val targetW = (logoVisualW + iconSize + 6.dp).roundToPx()
                val targetH = logoVisualH.roundToPx()
                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = 0,
                        maxWidth = targetW.coerceAtLeast(stripHeight.roundToPx() - 8),
                        minHeight = 0,
                        maxHeight = targetH.coerceAtLeast(stripWidth.roundToPx())
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.placeWithLayer(
                        x = (placeable.height - placeable.width) / 2,
                        y = (placeable.width - placeable.height) / 2
                    ) {
                        rotationZ = -90f
                    }
                }
            }
        ) {
            Image(
                painter = painterResource(id = R.drawable.coin_bull_idle_front),
                contentDescription = riderCd,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(iconSize)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Image(
                painter = painterResource(id = R.drawable.logo_varanasi_printed),
                contentDescription = logoCd,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(logoVisualW)
                    .height(logoVisualH)
            )
        }
    }
}

@Composable
fun BoardRightAdBorderStamp(
    stripWidth: Dp,
    stripHeight: Dp,
    textColor: Color,
    emailColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefix = stringResource(R.string.board_ad_contact_prefix)
    val email = stringResource(R.string.board_ad_contact_email)
    val suffix = stringResource(R.string.board_ad_contact_suffix)
    val subject = stringResource(R.string.board_ad_email_subject)
    val adCd = stringResource(R.string.board_ad_contact_cd)

    val styledText = buildAnnotatedString {
        append(prefix)
        append(" ")
        withStyle(SpanStyle(color = emailColor, fontWeight = FontWeight.Bold)) {
            append(email)
        }
        append(" ")
        append(suffix)
    }

    val fontSize = (stripWidth.value * 0.30f).coerceIn(7.5f, 11.5f).sp

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .width(stripWidth)
            .height(stripHeight)
            .semantics { contentDescription = adCd }
            .testTag("board_border_right_ad")
            .clickable {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:$email")
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                }
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, "$prefix $email", Toast.LENGTH_SHORT).show()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = styledText,
            fontSize = fontSize,
            lineHeight = fontSize * 1.1f,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.layout { measurable, constraints ->
                val maxLen = (stripHeight - 10.dp).roundToPx().coerceAtLeast(80)
                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = 0,
                        maxWidth = maxLen,
                        minHeight = 0,
                        maxHeight = stripWidth.roundToPx().coerceAtLeast(18)
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.placeWithLayer(
                        x = (placeable.height - placeable.width) / 2,
                        y = (placeable.width - placeable.height) / 2
                    ) {
                        rotationZ = 90f
                    }
                }
            }
        )
    }
}

@Composable
fun BoardHorizontalBorderLabel(
    text: String,
    stripHeight: Dp,
    textColor: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val fontSize = (stripHeight.value * 0.42f).coerceIn(8.5f, 13f).sp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stripHeight)
            .padding(horizontal = 24.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
