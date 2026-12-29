package com.carlos.jellyfinclient.ui.person

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.toUserFriendlyMessage
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.components.ErrorState
import com.carlos.jellyfinclient.ui.components.LoadingState
import com.carlos.jellyfinclient.ui.components.PosterCard
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

@Composable
fun PersonItemsScreen(
    repository: JellyfinRepository,
    serverUrl: String,
    personId: String,
    personName: String,
    onOpenDetail: (String) -> Unit,
    onBack: () -> Unit,
) {
    var items by remember(personId) { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var loading by remember(personId) { mutableStateOf(true) }
    var error by remember(personId) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        loading = true
        error = null
        scope.launch {
            repository.getItemsByPerson(personId)
                .onSuccess { items = it }
                .onFailure { error = it.toUserFriendlyMessage("Error cargando títulos de $personName") }
            loading = false
        }
    }

    LaunchedEffect(personId) { load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = JellyfinColors.OnBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = personName, style = MaterialTheme.typography.titleLarge)
                if (!loading && error == null) {
                    Text(
                        text = "${items.size} títulos en tu servidor",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        when {
            loading -> LoadingState()
            error != null -> ErrorState(message = error.orEmpty(), onRetry = { load() })
            items.isEmpty() -> Text(
                text = "No hay películas ni series de $personName en tu servidor.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(24.dp),
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items, key = { it.id }) { item ->
                    PosterCard(
                        item = item,
                        serverUrl = serverUrl,
                        onClick = { onOpenDetail(item.id) },
                    )
                }
            }
        }
    }
}
