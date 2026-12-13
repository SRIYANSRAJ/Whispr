package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.WHISPR_FEATURE_GUIDES
import com.example.ui.theme.WhisprAccent
import com.example.ui.theme.WhisprMuted
import com.example.ui.theme.WhisprLine
import com.example.ui.theme.WhisprSurface
import com.example.ui.theme.WhisprInk

@Composable
fun FeaturesScreen() {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 270.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(modifier = Modifier.padding(bottom = 6.dp)) {
                Text(
                    text = "Features",
                    style = MaterialTheme.typography.headlineLarge,
                    color = WhisprInk,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Everything Whispr can do, and how to use it. Hold your talk button or floating pill to try any of these.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WhisprMuted,
                )
            }
        }

        items(WHISPR_FEATURE_GUIDES, key = { it.number }) { guide ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WhisprSurface,
                border = BorderStroke(1.dp, WhisprLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row {
                        Text(
                            text = guide.number,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = WhisprAccent,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = guide.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = WhisprInk,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = guide.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WhisprMuted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(34.dp)
                                .background(WhisprAccent, RoundedCornerShape(2.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = guide.example,
                            style = MaterialTheme.typography.bodyMedium,
                            color = WhisprInk,
                        )
                    }
                }
            }
        }
    }
}
