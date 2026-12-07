package com.shaeed.fcmclient.myui.sms

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.shaeed.fcmclient.data.MessageEntity
import com.shaeed.fcmclient.util.UtilFunctions.formatTimestamp
import com.shaeed.fcmclient.viewmodel.ContactViewModel
import com.shaeed.fcmclient.viewmodel.ContactViewModelFactory
import com.shaeed.fcmclient.viewmodel.InboxViewModel
import com.shaeed.fcmclient.viewmodel.InboxViewModelFactory
import com.shaeed.fcmclient.viewmodel.SearchResults

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(navController: NavController, viewModel: InboxViewModel = viewModel(factory = InboxViewModelFactory(LocalContext.current))) {
    val conversations by viewModel.conversations.collectAsState()
    val contactViewModel: ContactViewModel = viewModel(factory = ContactViewModelFactory(LocalContext.current))
    val phonebook by contactViewModel.phonebook.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val searchActive by viewModel.isSearchActive.collectAsState()

    // Inbox is the start destination, so without this, Back while searching would exit the app.
    BackHandler(enabled = searchActive) { viewModel.closeSearch() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searchActive) {
                        SearchField(
                            query = searchQuery,
                            onQueryChange = viewModel::onSearchQueryChange,
                            onClear = viewModel::clearSearchQuery
                        )
                    } else {
                        Text("Inbox")
                    }
                },
                navigationIcon = {
                    if (searchActive) {
                        IconButton(onClick = viewModel::closeSearch) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close search")
                        }
                    }
                },
                actions = {
                    if (!searchActive) {
                        IconButton(onClick = viewModel::openSearch) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!searchActive) {
                FloatingActionButton(
                    onClick = { navController.navigate("inbox/newMessage") }
                ) {
                    Icon(Icons.Default.Sms, contentDescription = "New Message")
                }
            }
        }
    ) { innerPadding ->
        val modifier = Modifier
            .padding(innerPadding)
            .fillMaxSize()

        if (searchActive) {
            SearchResultsList(
                query = searchQuery.trim(),
                matchingConversations = filterConversations(conversations, phonebook, searchQuery),
                results = searchResults,
                phonebook = phonebook,
                onOpenConversation = { convo ->
                    navController.navigate("conversation/${convo.sender}/${convo.senderNormalized}")
                },
                onDeleteConversation = viewModel::deleteMessages,
                modifier = modifier
            )
        } else {
            LazyColumn(modifier = modifier) {
                items(conversations, key = { it.senderNormalized }) { convo ->
                    ConversationRow(
                        convo = convo,
                        contactName = phonebook[convo.senderNormalized] ?: convo.sender,
                        onClick = { navController.navigate("conversation/${convo.sender}/${convo.senderNormalized}") },
                        onDelete = { viewModel.deleteMessages(convo.senderNormalized) }
                    )
                }
            }
        }
    }
}

/**
 * Conversations whose contact name or phone number contains [query], ignoring case.
 * Contact names only exist in the UI layer's phonebook, so this match cannot be done in SQL;
 * message bodies are searched in the database instead (see [InboxViewModel.searchResults]).
 */
internal fun filterConversations(
    conversations: List<MessageEntity>,
    phonebook: Map<String, String>,
    query: String
): List<MessageEntity> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return emptyList()
    return conversations.filter { convo ->
        val name = phonebook[convo.senderNormalized]
        name?.contains(trimmed, ignoreCase = true) == true ||
                convo.sender.contains(trimmed, ignoreCase = true) ||
                convo.senderNormalized.contains(trimmed, ignoreCase = true)
    }
}

/**
 * A window of [body] around the first occurrence of [query], so that a match deep inside a long
 * message stays visible instead of being cut off by the preview's ellipsis.
 */
