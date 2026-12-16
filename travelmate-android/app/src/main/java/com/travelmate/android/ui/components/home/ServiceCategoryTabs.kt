package com.travelmate.android.ui.components.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Cottage
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Villa
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmNavy

@Composable
fun ServiceCategoryTabs(
    selectedCategory: HomeServiceCategory,
    onSelectCategory: (HomeServiceCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 74.dp),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color(0xFFEAF0F7))
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            val fitFiveEqually = maxWidth >= 320.dp
            val scrollState = rememberScrollState()
            Row(
                modifier = if (fitFiveEqually) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.horizontalScroll(scrollState)
                },
                horizontalArrangement = if (fitFiveEqually) Arrangement.SpaceBetween else Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeServiceCategory.entries.forEach { category ->
                    val selected = category == selectedCategory
                    ServiceCategoryTabItem(
                        category = category,
                        selected = selected,
                        onClick = { onSelectCategory(category) },
                        modifier = if (fitFiveEqually) {
                            Modifier.weight(1f)
                        } else {
                            Modifier.width(68.dp)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ServiceCategoryTabItem(
    category: HomeServiceCategory,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconColor = if (selected) TmHeroBlue else Color(0xFF4C6B91)
    val textColor = if (selected) TmHeroBlue else TmNavy

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (selected) TmIceBlue else Color(0xFFF3F7FC)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = category.label,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = category.label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 20.dp else 0.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) TmHeroBlue else Color.Transparent)
        )
    }
}

private fun categoryIcon(category: HomeServiceCategory): ImageVector = when (category) {
    HomeServiceCategory.HOTEL -> Icons.Outlined.Apartment
    HomeServiceCategory.VILLA -> Icons.Outlined.Villa
    HomeServiceCategory.HOMESTAY -> Icons.Outlined.Cottage
    HomeServiceCategory.RESORT -> Icons.Outlined.BeachAccess
    HomeServiceCategory.TOUR -> Icons.Outlined.Map
}
