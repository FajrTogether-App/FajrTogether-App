package com.fajr.together.ui.race

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fajr.together.data.PublicGroupInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupRaceScreen(
    groups: List<PublicGroupInfo>,
    currentGroupCode: String,
    userZone: String,
    onBack: () -> Unit
) {
    // 0: الأكثر نجوماً, 1: الأكثر أعضاءً, 2: الأعلى معدلاً
    var sortMode by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var onlyMyZone by remember { mutableStateOf(false) }

    val sortedGroups = remember(groups, sortMode) {
        when (sortMode) {
            1 -> groups.sortedByDescending { it.memberCount }
            2 -> groups.sortedByDescending { it.averageStars }
            else -> groups.sortedByDescending { it.totalStars }
        }
    }

    val filteredGroups = sortedGroups.mapIndexed { idx, g -> (idx + 1) to g }.filter { (_, g) ->
        val matchQuery = searchQuery.isBlank() ||
            g.groupName.contains(searchQuery, ignoreCase = true) ||
            g.zone.contains(searchQuery, ignoreCase = true)
        val matchZone = !onlyMyZone || g.zone.contains(userZone, ignoreCase = true)
        matchQuery && matchZone
    }

    val myRankPair = sortedGroups.mapIndexed { idx, g -> (idx + 1) to g }
        .find { it.second.groupCode == currentGroupCode }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "سباق المجموعات والمراتب",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (myRankPair != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ترتيب مجموعتك: #${myRankPair.first} (${myRankPair.second.groupName})",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "⭐ ${myRankPair.second.totalStars} • 👥 ${myRankPair.second.memberCount}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = "﴿وَفِي ذَٰلِكَ فَلْيَتَنَافَسِ الْمُتَنَافِسُونَ﴾ — اجعل نيتك خالصة لله وإعانة إخوانك على صلاة الفجر.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(12.dp)
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("ابحث بالمنطقة أو اسم المجموعة") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = sortMode == 0,
                    onClick = { sortMode = 0 },
                    label = { Text("الأكثر نجوماً") },
                    leadingIcon = { Icon(Icons.Default.Stars, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = sortMode == 1,
                    onClick = { sortMode = 1 },
                    label = { Text("الأكثر أعضاءً") },
                    leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = sortMode == 2,
                    onClick = { sortMode = 2 },
                    label = { Text("الأعلى معدلاً") }
                )
            }

            FilterChip(
                selected = onlyMyZone,
                onClick = { onlyMyZone = !onlyMyZone },
                label = { Text("مجموعات منطقتي ($userZone)") },
                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(filteredGroups, key = { _, pair -> pair.second.groupCode }) { _, (rank, group) ->
                    val medalColor = when (rank) {
                        1 -> Color(0xFFFFD54F)
                        2 -> Color(0xFFE0E0E0)
                        3 -> Color(0xFFFFAB91)
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val isMyGroup = group.groupCode == currentGroupCode

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isMyGroup) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = medalColor.copy(alpha = 0.2f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        if (rank <= 3) {
                                            Icon(
                                                imageVector = Icons.Default.EmojiEvents,
                                                contentDescription = null,
                                                tint = medalColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                        }
                                        Text(
                                            text = "#$rank",
                                            fontWeight = FontWeight.ExtraBold,
                                            color = medalColor
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = group.groupName,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "📍 ${group.zone} • المدير: ${group.adminName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "⭐ ${group.totalStars}",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "👥 ${group.memberCount} عضو",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
