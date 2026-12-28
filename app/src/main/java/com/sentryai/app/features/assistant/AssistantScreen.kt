package com.sentryai.app.features.assistant

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sentryai.app.domain.assistant.QuestionAnswerer

@Composable
fun AssistantRoute(viewModel: AssistantViewModel = hiltViewModel()) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    val shown = messages.filter { it.text.contains(search.trim(), ignoreCase = true) }
    val list = rememberLazyListState()
    val context = LocalContext.current

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            val heard = it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            // Hands-free: what was heard is sent at once and the answer is read out.
            if (heard != null) viewModel.ask(heard, aloud = true)
        }
    }

    LaunchedEffect(messages.size) {
        if (shown.isNotEmpty()) list.animateScrollToItem(shown.lastIndex)
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("AI Assistant", style = MaterialTheme.typography.headlineSmall)
                Text("Rule-based answers from detection data", style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = viewModel::clear) { Text("Clear") }
        }

        if (messages.size > 6) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search this chat") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        LazyColumn(
            state = list,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(shown, key = { it.id }) { message ->
                val colors = if (message.fromUser) {
                    CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                } else {
                    CardDefaults.cardColors()
                }
                Card(Modifier.fillMaxWidth(), colors = colors) {
                    Column(Modifier.padding(12.dp)) {
                        Text(message.text)
                        if (!message.fromUser) {
                            Row {
                                TextButton(onClick = { viewModel.speak(message.text) }) { Text("Read aloud") }
                                TextButton(onClick = {
                                    context.getSystemService(ClipboardManager::class.java)
                                        .setPrimaryClip(ClipData.newPlainText("Answer", message.text))
                                }) { Text("Copy") }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuestionAnswerer.SUGGESTIONS.forEach {
                AssistChip(onClick = { viewModel.ask(it) }, label = { Text(it) })
            }
        }

        notice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("Ask about the scene") },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 3,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                        )
                        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    notice = try {
                        speech.launch(intent)
                        null
                    } catch (_: ActivityNotFoundException) {
                        "No speech recognition app is installed."
                    }
                },
                modifier = Modifier.weight(1f),
            ) { Text("Talk") }
            Button(
                onClick = {
                    viewModel.ask(input)
                    input = ""
                },
                enabled = input.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) { Text("Send") }
        }
    }
}
