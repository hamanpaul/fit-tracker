package com.hamanpaul.healthintegrator.ui.training.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.training.model.Fatigue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FatigueChips(selected: Fatigue?, onSelect: (Fatigue?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Fatigue.entries.forEach { f ->
            FilterChip(
                selected = selected == f,
                onClick = { onSelect(if (selected == f) null else f) },
                label = { Text(f.label) },
            )
        }
    }
}
