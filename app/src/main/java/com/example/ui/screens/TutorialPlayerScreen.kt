package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.BannerArtwork
import com.example.ui.theme.DeepSlateTeal
import com.example.ui.tutorial.TutorialCatalog
import com.example.ui.tutorial.TutorialTarget
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialPlayerScreen(
    onBack: () -> Unit,
    onCompleted: () -> Unit,
    onJumpToTarget: (TutorialTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val chapters = TutorialCatalog.chapters
    var chapterIndex by remember { mutableIntStateOf(0) }
    var elapsedInChapter by remember { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(true) }
    var isHinglish by remember { mutableStateOf(true) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var ttsReady by remember { mutableStateOf(false) }

    val activeChapter = chapters[chapterIndex]
    val totalVideoSec = TutorialCatalog.totalDurationSec
    val globalElapsedSec = (TutorialCatalog.chapterStartSec(chapterIndex) + elapsedInChapter).toInt()
        .coerceIn(0, totalVideoSec)

    // Initialize Android TextToSpeech for real spoken voiceover narration
    val tts = remember(context) {
        var engineRef: TextToSpeech? = null
        engineRef = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engineRef?.language = Locale("en", "IN")
                ttsReady = true
            }
        }
        engineRef
    }

    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    // Speak active chapter caption when playing or language/chapter changes
    LaunchedEffect(chapterIndex, isPlaying, voiceEnabled, isHinglish, ttsReady, playbackSpeed) {
        if (!ttsReady) return@LaunchedEffect
        if (!isPlaying || !voiceEnabled) {
            tts.stop()
            return@LaunchedEffect
        }
        val locale = if (isHinglish) Locale("hi", "IN") else Locale("en", "IN")
        val langResult = tts.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.language = Locale("en", "IN")
        }
        tts.setSpeechRate(playbackSpeed)
        val speechText = if (isHinglish) activeChapter.captionHi else activeChapter.captionEn
        tts.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, activeChapter.id)
    }

    // Auto-advance timer emulating smooth video playback
    LaunchedEffect(chapterIndex, isPlaying, playbackSpeed) {
        while (isPlaying) {
            delay(100L)
            elapsedInChapter += 0.1f * playbackSpeed
            if (elapsedInChapter >= activeChapter.durationSec) {
                if (chapterIndex < chapters.lastIndex) {
                    chapterIndex += 1
                    elapsedInChapter = 0f
                } else {
                    elapsedInChapter = activeChapter.durationSec.toFloat()
                    isPlaying = false
                    onCompleted()
                }
            }
        }
    }

    val kenBurnsTransition = rememberInfiniteTransition(label = "ken_burns")
    val zoom by kenBurnsTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "zoom"
    )
    val panX by kenBurnsTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "panX"
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isHinglish) "App Video Guide" else "App Video Tutorial",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Chapter ${activeChapter.number} of ${chapters.size} • ${TutorialCatalog.formatTime(totalVideoSec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tutorial_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { voiceEnabled = !voiceEnabled },
                        modifier = Modifier.testTag("tutorial_voice_toggle")
                    ) {
                        Icon(
                            imageVector = if (voiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (voiceEnabled) "Mute voiceover" else "Enable voiceover",
                            tint = if (voiceEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Video player stage
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = DeepSlateTeal),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                                .clickable { isPlaying = !isPlaying }
                        ) {
                            AnimatedContent(
                                targetState = activeChapter,
                                transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(300)) },
                                label = "chapter_slide"
                            ) { chapter ->
                                BannerArtwork(
                                    resId = chapter.imageRes,
                                    contentDescription = if (isHinglish) chapter.titleHi else chapter.titleEn,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = if (isPlaying) zoom else 1f
                                            scaleY = if (isPlaying) zoom else 1f
                                            translationX = if (isPlaying) panX else 0f
                                        }
                                )
                            }

                            // Cinematic dark gradient scrim
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.35f),
                                                Color.Black.copy(alpha = 0.12f),
                                                DeepSlateTeal.copy(alpha = 0.92f)
                                            )
                                        )
                                    )
                            )

                            // Top badge overlay
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = if (isHinglish) activeChapter.badgeHi else activeChapter.badgeEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = 0.55f)
                                ) {
                                    Text(
                                        text = "%02d / %02d".format(activeChapter.number, chapters.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            // Center play indicator when paused
                            if (!isPlaying) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .size(60.dp)
                                        .align(Alignment.Center)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Play tutorial",
                                            tint = Color.White,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                            }

                            // Live subtitle/caption bar
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = if (isHinglish) activeChapter.titleHi else activeChapter.titleEn,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isHinglish) activeChapter.captionHi else activeChapter.captionEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Video transport controls
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Slider(
                                value = globalElapsedSec.toFloat(),
                                onValueChange = { targetSec ->
                                    var remaining = targetSec
                                    for (i in chapters.indices) {
                                        val dur = chapters[i].durationSec
                                        if (remaining <= dur || i == chapters.lastIndex) {
                                            chapterIndex = i
                                            elapsedInChapter = remaining.coerceIn(0f, dur.toFloat())
                                            break
                                        }
                                        remaining -= dur
                                    }
                                },
                                valueRange = 0f..totalVideoSec.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = MaterialTheme.colorScheme.tertiary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${TutorialCatalog.formatTime(globalElapsedSec)} / ${TutorialCatalog.formatTime(totalVideoSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (chapterIndex > 0) {
                                                chapterIndex -= 1
                                                elapsedInChapter = 0f
                                            } else {
                                                elapsedInChapter = 0f
                                            }
                                        },
                                        modifier = Modifier.testTag("tutorial_prev_button")
                                    ) {
                                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous chapter", tint = Color.White)
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                if (!isPlaying && chapterIndex == chapters.lastIndex && elapsedInChapter >= activeChapter.durationSec) {
                                                    chapterIndex = 0
                                                    elapsedInChapter = 0f
                                                }
                                                isPlaying = !isPlaying
                                            }
                                            .testTag("tutorial_play_pause_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = if (isPlaying) "Pause" else "Play",
                                                tint = DeepSlateTeal,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            if (chapterIndex < chapters.lastIndex) {
                                                chapterIndex += 1
                                                elapsedInChapter = 0f
                                            }
                                        },
                                        modifier = Modifier.testTag("tutorial_next_button")
                                    ) {
                                        Icon(Icons.Filled.SkipNext, contentDescription = "Next chapter", tint = Color.White)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            playbackSpeed = when {
                                                playbackSpeed < 1.1f -> 1.25f
                                                playbackSpeed < 1.4f -> 1.5f
                                                else -> 1f
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Speed, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${if (playbackSpeed == 1f) "1" else playbackSpeed}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Language toggle
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = isHinglish,
                        onClick = { isHinglish = true },
                        label = { Text("Hinglish (Hindi + English)") },
                        modifier = Modifier.testTag("tutorial_lang_hinglish")
                    )
                    FilterChip(
                        selected = !isHinglish,
                        onClick = { isHinglish = false },
                        label = { Text("English") },
                        modifier = Modifier.testTag("tutorial_lang_english")
                    )
                }
            }

            // Key steps card for current chapter + direct jump button
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isHinglish) "Is step mein kya seekhenge:" else "What you'll learn in this step:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val bullets = if (isHinglish) activeChapter.bulletsHi else activeChapter.bulletsEn
                        bullets.forEach { bullet ->
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Button(
                            onClick = {
                                isPlaying = false
                                onCompleted()
                                onJumpToTarget(activeChapter.target)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("tutorial_try_feature_button")
                        ) {
                            Text(if (isHinglish) activeChapter.ctaHi else activeChapter.ctaEn)
                        }
                    }
                }
            }

            // Chapter playlist header
            item {
                Text(
                    text = if (isHinglish) "Saare Video Chapters (${chapters.size})" else "All Tutorial Chapters (${chapters.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }

            itemsIndexed(chapters, key = { _, ch -> ch.id }) { idx, chapter ->
                val isActive = idx == chapterIndex
                val isDone = idx < chapterIndex
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    tonalElevation = if (isActive) 2.dp else 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            chapterIndex = idx
                            elapsedInChapter = 0f
                            isPlaying = true
                        }
                        .testTag("tutorial_chapter_${chapter.number}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = when {
                                isActive -> MaterialTheme.colorScheme.primary
                                isDone -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Watched",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Text(
                                        text = "${chapter.number}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHinglish) chapter.titleHi else chapter.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${TutorialCatalog.formatTime(chapter.durationSec)} • ${if (isHinglish) chapter.badgeHi else chapter.badgeEn}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isActive) {
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (elapsedInChapter / chapter.durationSec).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
