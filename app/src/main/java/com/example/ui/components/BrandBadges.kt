package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.ProviderCatalog
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.BrandPrimary

@Composable
fun DrDataLogoMark(
    size: Dp = 44.dp,
    containerColor: Color = BrandPrimary,
    accentColor: Color = AccentCyan
) {
    Image(
        painter = painterResource(R.drawable.dr_data_icon_mark),
        contentDescription = "Dr Data logo",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
    )
}

@Composable
fun ProviderBadge(
    code: String,
    size: Dp = 40.dp,
    selected: Boolean = false
) {
    val info = ProviderCatalog.badgeFor(code)
    val shape = RoundedCornerShape(12.dp)
    val isTelecomLogo = info.code.equals("MTN", true) ||
        info.code.equals("Airtel", true) ||
        info.code.equals("GLO", true) ||
        info.code.equals("9mobile", true)
    if (info.logoRes != null && isTelecomLogo) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .then(
                    if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(info.logoRes),
                contentDescription = "${info.name} logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else if (info.logoRes != null) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(Color.White)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else Color(0xFFE2E8F0),
                    shape = shape
                )
                .padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(info.logoRes),
                contentDescription = "${info.name} logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(10.dp))
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(info.bgColor)
                .then(
                    if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = info.shortLabel,
                color = info.fgColor,
                fontWeight = FontWeight.Bold,
                fontSize = if (info.shortLabel.length <= 3) 12.sp else 9.5.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun NetworkDetectedPill(network: String?) {
    if (network == null) return
    val info = ProviderCatalog.badgeFor(network)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(info.bgColor.copy(alpha = 0.16f))
            .border(1.dp, info.bgColor.copy(alpha = 0.50f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (info.logoRes != null) {
            Image(
                painter = painterResource(info.logoRes),
                contentDescription = "${info.name} logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(16.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(info.bgColor)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = network,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun NetworkCircleLogo(
    code: String,
    size: Dp = 44.dp
) {
    val info = ProviderCatalog.badgeFor(code)
    if (info.logoRes != null) {
        Image(
            painter = painterResource(info.logoRes),
            contentDescription = "${info.name} logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(info.bgColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = info.shortLabel.take(3),
                color = info.fgColor,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}
