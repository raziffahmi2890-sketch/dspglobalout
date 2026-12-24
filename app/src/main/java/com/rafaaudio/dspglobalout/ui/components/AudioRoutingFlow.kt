package com.rafaaudio.dspglobalout.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class RoutingItem(
    val id: String,
    val name: String,
    val icon: ImageVector,
    val isEnabled: Boolean,
    val description: String
)

@Composable
fun AudioRoutingFlow(
    routingOrder: List<String>,
    moduleStates: Map<String, Boolean>,
    onToggleModule: (String) -> Unit,
    onMoveModule: (String, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val allNodes = listOf(
        RoutingItem("system", "Tracks", Icons.Rounded.PhoneAndroid, true, "Local files"),
        RoutingItem("eq", "Param EQ", Icons.Rounded.Equalizer, moduleStates["eq"] ?: true, "5-Band PEQ"),
        RoutingItem("dynamics", "Dyn EQ", Icons.Rounded.Compress, moduleStates["dynamics"] ?: true, "4-band MBC"),
        RoutingItem("tube", "Tube Sat", Icons.Rounded.Whatshot, moduleStates["tube"] ?: false, "Harmonic Stage"),
        RoutingItem("imager", "Imager", Icons.Rounded.SurroundSound, moduleStates["imager"] ?: true, "Stereo Widener"),
        RoutingItem("limiter", "Limiter", Icons.Rounded.Shield, moduleStates["limiter"] ?: true, "Brickwall Peak"),
        RoutingItem("output", "Output", Icons.Rounded.Speaker, true, "Mixed tracks")
    )

    val nodesById = allNodes.associateBy { it.id }
    val orderedNodes = listOfNotNull(nodesById["system"]) +
        routingOrder.distinct().mapNotNull(nodesById::get) +
        listOfNotNull(nodesById["output"]) +
        allNodes.filter { item ->
            item.id != "system" && item.id != "output" && item.id !in routingOrder
        }
    val scrollState = rememberScrollState()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "DSP Signal Routing Flow",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                orderedNodes.forEachIndexed { index, node ->
                    RoutingNodeCard(
                        item = node,
                        onToggle = { if (node.id != "system" && node.id != "output") onToggleModule(node.id) },
                        onMoveUp = { onMoveModule(node.id, -1) },
                        onMoveDown = { onMoveModule(node.id, 1) },
                        canMove = node.id in routingOrder,
                        canMoveUp = routingOrder.indexOf(node.id) > 0,
                        canMoveDown = routingOrder.indexOf(node.id) in 0 until routingOrder.lastIndex
                    )
                    if (index < orderedNodes.size - 1) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowForward,
                            contentDescription = "Flow Arrow",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RoutingNodeCard(
    item: RoutingItem,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    canMove: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean
) {
    val containerColor = if (item.isEnabled) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    val contentColor = if (item.isEnabled) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    }

    Surface(
        onClick = onToggle,
        enabled = item.id != "system" && item.id != "output",
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = Modifier.width(90.dp)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.name,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                color = contentColor,
                maxLines = 1
            )
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                color = contentColor.copy(alpha = 0.8f),
                maxLines = 1
            )
            if (canMove) {
                Row(horizontalArrangement = Arrangement.Center) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = canMoveUp,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Move ${item.name} earlier",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = canMoveDown,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Move ${item.name} later",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