internal fun matchSnippet(body: String, query: String, radius: Int = 30): String {
    val trimmed = query.trim()
    val index = if (trimmed.isEmpty()) -1 else body.indexOf(trimmed, ignoreCase = true)
    if (index < 0) return body.take(radius * 2)

    val start = (index - radius).coerceAtLeast(0)
    val end = (index + trimmed.length + radius).coerceAtMost(body.length)
    val prefix = if (start > 0) "…" else ""
    val suffix = if (end < body.length) "…" else ""
    return prefix + body.substring(start, end) + suffix
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    // Only grab focus for a fresh search, so returning from a conversation with a query still
    // in the box does not pop the keyboard again.
    val autoFocus = remember { query.isEmpty() }
    LaunchedEffect(Unit) {
        if (autoFocus) runCatching { focusRequester.requestFocus() }
    }

    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        placeholder = { Text("Search messages") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                }
            }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun SearchResultsList(
    query: String,
    matchingConversations: List<MessageEntity>,
    results: SearchResults,
    phonebook: Map<String, String>,
    onOpenConversation: (MessageEntity) -> Unit,
    onDeleteConversation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (query.isEmpty()) {
        EmptySearchState("Search by contact, number or message text", modifier)
        return
    }
    // Body hits lag the typed query by the debounce, so only trust them once they catch up.
    val messagesAreCurrent = results.query == query
    val matchingMessages = if (messagesAreCurrent) results.messages else emptyList()
    if (matchingConversations.isEmpty() && matchingMessages.isEmpty()) {
        if (messagesAreCurrent) EmptySearchState("No results for \"$query\"", modifier)
        return
    }

    LazyColumn(modifier = modifier) {
        if (matchingConversations.isNotEmpty()) {
            item { SectionHeader("Conversations") }
            items(matchingConversations, key = { "convo-${it.senderNormalized}" }) { convo ->
                ConversationRow(
                    convo = convo,
                    contactName = phonebook[convo.senderNormalized] ?: convo.sender,
                    onClick = { onOpenConversation(convo) },
                    onDelete = { onDeleteConversation(convo.senderNormalized) }
                )
            }
        }
        if (matchingMessages.isNotEmpty()) {
            item { SectionHeader("Messages (${matchingMessages.size})") }
            items(matchingMessages, key = { "msg-${it.id}" }) { message ->
                MessageSearchResultItem(
                    message = message,
                    contactName = phonebook[message.senderNormalized] ?: message.sender,
                    query = query,
                    onClick = { onOpenConversation(message) }
                )
                HorizontalDivider(Modifier, DividerDefaults.Thickness, DividerDefaults.color)
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun EmptySearchState(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MessageSearchResultItem(
    message: MessageEntity,
    contactName: String,
    query: String,
    onClick: () -> Unit
) {
    val snippet = matchSnippet(message.body, query)
    val highlighted = buildAnnotatedString {
        val index = snippet.indexOf(query, ignoreCase = true)
        if (index < 0) {
            append(snippet)
        } else {
            append(snippet.substring(0, index))
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                append(snippet.substring(index, index + query.length))
            }
            append(snippet.substring(index + query.length))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = contactName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = formatTimestamp(message.timestamp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = highlighted,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A conversation row plus its divider and long-press delete confirmation. */
@Composable
private fun ConversationRow(
    convo: MessageEntity,
    contactName: String,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    ConversationListItem(
        convo,
        contactName,
        onClick = onClick,
        onLongPress = { showDialog = true }
    )
    HorizontalDivider(Modifier, DividerDefaults.Thickness, DividerDefaults.color)

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Delete Conversation") },
            text = { Text("Are you sure you want to delete all messages with $contactName?") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDialog = false
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ConversationListItem(
    convo: MessageEntity,
    contactName: String,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable (
                onClick = { onClick() },
                onLongClick = { onLongPress() }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Circle with sender's initial
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = contactName.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.width(12.dp))
        // Contact name
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = contactName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = formatTimestamp(convo.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            // Message content
            Text(
                text = convo.body.take(50),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (!convo.read) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}
