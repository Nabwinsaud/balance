package com.balance.ledger.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

fun Modifier.clipToRounded(radius: Int = 14): Modifier = clip(RoundedCornerShape(radius.dp))
fun Modifier.clickableRow(onClick: () -> Unit): Modifier = clickable(onClick = onClick)
