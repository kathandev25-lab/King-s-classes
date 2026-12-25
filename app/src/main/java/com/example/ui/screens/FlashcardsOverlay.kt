package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.HapticFeedbackHelper
import com.example.data.Flashcard
import com.example.data.StudyDocument

private enum class FlashcardFilter(val label: String) {
    ALL("All"),
    LEARNING("Still Learning"),
    MASTERED("Got It")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardsOverlay(
    flashcards: List<Flashcard>,
    documents: List<StudyDocument>,
    isGenerating: Boolean,
    onGenerate: (docId: String, count: Int) -> Unit,
    onMarkCard: (card: Flashcard, mastered: Boolean) -> Unit,
    onDeleteCard: (cardId: String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current

    var selectedDocId by remember { mutableStateOf("") }
    var selectedCount by remember { mutableIntStateOf(8) }
    var filter by remember { mutableStateOf(FlashcardFilter.ALL) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var showHint by remember { mutableStateOf(false) }
    var showGeneratorPanel by remember { mutableStateOf(flashcards.isEmpty()) }

    val filteredCards = remember(flashcards, filter, selectedDocId) {
        flashcards.filter { card ->
            val docMatch = selectedDocId.isBlank() || card.documentId == selectedDocId
            val statusMatch = when (filter) {
                FlashcardFilter.ALL -> true
                FlashcardFilter.LEARNING -> !card.mastered
                FlashcardFilter.MASTERED -> card.mastered
            }
            docMatch && statusMatch
        }
    }

    LaunchedEffect(filteredCards.size) {
        if (currentIndex >= filteredCards.size) {
            currentIndex = (filteredCards.size - 1).coerceAtLeast(0)
            isFlipped = false
            showHint = false
        }
    }

    LaunchedEffect(flashcards.size) {
        if (flashcards.isNotEmpty() && showGeneratorPanel && !isGenerating) {
            // Keep panel usable when toggled, only auto-collapse if user just had 0 cards
        }
    }

    val activeCard = filteredCards.getOrNull(currentIndex)
    val masteredCount = flashcards.count { it.mastered }
    val learningCount = flashcards.size - masteredCount

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "flashcard_flip"
    )
    val cameraDistance = 14f * LocalDensity.current.density

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Flashcards",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (flashcards.isNotEmpty()) {
                            Text(
                                text = "$masteredCount/${flashcards.size} mastered",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("flashcards_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            HapticFeedbackHelper.tap(context)
                            showGeneratorPanel = !showGeneratorPanel
                        },
                        modifier = Modifier.testTag("flashcards_toggle_generator")
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (showGeneratorPanel) "Hide" else "New Deck")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Generator Panel
                if (showGeneratorPanel || flashcards.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Generate Exam Flashcards from PDF",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (documents.isEmpty()) {
                                Text(
                                    text = "Upload a study PDF in your Library first to turn its core concepts into crisp active-recall flashcards.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "Source Document",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp)
                                ) {
                                    item {
                                        FilterChip(
                                            selected = selectedDocId.isBlank(),
                                            onClick = {
                                                HapticFeedbackHelper.tap(context)
                                                selectedDocId = ""
                                            },
                                            label = { Text("All PDFs") },
                                            modifier = Modifier.testTag("flashcards_doc_all")
                                        )
                                    }
                                    items(documents, key = { it.id }) { doc ->
                                        FilterChip(
                                            selected = selectedDocId == doc.id,
                                            onClick = {
                                                HapticFeedbackHelper.tap(context)
                                                selectedDocId = doc.id
                                            },
                                            label = {
                                                Text(
                                                    doc.title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Cards:",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    listOf(6, 8, 12).forEach { count ->
                                        FilterChip(
                                            selected = selectedCount == count,
                                            onClick = {
                                                HapticFeedbackHelper.tap(context)
                                                selectedCount = count
                                            },
                                            label = { Text("$count") }
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        HapticFeedbackHelper.tap(context)
                                        onGenerate(selectedDocId, selectedCount)
                                        showGeneratorPanel = false
                                    },
                                    enabled = !isGenerating,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("flashcards_generate_button")
                                ) {
                                    if (isGenerating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Creating Exam Cards...")
                                    } else {
                                        Icon(Icons.Rounded.Style, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Generate $selectedCount Flashcards")
                                    }
                                }
                            }
                        }
                    }
                }

                if (isGenerating && !showGeneratorPanel) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Generating high-yield flashcards from your PDF...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Filter bar
                if (flashcards.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FlashcardFilter.entries.forEach { f ->
                            val count = when (f) {
                                FlashcardFilter.ALL -> flashcards.size
                                FlashcardFilter.LEARNING -> learningCount
                                FlashcardFilter.MASTERED -> masteredCount
                            }
                            FilterChip(
                                selected = filter == f,
                                onClick = {
                                    HapticFeedbackHelper.tap(context)
                                    filter = f
                                    currentIndex = 0
                                    isFlipped = false
                                    showHint = false
                                },
                                label = { Text("${f.label} ($count)") },
                                modifier = Modifier.testTag("flashcards_filter_${f.name.lowercase()}")
                            )
                        }
                    }

                    // Overall progress bar
                    LinearProgressIndicator(
                        progress = {
                            if (flashcards.isEmpty()) 0f else masteredCount.toFloat() / flashcards.size.toFloat()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                }

                // Active 3D Flip Card
                if (activeCard != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Card ${currentIndex + 1} of ${filteredCards.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (activeCard.mastered) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Mastered",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteCard(activeCard.id) },
                                modifier = Modifier.testTag("flashcards_delete_button")
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete flashcard",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    // 3D Flippable Card
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 270.dp)
                            .graphicsLayer {
                                rotationY = rotation
                                this.cameraDistance = cameraDistance
                            }
                            .clickable {
                                HapticFeedbackHelper.flip(context)
                                isFlipped = !isFlipped
                            }
                            .testTag("flashcards_flip_card"),
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (rotation <= 90f) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            if (rotation <= 90f) MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 270.dp)
                                .padding(24.dp)
                                .graphicsLayer {
                                    if (rotation > 90f) rotationY = 180f
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (rotation <= 90f) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = activeCard.topic.ifBlank { "Key Concept" },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = activeCard.front,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                    if (activeCard.hint.isNotBlank() && showHint) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                text = "Hint: ${activeCard.hint}",
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Flip,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Tap card to reveal answer",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "ANSWER",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = activeCard.back,
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (activeCard.docTitle.isNotBlank()) {
                                        Text(
                                            text = "From: ${activeCard.docTitle}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Hint + Prev/Next controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (currentIndex > 0) {
                                    HapticFeedbackHelper.tap(context)
                                    currentIndex--
                                    isFlipped = false
                                    showHint = false
                                }
                            },
                            enabled = currentIndex > 0
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous card")
                        }

                        if (activeCard.hint.isNotBlank() && !isFlipped) {
                            TextButton(
                                onClick = {
                                    HapticFeedbackHelper.tap(context)
                                    showHint = !showHint
                                },
                                modifier = Modifier.testTag("flashcards_hint_button")
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (showHint) "Hide Hint" else "Show Hint")
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    HapticFeedbackHelper.flip(context)
                                    isFlipped = !isFlipped
                                }
                            ) {
                                Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isFlipped) "Show Question" else "Show Answer")
                            }
                        }

                        IconButton(
                            onClick = {
                                if (currentIndex < filteredCards.lastIndex) {
                                    HapticFeedbackHelper.tap(context)
                                    currentIndex++
                                    isFlipped = false
                                    showHint = false
                                }
                            },
                            enabled = currentIndex < filteredCards.lastIndex
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next card")
                        }
                    }

                    // Self-rating buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onMarkCard(activeCard, false)
                                isFlipped = false
                                showHint = false
                                if (currentIndex < filteredCards.lastIndex) currentIndex++
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("flashcards_still_learning_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Still Learning")
                        }

                        Button(
                            onClick = {
                                onMarkCard(activeCard, true)
                                isFlipped = false
                                showHint = false
                                if (filter == FlashcardFilter.ALL && currentIndex < filteredCards.lastIndex) {
                                    currentIndex++
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("flashcards_got_it_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Got It!")
                        }
                    }
                } else if (flashcards.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (filter == FlashcardFilter.LEARNING) "All caught up!" else "No cards in this filter",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (filter == FlashcardFilter.LEARNING) {
                                    "You've mastered every card in this deck. Switch to All or generate a new deck!"
                                } else {
                                    "Mark cards as 'Got It!' to see them here."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = { filter = FlashcardFilter.ALL }) {
                                Text("Show All Cards")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
