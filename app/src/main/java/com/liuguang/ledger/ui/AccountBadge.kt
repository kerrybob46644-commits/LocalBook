package com.liuguang.ledger.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuguang.ledger.R
import com.liuguang.ledger.data.AccountType
import com.liuguang.ledger.ui.theme.LocalDarkTheme

fun AccountType.accountIconRes(): Int? = when (this) {
    AccountType.WECHAT -> R.drawable.ic_account_wechat
    AccountType.ALIPAY -> R.drawable.ic_account_alipay
    AccountType.QQ -> R.drawable.ic_account_qq
    AccountType.DIGITAL_YUAN -> R.drawable.ic_account_digital_yuan
    else -> null
}

fun AccountType.brandColor(): Color = when (this) {
    AccountType.WECHAT -> Color(0xFF07C160)
    AccountType.ALIPAY -> Color(0xFF1677FF)
    AccountType.QQ -> Color(0xFF12B7F5)
    AccountType.DIGITAL_YUAN -> Color(0xFFE60012)
    else -> Color.Unspecified
}

@Composable
fun AccountBadge(
    type: AccountType,
    modifier: Modifier = Modifier,
    iconTint: Color = Color.Unspecified,
    iconSize: Dp = 20.dp,
    emojiSize: Int = 20
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.8f))
            .border(
                width = 1.dp,
                color = if (dark) Color.White.copy(alpha = 0.10f) else Color(0x268C8C8C),
                shape = RoundedCornerShape(14.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        val res = type.accountIconRes()
        if (res != null) {
            val tint = if (iconTint != Color.Unspecified) iconTint else type.brandColor()
            Image(
                painter = painterResource(res),
                contentDescription = type.label,
                modifier = Modifier.size(iconSize),
                colorFilter = ColorFilter.tint(tint)
            )
        } else {
            Text(text = type.emoji, fontSize = emojiSize.sp)
        }
    }
}
